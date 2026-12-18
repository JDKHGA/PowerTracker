package com.example.powertracker.data

import com.example.powertracker.models.AIInsightRequest
import com.example.powertracker.models.AIInsightResponse
import com.example.powertracker.models.Meter
import com.example.powertracker.models.NewMeter
import com.example.powertracker.models.Token
import com.example.powertracker.models.UsageLog
import io.github.jan.supabase.functions.functions
import io.github.jan.supabase.postgrest.exception.PostgrestRestException
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Order
import io.ktor.client.call.body
import io.ktor.client.plugins.timeout
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** The meter number or token code has already been added. */
class AlreadyAddedException(cause: Throwable) : Exception("Already added", cause)

/**
 * Meters with their tokens and usage. The database only returns the logged-in user's rows, so
 * queries don't filter by user.
 */
object MeterRepository {

    /** The most rows the API returns for one request */
    private const val PageSize = 1000

    suspend fun getMeters(): List<Meter> {
        AuthRepository.requireUserId()
        return supabase.postgrest.from("meters")
            .select { order("created_at", Order.ASCENDING) }
            .decodeList()
    }

    /** @throws AlreadyAddedException if the user already has a meter with this number */
    suspend fun addMeter(name: String, meterNumber: String, type: String) {
        AuthRepository.requireUserId()
        rejectingDuplicates {
            supabase.postgrest.from("meters").insert(NewMeter(name.trim(), meterNumber.trim(), type))
        }
    }

    /** Deletes every meter, and with them their tokens and usage. */
    suspend fun deleteAllMeters() {
        val userId = AuthRepository.requireUserId()
        supabase.postgrest.from("meters").delete { filter { eq("user_id", userId) } }
    }

    /** Takes the usage since the last sync off the balance and returns the updated meter. */
    suspend fun syncUsage(meterId: String): Meter =
        supabase.postgrest.rpc(
            "sync_meter_usage",
            buildJsonObject { put("p_meter_id", meterId) }
        ).decodeAs()

    /**
     * Saves a token and adds it to the meter's balance in one step.
     *
     * @param purchaseDate an ISO date
     * @throws AlreadyAddedException if this token was already added to the meter
     */
    suspend fun addToken(
        meterId: String,
        code: String,
        amount: Double,
        units: Double,
        purchaseDate: String
    ) {
        rejectingDuplicates {
            supabase.postgrest.rpc(
                "add_token",
                buildJsonObject {
                    put("p_meter_id", meterId)
                    put("p_token_code", code)
                    put("p_amount", amount)
                    put("p_units", units)
                    put("p_purchase_date", purchaseDate)
                }
            )
        }
    }

    /** All tokens, newest first. */
    suspend fun getTokens(): List<Token> = allPages { range ->
        supabase.postgrest.from("tokens").select {
            order("purchase_date", Order.DESCENDING)
            order("id", Order.ASCENDING)
            range(range)
        }.decodeList()
    }

    /** @param since an ISO date */
    suspend fun getTokens(meterId: String, since: String): List<Token> =
        supabase.postgrest.from("tokens").select {
            filter {
                eq("meter_id", meterId)
                gte("purchase_date", since)
            }
        }.decodeList()

    /**
     * Usage added up by hour, oldest first. Covers up to 40 days.
     *
     * @param since an ISO timestamp
     */
    suspend fun getHourlyUsage(meterId: String, since: String): List<UsageLog> =
        supabase.postgrest.from("usage_hourly").select {
            filter {
                eq("meter_id", meterId)
                gte("logged_at", since)
            }
            order("logged_at", Order.ASCENDING)
        }.decodeList()

    /** Every usage reading, newest first. */
    suspend fun getAllUsage(): List<UsageLog> = allPages { range ->
        supabase.postgrest.from("usage_logs").select {
            order("logged_at", Order.DESCENDING)
            order("id", Order.ASCENDING)
            range(range)
        }.decodeList()
    }

    /**
     * Gets when the credit will run out and asks the AI for saving tips. This can take up to a
     * minute.
     *
     * @param timeZone the user's IANA time zone ID, so the forecast names their day and time
     */
    suspend fun getInsights(meterId: String, timeZone: String): AIInsightResponse =
        supabase.functions.invoke("get-ai-insights") {
            contentType(ContentType.Application.Json)
            timeout { requestTimeoutMillis = 60_000 }
            setBody(AIInsightRequest(meterId, timeZone))
        }.body()

    private suspend fun <T> allPages(fetch: suspend (LongRange) -> List<T>): List<T> {
        val rows = mutableListOf<T>()
        do {
            val page = fetch(rows.size.toLong() until rows.size.toLong() + PageSize)
            rows += page
        } while (page.size == PageSize)
        return rows
    }

    private suspend fun rejectingDuplicates(write: suspend () -> Unit) {
        try {
            write()
        } catch (e: PostgrestRestException) {
            // Postgres' code for breaking a unique constraint
            throw if (e.code == "23505") AlreadyAddedException(e) else e
        }
    }
}
