package com.example.lahlou_quizapp_supabase;

import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.lahlou_quizapp_supabase.handlers.FraudAIAnalyzer;
import com.example.lahlou_quizapp_supabase.utils.Constants;

import java.util.List;

public class AdminFraudActivity extends AppCompatActivity {

    private Button btnAnalyser;
    private LinearLayout layoutProgress, layoutResults;
    private ProgressBar progressBar;
    private TextView tvProgressText, tvEmpty;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_fraud);

        btnAnalyser    = findViewById(R.id.btn_analyser);
        layoutProgress = findViewById(R.id.layout_progress);
        layoutResults  = findViewById(R.id.layout_results);
        progressBar    = findViewById(R.id.progress_bar);
        tvProgressText = findViewById(R.id.tv_progress_text);
        tvEmpty        = findViewById(R.id.tv_empty);

        btnAnalyser.setOnClickListener(v -> lancerAnalyse());
    }

    private void lancerAnalyse() {
        layoutResults.removeAllViews();
        tvEmpty.setVisibility(View.GONE);
        layoutProgress.setVisibility(View.VISIBLE);
        btnAnalyser.setEnabled(false);
        progressBar.setProgress(0);
        String accessToken = Constants.SUPABASE_SERVICE_KEY;

        FraudAIAnalyzer.analyzeAllUsers(accessToken,
                new FraudAIAnalyzer.AllUsersCallback() {

                    @Override
                    public void onProgress(int done, int total) {
                        progressBar.setMax(total);
                        progressBar.setProgress(done);
                    }

                    @Override
                    public void onComplete(List<FraudAIAnalyzer.UserFraudResult> results) {
                        layoutProgress.setVisibility(View.GONE);
                        btnAnalyser.setEnabled(true);

                        if (results.isEmpty()) {
                            tvEmpty.setVisibility(View.VISIBLE);
                            return;
                        }

                        // Tri personnalisé moderne compatible Android
                        results.sort((a, b) -> Integer.compare(b.suspectCount, a.suspectCount));

                        for (FraudAIAnalyzer.UserFraudResult r : results) {
                            ajouterCarteResultat(r);
                        }
                    }

                    @Override
                    public void onError(String message) {
                        layoutProgress.setVisibility(View.GONE);
                        btnAnalyser.setEnabled(true);
                        Toast.makeText(AdminFraudActivity.this,
                                "Erreur : " + message, Toast.LENGTH_LONG).show();
                    }
                }
        );
    }

    private void ajouterCarteResultat(FraudAIAnalyzer.UserFraudResult r) {
        int couleurRisque;
        switch (r.riskLevel) {
            case "CRITIQUE": couleurRisque = Color.parseColor("#F87171"); break;
            case "ELEVE":    couleurRisque = Color.parseColor("#FB923C"); break;
            case "MOYEN":    couleurRisque = Color.parseColor("#FBBF24"); break;
            default:         couleurRisque = Color.parseColor("#34D399"); break;
        }

        LinearLayout carte = new LinearLayout(this);
        carte.setOrientation(LinearLayout.VERTICAL);
        carte.setPadding(40, 32, 40, 32);
        carte.setBackgroundColor(Color.parseColor("#161B2E"));

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.setMargins(0, 0, 0, 24);
        carte.setLayoutParams(params);

        LinearLayout ligneTop = new LinearLayout(this);
        ligneTop.setOrientation(LinearLayout.HORIZONTAL);

        TextView tvUserId = new TextView(this);
        tvUserId.setText("👤 " + (r.userId.length() > 8 ? r.userId.substring(0, 8) + "..." : r.userId));
        tvUserId.setTextColor(Color.parseColor("#CBD5E1"));
        tvUserId.setTextSize(13f);
        tvUserId.setLayoutParams(new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView tvRisk = new TextView(this);
        tvRisk.setText(r.riskLevel);
        tvRisk.setTextColor(couleurRisque);
        tvRisk.setTextSize(14f);

        ligneTop.addView(tvUserId);
        ligneTop.addView(tvRisk);
        carte.addView(ligneTop);

        TextView tvPhotos = new TextView(this);
        tvPhotos.setText(r.suspectCount + " / " + r.totalPhotos + " photos suspectes");
        tvPhotos.setTextColor(Color.parseColor("#64748B"));
        tvPhotos.setTextSize(12f);
        LinearLayout.LayoutParams marginTop = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        marginTop.setMargins(0, 8, 0, 0);
        tvPhotos.setLayoutParams(marginTop);
        carte.addView(tvPhotos);

        if (!r.incidents.isEmpty()) {
            View separateur = new View(this);
            separateur.setBackgroundColor(Color.parseColor("#1E293B"));
            LinearLayout.LayoutParams sepParams = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, 1);
            sepParams.setMargins(0, 16, 0, 12);
            separateur.setLayoutParams(sepParams);
            carte.addView(separateur);

            for (String inc : r.incidents) {
                TextView tvInc = new TextView(this);
                tvInc.setText("• " + inc);
                tvInc.setTextColor(Color.parseColor("#94A3B8"));
                tvInc.setTextSize(12f);
                tvInc.setLineSpacing(4f, 1f);
                carte.addView(tvInc);
            }
        }

        layoutResults.addView(carte);
    }
}