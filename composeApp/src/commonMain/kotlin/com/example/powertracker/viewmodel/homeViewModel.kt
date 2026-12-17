package com.example.powertracker.viewmodel
import com.example.powertracker.getCurrentEpochMillis

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.NotificationService
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.data.NotLoggedInException
import com.example.powertracker.data.SettingsRepository
import com.example.powertracker.models.Meter
import com.example.powertracker.models.UsageLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalTime::class)
class HomeViewModel : ViewModel() {

    private var notificationService: NotificationService? = null
    private var syncJob: Job? = null

    fun setNotificationService(service: NotificationService) {
        this.notificationService = service
    }

    val meters = mutableStateListOf<Meter>()
    val selectedMeter = mutableStateOf<Meter?>(null)

    // Null until the value for the selected meter is known
    val balanceKwh = mutableStateOf<Double?>(null)
    val balanceGhs = mutableStateOf<Double?>(null)
    val daysLeft = mutableStateOf<Int?>(null)
    val depletionDate = mutableStateOf<LocalDate?>(null)
    val outlook = mutableStateOf<String?>(null)
    val todayKwh = mutableStateOf<Double?>(null)
    
    val dailyUsagePoints = mutableStateListOf<Float>()

    val meterDropdownExpanded = mutableStateOf(false)
    val isLoading = mutableStateOf(true)
    val isRefreshing = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)

    private fun formatValue(value: Double): String {
        return (round(value * 100) / 100.0).toString()
    }

    fun refresh() {
        viewModelScope.launch {
            isRefreshing.value = true
            loadMeters()
            isRefreshing.value = false
        }
    }

    fun loadMeters() {
        viewModelScope.launch {
            isLoading.value = true
            error.value = null
            try {
                val result = MeterRepository.getMeters()
                meters.clear()
                meters.addAll(result)

                if (result.isEmpty()) {
                    selectedMeter.value = null
                } else {
                    selectMeter(result.find { it.id == selectedMeter.value?.id } ?: result.first())
                }
            } catch (e: NotLoggedInException) {
                error.value = "You're logged out. Log in again to see your meters."
            } catch (e: Exception) {
                println("Failed to load meters: ${e.message}")
                error.value = "Couldn't load your meters. Check your connection."
            } finally {
                isLoading.value = false
            }
        }
    }

    fun selectMeter(meter: Meter) {
        if (selectedMeter.value?.id != meter.id) {
            daysLeft.value = null
            depletionDate.value = null
            outlook.value = null
            todayKwh.value = null
            dailyUsagePoints.clear()
        }
        selectedMeter.value = meter
        balanceKwh.value = meter.balanceKwh
        balanceGhs.value = meter.balanceGhs
        meterDropdownExpanded.value = false
        syncUsage(meter)
    }

    /** Brings the balance up to date, then works out the figures that depend on it. */
    private fun syncUsage(meter: Meter) {
        val meterId = meter.id ?: return
        // Switching meters mid-sync would otherwise show one meter's figures under another
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            try {
                val updated = MeterRepository.syncUsage(meterId)
                val index = meters.indexOfFirst { it.id == meterId }
                if (index >= 0) meters[index] = updated
                selectedMeter.value = updated
                balanceKwh.value = updated.balanceKwh
                balanceGhs.value = updated.balanceGhs

                val sevenDaysAgo = Instant.fromEpochMilliseconds(getCurrentEpochMillis())
                    .minus(7, DateTimeUnit.DAY, TimeZone.currentSystemDefault())
                val usage = MeterRepository.getHourlyUsage(meterId, since = sevenDaysAgo.toString())
                updatePredictions(updated, usage)
                updateTodayUsage(usage)

                if (updated.balanceKwh < meter.balanceKwh) notifyIfLow(updated)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("Failed to update usage: ${e.message}")
                error.value = "Couldn't update this meter. Showing the last saved balance."
            }
        }
    }

    private suspend fun notifyIfLow(meter: Meter) {
        try {
            val settings = SettingsRepository.getSettings()
            if (settings.notificationsEnabled && meter.balanceKwh <= settings.alertThreshold) {
                notificationService?.showNotification(
                    title = "Low Balance Alert",
                    message = "Your meter ${meter.name} has only ${formatValue(meter.balanceKwh)} kWh remaining."
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("Failed to check the low balance alert: ${e.message}")
        }
    }

    private fun updatePredictions(meter: Meter, logs: List<UsageLog>) {
        if (meter.balanceKwh <= 0) {
            daysLeft.value = 0
            depletionDate.value = null
            outlook.value = "Add a token to see how long your power will last."
            return
        }

        val totalUsage = logs.sumOf { it.usageKwh }
        val distinctDays = logs.mapNotNull { it.loggedAt?.take(10) }.distinct().size.coerceAtLeast(1)
        val dailyBurnRate = totalUsage / distinctDays
        
        if (dailyBurnRate <= 0) {
            daysLeft.value = null
            depletionDate.value = null
            outlook.value = "Not enough usage yet to predict how long this will last."
            return
        }

        val remainingDays = (meter.balanceKwh / dailyBurnRate).roundToInt()
        daysLeft.value = remainingDays
        
        val now = Instant.fromEpochMilliseconds(getCurrentEpochMillis())
        val depletionDate = now.plus(remainingDays, DateTimeUnit.DAY, TimeZone.currentSystemDefault())
        this.depletionDate.value = depletionDate.toLocalDateTime(TimeZone.currentSystemDefault()).date
        
        // Month end survival check
        val currentMonth = now.toLocalDateTime(TimeZone.currentSystemDefault()).month
        val nextMonthStart = now.plus(1, DateTimeUnit.MONTH, TimeZone.currentSystemDefault())
        // Simplified check: if remaining days is less than days to end of month
        val daysInMonth = 30 // Approximate
        val currentDay = now.toLocalDateTime(TimeZone.currentSystemDefault()).dayOfMonth
        val daysToMonthEnd = daysInMonth - currentDay
        
        val survivalStatus = if (remainingDays >= daysToMonthEnd) {
            "You have enough power to reach the end of the month."
        } else {
            val deficit = (daysToMonthEnd - remainingDays) * dailyBurnRate
            val costToSurvive = if (meter.balanceKwh > 0) (meter.balanceGhs / meter.balanceKwh) * deficit else 0.0
            "You may need about GHS ${costToSurvive.roundToInt()} more to reach the end of the month."
        }

        outlook.value = survivalStatus
    }

    private fun updateTodayUsage(usage: List<UsageLog>) {
        val timeZone = TimeZone.currentSystemDefault()
        val now = Instant.fromEpochMilliseconds(getCurrentEpochMillis()).toLocalDateTime(timeZone)
        val todayStart = now.date.atStartOfDayIn(timeZone)

        val hourlyUsage = FloatArray(24)
        usage.forEach { hour ->
            val time = hour.loggedAt?.let(Instant::parse) ?: return@forEach
            if (time >= todayStart) {
                hourlyUsage[time.toLocalDateTime(timeZone).hour] += hour.usageKwh.toFloat()
            }
        }

        todayKwh.value = hourlyUsage.sum().toDouble()
        dailyUsagePoints.clear()
        // Show up to the current hour
        dailyUsagePoints.addAll(hourlyUsage.take(now.hour + 1))
    }
}
