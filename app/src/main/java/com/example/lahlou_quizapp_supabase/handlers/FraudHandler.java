package com.example.lahlou_quizapp_supabase.handlers;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log; // Import important pour le debug

import com.example.lahlou_quizapp_supabase.services.FraudDetectionService;
import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.example.lahlou_quizapp_supabase.utils.SupabaseClient;

import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.File;
import java.io.IOException;
import java.util.UUID;

public class FraudHandler {
    private static final String TAG = "FraudHandler";
    private final Context context;
    private final SharedPreferences prefs;
    private final FraudDetectionService fraudDetectionService;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public FraudHandler(Context context) {
        this.context = context;
        this.prefs = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
        this.fraudDetectionService = new FraudDetectionService(context);
    }

    public void uploadPhotoAndDetectFraud(String photoPath, FraudCallback callback) {
        String userId = prefs.getString(Constants.PREF_USER_ID, "");
        String accessToken = prefs.getString(Constants.PREF_ACCESS_TOKEN, "");

        fraudDetectionService.detectFraudFromImage(photoPath, new FraudDetectionService.FraudDetectionCallback() {
            @Override
            public void onResult(boolean isFraud, java.util.List<com.google.mlkit.vision.face.Face> faces) {
                new Thread(() -> {
                    try {
                        File photoFile = new File(photoPath);
                        String photoUrl = uploadFileToSupabase(photoFile, "fraud-images", userId, accessToken);

                        detectFraudViaFastAPI(photoPath, new FastAPICallback() {
                            @Override
                            public void onSuccess(boolean isSuspiciousAPI) {
                                saveFraudLog(userId, photoUrl, null, isFraud || isSuspiciousAPI, accessToken, callback);
                            }
                            @Override
                            public void onError(String message) {
                                saveFraudLog(userId, photoUrl, null, isFraud, accessToken, callback);
                            }
                        });
                    } catch (Exception e) {
                        Log.e(TAG, "Erreur upload simple: " + e.getMessage());
                        mainHandler.post(() -> callback.onError(e.getMessage()));
                    }
                }).start();
            }

            @Override
            public void onError(Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public void uploadFraudEvidence(String photoPath, String audioPath, FraudCallback callback) {
        String userId = prefs.getString(Constants.PREF_USER_ID, "");
        String accessToken = prefs.getString(Constants.PREF_ACCESS_TOKEN, "");

        new Thread(() -> {
            try {
                String photoUrl = null;
                String audioUrl = null;

                if (photoPath != null) {
                    photoUrl = uploadFileToSupabase(new File(photoPath), "fraud-images", userId, accessToken);
                }
                if (audioPath != null) {
                    audioUrl = uploadFileToSupabase(new File(audioPath), "fraud-audios", userId, accessToken);
                }

                saveFraudLog(userId, photoUrl, audioUrl, false, accessToken, callback);

            } catch (Exception e) {
                Log.e(TAG, "Erreur upload evidence: " + e.getMessage());
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    private String uploadFileToSupabase(File file, String bucket, String userId, String accessToken) throws IOException {
        // Détermination de l'extension et du type MIME
        boolean isAudio = bucket.contains("audio");
        String extension = isAudio ? ".3gp" : ".jpg";
        String mimeType = isAudio ? "audio/3gpp" : "image/jpeg";

        String fileName = UUID.randomUUID().toString() + extension;
        String url = Constants.SUPABASE_URL + "/storage/v1/object/" + bucket + "/" + fileName;

        Log.d(TAG, "Upload vers " + bucket + " | Type: " + mimeType);

        RequestBody body = RequestBody.create(file, MediaType.parse(mimeType));

        Request request = new Request.Builder()
                .url(url)
                .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                // Utilisation de la clé Anon en secours si le token est vide
                .addHeader("Authorization", "Bearer " + (accessToken.isEmpty() ? Constants.SUPABASE_ANON_KEY : accessToken))
                .addHeader("Content-Type", mimeType)
                .post(body)
                .build();

        try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {
            if (response.isSuccessful()) {
                // Retourne l'URL publique pour l'insérer dans la table fraud_logs
                return Constants.SUPABASE_URL + "/storage/v1/object/public/" + bucket + "/" + fileName;
            } else {
                String errorMsg = response.body() != null ? response.body().string() : "Erreur inconnue";
                Log.e(TAG, "Erreur " + response.code() + " sur " + bucket + " : " + errorMsg);
                throw new IOException("Erreur Supabase: " + response.code());
            }
        }
    }
    private void detectFraudViaFastAPI(String filePath, FastAPICallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.FASTAPI_BASE_URL + Constants.FASTAPI_FRAUD_ENDPOINT;
                File file = new File(filePath);
                RequestBody body = RequestBody.create(file, MediaType.parse("application/octet-stream"));

                Request request = new Request.Builder().url(url).post(body).build();

                try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        JSONObject json = new JSONObject(response.body().string());
                        boolean isSuspicious = json.optBoolean("is_suspicious", false);
                        mainHandler.post(() -> callback.onSuccess(isSuspicious));
                    } else {
                        mainHandler.post(() -> callback.onError("FastAPI indisponible"));
                    }
                }
            } catch (IOException | JSONException e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    private void saveFraudLog(String userId, String photoUrl, String audioUrl, boolean isSuspicious, String accessToken, FraudCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL + "/rest/v1/fraud_logs";

                JSONObject json = new JSONObject();
                json.put("user_id", userId);
                if (photoUrl != null) json.put("photo_url", photoUrl);
                if (audioUrl != null) json.put("audio_url", audioUrl);
                json.put("is_suspicious", isSuspicious);

                RequestBody body = RequestBody.create(json.toString(), MediaType.parse("application/json"));
                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                        .addHeader("Authorization", "Bearer " + accessToken)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Prefer", "return=minimal")
                        .post(body)
                        .build();

                try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        Log.d(TAG, "Log de fraude enregistré dans la table fraud_logs");
                        mainHandler.post(() -> callback.onSuccess("OK"));
                    } else {
                        Log.e(TAG, "Erreur table fraud_logs code: " + response.code());
                        mainHandler.post(() -> callback.onError("Erreur sauvegarde log"));
                    }
                }
            } catch (IOException | JSONException e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        }).start();
    }

    public interface FraudCallback {
        void onSuccess(Object data);
        void onError(String message);
    }

    private interface FastAPICallback {
        void onSuccess(boolean isSuspicious);
        void onError(String message);
    }
}