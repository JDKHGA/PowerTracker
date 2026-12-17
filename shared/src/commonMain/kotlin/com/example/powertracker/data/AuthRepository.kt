package com.example.powertracker.data

import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class NotLoggedInException : Exception("Not logged in")

object AuthRepository {

    val currentEmail: String?
        get() = supabase.auth.currentUserOrNull()?.email

    /**
     * Waits for the saved session to load, then returns whether there is one. A session that
     * couldn't be refreshed, e.g. while offline, still counts: it is retried in the background.
     */
    suspend fun restoreSession(): Boolean {
        supabase.auth.awaitInitialization()
        return supabase.auth.sessionStatus.value !is SessionStatus.NotAuthenticated
    }

    suspend fun signIn(email: String, password: String) {
        supabase.auth.signInWith(Email) {
            this.email = email
            this.password = password
        }
    }

    /** Returns false if the email address has to be confirmed before logging in. */
    suspend fun signUp(fullName: String, email: String, password: String): Boolean {
        supabase.auth.signUpWith(Email) {
            this.email = email
            this.password = password
            data = buildJsonObject { put("full_name", fullName) }
        }
        return supabase.auth.currentSessionOrNull() != null
    }

    suspend fun signOut() = supabase.auth.signOut()

    /** @throws NotLoggedInException if there is no session */
    internal suspend fun requireUserId(): String {
        // The session is reloaded when the app returns to the foreground
        supabase.auth.awaitInitialization()
        return when (val status = supabase.auth.sessionStatus.value) {
            is SessionStatus.Authenticated -> status.session.user?.id ?: throw NotLoggedInException()
            is SessionStatus.RefreshFailure -> error("The session couldn't be refreshed")
            else -> throw NotLoggedInException()
        }
    }
}
