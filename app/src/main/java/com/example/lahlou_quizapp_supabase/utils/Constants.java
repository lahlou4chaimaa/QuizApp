package com.example.lahlou_quizapp_supabase.utils;


public class Constants {
    // Supabase
    public static final String SUPABASE_URL     = "https://tyqvecmwvbjjqjztclca.supabase.co";
    public static final String SUPABASE_ANON_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InR5cXZlY213dmJqanFqenRjbGNhIiwicm9sZSI6ImFub24iLCJpYXQiOjE3Nzc4ODY4NjMsImV4cCI6MjA5MzQ2Mjg2M30.LhSCBirKnguF0gNOY4LkNhtqaNKW9lBrlOFMTvHPGmY";
    // Clé service_role — Supabase → Settings → API → service_role
    public static final String SUPABASE_SERVICE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InR5cXZlY213dmJqanFqenRjbGNhIiwicm9sZSI6InNlcnZpY2Vfcm9sZSIsImlhdCI6MTc3Nzg4Njg2MywiZXhwIjoyMDkzNDYyODYzfQ.dNkddVaxNavAK9YRYDSj30C4oBup3j2IjqDo0hZixDQ";
    // FastAPI
    public static final String FASTAPI_BASE_URL       = "http://192.168.11.105:8000";
    public static final String FASTAPI_AI_ENDPOINT    = "/api/ask-ai";
    public static final String FASTAPI_FRAUD_ENDPOINT = "/api/detect-fraud";
    // Dans Constants.java, ajoute simplement :
    public static final String GEMINI_API_KEY = "AIzaSyDwmo6C6gUUObvwVTmh8eEzRfvGGlXdB3o";

    // SharedPreferences
    public static final String PREF_NAME          = "quiz_prefs";
    public static final String PREF_USER_ID       = "user_id";
    public static final String PREF_ACCESS_TOKEN  = "access_token";
    public static final String PREF_REFRESH_TOKEN = "refresh_token";
    public static final String PREF_USER_EMAIL    = "user_email";

    // Quiz
    public static final int TOTAL_QUESTIONS        = 30;
    public static final int TIME_PER_QUESTION      = 30;
    public static final int CORRECT_ANSWER_POINTS  = 10;
}