package com.example.lahlou_quizapp_supabase.handlers;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.example.lahlou_quizapp_supabase.utils.SupabaseClient;
import com.google.android.gms.maps.model.LatLng;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.Request;
import okhttp3.Response;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class MapHandler {
    private static final String TAG = "MapHandler";
    private final SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public MapHandler(Context context) {
        this.prefs = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
    }

    public void getAllPlayersLocations(MapCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL
                        + "/rest/v1/profiles"
                        + "?select=nom,prenom,email,score_max,latitude,longitude"
                        + "&latitude=not.is.null"
                        + "&longitude=not.is.null";

                String accessToken = prefs.getString(Constants.PREF_ACCESS_TOKEN, "");
                Log.d(TAG, "URL : " + url);
                String authHeaderValue = accessToken.isEmpty() ? Constants.SUPABASE_ANON_KEY : accessToken;
                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey",        Constants.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + authHeaderValue)
                        .addHeader("Accept",        "application/json")
                        .build();

                try (Response response = SupabaseClient.getInstance()
                        .getHttpClient().newCall(request).execute()) {

                    String body = response.body() != null ? response.body().string() : "[]";
                    Log.d(TAG, "HTTP " + response.code() + " → " + body);

                    if (response.isSuccessful()) {
                        JSONArray jsonArray = new JSONArray(body);
                        List<PlayerLocation> players = new ArrayList<>();

                        for (int i = 0; i < jsonArray.length(); i++) {
                            JSONObject obj = jsonArray.getJSONObject(i);
                            if (obj.isNull("latitude") || obj.isNull("longitude")) continue;
                            double lat = obj.getDouble("latitude");
                            double lng = obj.getDouble("longitude");
                            players.add(new PlayerLocation(
                                    obj.optString("nom",    "?"),
                                    obj.optString("prenom", "?"),
                                    obj.optString("email",  ""),
                                    obj.optInt("score_max", 0),
                                    new LatLng(lat, lng)
                            ));
                        }
                        Log.d(TAG, "Joueurs : " + players.size());
                        mainHandler.post(() -> callback.onSuccess(players));
                    } else {
                        mainHandler.post(() -> callback.onError("HTTP " + response.code()));
                    }
                }
            } catch (IOException | JSONException e) {
                Log.e(TAG, "Exception", e);
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    public static class PlayerLocation {
        public final String nom, prenom, email;
        public final int scoreMax;
        public final LatLng latLng;

        public PlayerLocation(String nom, String prenom, String email,
                              int scoreMax, LatLng latLng) {
            this.nom      = nom;
            this.prenom   = prenom;
            this.email    = email;
            this.scoreMax = scoreMax;
            this.latLng   = latLng;
        }

        public String getTitle()   { return prenom + " " + nom; }
        public String getSnippet() { int total = Constants.TOTAL_QUESTIONS * Constants.CORRECT_ANSWER_POINTS;
            return "Score: " + scoreMax + " / " + total + " | " + email; }
    }

    public interface MapCallback {
        void onSuccess(List<PlayerLocation> players);
        void onError(String message);
    }
}