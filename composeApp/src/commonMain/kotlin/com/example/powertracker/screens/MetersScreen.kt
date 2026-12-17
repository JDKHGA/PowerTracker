package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ElectricMeter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.powertracker.models.Meter
import com.example.powertracker.navigation.Routes
import com.example.powertracker.ui.components.AddButton
import com.example.powertracker.ui.components.EmptyState
import com.example.powertracker.ui.components.ErrorMessage
import com.example.powertracker.ui.components.Group
import com.example.powertracker.ui.components.ScreenHeader
import com.example.powertracker.ui.components.ScreenMargin
import com.example.powertracker.ui.components.formatDate
import com.example.powertracker.ui.components.formatGhs
import com.example.powertracker.ui.components.formatKwh
import com.example.powertracker.ui.components.parseIsoDate
import com.example.powertracker.ui.theme.tabular
import com.example.powertracker.viewmodel.MeterScreenViewModel

@Composable
fun MetersScreen(navController: NavController) {
    val viewModel: MeterScreenViewModel = viewModel { MeterScreenViewModel() }

    // Runs again on return from "Add meter", so the new meter shows up.
    LaunchedEffect(Unit) { viewModel.loadMeters() }

    MetersContent(
        meters = viewModel.meters,
        isLoading = viewModel.isLoading.value,
        error = viewModel.error.value,
        onRefresh = viewModel::loadMeters,
        onAddMeter = { navController.navigate(Routes.ADD_METER) }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MetersContent(
    meters: List<Meter>,
    isLoading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onAddMeter: () -> Unit,
) {
    Scaffold(
        topBar = { ScreenHeader("Meters") },
        floatingActionButton = {
            if (meters.isNotEmpty()) AddButton("Add meter", onAddMeter)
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
                    title = "No meters yet",
                    message = "Add the meter you buy power for. You'll find its number on the meter itself or on an old receipt.",
                    actionText = "Add meter",
                    onAction = onAddMeter
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    // Leaves room to scroll the last row clear of the add button.
                    contentPadding = PaddingValues(
                        start = ScreenMargin, end = ScreenMargin, top = 4.dp, bottom = 96.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (error != null) {
                        item { ErrorMessage(error, onRetry = onRefresh) }
                    }
                    items(meters) { MeterItem(it) }
                }
            }
        }
    }
}

@Composable
private fun MeterItem(meter: Meter) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Group {
        Column(Modifier.padding(16.dp)) {
            Text(meter.name, style = MaterialTheme.typography.titleMedium)
            Text(
                meter.meterNumber,
                style = MaterialTheme.typography.bodyMedium.tabular,
                color = muted
            )
            Spacer(Modifier.height(16.dp))
            // Wraps instead of colliding when the text size is turned up.
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.Bottom
            ) {
                Column(Modifier.padding(end = 16.dp)) {
                    Text(
                        formatKwh(meter.balanceKwh),
                        style = MaterialTheme.typography.headlineSmall.tabular
                    )
                    Text(
                        "Worth ${formatGhs(meter.balanceGhs)}",
                        style = MaterialTheme.typography.bodySmall.tabular,
                        color = muted
                    )
                }
                Column {
                    Text(meter.type, style = MaterialTheme.typography.bodySmall, color = muted)
                    parseIsoDate(meter.createdAt)?.let {
                        Text(
                            "Added ${formatDate(it)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = muted
                        )
                    }
                }
            }
        }
    }
}
