import { createClient } from "npm:@supabase/supabase-js@2"

const MODEL_ID = "gemini-3-flash-preview"

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } })

Deno.serve(async (req) => {
  try {
    // Runs as the caller, so row level security only returns their own meters and usage
    const supabase = createClient(
      Deno.env.get("SUPABASE_URL")!,
      Deno.env.get("SUPABASE_ANON_KEY")!,
      { global: { headers: { Authorization: req.headers.get("Authorization") ?? "" } } },
    )

    const { meterId } = await req.json()

    const { data: meter, error: meterError } = await supabase
      .from("meters")
      .select("balance_kwh")
      .eq("id", meterId)
      .maybeSingle()
    if (meterError) throw meterError
    if (!meter) return json({ error: "Meter not found" }, 404)

    const sevenDaysAgo = new Date(Date.now() - 7 * 24 * 60 * 60 * 1000)
    const { data: usage, error: usageError } = await supabase
      .from("usage_hourly")
      .select("usage_kwh, logged_at")
      .eq("meter_id", meterId)
      .gte("logged_at", sevenDaysAgo.toISOString())
      .order("logged_at")
    if (usageError) throw usageError

    const totals: Record<string, number> = {}
    for (const hour of usage) {
      const date = hour.logged_at.split("T")[0]
      totals[date] = (totals[date] ?? 0) + hour.usage_kwh
    }
    const dailyUsage = Object.entries(totals).map(([date, kwh]) => ({
      date,
      totalUsageKwh: Number(kwh.toFixed(2)),
    }))

    const apiKey = Deno.env.get("GEMINI_API_KEY")
    if (!apiKey) throw new Error("The GEMINI_API_KEY secret is missing")

    const prompt = `You are an energy expert analyzer.
Today's date: ${new Date().toISOString().split("T")[0]}.
Current Meter Balance: ${meter.balance_kwh} kWh.
Daily Usage Summary (last 7 days): ${JSON.stringify(dailyUsage)}.

Tasks:
1. Calculate the daily burn rate based on the summarized daily totals.
2. Using the current balance of ${meter.balance_kwh} kWh, predict exactly when it will hit zero.
3. Write a human-like forecast sentence (e.g., "At your current rate of 2.1 kWh/day, your credit is expected to last until Friday evening, Dec 27").
4. Provide 3 specific, actionable saving tips based on the observed daily usage patterns.

Return ONLY a raw JSON object with this exact structure:
{"forecastDate": "string", "peakUsageDescription": "string", "suggestions": ["string"]}`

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
    return json(JSON.parse(text.replace(/```json|```/g, "").trim()))
  } catch (error) {
    // The details stay in the function's logs
    console.error(error)
    return json({ error: "Couldn't get insights" }, 500)
  }
})
