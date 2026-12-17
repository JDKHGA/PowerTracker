package com.example.powertracker

import androidx.compose.runtime.Composable

@Composable
expect fun ShareData(data: String, onFinished: () -> Unit)

expect fun getPlatformName(): String

/**
 * Keeps the system bar icons readable against the app's own theme, which can differ from the
 * phone's. [darkStatusBar] is for a screen that puts something dark behind the status bar.
 */
@Composable
expect fun SystemBarsStyle(darkTheme: Boolean, darkStatusBar: Boolean)

interface NotificationService {
    fun showNotification(title: String, message: String)
    fun requestPermission(onGranted: (Boolean) -> Unit)
    fun getPushToken(onTokenReceived: (String) -> Unit)
}

@Composable
expect fun getNotificationService(): NotificationService
