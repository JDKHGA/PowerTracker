package com.example.powertracker

import io.github.jan.supabase.auth.user.UserSession
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Reads a login response the way supabase-kt does. It fails if the kotlinx-datetime version the
 * app resolves doesn't match the one supabase-kt was built with, which breaks every login.
 */
class LoginSessionTest {
    @OptIn(kotlin.time.ExperimentalTime::class)
    @Test
    fun readsLoginResponse() {
        val response = """
            {
              "access_token": "test-access",
              "refresh_token": "test-refresh",
              "token_type": "bearer",
              "expires_in": 3600,
              "user": {
                "id": "00000000-0000-0000-0000-000000000000",
                "aud": "authenticated",
                "email": "test@example.com",
                "created_at": "2026-01-02T03:04:05Z"
              }
            }
        """.trimIndent()

        val session = Json { ignoreUnknownKeys = true }
            .decodeFromString(UserSession.serializer(), response)

        assertEquals("test@example.com", session.user?.email)
        assertNotNull(session.user?.createdAt)
        assertNotNull(session.expiresAt)
    }
}
