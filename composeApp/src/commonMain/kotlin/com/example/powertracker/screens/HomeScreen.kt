
package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.powertracker.getNotificationService
import com.example.powertracker.models.Meter
import com.example.powertracker.navigation.Routes
import com.example.powertracker.ui.components.EmptyState
import com.example.powertracker.ui.components.ErrorMessage
import com.example.powertracker.ui.components.Group
import com.example.powertracker.ui.components.LowRunwayDays
import com.example.powertracker.ui.components.MeterSwitcher
import com.example.powertracker.ui.components.PrimaryButton
import com.example.powertracker.ui.components.Runway
import com.example.powertracker.ui.components.ScreenMargin
import com.example.powertracker.ui.components.UsageBar
import com.example.powertracker.ui.components.UsageChart
import com.example.powertracker.ui.components.boltButtonColors
import com.example.powertracker.ui.components.formatDay
import com.example.powertracker.ui.components.formatGhs
import com.example.powertracker.ui.components.formatKwh
import com.example.powertracker.ui.components.formatNumber
import com.example.powertracker.ui.theme.PowerTheme
import com.example.powertracker.ui.theme.tabular
import com.example.powertracker.viewmodel.HomeViewModel
import kotlinx.datetime.LocalDate

@Composable
fun HomeScreen(navController: NavController, viewModel: HomeViewModel) {
    val notificationService = getNotificationService()

    LaunchedEffect(Unit) {
        viewModel.setNotificationService(notificationService)
        viewModel.loadMeters()
    }

    HomeContent(
        meters = viewModel.meters,
        selectedMeter = viewModel.selectedMeter.value,
        balanceKwh = viewModel.balanceKwh.value,
        balanceGhs = viewModel.balanceGhs.value,
        daysLeft = viewModel.daysLeft.value,
        depletionDate = viewModel.depletionDate.value,
        outlook = viewModel.outlook.value,
        todayKwh = viewModel.todayKwh.value,
        hourlyKwh = viewModel.dailyUsagePoints,
        isLoading = viewModel.isLoading.value,
        error = viewModel.error.value,
        onSelectMeter = viewModel::selectMeter,
        onRefresh = viewModel::loadMeters,
        onAddToken = { navController.navigate(Routes.ADD_TOKEN) },
        onAddMeter = { navController.navigate(Routes.ADD_METER) },
        onOpenSettings = { navController.navigate(Routes.SETTINGS) },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeContent(
    meters: List<Meter>,
    selectedMeter: Meter?,
    balanceKwh: Double?,
    balanceGhs: Double?,
    daysLeft: Int?,
    depletionDate: LocalDate?,
    outlook: String?,
    todayKwh: Double?,
    hourlyKwh: List<Float>,
    isLoading: Boolean,
    error: String?,
    onSelectMeter: (Meter) -> Unit,
    onRefresh: () -> Unit,
    onAddToken: () -> Unit,
    onAddMeter: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Scaffold(
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = ScreenMargin, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MeterSwitcher(
                    meters = meters,
                    selected = selectedMeter,
                    onSelect = onSelectMeter,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            if (meters.isEmpty() && !isLoading && error == null) {
                EmptyState(
                    icon = Icons.Outlined.ElectricMeter,
                    title = "Add your first meter",
                    message = "PowerTracker follows the balance on a prepaid meter and tells you how many days of power you have left.",
                    actionText = "Add meter",
                    onAction = onAddMeter
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = ScreenMargin)
                        .padding(top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (error != null) {
                        ErrorMessage(error, onRetry = onRefresh)
                    }
                    // With no meter loaded there is only the error to show.
                    if (meters.isNotEmpty() || isLoading) {
                        BalancePanel(
                            balanceKwh = balanceKwh,
                            balanceGhs = balanceGhs,
                            daysLeft = daysLeft,
                            depletionDate = depletionDate,
                            outlook = outlook,
                            onAddToken = onAddToken
                        )
                        TodayUsage(todayKwh, hourlyKwh)
                    }
                }
            }
        }
    }
}

@Composable
private fun BalancePanel(
    balanceKwh: Double?,
    balanceGhs: Double?,
    daysLeft: Int?,
    depletionDate: LocalDate?,
    outlook: String?,
    onAddToken: () -> Unit,
) {
    val colors = PowerTheme.colors
    val isLow = daysLeft != null && daysLeft <= LowRunwayDays

    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = colors.panel,
        contentColor = colors.onPanel,
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp)) {
            Text(
                "Power left",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onPanelMuted
            )
            Spacer(Modifier.height(4.dp))
            // Shrinks rather than wraps, so a large balance still reads as one number.
            BasicText(
                text = buildAnnotatedString {
                    append(balanceKwh?.let { formatNumber(it, 2) } ?: "--.--")
                    withStyle(SpanStyle(fontSize = 0.38.em, letterSpacing = 0.em)) { append(" kWh") }
                },
                style = MaterialTheme.typography.displayLarge.tabular.copy(
                    color = if (balanceKwh == null) colors.onPanelMuted else colors.onPanel
                ),
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 28.sp, maxFontSize = 60.sp)
            )
            Text(
                text = balanceGhs?.let { "Worth ${formatGhs(it)}" } ?: " ",
                style = MaterialTheme.typography.bodyMedium.tabular,
                color = colors.onPanelMuted
            )

            Spacer(Modifier.height(28.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLow) {
                    Icon(
                        Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.low,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = daysLeftText(daysLeft, balanceKwh),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                if (depletionDate != null) {
                    Text(
                        text = "until ${formatDay(depletionDate)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onPanelMuted
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Runway(daysLeft)
            if (outlook != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = outlook,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onPanelMuted
                )
            }
            Spacer(Modifier.height(20.dp))
            PrimaryButton(
                text = "Add token",
                icon = Icons.Filled.Add,
                onClick = onAddToken,
                colors = boltButtonColors()
            )
        }
    }
}

private fun daysLeftText(daysLeft: Int?, balanceKwh: Double?): String = when {
    balanceKwh != null && balanceKwh <= 0 -> "Out of power"
    daysLeft == null -> "Working out days left"
    daysLeft < 1 -> "Less than a day left"
    daysLeft == 1 -> "About 1 day left"
    else -> "About $daysLeft days left"
}

@Composable
private fun TodayUsage(todayKwh: Double?, hourlyKwh: List<Float>) {
    // Snapshot the list so the chart resets its selection only when the readings change.
    val hours = hourlyKwh.toList()
    val bars = remember(hours) {
        List(24) { hour ->
            UsageBar(
                label = "${hourText(hour)} to ${hourText((hour + 1) % 24)}",
                kwh = hours.getOrNull(hour),
                tick = if (hour % 6 == 0) hourText(hour) else null
            )
        }
    }
    Group {
        UsageChart(
            title = "Used today",
            total = todayKwh?.let(::formatKwh) ?: "-- kWh",
            bars = bars,
            emptyText = if (todayKwh == null) {
                "Waiting for today's readings."
            } else {
                "Nothing logged yet today."
            }
        )
    }
}

private fun hourText(hour: Int): String = "${hour.toString().padStart(2, '0')}:00"
