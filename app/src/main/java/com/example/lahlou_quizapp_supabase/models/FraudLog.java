// com/example/lahlou_quizapp/models/FraudLog.java
package com.example.lahlou_quizapp_supabase.models;

public class FraudLog {
    private String id;
    private String userId;
    private String photoUrl;
    private String audioUrl;
    private boolean isSuspicious;

    public FraudLog() {}

    public FraudLog(String id, String userId) {
        this.id = id;
        this.userId = userId;
        this.isSuspicious = false;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }

    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }

    public boolean isSuspicious() { return isSuspicious; }
    public void setSuspicious(boolean suspicious) { isSuspicious = suspicious; }
}
