package com.example.powertracker.viewmodel
import com.example.powertracker.getCurrentEpochMillis

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.models.Token
import com.example.powertracker.models.UsageLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.time.ExperimentalTime

/** @param kwh null when nothing was logged that day */
data class DailyUsage(val date: LocalDate, val kwh: Float?)

@OptIn(ExperimentalTime::class)
class InsightsScreenViewModel: ViewModel() {

    private var loadJob: Job? = null

    var isLoading = mutableStateOf(true)
        private set

    var avgSpending = mutableStateOf("Calculating...")
        private set

    var avgDailyUsage = mutableStateOf("Calculating...")
        private set

    var peakUsageTime = mutableStateOf("Calculating...")
        private set

    var weekendVsWeekday = mutableStateOf("Calculating...")
        private set

    var aiForecast = mutableStateOf(
        "Analyzing your consumption patterns..."
    )
        private set

    val recommendations = mutableStateListOf<String>()
    
    // Data for the 30-day trend graph
    val trendData = mutableStateListOf<DailyUsage>()

    @OptIn(ExperimentalTime::class)
    fun loadInsights(meterId: String) {
        // Switching meters mid-load would otherwise mix two meters' results
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            isLoading.value = true
            aiForecast.value = "Analyzing your consumption patterns..."
            recommendations.clear()
            try {
                val now = Instant.fromEpochMilliseconds(getCurrentEpochMillis())
                val thirtyDaysAgo = now.minus(30, DateTimeUnit.DAY, TimeZone.currentSystemDefault())

                val logs = MeterRepository.getHourlyUsage(meterId, since = thirtyDaysAgo.toString())
                val tokens = MeterRepository.getTokens(
                    meterId,
                    since = thirtyDaysAgo.toLocalDateTime(TimeZone.currentSystemDefault()).date.toString()
                )

                calculateLocalStats(logs, tokens)
                // Show the numbers now; the AI forecast can take up to a minute
                isLoading.value = false

                fetchAIAnalysis(meterId)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Failed to load insights: ${e.message}")
                aiForecast.value = "Couldn't load insights. Check your connection."
                isLoading.value = false
            }
        }
    }

    private fun calculateLocalStats(logs: List<UsageLog>, tokens: List<Token>) {
        if (logs.isEmpty()) {
            avgDailyUsage.value = "0 kWh"
            peakUsageTime.value = "N/A"
            weekendVsWeekday.value = "N/A"
            avgSpending.value = "GHS 0"
            trendData.clear()
            return
        }

        // --- Average Daily Usage ---
        val totalUsage = logs.sumOf { it.usageKwh }
        val distinctDays = logs.mapNotNull { it.loggedAt?.take(10) }.distinct().size
        val avg = if (distinctDays > 0) totalUsage / distinctDays else 0.0
        avgDailyUsage.value = "${(avg * 10).roundToInt() / 10.0} kWh"

        // --- Average Spending ---
        val totalSpent = tokens.sumOf { it.amount }
        avgSpending.value = "GHS ${totalSpent.roundToInt()}"

        // --- Peak Usage Time ---
        val hourGroups = logs.groupBy { 
            it.loggedAt?.let { logTime ->
                try {
                    Instant.parse(logTime).toLocalDateTime(TimeZone.currentSystemDefault()).hour 
                } catch(e: Exception) { null }
            }
        }
        val peakHour = hourGroups.maxByOrNull { it.value.sumOf { log -> log.usageKwh } }?.key
        peakUsageTime.value = if (peakHour != null) {
            val endHour = (peakHour + 1) % 24
            "$peakHour:00 to $endHour:00"
        } else "N/A"

        // --- Weekend vs Weekday ---
        val weekendUsage = logs.filter { 
            try {
                val date = Instant.parse(it.loggedAt!!).toLocalDateTime(TimeZone.currentSystemDefault())
                date.dayOfWeek == kotlinx.datetime.DayOfWeek.SATURDAY || 
                date.dayOfWeek == kotlinx.datetime.DayOfWeek.SUNDAY
            } catch(e: Exception) { false }
        }.sumOf { it.usageKwh }
        
        val weekdayUsage = totalUsage - weekendUsage
        val weekendDailyAvg = if (distinctDays > 0) weekendUsage / 2.0 else 0.0
        val weekdayDailyAvg = if (distinctDays > 0) weekdayUsage / 5.0 else 0.0
        
        val diff = if (weekdayDailyAvg > 0) {
            ((weekendDailyAvg - weekdayDailyAvg) / weekdayDailyAvg * 100).roundToInt()
        } else 0

        weekendVsWeekday.value = when {
            diff > 5 -> "$diff% higher"
            diff < -5 -> "${-diff.coerceAtLeast(-100)}% lower"
            else -> "About the same"
        }

        // --- Graph Data (30-Day Trend) ---
        val dailyGroups = logs.groupBy { it.loggedAt?.take(10) }
        val today = Instant.fromEpochMilliseconds(getCurrentEpochMillis())
            .toLocalDateTime(TimeZone.currentSystemDefault()).date
        val trendPoints = (29 downTo 0).map { daysAgo ->
            val date = today.minus(daysAgo, DateTimeUnit.DAY)
            DailyUsage(date, dailyGroups[date.toString()]?.sumOf { it.usageKwh }?.toFloat())
        }
        
        trendData.clear()
        trendData.addAll(trendPoints)

        recommendations.clear()
        if (diff > 10) {
            recommendations.add("Your weekend usage is $diff% higher than weekdays.")
        }
    }

    private suspend fun fetchAIAnalysis(meterId: String) {
        try {
            val aiData = MeterRepository.getInsights(meterId, TimeZone.currentSystemDefault().id)
            aiForecast.value = aiData.forecastDate
            
            recommendations.addAll(aiData.suggestions)

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("AI analysis failed: ${e.message}")
            aiForecast.value = "The forecast isn't available right now. Your usage figures are still up to date."
        }
    }
}
