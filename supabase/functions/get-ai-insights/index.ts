import { createClient } from "npm:@supabase/supabase-js@2"

const MODEL_ID = "gemini-3-flash-preview"
const HOUR_MS = 60 * 60 * 1000
const DAY_MS = 24 * HOUR_MS
const WINDOW_DAYS = 7

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } })

/** The caller's IANA time zone, or UTC when it's missing or not one Deno knows. */
function validTimeZone(timeZone: unknown): string {
  if (typeof timeZone !== "string") return "UTC"
  try {
    new Intl.DateTimeFormat("en-GB", { timeZone })
    return timeZone
  } catch {
    return "UTC"
  }
}

/** "Friday evening, 27 Dec" in the caller's time zone. */
function describeMoment(moment: Date, timeZone: string): string {
  const format = (options: Intl.DateTimeFormatOptions) =>
    new Intl.DateTimeFormat("en-GB", { timeZone, ...options }).format(moment)
  const weekday = format({ weekday: "long" })
  const hour = Number(format({ hour: "numeric", hourCycle: "h23" }))
  const when =
    hour < 5 ? `early ${weekday} morning`
    : hour < 12 ? `${weekday} morning`
    : hour < 17 ? `${weekday} afternoon`
    : hour < 21 ? `${weekday} evening`
    : `${weekday} night`
  return `${when}, ${format({ day: "numeric", month: "short" })}`
}

/** The forecast sentence the app shows. Worked out here, not by the model, so the date is right. */
function describeRunOut(
  balanceKwh: number,
  kwhPerDay: number | null,
  runsOutAt: Date | null,
  timeZone: string,
): string {
  if (balanceKwh <= 0) return "Your credit has run out. Load a token to top up."
  if (kwhPerDay === null || runsOutAt === null) {
    return `There isn't enough usage in the last ${WINDOW_DAYS} days to forecast when your credit will run out.`
  }

  const rate = `At your current rate of ${kwhPerDay.toFixed(1)} kWh a day`
  const hoursLeft = (runsOutAt.getTime() - Date.now()) / HOUR_MS
  if (hoursLeft <= 0) return `${rate}, your credit has probably run out by now.`
  if (hoursLeft < 1) return `${rate}, your credit is about to run out.`
  if (hoursLeft < 24) {
    const hours = Math.round(hoursLeft)
    return `${rate}, your credit should run out in about ${hours} hour${hours === 1 ? "" : "s"}.`
  }
  if (hoursLeft > 60 * 24) {
    const date = new Intl.DateTimeFormat("en-GB", {
      timeZone, day: "numeric", month: "long", year: "numeric",
    }).format(runsOutAt)
    return `${rate}, your credit should last until about ${date}.`
  }
  return `${rate}, your credit should last until ${describeMoment(runsOutAt, timeZone)}.`
}

Deno.serve(async (req) => {
  try {
    // Runs as the caller, so row level security only returns their own meters and usage
    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_ANON_KEY")!,
      { global: { headers: { Authorization: req.headers.get("Authorization") ?? "" } } },
    )

    const { meterId, timeZone: requestedTimeZone } = await req.json()
    const timeZone = validTimeZone(requestedTimeZone)

    const { data: meter, error: meterError } = await supabase
      .from("meters")
      .select("balance_kwh, usage_synced_at, created_at")
      .eq("id", meterId)
      .maybeSingle()
    if (meterError) throw meterError
    if (!meter) return json({ error: "Meter not found" }, 404)

    // The balance is correct as of the last sync, so measure the rate up to then and count down
    // from then. The window starts no earlier than the meter was added.
    const balanceKwh = Number(meter.balance_kwh)
    const syncedAt = new Date(meter.usage_synced_at)
    const windowStart = new Date(
      Math.max(syncedAt.getTime() - WINDOW_DAYS * DAY_MS, new Date(meter.created_at).getTime()),
    )

    const { data: usage, error: usageError } = await supabase
      .from("usage_hourly")
      .select("usage_kwh, logged_at")
      .eq("meter_id", meterId)
      .gte("logged_at", windowStart.toISOString())
      .lte("logged_at", syncedAt.toISOString())
      .order("logged_at")
    if (usageError) throw usageError

    // Usage is logged at each sync and covers all the time since the one before, so this is
    // total use over elapsed time: an hour with no row isn't an hour with no use. Time when the
    // meter was empty counts as no use, so the rate reads a little low just after a top-up.
    const totalKwh = usage.reduce((sum, hour) => sum + Number(hour.usage_kwh), 0)
    const elapsedMs = syncedAt.getTime() - windowStart.getTime()
    const kwhPerDay = totalKwh > 0 && elapsedMs >= HOUR_MS ? totalKwh / (elapsedMs / DAY_MS) : null
    const runsOutAt = kwhPerDay ? new Date(syncedAt.getTime() + (balanceKwh / kwhPerDay) * DAY_MS) : null
    const forecast = describeRunOut(balanceKwh, kwhPerDay, runsOutAt, timeZone)

    // Daily totals by the caller's calendar, so weekend tips line up with their weekend
    const localDate = new Intl.DateTimeFormat("en-CA", {
      timeZone, year: "numeric", month: "2-digit", day: "2-digit",
    })
    const totals: Record<string, number> = {}
    for (const hour of usage) {
      const date = localDate.format(new Date(hour.logged_at))
      totals[date] = (totals[date] ?? 0) + Number(hour.usage_kwh)
    }
    const dailyUsage = Object.entries(totals).map(([date, kwh]) => ({
      date,
      totalUsageKwh: Number(kwh.toFixed(2)),
    }))

    // The forecast doesn't depend on the model, so a failure here only costs the tips
    let tips = { peakUsageDescription: "", suggestions: [] as string[] }
    try {
      tips = await askForTips(balanceKwh, kwhPerDay, forecast, dailyUsage)
    } catch (error) {
      console.error(error)
    }

    return json({ forecastDate: forecast, ...tips })
  } catch (error) {
    // The details stay in the function's logs
    console.error(error)
    return json({ error: "Couldn't get insights" }, 500)
  }
})

async function askForTips(
  balanceKwh: number,
  kwhPerDay: number | null,
  forecast: string,
  dailyUsage: { date: string; totalUsageKwh: number }[],
): Promise<{ peakUsageDescription: string; suggestions: string[] }> {
  const apiKey = Deno.env.get("GEMINI_API_KEY")
  if (!apiKey) throw new Error("The GEMINI_API_KEY secret is missing")

  const prompt = `You are an energy-saving advisor for a household on a prepaid electricity meter.
Current balance: ${balanceKwh.toFixed(2)} kWh.
Average use: ${kwhPerDay === null ? "unknown" : `${kwhPerDay.toFixed(2)} kWh a day`}.
Forecast already shown to the user: "${forecast}"
Daily usage (last ${WINDOW_DAYS} days, local dates): ${JSON.stringify(dailyUsage)}.

Tasks:
1. In one sentence, describe when usage is highest, based on the daily totals.
2. Give 3 specific, actionable saving tips based on the observed daily usage patterns.
Don't restate or recalculate the forecast.

Return ONLY a raw JSON object with this exact structure:
{"peakUsageDescription": "string", "suggestions": ["string"]}`

  const response = await fetch(
    `https://generativelanguage.googleapis.com/v1beta/models/${MODEL_ID}:generateContent`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey },
      body: JSON.stringify({
        contents: [{ role: "user", parts: [{ text: prompt }] }],
        generationConfig: { temperature: 0.7, responseMimeType: "application/json" },
      }),
    },
  )
  const result = await response.json()
  const text = result.candidates?.[0]?.content?.parts?.[0]?.text
  if (!text) throw new Error(`Gemini returned no answer: ${JSON.stringify(result.error ?? result)}`)

  // Gemini sometimes wraps JSON in a Markdown code block
  const answer = JSON.parse(text.replace(/```json|```/g, "").trim())
  return {
    peakUsageDescription: typeof answer.peakUsageDescription === "string" ? answer.peakUsageDescription : "",
    suggestions: Array.isArray(answer.suggestions)
      ? answer.suggestions.filter((tip: unknown) => typeof tip === "string")
      : [],
  }
}
