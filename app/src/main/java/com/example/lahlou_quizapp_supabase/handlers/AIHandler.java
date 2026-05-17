package com.example.lahlou_quizapp_supabase.handlers;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.example.lahlou_quizapp_supabase.utils.SupabaseClient;

import org.json.JSONException;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.io.IOException;

public class AIHandler {
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public AIHandler(Context context) {
        // context conservé pour extensibilité future
    }

    public void askAI(String question, AICallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.FASTAPI_BASE_URL + Constants.FASTAPI_AI_ENDPOINT;

                JSONObject json = new JSONObject();
                json.put("question", question);

                RequestBody body = RequestBody.create(
                        json.toString(),
                        MediaType.parse("application/json")
                );

                Request request = new Request.Builder()
                        .url(url)
                        .addHeader("Content-Type", "application/json")
                        .post(body)
                        .build();

                try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {
                    if (response.isSuccessful() && response.body() != null) {
                        JSONObject responseJson = new JSONObject(response.body().string());
                        String answer = responseJson.optString("answer", "Pas de réponse");
                        mainHandler.post(() -> callback.onSuccess(answer));
                    } else {
                        mainHandler.post(() -> callback.onError("Erreur serveur FastAPI (HTTP " + response.code() + ")"));
                    }
                }
            } catch (IOException | JSONException e) {
                mainHandler.post(() -> callback.onError(e.getMessage() != null ? e.getMessage() : "Erreur réseau"));
            }
        }).start();
    }

    public interface AICallback {
        void onSuccess(String response);
        void onError(String message);
    }
}
