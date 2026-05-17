package com.example.lahlou_quizapp_supabase.services;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LifecycleOwner;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.face.Face;
import com.google.mlkit.vision.face.FaceDetection;
import com.google.mlkit.vision.face.FaceDetector;
import com.google.mlkit.vision.face.FaceDetectorOptions;

import java.io.File;
import java.util.List;

public class FraudDetectionService {

    private final Context context;
    private ProcessCameraProvider cameraProvider;
    private ImageCapture imageCapture;
    private final FaceDetector faceDetector;

    public FraudDetectionService(Context context) {
        this.context = context;
        this.faceDetector = initializeFaceDetector();
    }

    private FaceDetector initializeFaceDetector() {
        FaceDetectorOptions options = new FaceDetectorOptions.Builder()
                .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                .build();
        return FaceDetection.getClient(options);
    }

    public void startFraudDetection(PreviewView previewView, LifecycleOwner lifecycleOwner) {
        try {
            ProcessCameraProvider.getInstance(context).addListener(() -> {
                try {
                    cameraProvider = ProcessCameraProvider.getInstance(context).get();

                    Preview preview = new Preview.Builder().build();
                    preview.setSurfaceProvider(previewView.getSurfaceProvider());

                    imageCapture = new ImageCapture.Builder().build();

                    CameraSelector cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA;

                    cameraProvider.unbindAll();
                    cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageCapture
                    );
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }, ContextCompat.getMainExecutor(context));
        } catch (Exception e) {
            e.printStackTrace();
        }
    }


    public void stopFraudDetection() {
        try {
            if (cameraProvider != null) {
                cameraProvider.unbindAll();
                cameraProvider = null;
            }
            imageCapture = null;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
    // ─────────────────────────────────────────────────────────────────────

    public void captureFrame(CaptureCallback callback) {
        if (imageCapture == null) {
            callback.onError(new Exception("Camera non initialisée"));
            return;
        }

        File outputFile = new File(
                context.getCacheDir(),
                "fraud_" + System.currentTimeMillis() + ".jpg"
        );

        ImageCapture.OutputFileOptions options =
                new ImageCapture.OutputFileOptions.Builder(outputFile).build();

        imageCapture.takePicture(
                options,
                ContextCompat.getMainExecutor(context),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults r) {
                        callback.onFrameCaptured(outputFile.getAbsolutePath());
                    }
                    @Override
                    public void onError(@NonNull ImageCaptureException e) {
                        callback.onError(e);
                    }
                }
        );
    }

    public void detectFraudFromImage(String imagePath, FraudDetectionCallback callback) {
        try {
            InputImage image = InputImage.fromFilePath(
                    context, Uri.fromFile(new File(imagePath)));

            faceDetector.process(image)
                    .addOnSuccessListener(faces -> {
                        boolean isFraud = (faces == null) || (faces.size() != 1);
                        callback.onResult(isFraud, faces);
                    })
                    .addOnFailureListener(callback::onError);

        } catch (Exception e) {
            e.printStackTrace();
            callback.onError(e);
        }
    }

    public interface CaptureCallback {
        void onFrameCaptured(String imagePath);
        void onError(Exception e);
    }

    public interface FraudDetectionCallback {
        void onResult(boolean isFraud, List<Face> faces);
        void onError(Exception e);
    }
}