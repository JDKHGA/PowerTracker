package com.example.powertracker.viewmodel

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.data.AlreadyAddedException
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.data.NotLoggedInException
import kotlinx.coroutines.launch

class AddMeterScreenViewModel : ViewModel() {
    val meterName = mutableStateOf("")
    val meterNumber = mutableStateOf("")

    val meterTypes = listOf("Prepaid", "Postpaid")
    val selectedMeterType = mutableStateOf(meterTypes.first())

    val isLoading = mutableStateOf(false)
    val error = mutableStateOf<String?>(null)

    fun saveMeter(onSuccess: () -> Unit) {
        val name = meterName.value
        val number = meterNumber.value
        val type = selectedMeterType.value

        if (name.isBlank() || number.isBlank()) {
            error.value = "Enter a name and a meter number."
            return
        }

        viewModelScope.launch {
            isLoading.value = true
            error.value = null
            try {
                MeterRepository.addMeter(name, number, type)
                onSuccess()
            } catch (e: NotLoggedInException) {
                error.value = "You're logged out. Log in again to add a meter."
            } catch (e: AlreadyAddedException) {
                error.value = "That meter number has already been added."
            } catch (e: Exception) {
                println("Failed to save meter: ${e.message}")
                error.value = "Couldn't save the meter. Check your connection and try again."
            } finally {
                isLoading.value = false
            }
        }
    }
}
