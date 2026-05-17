package com.example.lahlou_quizapp_supabase;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.lahlou_quizapp_supabase.handlers.LocationHandler;
import com.example.lahlou_quizapp_supabase.services.LocationService;
import com.example.lahlou_quizapp_supabase.utils.Constants;

import com.example.lahlou_quizapp_supabase.handlers.FraudAIAnalyzer;
import java.util.List;

import java.util.Locale;

public class ResultActivity extends AppCompatActivity {

    private static final String TAG = "ResultActivity_Debug";
    private static final int LOCATION_PERMISSION_CODE = 200;
    private static final int GPS_TIMEOUT_MS = 15000;

    private TextView tvScore, tvMessage, tvLocationStatus;
    private LinearLayout btnVoirCarte, btnRejouer;

    private int scorePoints; // Le score en points (ex: 280)
    private LocationService locationService;
    private LocationHandler locationHandler;
    private boolean locationSaved = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        // Récupération du score passé par QuizActivity
        scorePoints = getIntent().getIntExtra("score", 0);

        locationService = new LocationService(this);
        locationHandler = new LocationHandler(this);

        initViews();
        displayScore();
        checkAndSaveLocation();
        lancerAnalyseIA();
    }

    private void initViews() {
        tvScore          = findViewById(R.id.tv_score);
        tvMessage        = findViewById(R.id.tv_message);
        tvLocationStatus = findViewById(R.id.tv_location_status);
        btnVoirCarte     = findViewById(R.id.btn_voir_carte);
        btnRejouer       = findViewById(R.id.btn_rejouer);

        btnVoirCarte.setOnClickListener(v ->
                startActivity(new Intent(this, MapActivity.class)));

        btnRejouer.setOnClickListener(v -> {
            startActivity(new Intent(this, QuizActivity.class));
            finish();
        });

    }

    private void displayScore() {
        // Calcul pour retrouver le nombre de questions (ex: 280 / 10 = 28)
        int nbQuestionsCorrectes = scorePoints / Constants.CORRECT_ANSWER_POINTS;

        // Affichage : "28 / 30"
        tvScore.setText(nbQuestionsCorrectes + " / " + Constants.TOTAL_QUESTIONS);

        // Le message de félicitations reste basé sur le ratio
        float pct = (float) nbQuestionsCorrectes / Constants.TOTAL_QUESTIONS;
        String msg;
        if      (pct >= 0.9f) msg = "🏆 Excellent !";
        else if (pct >= 0.7f) msg = "👍 Très bien !";
        else if (pct >= 0.5f) msg = "📚 Pas mal !";
        else                   msg = "💪 Continue !";
        tvMessage.setText(msg);
    }

    // ── ÉTAPE 1 : Permissions ──
    private void checkAndSaveLocation() {
        boolean hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;

        if (hasFine || hasCoarse) {
            tryGetLocation();
        } else {
            setStatus("📍 Demande de permission GPS...");
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                    LOCATION_PERMISSION_CODE);
        }
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] perms, @NonNull int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == LOCATION_PERMISSION_CODE && results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
            tryGetLocation();
        } else {
            setStatus("📍 Permission GPS refusée");
        }
    }

    // ── ÉTAPE 2 : Récupération de la position ──
    private void tryGetLocation() {
        setStatus("📍 Localisation en cours...");

        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER) && !lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
            setStatus("📍 Active le GPS pour enregistrer ton score !");
            return;
        }

        // Essai 1 : Dernière position connue
        locationService.getLastKnownLocation(location -> {
            if (location != null && !locationSaved) {
                saveToSupabase(location);
            } else {
                // Essai 2 : Écoute en direct si pas de position connue
                setStatus("📍 Recherche GPS (Live)...");
                startLiveLocation();
            }
        });
    }

    private void startLiveLocation() {
        locationService.startLocationUpdates(location -> {
            if (location != null && !locationSaved) {
                locationService.stopLocationUpdates();
                saveToSupabase(location);
            }
        });

        // Timeout de sécurité
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!locationSaved) {
                locationService.stopLocationUpdates();
                setStatus("📍 GPS introuvable - Position non sauvée");
            }
        }, GPS_TIMEOUT_MS);
    }

    // ── ÉTAPE 3 : Sauvegarde Score + Position ──
    private void saveToSupabase(Location location) {
        locationSaved = true;

        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        String userId = prefs.getString(Constants.PREF_USER_ID, "");

        if (userId.isEmpty()) {
            setStatus("📍 Erreur : Session expirée");
            return;
        }

        double lat = location.getLatitude();
        double lng = location.getLongitude();

        setStatus("📍 Sauvegarde du score...");

        // On calcule le score sur 30 (ex: 300 / 10 = 30)
        int scoreFinalPourBD = scorePoints / Constants.CORRECT_ANSWER_POINTS;

        // IMPORTANT : On passe scoreFinalPourBD et non scorePoints
        locationHandler.saveLocation(userId, lat, lng, scoreFinalPourBD, new LocationHandler.LocationCallback() {
            @Override
            public void onSuccess() {
                Log.d(TAG, "✅ Score (" + scoreFinalPourBD + ") et Position mis à jour !");
                setStatus(String.format(Locale.getDefault(), "📍 %.4f, %.4f ✅ Enregistré", lat, lng));
            }

            @Override
            public void onError(String message) {
                Log.e(TAG, "❌ Erreur : " + message);
                setStatus("📍 Erreur de sauvegarde : " + message);
                locationSaved = false; // Permet de réessayer si ça échoue
            }
        });
    }

    private void setStatus(String msg) {
        runOnUiThread(() -> {
            if (tvLocationStatus != null) tvLocationStatus.setText(msg);
        });
    }
    private void lancerAnalyseIA() {
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        String userId      = prefs.getString(Constants.PREF_USER_ID, "");
        String accessToken = prefs.getString(Constants.PREF_ACCESS_TOKEN, Constants.SUPABASE_ANON_KEY);

        if (userId.isEmpty()) return;

        FraudAIAnalyzer.analyzeUserSession(userId, accessToken,
                new FraudAIAnalyzer.AnalysisCallback() {
                    @Override
                    public void onProgress(int done, int total) {
                        Log.d(TAG, "IA analyse : " + done + "/" + total);
                    }

                    @Override
                    public void onComplete(int suspectCount, int total, List<String> incidents) {
                        Log.d(TAG, "✅ Analyse terminée : " + suspectCount + "/" + total + " suspectes");
                        for (String inc : incidents) Log.w(TAG, "⚠️ " + inc);
                    }

                    @Override
                    public void onError(String message) {
                        Log.e(TAG, "❌ Erreur analyse IA : " + message);
                    }
                }
        );
    }
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationService != null) locationService.stopLocationUpdates();
    }

}