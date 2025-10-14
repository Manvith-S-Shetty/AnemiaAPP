package com.example.myapplication;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CaptureActivity extends AppCompatActivity {

    private static final int CAMERA_PERMISSION_REQUEST = 2;
    private static final int STORAGE_PERMISSION_REQUEST = 3;
    
    private Button captureButton;
    private Button backButton;
    private ImageView previewImageView;
    private PreviewView cameraView;
    private LinearLayout aiAssistanceOverlay;
    private TextView aiGuideText;
    private TextView aiSubText;
    
    private String currentPhotoPath;
    private Bitmap capturedBitmap;
    
    // CameraX components
    private ImageCapture imageCapture;
    private ExecutorService cameraExecutor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_capture);
        
        initializeUI();
        setupButtonListeners();
        
        // Initialize camera executor
        cameraExecutor = Executors.newSingleThreadExecutor();
        
        // Show initial AI guidance
        showInitialGuidance();
        
        // Check permissions and start camera
        checkAllPermissionsAndStartCamera();
    }
    
    private void initializeUI() {
        captureButton = findViewById(R.id.captureButton);
        backButton = findViewById(R.id.backButton);
        previewImageView = findViewById(R.id.previewImageView);
        cameraView = findViewById(R.id.cameraView);
        aiAssistanceOverlay = findViewById(R.id.aiAssistanceOverlay);
        aiGuideText = findViewById(R.id.aiGuideText);
        aiSubText = findViewById(R.id.aiSubText);
    }
    
    private void setupButtonListeners() {
        captureButton.setOnClickListener(v -> takePhoto());
        backButton.setOnClickListener(v -> finish());
    }
    
    private void showInitialGuidance() {
        aiGuideText.setText("📸 Ready to Capture");
        aiSubText.setText("Position your eye or fingernail in the center\nUse natural lighting for best results");
        aiAssistanceOverlay.setVisibility(View.VISIBLE);
    }
    
    private void checkAllPermissionsAndStartCamera() {
        // Check camera permission first
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
                != PackageManager.PERMISSION_GRANTED) {
            // Show permission dialog with explanation
            if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.CAMERA)) {
                Toast.makeText(this, "Camera permission is needed to take photos for anemia detection", Toast.LENGTH_LONG).show();
            }
            
            // Request camera permission
            ActivityCompat.requestPermissions(this, 
                    new String[]{Manifest.permission.CAMERA}, 
                    CAMERA_PERMISSION_REQUEST);
            return;
        }
        
        // Check storage permission for older Android versions
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) 
                    != PackageManager.PERMISSION_GRANTED) {
                // Show permission dialog with explanation
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)) {
                    Toast.makeText(this, "Storage permission is needed to save photos", Toast.LENGTH_LONG).show();
                }
                
                // Request storage permission
                ActivityCompat.requestPermissions(this, 
                        new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 
                        STORAGE_PERMISSION_REQUEST);
                return;
            }
        }
        
        // All permissions granted, start camera
        startCamera();
    }
    
    private void startCamera() {
        ListenableFuture<ProcessCameraProvider> cameraProviderFuture = 
                ProcessCameraProvider.getInstance(this);

        cameraProviderFuture.addListener(() -> {
            try {
                ProcessCameraProvider cameraProvider = cameraProviderFuture.get();
                
                // Set up Preview use case
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(cameraView.getSurfaceProvider());
                
                // Set up ImageCapture use case
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();
                
                // Select back camera
                CameraSelector cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA;
                
                // Unbind any bound use cases before rebinding
                cameraProvider.unbindAll();
                
                // Bind use cases to camera
                cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture);
                
            } catch (ExecutionException | InterruptedException e) {
                Toast.makeText(this, "Error starting camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }, ContextCompat.getMainExecutor(this));
    }
    
    private void takePhoto() {
        if (imageCapture == null) {
            Toast.makeText(this, "Camera not ready", Toast.LENGTH_SHORT).show();
            return;
        }
        
        try {
            // Create image file
            File photoFile = createImageFile();
            currentPhotoPath = photoFile.getAbsolutePath();
            
            // Create output options
            ImageCapture.OutputFileOptions outputOptions = 
                    new ImageCapture.OutputFileOptions.Builder(photoFile).build();
            
            // Take picture
            imageCapture.takePicture(outputOptions, ContextCompat.getMainExecutor(this),
                    new ImageCapture.OnImageSavedCallback() {
                        @Override
                        public void onImageSaved(@NonNull ImageCapture.OutputFileResults output) {
                            // Photo saved successfully
                            processCapturedPhoto();
                        }
                        
                        @Override
                        public void onError(@NonNull ImageCaptureException exception) {
                            Toast.makeText(CaptureActivity.this, 
                                    "Error taking photo: " + exception.getMessage(), 
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                    
        } catch (IOException e) {
            Toast.makeText(this, "Error creating image file: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void processCapturedPhoto() {
        try {
            if (currentPhotoPath != null) {
                capturedBitmap = BitmapFactory.decodeFile(currentPhotoPath);
                if (capturedBitmap != null) {
                    // Hide camera preview and show captured image
                    cameraView.setVisibility(View.GONE);
                    previewImageView.setImageBitmap(capturedBitmap);
                    previewImageView.setVisibility(View.VISIBLE);
                    
                    // Analyze image and show guidance
                    analyzeImageAndShowGuidance(capturedBitmap);
                    
                    // Change button text
                    captureButton.setText("✅ Photo Captured - Tap to Analyze");
                    captureButton.setBackgroundColor(Color.parseColor("#4CAF50"));
                    
                    // Set up for analysis
                    captureButton.setOnClickListener(v -> analyzePhoto());
                    
                } else {
                    Toast.makeText(this, "Error loading captured image", Toast.LENGTH_SHORT).show();
                }
            } else {
                Toast.makeText(this, "Error: No photo path available", Toast.LENGTH_SHORT).show();
            }
        } catch (OutOfMemoryError e) {
            Toast.makeText(this, "Image too large for device memory", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error processing captured image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }
    
    private File createImageFile() throws IOException {
        try {
            // Create an image file name
            String timeStamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(new Date());
            String imageFileName = "JPEG_" + timeStamp + "_";
            
            File storageDir;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Use app-specific directory for Android 10+
                storageDir = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
            } else {
                // Use public directory for older versions
                storageDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES);
            }
            
            // Ensure directory exists
            if (!storageDir.exists()) {
                storageDir.mkdirs();
            }
            
            File image = File.createTempFile(
                imageFileName,  /* prefix */
                ".jpg",         /* suffix */
                storageDir      /* directory */
            );
            
            return image;
        } catch (IOException e) {
            throw new IOException("Failed to create image file: " + e.getMessage());
        }
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
                                         @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        try {
            if (requestCode == CAMERA_PERMISSION_REQUEST) {
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    // Camera permission granted, check storage permission if needed
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) 
                                != PackageManager.PERMISSION_GRANTED) {
                            // Request storage permission
                            ActivityCompat.requestPermissions(this, 
                                    new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 
                                    STORAGE_PERMISSION_REQUEST);
                            return;
                        }
                    }
                    // All permissions granted, start camera
                    startCamera();
                } else {
                    // Camera permission denied
                    Toast.makeText(this, "Camera permission is required to take a photo.", Toast.LENGTH_LONG).show();
                }
            } else if (requestCode == STORAGE_PERMISSION_REQUEST) {
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    // Storage permission granted, start camera
                    startCamera();
                } else {
                    // Storage permission denied
                    Toast.makeText(this, "Storage permission is required to save photos.", Toast.LENGTH_LONG).show();
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Permission error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private void analyzeImageAndShowGuidance(Bitmap bitmap) {
        try {
            double brightness = calculateBrightness(bitmap);
            double size = calculateSubjectSize(bitmap);
            
            if (brightness < 0.3) {
                aiGuideText.setText("⚠️ Image Too Dark");
                aiSubText.setText("Move to better lighting\nNatural light works best");
                aiAssistanceOverlay.setBackgroundColor(Color.parseColor("#FF5722"));
            } else if (size < 0.1) {
                aiGuideText.setText("📏 Move Closer");
                aiSubText.setText("Subject is too small\nGet closer to the camera");
                aiAssistanceOverlay.setBackgroundColor(Color.parseColor("#FF9800"));
            } else {
                aiGuideText.setText("✅ Good Quality");
                aiSubText.setText("Image looks good!\nReady for analysis");
                aiAssistanceOverlay.setBackgroundColor(Color.parseColor("#4CAF50"));
            }
            
            aiAssistanceOverlay.setVisibility(View.VISIBLE);
        } catch (Exception e) {
            Toast.makeText(this, "Error analyzing image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    private double calculateBrightness(Bitmap bitmap) {
        try {
            Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, 100, 100, true);
            
            double totalBrightness = 0.0;
            int pixelCount = 0;
            
            for (int x = 0; x < resizedBitmap.getWidth(); x++) {
                for (int y = 0; y < resizedBitmap.getHeight(); y++) {
                    int pixel = resizedBitmap.getPixel(x, y);
                    int red = Color.red(pixel);
                    int green = Color.green(pixel);
                    int blue = Color.blue(pixel);
                    
                    double brightness = (0.299 * red + 0.587 * green + 0.114 * blue) / 255.0;
                    totalBrightness += brightness;
                    pixelCount++;
                }
            }
            
            resizedBitmap.recycle();
            return pixelCount > 0 ? (double) totalBrightness / pixelCount : 0.0;
        } catch (Exception e) {
            return 0.5; // Default brightness if calculation fails
        }
    }
    
    private double calculateSubjectSize(Bitmap bitmap) {
        try {
            // Simple edge detection to estimate subject size
            Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, 50, 50, true);
            
            int edgePixels = 0;
            int totalPixels = resizedBitmap.getWidth() * resizedBitmap.getHeight();
            
            for (int x = 0; x < resizedBitmap.getWidth(); x++) {
                for (int y = 0; y < resizedBitmap.getHeight(); y++) {
                    int pixel = resizedBitmap.getPixel(x, y);
                    int brightness = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3;
                    
                    // Simple edge detection
                    if (brightness < 128) {
                        edgePixels++;
                    }
                }
            }
            
            resizedBitmap.recycle();
            return (double) edgePixels / totalPixels;
        } catch (Exception e) {
            return 0.2; // Default size if calculation fails
        }
    }
    
    private void analyzePhoto() {
        try {
            if (capturedBitmap != null) {
                Intent intent = new Intent(CaptureActivity.this, ResultActivity.class);
                intent.putExtra("photo_path", currentPhotoPath);
                startActivity(intent);
                finish();
            } else {
                Toast.makeText(this, "No photo available for analysis", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error starting analysis: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (cameraExecutor != null) {
            cameraExecutor.shutdown();
        }
    }
}
