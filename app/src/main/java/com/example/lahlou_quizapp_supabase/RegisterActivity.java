
package com.example.lahlou_quizapp_supabase;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

import com.example.lahlou_quizapp_supabase.AIAgentActivity;
import com.example.lahlou_quizapp_supabase.R;
import com.example.lahlou_quizapp_supabase.handlers.AuthHandler;

public class RegisterActivity extends AppCompatActivity {

    private EditText etNom, etPrenom, etEmail, etPassword;
    private Button btnRegister;
    private AuthHandler authHandler;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        etNom      = findViewById(R.id.et_nom);
        etPrenom   = findViewById(R.id.et_prenom);
        etEmail    = findViewById(R.id.et_email);
        etPassword = findViewById(R.id.et_password);
        btnRegister = findViewById(R.id.btn_register);
        authHandler = new AuthHandler(this);

        btnRegister.setOnClickListener(v -> {
            String nom      = etNom.getText().toString().trim();
            String prenom   = etPrenom.getText().toString().trim();
            String email    = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            if (nom.isEmpty() || prenom.isEmpty() || email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Veuillez remplir tous les champs", Toast.LENGTH_SHORT).show();
                return;
            }

            btnRegister.setEnabled(false);
            btnRegister.setText("Inscription...");



            authHandler.register(nom, prenom, email, password, new AuthHandler.AuthCallback() {
                @Override
                public void onSuccess(String userId) {
                    Toast.makeText(RegisterActivity.this, "Inscription réussie !", Toast.LENGTH_SHORT).show();
                    // → Agent IA d'abord
                    startActivity(new Intent(RegisterActivity.this, QuizActivity.class));
                    finish();
                }
                @Override
                public void onError(String message) {
                    btnRegister.setEnabled(true);
                    btnRegister.setText("S'inscrire");
                    Toast.makeText(RegisterActivity.this, "Erreur : " + message, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }
}