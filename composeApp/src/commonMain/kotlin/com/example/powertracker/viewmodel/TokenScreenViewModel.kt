package com.example.powertracker.viewmodel

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.powertracker.data.MeterRepository
import com.example.powertracker.models.Token
import kotlinx.coroutines.launch

class TokenScreenViewModel : ViewModel() {
    val tokens = mutableStateListOf<Token>()
    val isLoading = mutableStateOf(true)
    val error = mutableStateOf<String?>(null)

    fun loadTokens() {
        viewModelScope.launch {
            isLoading.value = true
            error.value = null
            try {
                val result = MeterRepository.getTokens()
                tokens.clear()
                tokens.addAll(result)
            } catch (e: Exception) {
                println("Failed to load tokens: ${e.message}")
                error.value = "Couldn't load your tokens. Check your connection."
            } finally {
                isLoading.value = false
            }
        }
    }
}
