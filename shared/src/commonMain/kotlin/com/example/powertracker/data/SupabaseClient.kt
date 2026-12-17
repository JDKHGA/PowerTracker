package com.example.powertracker.data

import com.example.powertracker.SupabaseConfig
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.functions.Functions
import io.github.jan.supabase.postgrest.Postgrest

/**
 * The app's one connection to Supabase. Only the repositories in this package use it.
 *
 * The project comes from SUPABASE_URL and SUPABASE_ANON_KEY in gradle.properties, which
 * local.properties (supabase.url, supabase.key) or environment variables can override.
 */
internal val supabase: SupabaseClient by lazy {
    check(SupabaseConfig.URL.isNotBlank() && SupabaseConfig.KEY.isNotBlank()) {
        "Supabase isn't configured. Set SUPABASE_URL and SUPABASE_ANON_KEY in gradle.properties."
    }
    createSupabaseClient(SupabaseConfig.URL, SupabaseConfig.KEY) {
        install(Auth)
        install(Postgrest)
        install(Functions)
    }
}
