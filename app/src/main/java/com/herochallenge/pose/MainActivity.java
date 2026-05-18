package com.herochallenge.pose;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;
import android.util.Size;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.view.PreviewView;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends ComponentActivity {
    private static final String TAG = "HeroPose";
    private static final int MAX_RENDERED_PEOPLE = 4;

    private PreviewView previewView;
    private PoseOverlay overlay;
    private TextView peopleBadge;
    private TextView fpsBadge;
    private TextView statusLabel;
    private Button switchButton;
    private Button pauseButton;

    private ExecutorService cameraExecutor;
    private MovenetPoseDetector poseDetector;
    private ActivityResultLauncher<String> cameraPermissionLauncher;
    private int lensFacing = CameraSelector.LENS_FACING_FRONT;
    private boolean paused;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        cameraExecutor = Executors.newSingleThreadExecutor();
        cameraPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        startCamera();
                    } else {
                        statusLabel.setText("Camera permission required");
                    }
                }
        );
        buildUi();
        hideSystemBars();

        try {
            poseDetector = new MovenetPoseDetector(this);
            statusLabel.setText("Ready");
        } catch (IOException | RuntimeException error) {
            statusLabel.setText("Model missing");
            Log.e(TAG, "Failed to load MoveNet model", error);
        }

        if (hasCameraPermission()) {
            startCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (poseDetector != null) {
            poseDetector.close();
        }
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.BLACK);

        previewView = new PreviewView(this);
        previewView.setScaleType(PreviewView.ScaleType.FILL_CENTER);
        root.addView(previewView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        overlay = new PoseOverlay(this);
        root.addView(overlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
        ));

        LinearLayout topBar = new LinearLayout(this);
        topBar.setOrientation(LinearLayout.HORIZONTAL);
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        topBar.setPadding(dp(12), dp(10), dp(12), dp(10));
        topBar.setBackgroundColor(Color.argb(168, 5, 7, 12));

        peopleBadge = badge("0/4 people");
        fpsBadge = badge("-- FPS");
        statusLabel = badge("Loading");
        topBar.addView(peopleBadge);
        topBar.addView(fpsBadge);
        topBar.addView(statusLabel);

        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        topParams.gravity = Gravity.TOP;
        root.addView(topBar, topParams);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER);
        controls.setPadding(dp(12), dp(12), dp(12), dp(24));
        controls.setBackgroundColor(Color.argb(128, 5, 7, 12));

        switchButton = controlButton("Flip");
        switchButton.setOnClickListener(view -> {
            lensFacing = lensFacing == CameraSelector.LENS_FACING_FRONT
                    ? CameraSelector.LENS_FACING_BACK
                    : CameraSelector.LENS_FACING_FRONT;
            startCamera();
        });

        pauseButton = controlButton("Pause");
        pauseButton.setOnClickListener(view -> {
            paused = !paused;
            pauseButton.setText(paused ? "Resume" : "Pause");
            if (paused) {
                overlay.setResults(Collections.emptyList(), 0, 0, false, 0f);
                peopleBadge.setText("Paused");
                fpsBadge.setText("-- FPS");
            }
        });

        controls.addView(switchButton);
        controls.addView(pauseButton);

        FrameLayout.LayoutParams controlParams = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
        );
        controlParams.gravity = Gravity.BOTTOM;
        root.addView(controls, controlParams);

        setContentView(root);
    }

    private TextView badge(String text) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(Color.WHITE);
        label.setTextSize(14);
        label.setGravity(Gravity.CENTER);
        label.setSingleLine(true);
        label.setPadding(dp(10), dp(6), dp(10), dp(6));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        params.setMargins(dp(3), 0, dp(3), 0);
        label.setLayoutParams(params);
        return label;
    }

    private Button controlButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setBackgroundColor(Color.argb(210, 30, 36, 48));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(48), 1f);
        params.setMargins(dp(6), 0, dp(6), 0);
        button.setLayoutParams(params);
        return button;
    }

    private void startCamera() {
        if (poseDetector == null || !hasCameraPermission()) {
            return;
        }

        ListenableFuture<ProcessCameraProvider> providerFuture = ProcessCameraProvider.getInstance(this);
        providerFuture.addListener(() -> {
            try {
                bindCamera(providerFuture.get());
            } catch (ExecutionException | InterruptedException error) {
                Thread.currentThread().interrupt();
                statusLabel.setText("Camera unavailable");
                Log.e(TAG, "Failed to start camera", error);
            }
        }, getMainExecutor());
    }

    private void bindCamera(ProcessCameraProvider cameraProvider) {
        Preview preview = new Preview.Builder().build();
        preview.setSurfaceProvider(previewView.getSurfaceProvider());

        ResolutionSelector resolutionSelector = new ResolutionSelector.Builder()
                .setResolutionStrategy(new ResolutionStrategy(
                        new Size(640, 480),
                        ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                ))
                .build();

        ImageAnalysis analysis = new ImageAnalysis.Builder()
                .setResolutionSelector(resolutionSelector)
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                .build();
        analysis.setAnalyzer(cameraExecutor, this::analyzeFrame);

        CameraSelector selector = new CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build();

        cameraProvider.unbindAll();
        cameraProvider.bindToLifecycle(this, selector, preview, analysis);
        statusLabel.setText(lensFacing == CameraSelector.LENS_FACING_FRONT ? "Front" : "Back");
    }

    private void analyzeFrame(ImageProxy imageProxy) {
        try {
            if (paused || poseDetector == null) {
                return;
            }

            long startNs = SystemClock.elapsedRealtimeNanos();
            android.graphics.Bitmap frame = CameraFrameConverter.toBitmap(imageProxy);
            if (frame == null) {
                return;
            }

            List<PersonPose> poses = poseDetector.detect(frame, MAX_RENDERED_PEOPLE);
            float latencyMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000f;
            boolean mirror = lensFacing == CameraSelector.LENS_FACING_FRONT;
            int width = frame.getWidth();
            int height = frame.getHeight();
            frame.recycle();

            runOnUiThread(() -> updateResults(poses, width, height, mirror, latencyMs));
        } catch (RuntimeException error) {
            Log.e(TAG, "Pose analysis failed", error);
        } finally {
            imageProxy.close();
        }
    }

    private void updateResults(List<PersonPose> poses, int width, int height, boolean mirror, float latencyMs) {
        overlay.setResults(poses, width, height, mirror, latencyMs);
        peopleBadge.setText(String.format(Locale.US, "%d/4 people", poses.size()));
        if (latencyMs > 0f) {
            fpsBadge.setText(String.format(Locale.US, "%.1f FPS", 1000f / latencyMs));
        }
    }

    private boolean hasCameraPermission() {
        return checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED;
    }

    @SuppressWarnings("deprecation")
    private void hideSystemBars() {
        Window window = getWindow();
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            if (controller != null) {
                controller.hide(WindowInsets.Type.statusBars());
            }
        } else {
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN);
        }
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
