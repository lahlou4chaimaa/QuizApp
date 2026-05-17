package com.example.lahlou_quizapp_supabase;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;  // ← import manquant

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;

public class MainActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main); // ← doit être EN PREMIER

        ImageView gifWelcome = findViewById(R.id.gif_welcome);
        Glide.with(this)
                .asGif()
                .load(R.drawable.seeyou)
                .placeholder(R.drawable.btn_gradient_main)
                .into(gifWelcome);

        Button btnLogin    = findViewById(R.id.btn_login);
        Button btnRegister = findViewById(R.id.btn_register);
        LinearLayout btnAdmin = findViewById(R.id.btn_admin); // ← après setContentView

        btnLogin.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, LoginActivity.class))
        );

        btnRegister.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, RegisterActivity.class))
        );

        btnAdmin.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AdminFraudActivity.class))
        );
    }
}