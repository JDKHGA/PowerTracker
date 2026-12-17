package com.example.powertracker.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.AppSettings
import com.example.powertracker.data.AuthRepository
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.data.NotLoggedInException
import com.example.powertracker.data.SettingsRepository
import com.example.powertracker.getPlatformName
import com.example.powertracker.models.UserSettings
import com.russhwolf.settings.Settings
import com.russhwolf.settings.set
import kotlinx.coroutines.launch

class SettingsScreenViewModel : ViewModel() {

    private val settings: Settings = Settings()

    // User Information
    val userEmail = mutableStateOf("Loading...")

    // Persistent States
    val notificationsEnabled = mutableStateOf(settings.getBoolean("notifications_enabled", false))
    val alertThreshold = mutableStateOf(settings.getFloat("alert_threshold", 10f))
    val backupEnabled = mutableStateOf(settings.getBoolean("backup_enabled", false))
    
    // Linked to Global AppSettings
    val darkModeEnabled = AppSettings.isDarkMode
    val lastSyncTime = AppSettings.lastSyncTime

    // Dialog & UI States
    val showLogoutDialog = mutableStateOf(false)
    val showClearDataDialog = mutableStateOf(false)
    val showPrivacyPolicy = mutableStateOf(false)
    val showTermsOfService = mutableStateOf(false)

    val exportedData = mutableStateOf<String?>(null)
    val isExporting = mutableStateOf(false)
    val errorMessage = mutableStateOf<String?>(null)

    // Static app information
    val appVersion = "1.0.0"
    val appBuild = "2024.12"
    val developer = "JDKorp"

    init {
        loadUserEmail()
        syncWithSupabase()
    }

    private fun loadUserEmail() {
        userEmail.value = AuthRepository.currentEmail ?: "Not logged in"
    }

    private fun syncWithSupabase() {
        viewModelScope.launch {
            try {
                val userSettings = SettingsRepository.getSettings()
                notificationsEnabled.value = userSettings.notificationsEnabled
                alertThreshold.value = userSettings.alertThreshold
                backupEnabled.value = userSettings.backupEnabled

                settings["notifications_enabled"] = userSettings.notificationsEnabled
                settings["alert_threshold"] = userSettings.alertThreshold
                settings["backup_enabled"] = userSettings.backupEnabled

                AppSettings.updateSyncTime()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun saveSettingsToSupabase() {
        viewModelScope.launch {
            try {
                SettingsRepository.saveSettings(
                    UserSettings(
                        notificationsEnabled = notificationsEnabled.value,
                        alertThreshold = alertThreshold.value,
                        backupEnabled = backupEnabled.value
                    )
                )
                AppSettings.updateSyncTime()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun updateDeviceToken(token: String) {
        viewModelScope.launch {
            try {
                SettingsRepository.saveDeviceToken(token, getPlatformName())
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        notificationsEnabled.value = enabled
        settings["notifications_enabled"] = enabled
        saveSettingsToSupabase()
    }

    fun updateAlertThreshold(value: Float) {
        alertThreshold.value = value
        settings["alert_threshold"] = value
        saveSettingsToSupabase()
    }

    fun toggleDarkMode(enabled: Boolean) {
        AppSettings.setDarkMode(enabled)
    }

    fun toggleBackup(enabled: Boolean) {
        backupEnabled.value = enabled
        settings["backup_enabled"] = enabled
        saveSettingsToSupabase()
    }

    fun clearAllData() {
        viewModelScope.launch {
            try {
                MeterRepository.deleteAllMeters()
                showClearDataDialog.value = false
            } catch (e: Exception) {
                println("Failed to clear data: ${e.message}")
                errorMessage.value = "Couldn't delete your data. Check your connection and try again."
            }
        }
    }

    private fun formatIsoDate(isoDate: String?): String {
        if (isoDate == null) return ""
        return isoDate.substringBefore(".").replace("T", " ")
    }

    fun exportData() {
        if (isExporting.value) return
        isExporting.value = true
        errorMessage.value = null
        
        viewModelScope.launch {
            try {
                val meterNames = MeterRepository.getMeters().associate { it.id to it.name }
                val tokens = MeterRepository.getTokens()
                val usageLogs = MeterRepository.getAllUsage()

                val activities = mutableListOf<ExportRow>()
                
                tokens.forEach {
                    activities.add(ExportRow(
                        meter = meterNames[it.meterId] ?: "Unknown",
                        date = it.purchaseDate,
                        type = "Token Purchase",
                        value = "${it.amount} GHS",
                        units = "${it.units} kWh",
                        details = "Token: ${it.tokenCode}"
                    ))
                }
                
                usageLogs.forEach {
                    activities.add(ExportRow(
                        meter = meterNames[it.meterId] ?: "Unknown",
                        date = formatIsoDate(it.loggedAt),
                        type = "Power Usage",
                        value = "",
                        units = "${it.usageKwh} kWh",
                        details = ""
                    ))
                }
                
                val sortedActivities = activities.sortedByDescending { it.date }
                
                val csvResult = buildString {
                    append("Meter,Date,Activity,Value,Units,Details\n")
                    sortedActivities.forEach {
                        append("${it.meter},${it.date},${it.type},${it.value},${it.units},\"${it.details}\"\n")
                    }
                }
                
                exportedData.value = csvResult
            } catch (e: NotLoggedInException) {
                errorMessage.value = "You're logged out. Log in again to export."
            } catch (e: Exception) {
                println("Export failed: ${e.message}")
                errorMessage.value = "Couldn't export your data. Check your connection and try again."
            } finally {
                isExporting.value = false
            }
        }
    }

    private data class ExportRow(
        val meter: String,
        val date: String,
        val type: String,
        val value: String,
        val units: String,
        val details: String
    )

    fun logout(onLogoutSuccess: () -> Unit) {
        viewModelScope.launch {
            try {
                AuthRepository.signOut()
                onLogoutSuccess()
            } catch (e: Exception) {
                println("Logout failed: ${e.message}")
                errorMessage.value = "Couldn't log out. Check your connection and try again."
            }
        }
    }
}
