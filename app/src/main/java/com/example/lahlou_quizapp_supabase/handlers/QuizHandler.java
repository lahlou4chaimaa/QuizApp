package com.example.lahlou_quizapp_supabase.handlers;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.lahlou_quizapp_supabase.models.Question;
import com.example.lahlou_quizapp_supabase.utils.Constants;
import com.example.lahlou_quizapp_supabase.utils.SupabaseClient;

import org.json.JSONArray;
import org.json.JSONObject;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

import java.util.ArrayList;
import java.util.List;

public class QuizHandler {
    private static final String TAG = "QuizHandler";
    private final SharedPreferences prefs;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public QuizHandler(Context context) {
        this.prefs = context.getSharedPreferences(Constants.PREF_NAME, Context.MODE_PRIVATE);
    }

    public void getQuestions(QuizCallback callback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL + "/rest/v1/questions?select=*&limit=30";
                String accessToken = prefs.getString(Constants.PREF_ACCESS_TOKEN, "");

                Log.d(TAG, "URL requête : " + url);
                Log.d(TAG, "Access token existe : " + !accessToken.isEmpty());

                Request.Builder builder = new Request.Builder()
                        .url(url)
                        .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json");

                // Utiliser le token d'authentification si disponible
                if (!accessToken.isEmpty()) {
                    builder.addHeader("Authorization", "Bearer " + accessToken);
                    Log.d(TAG, "Utilisation du token utilisateur");
                } else {
                    builder.addHeader("Authorization", "Bearer " + Constants.SUPABASE_ANON_KEY);
                    Log.d(TAG, "Utilisation de l'anon key");
                }

                Request request = builder.build();

                try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {

                    Log.d(TAG, "Code réponse : " + response.code());

                    if (response.isSuccessful() && response.body() != null) {
                        String bodyString = response.body().string();
                        Log.d(TAG, "Réponse body : " + bodyString);

                        JSONArray array = new JSONArray(bodyString);
                        Log.d(TAG, "Nombre de questions récupérées : " + array.length());

                        if (array.length() == 0) {
                            mainHandler.post(() -> callback.onError("Aucune question dans la base de données"));
                            return;
                        }

                        List<Question> questions = new ArrayList<>();
                        for (int i = 0; i < array.length(); i++) {
                            JSONObject obj = array.getJSONObject(i);
                            questions.add(new Question(
                                    obj.getLong("id"),
                                    obj.getString("question_text"),
                                    obj.getString("choice_a"),
                                    obj.getString("choice_b"),
                                    obj.getString("choice_c"),
                                    obj.getString("choice_d"),
                                    obj.getInt("correct_option"),
                                    obj.optString("explanation", ""),
                                    obj.optString("image_url", "")
                            ));
                        }
                        mainHandler.post(() -> callback.onSuccess(questions));
                    } else {
                        String errorBody = response.body() != null ? response.body().string() : "Pas de détails";
                        Log.e(TAG, "Erreur HTTP " + response.code() + " : " + errorBody);
                        mainHandler.post(() -> callback.onError("Erreur HTTP " + response.code() + ": " + errorBody));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Exception lors du chargement des questions", e);
                mainHandler.post(() -> callback.onError("Exception: " + e.getMessage()));
            }
        }).start();
    }

    public void saveScore(String userId, int score, QuizCallback quizCallback) {
        new Thread(() -> {
            try {
                String url = Constants.SUPABASE_URL + "/rest/v1/scores";
                String accessToken = prefs.getString(Constants.PREF_ACCESS_TOKEN, "");

                JSONObject scoreData = new JSONObject();
                scoreData.put("user_id", userId);
                scoreData.put("score", score);

                RequestBody body = RequestBody.create(
                        scoreData.toString(),
                        MediaType.parse("application/json")
                );

                Request.Builder builder = new Request.Builder()
                        .url(url)
                        .post(body)
                        .addHeader("apikey", Constants.SUPABASE_ANON_KEY)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Prefer", "return=representation");

                if (!accessToken.isEmpty()) {
                    builder.addHeader("Authorization", "Bearer " + accessToken);
                }

                Request request = builder.build();

                try (Response response = SupabaseClient.getInstance().getHttpClient().newCall(request).execute()) {
                    if (response.isSuccessful()) {
                        mainHandler.post(() -> quizCallback.onSuccess(new ArrayList<>()));
                    } else {
                        String errorBody = response.body() != null ? response.body().string() : "";
                        Log.e(TAG, "Erreur sauvegarde score : " + errorBody);
                        mainHandler.post(() -> quizCallback.onError("Erreur sauvegarde : " + response.code()));
                    }
                }
            } catch (Exception e) {
                Log.e(TAG, "Exception sauvegarde score", e);
                mainHandler.post(() -> quizCallback.onError(e.getMessage()));
            }
        }).start();
    }

    public interface QuizCallback {
        void onSuccess(List<Question> questions);
        void onError(String message);
    }
}