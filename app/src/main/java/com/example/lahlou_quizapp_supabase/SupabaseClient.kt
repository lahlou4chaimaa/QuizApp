package com.example.lahlou_quizapp_supabase

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage // <--- IMPORT INDISPENSABLE
import kotlinx.coroutines.runBlocking

object SupabaseManager {
    val client: SupabaseClient = createSupabaseClient(
        supabaseUrl = "https://tyqvecmwvbjjqjztclca.supabase.co",
        supabaseKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InR5cXZlY213dmJqanFqenRjbGNhIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Nzc4ODY4NjMsImV4cCI6MjA5MzQ2Mjg2M30.LhSCBirKnguF0gNOY4LkNhtqaNKW9lBrlOFMTvHPGmY"
    ) {
        install(Auth)
        install(Postgrest)
        install(Storage)
    }
}