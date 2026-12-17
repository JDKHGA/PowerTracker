package com.example.powertracker.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.powertracker.data.AuthRepository
import com.example.powertracker.navigation.Routes
import com.example.powertracker.ui.components.AppTextField
import com.example.powertracker.ui.components.ErrorMessage
import com.example.powertracker.ui.components.PasswordField
import com.example.powertracker.ui.components.PrimaryButton
import com.example.powertracker.ui.components.Runway
import com.example.powertracker.ui.components.ScreenMargin
import com.example.powertracker.ui.theme.PowerTheme
import kotlinx.coroutines.launch

@Composable
fun LoginScreen(navController: NavController) {
    var error by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LoginContent(
        isSubmitting = isSubmitting,
        error = error,
        onLogin = { emailInput, passwordInput ->
            scope.launch {
                isSubmitting = true
                error = null
                try {
                    AuthRepository.signIn(emailInput.trim(), passwordInput)
                    navController.navigate(Routes.MAIN) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                } catch (e: Exception) {
                    val message = e.message ?: ""
                    println("Login failed: $message")
                    error = when {
                        "email_not_confirmed" in message ->
                            "Confirm your email address first. Look for our message in your inbox."
                        "invalid_credentials" in message ->
                            "That email and password don't match an account."
                        else -> "Couldn't log in. Check your details and connection, then try again."
                    }
                } finally {
                    isSubmitting = false
                }
            }
        },
        onRegister = { navController.navigate(Routes.REGISTER) }
    )
}

@Composable
internal fun LoginContent(
    isSubmitting: Boolean,
    error: String?,
    onLogin: (email: String, password: String) -> Unit,
    onRegister: () -> Unit,
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
    ) {
        WelcomePanel()
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(horizontal = ScreenMargin, vertical = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "Log in",
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() }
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
                label = "Password",
                imeAction = ImeAction.Done
            )
            Spacer(Modifier.height(0.dp))
            if (error != null) ErrorMessage(error)
            PrimaryButton(
                text = "Log in",
                onClick = { onLogin(email, password) },
                loading = isSubmitting
            )
            TextButton(
                onClick = onRegister,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text("New here? Create an account", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WelcomePanel() {
    val colors = PowerTheme.colors
    Surface(
        shape = MaterialTheme.shapes.extraLarge.copy(
            topStart = CornerSize(0.dp),
            topEnd = CornerSize(0.dp)
        ),
        color = colors.panel,
        contentColor = colors.onPanel
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = ScreenMargin, end = ScreenMargin, top = 24.dp, bottom = 32.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = colors.bolt,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("PowerTracker", style = MaterialTheme.typography.titleLarge)
            }
            Spacer(Modifier.height(56.dp))
            Text(
                "Know how many days of power you have left.",
                style = MaterialTheme.typography.headlineLarge
            )
            Spacer(Modifier.height(28.dp))
            Runway(daysLeft = 19)
        }
    }
}
