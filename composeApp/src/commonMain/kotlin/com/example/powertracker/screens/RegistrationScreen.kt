package com.example.powertracker.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.powertracker.data.AuthRepository
import com.example.powertracker.navigation.Routes
import com.example.powertracker.ui.components.AppTextField
import com.example.powertracker.ui.components.FormScreen
import com.example.powertracker.ui.components.PasswordField
import kotlinx.coroutines.launch

@Composable
fun RegistrationScreen(navController: NavController) {
    var error by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    RegistrationContent(
        isSubmitting = isSubmitting,
        error = error,
        successMessage = successMessage,
        onRegister = { fullName, email, password, confirmPassword ->
            if (password != confirmPassword) {
                error = "The two passwords don't match."
                return@RegistrationContent
            }
            scope.launch {
                isSubmitting = true
                error = null
                successMessage = null
                try {
                    val isLoggedIn = AuthRepository.signUp(fullName.trim(), email.trim(), password)
                    if (isLoggedIn) {
                        navController.navigate(Routes.MAIN) {
                            popUpTo(Routes.LOGIN) { inclusive = true }
                        }
                    } else {
                        successMessage = "Account created. Open the link we sent to $email, then log in."
                    }
                } catch (e: Exception) {
                    val message = e.message ?: ""
                    println("Registration failed: $message")
                    error = when {
                        "user_already_exists" in message ->
                            "There's already an account with that email. Log in instead."
                        "weak_password" in message ->
                            "Choose a longer or less common password."
                        else -> "Couldn't create your account. Check your details and connection, then try again."
                    }
                } finally {
                    isSubmitting = false
                }
            }
        },
        onBack = { navController.popBackStack() }
    )
}

@Composable
internal fun RegistrationContent(
    isSubmitting: Boolean,
    error: String?,
    successMessage: String?,
    onRegister: (fullName: String, email: String, password: String, confirmPassword: String) -> Unit,
    onBack: () -> Unit,
) {
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    FormScreen(
        title = "Create an account",
        submitText = "Create account",
        isSubmitting = isSubmitting,
        error = error,
        onSubmit = { onRegister(fullName, email, password, confirmPassword) },
        onBack = onBack
    ) {
        if (successMessage != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
            ) {
                Text(
                    successMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        AppTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = "Full name"
        )
        AppTextField(
            value = email,
            onValueChange = { email = it },
            label = "Email",
            keyboardType = KeyboardType.Email
        )
        PasswordField(
            value = password,
            onValueChange = { password = it },
            label = "Password"
        )
        PasswordField(
            value = confirmPassword,
            onValueChange = { confirmPassword = it },
            label = "Confirm password",
            imeAction = ImeAction.Done
        )
    }
}
