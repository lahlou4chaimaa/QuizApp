package com.example.lahlou_quizapp_supabase.models;

public class Question {
    private long id;
    private String questionText;
    private String choiceA;
    private String choiceB;
    private String choiceC;
    private String choiceD;
    private int correctOption;
    private String explanation;
    private String imageUrl; // NOUVEAU

    public Question() {}

    public Question(long id, String questionText, String choiceA, String choiceB,
                    String choiceC, String choiceD, int correctOption,
                    String explanation, String imageUrl) {
        this.id = id;
        this.questionText = questionText;
        this.choiceA = choiceA;
        this.choiceB = choiceB;
        this.choiceC = choiceC;
        this.choiceD = choiceD;
        this.correctOption = correctOption;
        this.explanation = explanation;
        this.imageUrl = imageUrl;
    }

    // Getters
    public long getId() { return id; }
    public String getQuestionText() { return questionText; }
    public String getChoiceA() { return choiceA; }
    public String getChoiceB() { return choiceB; }
    public String getChoiceC() { return choiceC; }
    public String getChoiceD() { return choiceD; }
    public int getCorrectOption() { return correctOption; }
    public String getExplanation() { return explanation; }
    public String getImageUrl() { return imageUrl; }
    public boolean hasImage() { return imageUrl != null && !imageUrl.isEmpty(); }
}
