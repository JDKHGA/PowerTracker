package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.powertracker.models.Meter
import com.example.powertracker.navigation.Routes
import com.example.powertracker.ui.components.EmptyState
import com.example.powertracker.ui.components.ErrorMessage
import com.example.powertracker.ui.components.Group
import com.example.powertracker.ui.components.GroupDivider
import com.example.powertracker.ui.components.GroupRow
import com.example.powertracker.ui.components.MeterSwitcher
import com.example.powertracker.ui.components.ScreenHeader
import com.example.powertracker.ui.components.ScreenMargin
import com.example.powertracker.ui.components.SectionTitle
import com.example.powertracker.ui.components.UsageBar
import com.example.powertracker.ui.components.UsageChart
import com.example.powertracker.ui.components.formatDay
import com.example.powertracker.ui.components.formatKwh
import com.example.powertracker.ui.theme.tabular
import com.example.powertracker.viewmodel.DailyUsage
import com.example.powertracker.viewmodel.HomeViewModel
import com.example.powertracker.viewmodel.InsightsScreenViewModel

@Composable
fun InsightsScreen(navController: NavController, homeViewModel: HomeViewModel) {
    val viewModel: InsightsScreenViewModel = viewModel { InsightsScreenViewModel() }
    val selectedMeter = homeViewModel.selectedMeter.value

    LaunchedEffect(Unit) {
        if (homeViewModel.meters.isEmpty()) homeViewModel.loadMeters()
    }
    LaunchedEffect(selectedMeter?.id) {
        selectedMeter?.id?.let(viewModel::loadInsights)
    }

    InsightsContent(
        meters = homeViewModel.meters,
        selectedMeter = selectedMeter,
        isLoading = if (selectedMeter == null) homeViewModel.isLoading.value else viewModel.isLoading.value,
        error = if (selectedMeter == null) homeViewModel.error.value else null,
        trend = viewModel.trendData,
        spent = viewModel.avgSpending.value,
        dailyAverage = viewModel.avgDailyUsage.value,
        peakHour = viewModel.peakUsageTime.value,
        weekend = viewModel.weekendVsWeekday.value,
        forecast = viewModel.aiForecast.value,
        suggestions = viewModel.recommendations,
        onSelectMeter = homeViewModel::selectMeter,
        onRetry = homeViewModel::loadMeters,
        onAddMeter = { navController.navigate(Routes.ADD_METER) },
    )
}

@Composable
internal fun InsightsContent(
    meters: List<Meter>,
    selectedMeter: Meter?,
    isLoading: Boolean,
    error: String?,
    trend: List<DailyUsage>,
    spent: String,
    dailyAverage: String,
    peakHour: String,
    weekend: String,
    forecast: String,
    suggestions: List<String>,
    onSelectMeter: (Meter) -> Unit,
    onRetry: () -> Unit,
    onAddMeter: () -> Unit,
) {
    Scaffold(topBar = { ScreenHeader("Insights") }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (selectedMeter != null) {
                MeterSwitcher(
                    meters = meters,
                    selected = selectedMeter,
                    onSelect = onSelectMeter,
                    nameStyle = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = ScreenMargin)
                )
                Spacer(Modifier.height(8.dp))
            }
            when {
                isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                error != null -> ErrorMessage(
                    error,
                    modifier = Modifier.padding(horizontal = ScreenMargin),
                    onRetry = onRetry
                )
                selectedMeter == null -> EmptyState(
                    icon = Icons.Outlined.ElectricMeter,
                    title = "No meter to look at yet",
                    message = "Once you add a meter, this is where you'll see your usage trend and a forecast.",
                    actionText = "Add meter",
                    onAction = onAddMeter
                )
                else -> LazyColumn(
                    contentPadding = PaddingValues(
                        start = ScreenMargin, end = ScreenMargin, top = 4.dp, bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { Forecast(forecast) }
                    item { Trend(trend) }
                    item {
                        Group {
                            StatRow("Spent on tokens", spent, "Last 30 days")
                            GroupDivider()
                            StatRow("Average per day", dailyAverage)
                            GroupDivider()
                            StatRow("Busiest hour", peakHour)
                            GroupDivider()
                            StatRow("Weekends", weekend, "Compared with weekdays")
                        }
                    }
                    if (suggestions.isNotEmpty()) {
                        item { Suggestions(suggestions) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Forecast(text: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                SectionTitle("AI forecast")
            }
            Spacer(Modifier.height(8.dp))
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun Trend(trend: List<DailyUsage>) {
    val days = trend.toList()
    val bars = remember(days) {
        days.mapIndexed { index, day ->
            val date = formatDay(day.date)
            UsageBar(
                label = date,
                kwh = day.kwh,
                // Count back from today, so the last tick is always the current date.
                tick = if ((days.lastIndex - index) % 7 == 0) date else null
            )
        }
    }
    Group {
        UsageChart(
            title = "Last 30 days",
            total = formatKwh(days.sumOf { (it.kwh ?: 0f).toDouble() }),
            bars = bars,
            emptyText = "No usage logged yet. Check back after a day or two.",
            plotHeight = 160.dp
        )
    }
}

@Composable
private fun StatRow(title: String, value: String, subtitle: String? = null) {
    GroupRow(title = title, subtitle = subtitle) {
        Text(value, style = MaterialTheme.typography.titleMedium.tabular)
    }
}

@Composable
private fun Suggestions(suggestions: List<String>) {
    Column {
        SectionTitle("Ways to save", Modifier.padding(top = 8.dp, bottom = 12.dp))
        Group {
            suggestions.forEachIndexed { index, suggestion ->
                if (index > 0) GroupDivider()
                Text(
                    text = suggestion,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    }
}
