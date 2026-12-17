package com.example.powertracker

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import java.io.File

@Composable
actual fun ShareData(data: String, onFinished: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(data) {
        if (data.isNotEmpty()) {
            try {
                val cachePath = File(context.cacheDir, "exports")
                cachePath.mkdirs()
                val file = File(cachePath, "powertracker_data.csv")
                file.writeText(data)

                val contentUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                val sendIntent: Intent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    type = "text/csv"
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }

                val shareIntent = Intent.createChooser(sendIntent, "Export PowerTracker Data")
                context.startActivity(shareIntent)
            } catch (e: Exception) {
                Log.e("PowerTracker", "Export error", e)
            } finally {
                onFinished()
            }
        }
    }
}

actual fun getPlatformName(): String = "Android"

@Composable
actual fun SystemBarsStyle(darkTheme: Boolean, darkStatusBar: Boolean) {
    val activity = LocalActivity.current as? ComponentActivity ?: return
    LaunchedEffect(activity, darkTheme, darkStatusBar) {
        activity.enableEdgeToEdge(
            statusBarStyle = barStyle(darkStatusBar),
            navigationBarStyle = barStyle(darkTheme)
        )
    }
}

private fun barStyle(dark: Boolean): SystemBarStyle = if (dark) {
    SystemBarStyle.dark(Color.TRANSPARENT)
} else {
    // The second color is a scrim for old Android versions that can't draw dark icons.
    SystemBarStyle.light(Color.TRANSPARENT, Color.argb(0x80, 0x1b, 0x1b, 0x1b))
}

class AndroidNotificationService(private val context: Context) : NotificationService {
    private val channelId = "power_tracker_alerts"

    init {
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val name = "PowerTracker Alerts"
            val descriptionText = "Alerts for low meter balance"
            val importance = NotificationManager.IMPORTANCE_HIGH
            val channel = NotificationChannel(channelId, name, importance).apply {
                description = descriptionText
                enableLights(true)
                enableVibration(true)
            }
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    override fun showNotification(title: String, message: String) {
        Log.d("PowerTracker", "Showing notification: $title - $message")
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                Log.w("PowerTracker", "Notification permission not granted")
                return
            }
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_ALL)

        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(System.currentTimeMillis().toInt(), builder.build())
    }

    override fun requestPermission(onGranted: (Boolean) -> Unit) {
        Log.d("PowerTracker", "Requesting permission")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val activity = context.findActivity()
            if (activity != null) {
                if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                    onGranted(true)
                } else {
                    ActivityCompat.requestPermissions(
                        activity,
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        101
                    )
                    onGranted(true)
                }
            } else {
                Log.e("PowerTracker", "Could not find Activity to request permission")
                onGranted(true)
            }
        } else {
            onGranted(true)
        }
    }

    override fun getPushToken(onTokenReceived: (String) -> Unit) {
        // Mock token for Android demonstration
        onTokenReceived("android_mock_token_${System.currentTimeMillis()}")
    }

    private fun Context.findActivity(): Activity? {
        var context = this
        while (context is ContextWrapper) {
            if (context is Activity) return context
            context = context.baseContext
        }
        return null
    }
}

private var notificationService: NotificationService? = null

@Composable
actual fun getNotificationService(): NotificationService {
    val context = LocalContext.current
    if (notificationService == null) {
        notificationService = AndroidNotificationService(context)
    }
    return notificationService!!
}
