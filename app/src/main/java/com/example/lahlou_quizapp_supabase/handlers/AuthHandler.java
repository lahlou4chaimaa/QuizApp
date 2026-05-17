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

public class AuthHandler {
    private static final String TAG = "AuthHandler";
    private final Context context;
    private final SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public AuthHandler(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
    }

    // ─────────────────────────────────────────────────────────────────────
    //  LOGIN
    // ─────────────────────────────────────────────────────────────────────
    public void login(String email, String password, AuthCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL + "/auth/v1/token?grant_type=password";

                JSONObject json = new JSONObject();
                json.put("email", email);
                json.put("password", password);

                RequestBody body = RequestBody.create(
                        json.toString(), MediaType.parse("application/json"));

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(body)
                        .build();

                try (Response response = SupabaseClient.getInstance()
                        .getHttpClient().newCall(request).execute()) {

                    String bodyString = response.body() != null ? response.body().string() : "";
                    Log.d(TAG, "Login HTTP " + response.code());

                    if (response.isSuccessful()) {
                        JSONObject resp = new JSONObject(bodyString);

                        // FIX : extraire TOUTES les valeurs dans des variables final
                        // avant tout lambda — pas de réassignation possible
                        final String accessToken  = resp.optString("access_token", "");
                        final String refreshToken = resp.optString("refresh_token", "");
                        final String userId       = resp.has("user") && !resp.isNull("user")
                                ? resp.getJSONObject("user").optString("id", "")
                                : "";

                        if (accessToken.isEmpty() || userId.isEmpty()) {
                            mainHandler.post(() -> callback.onError(
                                    "Réponse invalide du serveur (token ou userId manquant)"));
                            return;
                        }

                        prefs.edit()
                                .putString(Constants.PREF_USER_ID,       userId)
                                .putString(Constants.PREF_ACCESS_TOKEN,  accessToken)
                                .putString(Constants.PREF_REFRESH_TOKEN, refreshToken)
                                .putString(Constants.PREF_USER_EMAIL,    email)
                                .apply();

                        Log.d(TAG, "Login OK, userId=" + userId);
                        mainHandler.post(() -> callback.onSuccess(userId));

                    } else {
                        final String errorMsg = parseErrorMessage(bodyString,
                                "Email ou mot de passe incorrect");
                        mainHandler.post(() -> callback.onError(errorMsg));
                    }
                }

            } catch (IOException | JSONException e) {
                Log.e(TAG, "Exception login", e);
                mainHandler.post(() -> callback.onError("Erreur réseau : " + e.getMessage()));
            }
        }).start();
    }

    // ─────────────────────────────────────────────────────────────────────
    //  REGISTER
    // ─────────────────────────────────────────────────────────────────────
    public void register(String nom, String prenom, String email,
                         String password, AuthCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL + "/auth/v1/signup";

                // On prépare les données utilisateur (metadata)
                JSONObject metadata = new JSONObject();
                metadata.put("nom", nom);
                metadata.put("prenom", prenom);

                JSONObject json = new JSONObject();
                json.put("email", email);
                json.put("password", password);
                json.put("data", metadata); // <--- C'est ici qu'on envoie le nom et prénom

                RequestBody body = RequestBody.create(
                        json.toString(), MediaType.parse("application/json"));

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .post(body)
                        .build();

                try (Response response = SupabaseClient.getInstance()
                        .getHttpClient().newCall(request).execute()) {

                    String bodyString = response.body() != null ? response.body().string() : "";
                    Log.d(TAG, "Register HTTP " + response.code());

                    if (response.isSuccessful()) {
                        JSONObject resp = new JSONObject(bodyString);
                        final String userId = resp.has("user") && !resp.isNull("user")
                                ? resp.getJSONObject("user").optString("id", "")
                                : "";

                        if (userId.isEmpty()) {
                            mainHandler.post(() -> callback.onError("Erreur d'ID utilisateur"));
                            return;
                        }

                        // On sauvegarde les infos localement
                        prefs.edit()
                                .putString(Constants.PREF_USER_ID, userId)
                                .putString(Constants.PREF_USER_EMAIL, email)
                                .apply();

                        // Plus besoin de createProfile() ici, le Trigger SQL s'en occupe !
                        mainHandler.post(() -> callback.onSuccess(userId));

                    } else {
                        final String errorMsg = parseErrorMessage(bodyString, "Erreur inscription");
                        mainHandler.post(() -> callback.onError(errorMsg));
                    }
                }

            } catch (IOException | JSONException e) {
                Log.e(TAG, "Exception register", e);
                mainHandler.post(() -> callback.onError("Erreur réseau"));
            }
        }).start();
    }
    // ─────────────────────────────────────────────────────────────────────
    //  CRÉER LE PROFIL
    // ─────────────────────────────────────────────────────────────────────
    private void createProfile(String userId, String nom, String prenom,
                               String email, String accessToken, AuthCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL + "/rest/v1/profiles";

                JSONObject json = new JSONObject();
                json.put("id",        userId);
                json.put("nom",       nom);
                json.put("prenom",    prenom);
                json.put("email",     email);
                json.put("score_max", 0);

                RequestBody body = RequestBody.create(
                        json.toString(), MediaType.parse("application/json"));

                // Si pas de token, utiliser l'anon key
                final String authHeader = accessToken.isEmpty()
                        ? Constants.SUPABASE_ANON_KEY
                        : accessToken;

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey",        Constants.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + authHeader)
                        .addHeader("Content-Type",  "application/json")
                        .addHeader("Prefer",        "return=minimal")
                        .post(body)
                        .build();

                try (Response response = SupabaseClient.getInstance()
                        .getHttpClient().newCall(request).execute()) {

                    Log.d(TAG, "createProfile HTTP " + response.code());
                    // 201 créé, 409 déjà existant → les deux sont OK
                    mainHandler.post(() -> callback.onSuccess(userId));
                }

            } catch (IOException | JSONException e) {
                Log.e(TAG, "Exception createProfile", e);
                // Ne pas bloquer l'inscription si le profil échoue
                mainHandler.post(() -> callback.onSuccess(userId));
            }
        }).start();
    }

    // ─────────────────────────────────────────────────────────────────────
    //  HELPER : parser le message d'erreur Supabase
    // ─────────────────────────────────────────────────────────────────────
    private String parseErrorMessage(String body, String defaultMsg) {
        try {
            JSONObject err = new JSONObject(body);
            String msg = err.optString("error_description",
                    err.optString("msg",
                            err.optString("message", "")));
            return msg.isEmpty() ? defaultMsg : msg;
        } catch (JSONException e) {
            return defaultMsg;
        }
    }

    // ─────────────────────────────────────────────────────────────────────
    public interface AuthCallback {
        void onSuccess(String userId);
        void onError(String message);
    }
}