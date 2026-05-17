package com.example.lahlou_quizapp_supabase;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.example.lahlou_quizapp_supabase.handlers.FraudHandler;
import com.example.lahlou_quizapp_supabase.handlers.QuizHandler;
import com.example.lahlou_quizapp_supabase.models.Question;
import com.example.lahlou_quizapp_supabase.services.AudioRecordingService;
import com.example.lahlou_quizapp_supabase.services.FraudDetectionService;
import com.example.lahlou_quizapp_supabase.utils.Constants;

import java.util.List;

public class QuizActivity extends AppCompatActivity {

    private static final String TAG = "QuizActivity";
    private static final int PERMISSION_REQUEST_CODE = 100;

    // ── Détection de fraude en temps réel ────────────────────────────────
    private final Handler fraudHandlerLoop = new Handler(Looper.getMainLooper());
    private Runnable fraudRunnable;
    private static final int FRAUD_TICK_MS = 10000; // Intervalle de 2 secondes

    // ── Vues ──────────────────────────────────────────────────────────────
    private TextView tvQuestion, tvQuestionNumber, tvTimer;
    private TextView tvResultEmoji, tvExplanation;
    private Button btnChoiceA, btnChoiceB, btnChoiceC, btnChoiceD, btnNext;
    private ProgressBar progressBar;
    private PreviewView previewView;
    private ImageView ivQuestionImage;
    private LinearLayout cardExplanation;

    // ── Services ──────────────────────────────────────────────────────────
    private QuizHandler quizHandler;
    private FraudHandler fraudHandler;
    private FraudDetectionService fraudDetectionService;
    private AudioRecordingService audioRecordingService;

    // ── État ──────────────────────────────────────────────────────────────
    private List<Question> questions;
    private int currentQuestionIndex = 0;
    private int score = 0;
    private int selectedChoice = -1;
    private CountDownTimer timer;
    private boolean choiceConfirmed = false;

    // ── Couleurs ARGB ─────────────────────────────────────────────────────
    private static final int COLOR_DEFAULT_BG  = 0xFF161B2E;
    private static final int COLOR_DEFAULT_TXT = 0xFFCBD5E1;
    private static final int COLOR_SELECT_BG   = 0xFF312E81;
    private static final int COLOR_SELECT_TXT  = 0xFFE0E7FF;
    private static final int COLOR_GREEN_BG    = 0xFF052E16;
    private static final int COLOR_GREEN_TXT   = 0xFF34D399;
    private static final int COLOR_RED_BG      = 0xFF2D0A0A;
    private static final int COLOR_RED_TXT     = 0xFFF87171;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_quiz);

        initViews();
        quizHandler  = new QuizHandler(this);
        fraudHandler = new FraudHandler(this);

        loadQuestions();
        requestPermissionsIfNeeded();
    }

    // ── Boucle de fraude (Temps réel) ────────────────────────────────────
    private void startFraudLoop() {
        fraudRunnable = new Runnable() {
            @Override
            public void run() {
                captureAndUploadEvidence();
                fraudHandlerLoop.postDelayed(this, FRAUD_TICK_MS);
            }
        };
        fraudHandlerLoop.post(fraudRunnable);
    }

    private void captureAndUploadEvidence() {
        if (fraudDetectionService != null) {
            fraudDetectionService.captureFrame(new FraudDetectionService.CaptureCallback() {
                @Override
                public void onFrameCaptured(String photoPath) {
                    String audioPath = (audioRecordingService != null) ? audioRecordingService.getOutputFile() : null;

                    fraudHandler.uploadFraudEvidence(photoPath, audioPath, new FraudHandler.FraudCallback() {
                        @Override
                        public void onSuccess(Object data) {
                            Log.d(TAG, "Preuve de fraude envoyée à Supabase");
                        }
                        @Override
                        public void onError(String message) {
                            Log.e(TAG, "Erreur upload preuve: " + message);
                        }
                    });
                }
                @Override
                public void onError(Exception e) {
                    Log.e(TAG, "Erreur capture frame: " + e.getMessage());
                }
            });
        }
    }

    // ── Permissions & Services ───────────────────────────────────────────
    private void requestPermissionsIfNeeded() {
        String[] perms = { Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO };
        boolean ok = true;
        for (String p : perms)
            if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED)
            { ok = false; break; }

        if (ok) startFraudDetectionSafe();
        else ActivityCompat.requestPermissions(this, perms, PERMISSION_REQUEST_CODE);
    }

    @Override
    public void onRequestPermissionsResult(int code, @NonNull String[] p, @NonNull int[] r) {
        super.onRequestPermissionsResult(code, p, r);
        if (code == PERMISSION_REQUEST_CODE) startFraudDetectionSafe();
    }

    private void startFraudDetectionSafe() {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                fraudDetectionService = new FraudDetectionService(this);
                fraudDetectionService.startFraudDetection(previewView, this);
            }
        } catch (Exception e) { Log.e(TAG, "Cam fail: " + e.getMessage()); }

        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                audioRecordingService = new AudioRecordingService(this);
                audioRecordingService.startRecording();
            }
        } catch (Exception e) { Log.e(TAG, "Audio fail: " + e.getMessage()); }

        startFraudLoop();
    }

    private void stopFraudDetectionSafe() {
        if (fraudHandlerLoop != null && fraudRunnable != null) {
            fraudHandlerLoop.removeCallbacks(fraudRunnable);
        }
        try { if (audioRecordingService != null) audioRecordingService.stopRecording(); }
        catch (Exception e) { Log.e(TAG, "stop audio: " + e.getMessage()); }
        try { if (fraudDetectionService != null) fraudDetectionService.stopFraudDetection(); }
        catch (Exception e) { Log.e(TAG, "stop cam: " + e.getMessage()); }
    }

    // ── Gestion du Quiz ──────────────────────────────────────────────────
    private void initViews() {
        tvQuestion       = findViewById(R.id.tv_question);
        tvQuestionNumber = findViewById(R.id.tv_question_number);
        tvTimer          = findViewById(R.id.tv_timer);
        tvResultEmoji    = findViewById(R.id.tv_result_emoji);
        tvExplanation    = findViewById(R.id.tv_explanation);
        btnChoiceA       = findViewById(R.id.btn_choice_a);
        btnChoiceB       = findViewById(R.id.btn_choice_b);
        btnChoiceC       = findViewById(R.id.btn_choice_c);
        btnChoiceD       = findViewById(R.id.btn_choice_d);
        btnNext          = findViewById(R.id.btn_next);
        progressBar      = findViewById(R.id.progress_bar);
        previewView      = findViewById(R.id.preview_view);
        ivQuestionImage  = findViewById(R.id.iv_question_image);
        cardExplanation  = findViewById(R.id.card_explanation);

        btnChoiceA.setOnClickListener(v -> selectChoice(1));
        btnChoiceB.setOnClickListener(v -> selectChoice(2));
        btnChoiceC.setOnClickListener(v -> selectChoice(3));
        btnChoiceD.setOnClickListener(v -> selectChoice(4));
        btnNext.setOnClickListener(v -> confirmAndNext());
    }

    private void loadQuestions() {
        quizHandler.getQuestions(new QuizHandler.QuizCallback() {
            @Override
            public void onSuccess(List<Question> list) {
                questions = list;
                if (questions == null || questions.isEmpty()) {
                    Toast.makeText(QuizActivity.this, "Aucune question disponible", Toast.LENGTH_LONG).show();
                    finish(); return;
                }
                if (questions.size() > Constants.TOTAL_QUESTIONS)
                    questions = questions.subList(0, Constants.TOTAL_QUESTIONS);
                displayQuestion();
            }
            @Override
            public void onError(String msg) {
                Toast.makeText(QuizActivity.this, "Erreur chargement : " + msg, Toast.LENGTH_LONG).show();
                new Handler(Looper.getMainLooper()).postDelayed(QuizActivity.this::finish, 2000);
            }
        });
    }

    private void displayQuestion() {
        if (currentQuestionIndex >= questions.size()) { endQuiz(); return; }

        Question q = questions.get(currentQuestionIndex);
        tvQuestionNumber.setText("Q " + (currentQuestionIndex + 1) + " / " + questions.size());
        progressBar.setMax(questions.size());
        progressBar.setProgress(currentQuestionIndex);
        tvQuestion.setText(q.getQuestionText());
        btnChoiceA.setText("A. " + q.getChoiceA());
        btnChoiceB.setText("B. " + q.getChoiceB());
        btnChoiceC.setText("C. " + q.getChoiceC());
        btnChoiceD.setText("D. " + q.getChoiceD());

        if (q.hasImage()) {
            String name = q.getImageUrl();
            if (name.contains(".")) name = name.substring(0, name.lastIndexOf('.'));
            int resId = getResources().getIdentifier(name.trim(), "drawable", getPackageName());
            if (resId != 0) {
                ivQuestionImage.setImageResource(resId);
                ivQuestionImage.setVisibility(View.VISIBLE);
            } else { ivQuestionImage.setVisibility(View.GONE); }
        } else { ivQuestionImage.setVisibility(View.GONE); }

        cardExplanation.setVisibility(View.GONE);
        resetChoiceStyle();
        selectedChoice = -1;
        choiceConfirmed = false;
        enableChoiceButtons(true);
        btnNext.setEnabled(true);
        startTimer();
    }

    private void selectChoice(int choice) {
        if (choiceConfirmed) return;
        selectedChoice = choice;
        resetChoiceStyle();
        Button selected = getChoiceButton(choice);
        if (selected != null) applyStyle(selected, COLOR_SELECT_BG, COLOR_SELECT_TXT);
    }

    private void confirmAndNext() {
        if (choiceConfirmed) return;
        if (timer != null) timer.cancel();
        choiceConfirmed = true;
        enableChoiceButtons(false);
        btnNext.setEnabled(false);

        Question q = questions.get(currentQuestionIndex);
        boolean correct = (selectedChoice == q.getCorrectOption());
        if (correct) score += Constants.CORRECT_ANSWER_POINTS;

        if (selectedChoice != -1 && !correct) {
            Button w = getChoiceButton(selectedChoice);
            if (w != null) applyStyle(w, COLOR_RED_BG, COLOR_RED_TXT);
        }
        Button ok = getChoiceButton(q.getCorrectOption());
        if (ok != null) applyStyle(ok, COLOR_GREEN_BG, COLOR_GREEN_TXT);

        showExplanationCard(q, correct);

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            currentQuestionIndex++;
            displayQuestion();
        }, 3000);
    }

    private void showExplanationCard(Question q, boolean correct) {
        cardExplanation.setVisibility(View.VISIBLE);
        if (correct) {
            cardExplanation.setBackgroundColor(0xFF0A1F12);
            tvResultEmoji.setText("✅ Bonne réponse !");
            tvResultEmoji.setTextColor(COLOR_GREEN_TXT);
        } else if (selectedChoice == -1) {
            cardExplanation.setBackgroundColor(0xFF1A1500);
            tvResultEmoji.setText("⏱ Temps écoulé !");
            tvResultEmoji.setTextColor(0xFFF59E0B);
        } else {
            cardExplanation.setBackgroundColor(0xFF1F0A0A);
            tvResultEmoji.setText("❌ Mauvaise réponse");
            tvResultEmoji.setTextColor(COLOR_RED_TXT);
        }
        tvExplanation.setText(q.getExplanation().isEmpty() ? "Pas d'explication." : q.getExplanation());
    }

    private void startTimer() {
        if (timer != null) timer.cancel();
        timer = new CountDownTimer(Constants.TIME_PER_QUESTION * 1000L, 1000) {
            @Override public void onTick(long ms) {
                int s = (int)(ms / 1000);
                tvTimer.setText(s + "s");
                tvTimer.setTextColor(s <= 10 ? 0xFFF87171 : 0xFFF59E0B);
            }
            @Override public void onFinish() {
                tvTimer.setText("0s");
                if (!choiceConfirmed) confirmAndNext();
            }
        }.start();
    }

    private void endQuiz() {
        stopFraudDetectionSafe();
        saveScoreAndFinish();
    }

    private void saveScoreAndFinish() {
        SharedPreferences prefs = getSharedPreferences(Constants.PREF_NAME, MODE_PRIVATE);
        String userId = prefs.getString(Constants.PREF_USER_ID, "");
        if (userId.isEmpty()) { goToResult(); return; }

        quizHandler.saveScore(userId, score, new QuizHandler.QuizCallback() {
            @Override public void onSuccess(List<Question> q) { goToResult(); }
            @Override public void onError(String m)           { goToResult(); }
        });
    }

    private void goToResult() {
        Intent i = new Intent(this, ResultActivity.class);
        i.putExtra("score", score);
        startActivity(i);
        finish();
    }

    // ── Utilitaires ──────────────────────────────────────────────────────
    private void applyStyle(Button btn, int bg, int txt) {
        btn.setBackgroundColor(bg);
        btn.setTextColor(txt);
    }

    private void resetChoiceStyle() {
        applyStyle(btnChoiceA, COLOR_DEFAULT_BG, COLOR_DEFAULT_TXT);
        applyStyle(btnChoiceB, COLOR_DEFAULT_BG, COLOR_DEFAULT_TXT);
        applyStyle(btnChoiceC, COLOR_DEFAULT_BG, COLOR_DEFAULT_TXT);
        applyStyle(btnChoiceD, COLOR_DEFAULT_BG, COLOR_DEFAULT_TXT);
    }

    private void enableChoiceButtons(boolean e) {
        btnChoiceA.setEnabled(e); btnChoiceB.setEnabled(e);
        btnChoiceC.setEnabled(e); btnChoiceD.setEnabled(e);
    }

    private Button getChoiceButton(int c) {
        switch (c) {
            case 1: return btnChoiceA; case 2: return btnChoiceB;
            case 3: return btnChoiceC; case 4: return btnChoiceD;
            default: return null;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (timer != null) timer.cancel();
        stopFraudDetectionSafe();
    }
}