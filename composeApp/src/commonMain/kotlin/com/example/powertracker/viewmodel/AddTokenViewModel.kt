package com.example.powertracker.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.data.AlreadyAddedException
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.models.Meter
import kotlinx.coroutines.launch

class AddTokenViewModel : ViewModel() {
    val tokenCode = mutableStateOf("")
    val amount = mutableStateOf("")
    val units = mutableStateOf("")
    val purchaseDate = mutableStateOf("")

    val meters = mutableStateOf<List<Meter>>(emptyList())
    val selectedMeter = mutableStateOf<Meter?>(null)
    
    val isLoading = mutableStateOf(false)
    val isFetchingMeters = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)

    init {
        fetchMeters()
    }

    fun fetchMeters() {
        viewModelScope.launch {
            isFetchingMeters.value = true
            error.value = null
            try {
                val result = MeterRepository.getMeters()
                meters.value = result
                selectedMeter.value = result.firstOrNull()
            } catch (e: Exception) {
                println("Failed to load meters: ${e.message}")
                error.value = "Couldn't load your meters. Check your connection."
            } finally {
                isFetchingMeters.value = false
            }
        }
    }

    fun saveToken(onSuccess: () -> Unit) {
        val code = tokenCode.value
        val amt = amount.value.toDoubleOrNull()
        val unts = units.value.toDoubleOrNull()
        val date = purchaseDate.value
        val currentMeter = selectedMeter.value

        if (code.isBlank() || amt == null || unts == null || date.isBlank() || currentMeter == null) {
            error.value = "Fill in every field. Amount and units must be numbers."
            return
        }
        if (amt < 0 || unts <= 0) {
            error.value = "Enter the amount you paid and the units you got."
            return
        }

        val meterId = currentMeter.id ?: run {
            error.value = "Choose a different meter and try again."
            return
        }

        viewModelScope.launch {
            isLoading.value = true
            error.value = null
            try {
                MeterRepository.addToken(meterId, code, amt, unts, date)
                onSuccess()
            } catch (e: AlreadyAddedException) {
                error.value = "That token has already been added to this meter."
            } catch (e: Exception) {
                println("Failed to save token: ${e.message}")
                error.value = "Couldn't save the token. Check your connection and try again."
            } finally {
                isLoading.value = false
            }
        }
    }
}
