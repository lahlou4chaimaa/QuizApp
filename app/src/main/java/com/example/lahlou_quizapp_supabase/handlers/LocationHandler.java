package com.example.lahlou_quizapp_supabase.handlers;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.example.lahlou_quizapp_supabase.utils.SupabaseClient;

import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;

public class LocationHandler {
    private static final String TAG = "LocationHandler";
    private final SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public LocationHandler(Context context) {
        this.prefs = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
    }

    // Sauvegarder latitude/longitude dans profiles
    public void saveLocation(String userId, double latitude, double longitude,int score , LocationCallback callback) {
        new Thread(() -> {
            try {
                // Sécurité : Vérifier si l'ID n'est pas vide pour éviter le 404
                if (userId == null || userId.isEmpty()) {
                    mainHandler.post(() -> callback.onError("ID utilisateur manquant"));
                    return;
                }

                String url = Constants.SUPABASE_URL + "/rest/v1/profiles?id=eq." + userId;
                String token = prefs.getString(Constants.PREF_ACCESS_TOKEN, "");

                JSONObject json = new JSONObject();
                json.put("latitude", latitude);
                json.put("longitude", longitude);
                json.put("score_max",   score);
                // Suppression de "now()" qui cause des erreurs de type SQL via JSON

                RequestBody body = RequestBody.create(
                        json.toString(), MediaType.parse("application/json"));

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + token)
                        .addHeader("Content-Type", "application/json")
                        .patch(body) // Utilise PATCH pour mettre à jour
                        .build();

                try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        Log.d(TAG, "Localisation enregistrée avec succès !");
                        mainHandler.post(callback::onSuccess);
                    } else {
                        String errorBody = response.body() != null ? response.body().string() : "";
                        Log.e(TAG, "Erreur SaveLocation: " + response.code() + " - " + errorBody);
                        mainHandler.post(() -> callback.onError("Erreur " + response.code()));
                    }
                }
            } catch (IOException | JSONException e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    public interface LocationCallback {
        void onSuccess();
        void onError(String message);
    }
}