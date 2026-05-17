package com.example.lahlou_quizapp_supabase

// Ce fichier est conservé pour compatibilité - utiliser SupabaseManager.client
@Deprecated("Utiliser SupabaseManager.client à la place")
object SupabaseClientProvider {
    val supabase get() = SupabaseManager.client
}
