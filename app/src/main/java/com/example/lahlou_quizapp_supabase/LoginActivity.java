package com.example.lahlou_quizapp_supabase;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.example.lahlou_quizapp_supabase.handlers.AuthHandler;
import com.example.lahlou_quizapp_supabase.utils.Constants;

public class LoginActivity extends AppCompatActivity {

    private EditText etEmail, etPassword;
    private Button btnLogin;
    private AuthHandler authHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etEmail    = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        btnLogin   = findViewById(R.id.btn_login);
        authHandler = new AuthHandler(this);

        btnLogin.setOnClickListener(v -> {
            String email    = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Veuillez remplir tous les champs", Toast.LENGTH_SHORT).show();
                return;
            }

            btnLogin.setEnabled(false);
            btnLogin.setText("Connexion...");

            authHandler.login(email, password, new AuthHandler.AuthCallback() {
                @Override
                public void onSuccess(String userId) {
                    SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putString(Constants.PREF_USER_ID, userId);
                    editor.apply();

                    Toast.makeText(LoginActivity.this, "Connexion réussie !", Toast.LENGTH_SHORT).show();

                    // ── LANCEMENT DU DIALOGUE DE RÉVISION ─────────────────────
                    showRevisionDialog();
                }
                @Override
                public void onError(String message) {
                    btnLogin.setEnabled(true);
                    btnLogin.setText("Se connecter");
                    Toast.makeText(LoginActivity.this, "Erreur : " + message, Toast.LENGTH_LONG).show();
                }
            });
        });
    }

    // ─────────────────────────────────────────────────────────────────────
    //  DIALOGUE RÉVISION : AI ou quiz direct
    // ─────────────────────────────────────────────────────────────────────
    private void showRevisionDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Révision avec l'agent IA")
                .setMessage("Voulez-vous réviser avec l'agent IA avant de passer le quiz ?")
                .setPositiveButton("Oui", (dialog, which) -> {
                    // Ouvre l'agent IA pour révision
                    startActivity(new Intent(LoginActivity.this, AIAgentActivity.class));
                    finish(); // optionnel : ferme LoginActivity
                })
                .setNegativeButton("Non", (dialog, which) -> {
                    // Va directement au quiz
                    startActivity(new Intent(LoginActivity.this, QuizActivity.class));
                    finish(); // optionnel
                })
                .setCancelable(false)
                .show();
    }
}