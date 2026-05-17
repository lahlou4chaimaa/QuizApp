package com.example.lahlou_quizapp_supabase.services;

import android.content.Context;
import android.media.MediaRecorder;
import android.os.Environment;
import java.io.File;
import java.io.IOException;

public class AudioRecordingService {
    private MediaRecorder mediaRecorder;
    private String outputFile;
    private boolean isRecording = false;

    public AudioRecordingService(Context context) {
        File audioDir = new File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "audio");
        if (!audioDir.exists()) {
            audioDir.mkdirs();
        }
        this.outputFile = new File(audioDir, "recording_" + System.currentTimeMillis() + ".3gp").getAbsolutePath();
    }

    public void startRecording() throws IOException {
        mediaRecorder = new MediaRecorder();
        mediaRecorder.setAudioSource(MediaRecorder.AudioSource.MIC);
        mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP);
        mediaRecorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB);
        mediaRecorder.setOutputFile(outputFile);
        mediaRecorder.prepare();
        mediaRecorder.start();
        isRecording = true;
    }

    public void stopRecording() {
        if (mediaRecorder != null && isRecording) {
            mediaRecorder.stop();
            mediaRecorder.release();
            mediaRecorder = null;
            isRecording = false;
        }
    }

    public String getOutputFile() {
        return outputFile;
    }

    public boolean isRecording() {
        return isRecording;
    }
}
