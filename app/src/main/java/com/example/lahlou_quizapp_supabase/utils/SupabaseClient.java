
package com.example.lahlou_quizapp_supabase.utils;

import okhttp3.OkHttpClient;
import java.util.concurrent.TimeUnit;

public class SupabaseClient {
    private static SupabaseClient instance;
    private OkHttpClient httpClient;

    private SupabaseClient() {
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build();
    }

    public static synchronized SupabaseClient getInstance() {
        if (instance == null) {
            instance = new SupabaseClient();
        }
        return instance;
    }

    public OkHttpClient getHttpClient() {
        return httpClient;
    }
}
