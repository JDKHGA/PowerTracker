package com.example.powertracker.viewmodel

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.data.NotLoggedInException
import com.example.powertracker.models.Meter
import kotlinx.coroutines.launch

class MeterScreenViewModel : ViewModel() {
    val meters = mutableStateListOf<Meter>()
    val isLoading = mutableStateOf(true)
    val error = mutableStateOf<String?>(null)

    fun loadMeters() {
        viewModelScope.launch {
            isLoading.value = true
            error.value = null
            try {
                val result = MeterRepository.getMeters()
                meters.clear()
                meters.addAll(result)
            } catch (e: NotLoggedInException) {
                error.value = "You're logged out. Log in again to see your meters."
            } catch (e: Exception) {
                println("Failed to load meters: ${e.message}")
                error.value = "Couldn't load your meters. Check your connection."
            } finally {
                isLoading.value = false
            }
        }
    }
}
