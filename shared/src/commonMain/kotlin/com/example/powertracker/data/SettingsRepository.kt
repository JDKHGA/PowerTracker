package com.example.powertracker.data

import com.example.powertracker.models.DeviceToken
import com.example.powertracker.models.UserSettings
import io.github.jan.supabase.postgrest.postgrest

/** Settings that follow the account. The database creates them when the user signs up. */
object SettingsRepository {

    suspend fun getSettings(): UserSettings {
        val userId = AuthRepository.requireUserId()
        return supabase.postgrest.from("user_settings")
            .select { filter { eq("user_id", userId) } }
            .decodeSingle()
    }

    suspend fun saveSettings(settings: UserSettings) {
        val userId = AuthRepository.requireUserId()
        // Set one by one: encoding the object would leave out any value equal to its default
        supabase.postgrest.from("user_settings").update({
            set("notifications_enabled", settings.notificationsEnabled)
            set("alert_threshold", settings.alertThreshold)
            set("backup_enabled", settings.backupEnabled)
        }) {
            filter { eq("user_id", userId) }
        }
    }

    suspend fun saveDeviceToken(token: String, platform: String) {
        val userId = AuthRepository.requireUserId()
        supabase.postgrest.from("device_tokens").upsert(DeviceToken(userId, token, platform)) {
            onConflict = "user_id,fcm_token"
        }
    }
}
