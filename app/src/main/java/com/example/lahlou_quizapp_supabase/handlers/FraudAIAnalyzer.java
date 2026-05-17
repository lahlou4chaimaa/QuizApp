package com.example.lahlou_quizapp_supabase.handlers;

import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.util.Log;

import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.example.lahlou_quizapp_supabase.utils.SupabaseClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class FraudAIAnalyzer {

    private static final String TAG = "FraudAIAnalyzer";

    private static final String GROQ_API_URL =
            "https://api.groq.com/openai/v1/chat/completions";

    private static final String GROQ_API_KEY =
            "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";

    private static final String FRAUD_PROMPT =
            "Analyse cette image de webcam d'examen. Réponds UNIQUEMENT en JSON pur sans markdown ni explication:\n" +
                    "{\"suspect\": true, \"raison\": \"IMAGE_NOIRE ou REGARD_AILLEURS ou ABSENCE_VISAGE ou MULTIPLE_PERSONNES\"}\n" +
                    "ou\n" +
                    "{\"suspect\": false, \"raison\": \"RAS\"}\n\n" +
                    "Critères stricts:\n" +
                    "1. IMAGE_NOIRE : image noire, très sombre, blanche, ou caméra cachée/couverte\n" +
                    "2. REGARD_AILLEURS : la personne ne regarde pas l'écran (regarde ailleurs, en bas, sur le côté)\n" +
                    "3. ABSENCE_VISAGE : aucun visage visible, chaise vide, mur, plafond\n" +
                    "4. MULTIPLE_PERSONNES : plus d'une personne visible\n" +
                    "Ne réponds RIEN d'autre que le JSON.";

    // ── Interfaces ────────────────────────────────────────────────────────

    public interface AnalysisCallback {
        void onProgress(int done, int total);
        void onComplete(int suspectCount, int totalCount, List<String> incidents);
        void onError(String message);
    }

    public interface AllUsersCallback {
        void onProgress(int done, int total);
        void onComplete(List<UserFraudResult> results);
        void onError(String message);
    }

    // ── Modèle résultat par utilisateur ──────────────────────────────────

    public static class UserFraudResult {
        public String userId;
        public int suspectCount;
        public int totalPhotos;
        public List<String> incidents;
        public String riskLevel;

        public UserFraudResult(String userId, int suspectCount,
                               int totalPhotos, List<String> incidents) {
            this.userId       = userId;
            this.suspectCount = suspectCount;
            this.totalPhotos  = totalPhotos;
            this.incidents    = incidents;

            double ratio = totalPhotos > 0 ? (double) suspectCount / totalPhotos : 0;
            if      (ratio >= 0.5) this.riskLevel = "CRITIQUE";
            else if (ratio >= 0.3) this.riskLevel = "ELEVE";
            else if (ratio >= 0.1) this.riskLevel = "MOYEN";
            else                   this.riskLevel = "OK";
        }
    }

    // ── Analyse un seul utilisateur ──────────────────────────────────────

    public static void analyzeUserSession(String userId, String accessToken,
                                          AnalysisCallback callback) {
        new Thread(() -> {
            try {
                List<String> photoUrls = fetchPhotoUrlsFromLogs(userId,
                        Constants.SUPABASE_SERVICE_KEY);

                if (photoUrls.isEmpty()) {
                    new Handler(Looper.getMainLooper()).post(() ->
                            callback.onError("Aucune photo trouvée pour cet utilisateur"));
                    return;
                }

                Log.d(TAG, "Photos trouvées : " + photoUrls.size());

                List<String> incidents = new ArrayList<>();
                int suspectCount = 0;
                int total = photoUrls.size();

                for (int i = 0; i < total; i++) {
                    try {
                        byte[] imageBytes = downloadImage(photoUrls.get(i));
                        if (imageBytes == null) continue;

                        String base64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP);
                        JSONObject result = askGroq(base64);

                        if (result.optBoolean("suspect", false)) {
                            suspectCount++;
                            String raison = result.optString("raison", "Comportement suspect");
                            incidents.add("Photo " + (i + 1) + " : " + raison + "\n🔗 " + photoUrls.get(i));
                            updateFraudLog(photoUrls.get(i));
                        }

                        final int done = i + 1;
                        new Handler(Looper.getMainLooper()).post(() ->
                                callback.onProgress(done, total));

                    } catch (Exception e) {
                        Log.e(TAG, "Erreur photo " + i + " : " + e.getMessage());
                    }
                }

                final int finalSuspect = suspectCount;
                final List<String> finalIncidents = incidents;
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onComplete(finalSuspect, total, finalIncidents));

            } catch (Exception e) {
                Log.e(TAG, "Erreur analyse : " + e.getMessage());
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onError(e.getMessage()));
            }
        }).start();
    }

    // ── Analyse TOUS les utilisateurs ────────────────────────────────────

    public static void analyzeAllUsers(String accessToken, AllUsersCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL
                        + "/rest/v1/fraud_logs?select=user_id,photo_url"
                        + "&photo_url=not.is.null"
                        + "&order=user_id";

                Request request = new Request.Builder()
                        .url(url)
                        .get()
                        .addHeader("apikey", Constants.SUPABASE_SERVICE_KEY)
                        .addHeader("Authorization", "Bearer " + Constants.SUPABASE_SERVICE_KEY)
                        .build();

                try (Response response = SupabaseClient.getInstance()
                        .getHttpClient().newCall(request).execute()) {

                    String body = response.body().string();
                    Log.d(TAG, "fraud_logs réponse : " + body);

                    if (body.trim().startsWith("{")) {
                        JSONObject err = new JSONObject(body);
                        String msg = err.optString("message",
                                err.optString("hint", "Erreur Supabase inconnue"));
                        Log.e(TAG, "Erreur Supabase : " + msg);
                        new Handler(Looper.getMainLooper()).post(() ->
                                callback.onError("Supabase : " + msg));
                        return;
                    }

                    JSONArray arr = new JSONArray(body);
                    Log.d(TAG, "Lignes récupérées : " + arr.length());

                    Map<String, List<String>> photosByUser = new LinkedHashMap<>();
                    for (int i = 0; i < arr.length(); i++) {
                        String userId   = arr.getJSONObject(i).optString("user_id");
                        String photoUrl = arr.getJSONObject(i).optString("photo_url");
                        if (!userId.isEmpty() && !photoUrl.isEmpty()) {
                            photosByUser.computeIfAbsent(userId, k -> new ArrayList<>())
                                    .add(photoUrl);
                        }
                    }

                    Log.d(TAG, "Utilisateurs à analyser : " + photosByUser.size());

                    if (photosByUser.isEmpty()) {
                        new Handler(Looper.getMainLooper()).post(() ->
                                callback.onComplete(new ArrayList<>()));
                        return;
                    }

                    List<UserFraudResult> results = new ArrayList<>();
                    int userIndex  = 0;
                    int totalUsers = photosByUser.size();

                    for (Map.Entry<String, List<String>> entry : photosByUser.entrySet()) {
                        String userId          = entry.getKey();
                        List<String> photoUrls = entry.getValue();
                        List<String> incidents = new ArrayList<>();
                        int suspectCount       = 0;

                        for (int i = 0; i < photoUrls.size(); i++) {
                            try {
                                byte[] imageBytes = downloadImage(photoUrls.get(i));
                                if (imageBytes == null) continue;

                                String base64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP);
                                JSONObject result = askGroq(base64);

                                if (result.optBoolean("suspect", false)) {
                                    suspectCount++;
                                    String raison = result.optString("raison", "Comportement suspect");
                                    incidents.add("Photo " + (i + 1) + " : " + raison + "\n🔗 " + photoUrls.get(i));
                                    updateFraudLog(photoUrls.get(i));
                                }
                            } catch (Exception e) {
                                Log.e(TAG, "Erreur photo user " + userId + " : " + e.getMessage());
                            }
                        }

                        results.add(new UserFraudResult(userId, suspectCount,
                                photoUrls.size(), incidents));
                        userIndex++;
                        final int done = userIndex;
                        new Handler(Looper.getMainLooper()).post(() ->
                                callback.onProgress(done, totalUsers));
                    }

                    new Handler(Looper.getMainLooper()).post(() ->
                            callback.onComplete(results));
                }

            } catch (Exception e) {
                Log.e(TAG, "analyzeAllUsers error : " + e.getMessage());
                new Handler(Looper.getMainLooper()).post(() ->
                        callback.onError(e.getMessage()));
            }
        }).start();
    }

    // ── Méthodes privées ─────────────────────────────────────────────────

    private static List<String> fetchPhotoUrlsFromLogs(String userId,
                                                       String token) throws Exception {
        String url = Constants.SUPABASE_URL
                + "/rest/v1/fraud_logs?user_id=eq." + userId
                + "&photo_url=not.is.null&select=photo_url";

        Request request = new Request.Builder()
                .url(url)
                .get()
                .addHeader("apikey", Constants.SUPABASE_SERVICE_KEY)
                .addHeader("Authorization", "Bearer " + Constants.SUPABASE_SERVICE_KEY)
                .build();

        try (Response response = SupabaseClient.getInstance()
                .getHttpClient().newCall(request).execute()) {
            String body = response.body().string();

            if (body.trim().startsWith("{")) {
                Log.e(TAG, "fetchPhotoUrls erreur : " + body);
                return new ArrayList<>();
            }

            JSONArray arr = new JSONArray(body);
            List<String> urls = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) {
                String photoUrl = arr.getJSONObject(i).optString("photo_url");
                if (!photoUrl.isEmpty()) urls.add(photoUrl);
            }
            return urls;
        }
    }

    private static byte[] downloadImage(String photoUrl) throws Exception {
        Request request = new Request.Builder()
                .url(photoUrl)
                .get()
                .addHeader("apikey", Constants.SUPABASE_SERVICE_KEY)
                .addHeader("Authorization", "Bearer " + Constants.SUPABASE_SERVICE_KEY)
                .build();

        try (Response response = SupabaseClient.getInstance()
                .getHttpClient().newCall(request).execute()) {
            if (response.isSuccessful() && response.body() != null) {
                return response.body().bytes();
            }
            Log.e(TAG, "downloadImage failed : " + response.code() + " " + photoUrl);
            return null;
        }
    }

    // ── Groq Vision ───────────────────────────────────────────────────────

    private static JSONObject askGroq(String base64Image) throws Exception {
        JSONObject body = new JSONObject();
        body.put("model", "meta-llama/llama-4-scout-17b-16e-instruct");
        body.put("max_tokens", 150);
        body.put("temperature", 0.1);

        JSONArray messages = new JSONArray();
        JSONObject message = new JSONObject();
        message.put("role", "user");

        JSONArray content = new JSONArray();

        // Image
        JSONObject imageContent = new JSONObject();
        imageContent.put("type", "image_url");
        JSONObject imageUrl = new JSONObject();
        imageUrl.put("url", "data:image/jpeg;base64," + base64Image);
        imageContent.put("image_url", imageUrl);
        content.put(imageContent);

        // Prompt
        JSONObject textContent = new JSONObject();
        textContent.put("type", "text");
        textContent.put("text", FRAUD_PROMPT);
        content.put(textContent);

        message.put("content", content);
        messages.put(message);
        body.put("messages", messages);

        RequestBody requestBody = RequestBody.create(
                body.toString(), MediaType.parse("application/json"));

        Request request = new Request.Builder()
                .url(GROQ_API_URL)
                .post(requestBody)
                .addHeader("Authorization", "Bearer " + GROQ_API_KEY)
                .addHeader("Content-Type", "application/json")
                .build();

        try (Response response = SupabaseClient.getInstance()
                .getHttpClient().newCall(request).execute()) {
            String responseStr = response.body().string();
            Log.d(TAG, "Groq réponse brute : " + responseStr);

            JSONObject data = new JSONObject(responseStr);

            if (data.has("error")) {
                String msg = data.getJSONObject("error").optString("message", "Erreur Groq");
                throw new Exception("Groq API : " + msg);
            }

            String text = data.getJSONArray("choices")
                    .getJSONObject(0)
                    .getJSONObject("message")
                    .getString("content")
                    .replaceAll("```json|```", "").trim();

            Log.d(TAG, "Groq JSON extrait : " + text);
            return new JSONObject(text);
        }
    }

    // ── Mise à jour Supabase ──────────────────────────────────────────────

    private static void updateFraudLog(String photoUrl) {
        try {
            String url = Constants.SUPABASE_URL
                    + "/rest/v1/fraud_logs?photo_url=eq." + photoUrl;

            JSONObject patch = new JSONObject();
            patch.put("is_suspicious", true);

            RequestBody body = RequestBody.create(
                    patch.toString(), MediaType.parse("application/json"));

            Request request = new Request.Builder()
                    .url(url)
                    .patch(body)
                    .addHeader("apikey", Constants.SUPABASE_SERVICE_KEY)
                    .addHeader("Authorization", "Bearer " + Constants.SUPABASE_SERVICE_KEY)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("Prefer", "return=minimal")
                    .build();

            SupabaseClient.getInstance().getHttpClient().newCall(request).execute();

        } catch (Exception e) {
            Log.e(TAG, "updateFraudLog error: " + e.getMessage());
        }
    }
}