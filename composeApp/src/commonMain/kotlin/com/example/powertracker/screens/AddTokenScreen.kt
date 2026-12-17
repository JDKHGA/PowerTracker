package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.powertracker.models.Meter
import com.example.powertracker.ui.components.AppTextField
import com.example.powertracker.ui.components.ClickableField
import com.example.powertracker.ui.components.FormScreen
import com.example.powertracker.ui.components.SelectField
import com.example.powertracker.ui.components.formatDate
import com.example.powertracker.ui.components.parseIsoDate
import com.example.powertracker.viewmodel.AddTokenViewModel
import kotlinx.datetime.LocalDate

private const val MillisPerDay = 86_400_000L

@Composable
fun AddTokenScreen(navController: NavController) {
    val viewModel: AddTokenViewModel = viewModel { AddTokenViewModel() }

    AddTokenContent(
        meters = viewModel.meters.value,
        selectedMeter = viewModel.selectedMeter.value,
        onSelectMeter = { viewModel.selectedMeter.value = it },
        isLoadingMeters = viewModel.isFetchingMeters.value,
        code = viewModel.tokenCode.value,
        onCodeChange = { viewModel.tokenCode.value = it },
        amount = viewModel.amount.value,
        onAmountChange = { viewModel.amount.value = it },
        units = viewModel.units.value,
        onUnitsChange = { viewModel.units.value = it },
        purchaseDate = viewModel.purchaseDate.value,
        onPurchaseDateChange = { viewModel.purchaseDate.value = it },
        isSaving = viewModel.isLoading.value,
        error = viewModel.error.value,
        onSave = { viewModel.saveToken { navController.popBackStack() } },
        onBack = { navController.popBackStack() }
    )
}

@Composable
internal fun AddTokenContent(
    meters: List<Meter>,
    selectedMeter: Meter?,
    onSelectMeter: (Meter) -> Unit,
    isLoadingMeters: Boolean,
    code: String,
    onCodeChange: (String) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit,
    units: String,
    onUnitsChange: (String) -> Unit,
    purchaseDate: String,
    onPurchaseDateChange: (String) -> Unit,
    isSaving: Boolean,
    error: String?,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        PurchaseDateDialog(
            onPick = onPurchaseDateChange,
            onDismiss = { showDatePicker = false }
        )
    }

    FormScreen(
        title = "Add token",
        submitText = "Save token",
        isSubmitting = isSaving,
        error = error,
        onSubmit = onSave,
        onBack = onBack
    ) {
        SelectField(
            label = "Meter",
            selected = selectedMeter,
            options = meters,
            optionLabel = { it.name },
            onSelect = onSelectMeter,
            placeholder = when {
                isLoadingMeters -> "Loading meters"
                meters.isEmpty() -> "No meters added yet"
                else -> "Choose a meter"
            }
        )
        AppTextField(
            value = code,
            onValueChange = onCodeChange,
            label = "Token code",
            placeholder = "1234 5678 9012 3456 7890",
            keyboardType = KeyboardType.Phone
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField(
                value = amount,
                onValueChange = onAmountChange,
                label = "Paid (GHS)",
                placeholder = "100.00",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f)
            )
            AppTextField(
                value = units,
                onValueChange = onUnitsChange,
                label = "Units (kWh)",
                placeholder = "30.0",
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done,
                modifier = Modifier.weight(1f)
            )
        }
        ClickableField(
            value = parseIsoDate(purchaseDate)?.let(::formatDate) ?: purchaseDate,
            label = "Purchase date",
            onClick = { showDatePicker = true },
            icon = { Icon(Icons.Outlined.CalendarToday, contentDescription = null) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PurchaseDateDialog(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberDatePickerState()
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                enabled = state.selectedDateMillis != null,
                onClick = {
                    // The picker reports midnight UTC, so convert without the local time zone.
                    state.selectedDateMillis?.let {
                        onPick(LocalDate.fromEpochDays((it / MillisPerDay).toInt()).toString())
                    }
                    onDismiss()
                }
            ) { Text("Set date") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = state)
    }
}
