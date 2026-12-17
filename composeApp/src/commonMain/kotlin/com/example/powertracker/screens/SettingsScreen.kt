package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.powertracker.ShareData
import com.example.powertracker.ui.components.ConfirmationDialog
import com.example.powertracker.getNotificationService
import com.example.powertracker.ui.components.Group
import com.example.powertracker.ui.components.GroupDivider
import com.example.powertracker.ui.components.GroupRow
import com.example.powertracker.ui.components.ScreenHeader
import com.example.powertracker.ui.components.ScreenMargin
import com.example.powertracker.ui.components.SectionTitle
import com.example.powertracker.ui.theme.tabular
import com.example.powertracker.viewmodel.SettingsScreenViewModel
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(navController: NavController, onLogout: () -> Unit) {
    val viewModel: SettingsScreenViewModel = viewModel { SettingsScreenViewModel() }
    val snackbarHostState = remember { SnackbarHostState() }
    val notificationService = getNotificationService()

    LaunchedEffect(viewModel.errorMessage.value) {
        viewModel.errorMessage.value?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.errorMessage.value = null
        }
    }

    SettingsContent(
        email = viewModel.userEmail.value,
        notificationsEnabled = viewModel.notificationsEnabled.value,
        onNotificationsChange = { enabled ->
            if (enabled) {
                notificationService.requestPermission { granted ->
                    if (granted) {
                        viewModel.toggleNotifications(true)
                        notificationService.getPushToken { token ->
                            viewModel.updateDeviceToken(token)
                        }
                    } else {
                        viewModel.errorMessage.value =
                            "Notifications are blocked. Allow them in your phone's settings."
                    }
                }
            } else {
                viewModel.toggleNotifications(false)
            }
        },
        alertThreshold = viewModel.alertThreshold.value,
        onAlertThresholdChange = viewModel::updateAlertThreshold,
        darkMode = viewModel.darkModeEnabled.value,
        onDarkModeChange = viewModel::toggleDarkMode,
        backupEnabled = viewModel.backupEnabled.value,
        onBackupChange = viewModel::toggleBackup,
        lastSyncTime = viewModel.lastSyncTime.value,
        isExporting = viewModel.isExporting.value,
        onExport = viewModel::exportData,
        onClearData = { viewModel.showClearDataDialog.value = true },
        onPrivacyPolicy = { viewModel.showPrivacyPolicy.value = true },
        onTerms = { viewModel.showTermsOfService.value = true },
        version = "${viewModel.appVersion} (${viewModel.appBuild})",
        developer = viewModel.developer,
        onLogout = { viewModel.showLogoutDialog.value = true },
        onBack = { navController.popBackStack() },
        snackbarHostState = snackbarHostState
    )

    viewModel.exportedData.value?.let { data ->
        ShareData(data = data) {
            viewModel.exportedData.value = null
        }
    }

    if (viewModel.showLogoutDialog.value) {
        ConfirmationDialog(
            title = "Log out?",
            message = "Your meters and tokens stay saved to your account.",
            confirmText = "Log out",
            onConfirm = {
                viewModel.showLogoutDialog.value = false
                viewModel.logout(onLogout)
            },
            onDismiss = { viewModel.showLogoutDialog.value = false }
        )
    }

    if (viewModel.showClearDataDialog.value) {
        ConfirmationDialog(
            title = "Delete all data?",
            message = "This deletes your meters, tokens and usage history for good. You can't undo it.",
            confirmText = "Delete all data",
            isDestructive = true,
            onConfirm = { viewModel.clearAllData() },
            onDismiss = { viewModel.showClearDataDialog.value = false }
        )
    }

    if (viewModel.showPrivacyPolicy.value) {
        LegalDialog(
            title = "Privacy policy",
            content = privacyPolicyText,
            onDismiss = { viewModel.showPrivacyPolicy.value = false }
        )
    }

    if (viewModel.showTermsOfService.value) {
        LegalDialog(
            title = "Terms of service",
            content = termsOfServiceText,
            onDismiss = { viewModel.showTermsOfService.value = false }
        )
    }
}

@Composable
internal fun SettingsContent(
    email: String,
    notificationsEnabled: Boolean,
    onNotificationsChange: (Boolean) -> Unit,
    alertThreshold: Float,
    onAlertThresholdChange: (Float) -> Unit,
    darkMode: Boolean,
    onDarkModeChange: (Boolean) -> Unit,
    backupEnabled: Boolean,
    onBackupChange: (Boolean) -> Unit,
    lastSyncTime: String?,
    isExporting: Boolean,
    onExport: () -> Unit,
    onClearData: () -> Unit,
    onPrivacyPolicy: () -> Unit,
    onTerms: () -> Unit,
    version: String,
    developer: String,
    onLogout: () -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState,
) {
    Scaffold(
        topBar = { ScreenHeader("Settings", onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(horizontal = ScreenMargin)
                .padding(top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Section("Alerts") {
                SwitchRow(
                    title = "Low balance alerts",
                    subtitle = "When your power is running out",
                    checked = notificationsEnabled,
                    onCheckedChange = onNotificationsChange
                )
                GroupDivider()
                ThresholdRow(alertThreshold, onAlertThresholdChange)
            }

            Section("Appearance") {
                SwitchRow(title = "Dark mode", checked = darkMode, onCheckedChange = onDarkModeChange)
            }

            Section("Your data") {
                SwitchRow(
                    title = "Backup and sync",
                    subtitle = lastSyncTime?.let { "Last synced at $it" } ?: "Not synced yet",
                    checked = backupEnabled,
                    onCheckedChange = onBackupChange
                )
                GroupDivider()
                GroupRow(
                    title = "Export data",
                    subtitle = "Save tokens and usage as a spreadsheet",
                    onClick = onExport
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    }
                }
                GroupDivider()
                GroupRow(
                    title = "Delete all data",
                    titleColor = MaterialTheme.colorScheme.error,
                    onClick = onClearData
                )
            }

            Section("About") {
                GroupRow(title = "Privacy policy", onClick = onPrivacyPolicy)
                GroupDivider()
                GroupRow(title = "Terms of service", onClick = onTerms)
                GroupDivider()
                InfoRow("Version", version)
                GroupDivider()
                InfoRow("Developer", developer)
            }

            Section("Account") {
                GroupRow(title = email, subtitle = "Logged in")
                GroupDivider()
                GroupRow(
                    title = "Log out",
                    titleColor = MaterialTheme.colorScheme.primary,
                    onClick = onLogout
                )
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        SectionTitle(title, Modifier.padding(bottom = 10.dp))
        Group(content = content)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitle: String? = null,
) {
    GroupRow(
        title = title,
        subtitle = subtitle,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = onCheckedChange
        )
    ) {
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun ThresholdRow(threshold: Float, onThresholdChange: (Float) -> Unit) {
    // Follows the finger locally and saves once on release, since every save is a network call.
    var position by remember(threshold) { mutableStateOf(threshold) }

    Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Alert me below", style = MaterialTheme.typography.bodyLarge)
            Text(
                "${position.roundToInt()} kWh",
                style = MaterialTheme.typography.titleMedium.tabular
            )
        }
        Slider(
            value = position,
            onValueChange = { position = it },
            onValueChangeFinished = { onThresholdChange(position) },
            valueRange = 0f..50f,
            steps = 49,
            colors = SliderDefaults.colors(
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
                inactiveTrackColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.semantics { contentDescription = "Alert threshold in kilowatt hours" }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    GroupRow(title = label) {
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LegalDialog(title: String, content: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 400.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(content, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

private val privacyPolicyText = """
    Last Updated: December 2024
    
    1. Information We Collect
    PowerTracker stores your meter numbers, token purchases, and power usage logs to provide tracking services.
    
    2. Data Security
    Your data is stored securely using Supabase. We do not share your personal energy usage data with third parties.
    
    3. Your Rights
    You can export or delete all your data at any time from the Settings menu.
    
    4. Contact
    For any questions, please contact the development team.
""".trimIndent()

private val termsOfServiceText = """
    Last Updated: January 2025
    
    1. Use of Service
    PowerTracker is provided "as is" for monitoring electricity usage.
    
    2. Accuracy
    While we strive for accuracy, balances and usage logs are estimates based on your input. Always refer to your official utility provider for billing.
    
    3. Account Responsibility
    You are responsible for maintaining the security of your login credentials.
    
    4. Changes to Terms
    We reserve the right to modify these terms at any time.
""".trimIndent()
