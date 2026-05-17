package com.example.lahlou_quizapp_supabase;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.lahlou_quizapp_supabase.handlers.AIHandler;

public class AIAgentActivity extends AppCompatActivity {

    private EditText etQuestion;
    private Button btnSend, btnStartQuiz;
    private TextView tvResponse;
    private ScrollView scrollView;
    private AIHandler aiHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ai_agent);

        etQuestion = findViewById(R.id.et_question);
        btnSend = findViewById(R.id.btn_send);
        btnStartQuiz = findViewById(R.id.btn_start_quiz);
        tvResponse = findViewById(R.id.tv_response);
        scrollView = findViewById(R.id.scroll_view);

        aiHandler = new AIHandler(this);

        btnSend.setOnClickListener(v -> {
            String question = etQuestion.getText().toString().trim();

            if (question.isEmpty()) {
                Toast.makeText(this, "Veuillez entrer une question", Toast.LENGTH_SHORT).show();
                return;
            }

            // 1. Afficher la question de l'utilisateur dans l'historique
            tvResponse.append("\n\nVous : " + question);

            // 2. Afficher un indicateur de chargement temporaire
            tvResponse.append("\nAgent IA : En train de réfléchir...");

            btnSend.setEnabled(false);
            etQuestion.setText(""); // On vide l'input tout de suite

            aiHandler.askAI(question, new AIHandler.AICallback() {
                @Override
                public void onSuccess(String response) {
                    // 3. Supprimer le message "En train de réfléchir..."
                    // On récupère le texte actuel et on remplace la dernière ligne de chargement
                    String currentText = tvResponse.getText().toString();
                    String updatedText = currentText.replace("Agent IA : En train de réfléchir...", "🤖 Agent : " + response);

                    tvResponse.setText(updatedText);

                    // Scroll automatique vers le bas
                    scrollView.post(() -> scrollView.fullScroll(ScrollView.FOCUS_DOWN));
                    btnSend.setEnabled(true);
                }

                @Override
                public void onError(String message) {
                    String currentText = tvResponse.getText().toString();
                    String updatedText = currentText.replace("Agent IA : En train de réfléchir...", "❌ Erreur : " + message);
                    tvResponse.setText(updatedText);
                    btnSend.setEnabled(true);
                }
            });
        });

        // ── BOUTON POUR PASSER AU QUIZ ─────────────────────────────────────
        btnStartQuiz.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle("Continuer")
                    .setMessage("Voulez‑vous maintenant passer au quiz ?")
                    .setPositiveButton("Oui", (d, w) -> {
                        startActivity(new Intent(AIAgentActivity.this, QuizActivity.class));
                        finish(); // optionnel : ferme l’agent IA
                    })
                    .setNegativeButton("Non, rester en révision", null)
                    .show();
        });
    }
}