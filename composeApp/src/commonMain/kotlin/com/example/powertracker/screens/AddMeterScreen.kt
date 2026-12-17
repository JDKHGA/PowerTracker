package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.powertracker.ui.components.AppTextField
import com.example.powertracker.ui.components.FormScreen
import com.example.powertracker.viewmodel.AddMeterScreenViewModel

@Composable
fun AddMeterScreen(navController: NavController) {
    val viewModel: AddMeterScreenViewModel = viewModel { AddMeterScreenViewModel() }

    AddMeterContent(
        name = viewModel.meterName.value,
        onNameChange = { viewModel.meterName.value = it },
        number = viewModel.meterNumber.value,
        onNumberChange = { viewModel.meterNumber.value = it },
        types = viewModel.meterTypes,
        selectedType = viewModel.selectedMeterType.value,
        onSelectType = { viewModel.selectedMeterType.value = it },
        isSaving = viewModel.isLoading.value,
        error = viewModel.error.value,
        onSave = { viewModel.saveMeter { navController.popBackStack() } },
        onBack = { navController.popBackStack() }
    )
}

@Composable
internal fun AddMeterContent(
    name: String,
    onNameChange: (String) -> Unit,
    number: String,
    onNumberChange: (String) -> Unit,
    types: List<String>,
    selectedType: String,
    onSelectType: (String) -> Unit,
    isSaving: Boolean,
    error: String?,
    onSave: () -> Unit,
    onBack: () -> Unit,
) {
    FormScreen(
        title = "Add meter",
        submitText = "Save meter",
        isSubmitting = isSaving,
        error = error,
        onSubmit = onSave,
        onBack = onBack
    ) {
        AppTextField(
            value = name,
            onValueChange = onNameChange,
            label = "Name",
            placeholder = "Home, Shop, Office"
        )
        AppTextField(
            value = number,
            onValueChange = onNumberChange,
            label = "Meter number",
            placeholder = "04-0575-475893-00",
            imeAction = ImeAction.Done
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Type", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { index, type ->
                    SegmentedButton(
                        selected = type == selectedType,
                        onClick = { onSelectType(type) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = types.size,
                            baseShape = MaterialTheme.shapes.medium
                        ),
                        label = { Text(type, style = MaterialTheme.typography.labelLarge) }
                    )
                }
            }
        }
    }
}
