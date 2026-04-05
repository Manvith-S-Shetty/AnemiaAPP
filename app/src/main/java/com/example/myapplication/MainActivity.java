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
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.DataType;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.common.ops.NormalizeOp;
import org.tensorflow.lite.support.image.ops.ResizeOp;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    // Request codes
    private static final int PICK_IMAGE_REQUEST = 1;
    private static final int CAMERA_REQUEST = 2;
    private static final int CROP_REQUEST = 1001;
    private static final int PERMISSION_REQUEST_CODE = 3;
    private static final int CAMERA_PERMISSION_REQUEST = 4;
    
    // UI Components
    private Button openCameraButton;
    private Button uploadImageButton;
    private Button predictAgainButton;
    private Button pickImageButton; // Original button (kept for compatibility)
    private ImageView imageView;
    private TextView resultTextView;
    private LinearLayout aiAssistanceOverlay;
    private TextView aiGuideText;
    
    // TensorFlow Lite components
    private TFLiteAnemiaClassifier classifier;
    
    // Camera and file handling
    private String currentPhotoPath;
    private Uri photoURI;
    private String lastCroppedPath; // remembers last cropped file path from CropActivity
    
    // Model input parameters
    private static final int INPUT_SIZE = 224; // fallback if tensor query fails
    private static final int NUM_CLASSES = 2; // fallback if tensor query fails
    private static final String TAG = "MainActivity";
    
    // Brightness threshold for AI assistance
    private static final double BRIGHTNESS_THRESHOLD = 0.0;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        // Initialize UI components
        initializeUI();
        
        // Set up button click listeners
        setupButtonListeners();
        
        // Initialize TensorFlow Lite
        initializeTensorFlowLite();
        
        // Check if coming from gallery
        if (getIntent().getBooleanExtra("from_gallery", false)) {
            // Hide camera button and show only gallery functionality
            openCameraButton.setVisibility(View.GONE);
            uploadImageButton.setText("🖼️ Select Image from Gallery");
            uploadImageButton.setBackgroundColor(Color.parseColor("#2196F3"));
        }
    }
    
    /**
     * Initialize all UI components
     */
    private void initializeUI() {
        openCameraButton = findViewById(R.id.openCameraButton);
        uploadImageButton = findViewById(R.id.uploadImageButton);
        predictAgainButton = findViewById(R.id.predictAgainButton);
        pickImageButton = findViewById(R.id.pickImageButton); // Original button
        imageView = findViewById(R.id.imageView);
        resultTextView = findViewById(R.id.resultTextView);
        aiAssistanceOverlay = findViewById(R.id.aiAssistanceOverlay);
        aiGuideText = findViewById(R.id.aiGuideText);
    }
    
    /**
     * Set up button click listeners
     */
    private void setupButtonListeners() {
        // New camera button
        openCameraButton.setOnClickListener(v -> checkCameraPermissionAndOpenCamera());
        
        // New gallery button
        uploadImageButton.setOnClickListener(v -> checkPermissionAndPickImage());
        
        // Predict again button
        predictAgainButton.setOnClickListener(v -> {
            try {
                if (imageView.getDrawable() != null) {
                    // Re-run prediction on current image
                    Bitmap currentBitmap = getBitmapFromImageView(imageView);
                    if (currentBitmap != null) {
                        runInference(currentBitmap);
                    } else {
                        Toast.makeText(this, "Error getting image for analysis", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Toast.makeText(this, "No image available for analysis", Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Toast.makeText(this, "Error running prediction: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        });
        
        // Removed Detect Palm button and its click listener
        
        // Original button (kept for backward compatibility)
        pickImageButton.setOnClickListener(v -> checkPermissionAndPickImage());
    }
    
    private void initializeTensorFlowLite() {
        try {
            classifier = new TFLiteAnemiaClassifier(this);
            Toast.makeText(this, "Model loaded successfully!", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error initializing TensorFlow Lite: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
    }
    
    /**
     * Check camera permission and open camera
     */
    private void checkCameraPermissionAndOpenCamera() {
        try {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, 
                        new String[]{Manifest.permission.CAMERA}, 
                        CAMERA_PERMISSION_REQUEST);
            } else {
                openCamera();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error checking camera permission: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Open camera to take a photo
     */
    private void openCamera() {
        try {
            Intent takePictureIntent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            
            // Ensure that there's a camera activity to handle the intent
            if (takePictureIntent.resolveActivity(getPackageManager()) != null) {
                // Create the File where the photo should go
                File photoFile = null;
                try {
                    photoFile = createImageFile();
                } catch (IOException ex) {
                    Toast.makeText(this, "Error creating image file: " + ex.getMessage(), Toast.LENGTH_SHORT).show();
                    return;
                }
                
                // Continue only if the File was successfully created
                if (photoFile != null) {
                    try {
                        photoURI = FileProvider.getUriForFile(this,
                                getApplicationContext().getPackageName() + ".fileprovider",
                                photoFile);
                        takePictureIntent.putExtra(MediaStore.EXTRA_OUTPUT, photoURI);
                        
                        // Grant URI permissions for camera app
                        takePictureIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        takePictureIntent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                        
                        startActivityForResult(takePictureIntent, CAMERA_REQUEST);
                    } catch (IllegalArgumentException e) {
                        // Fallback for devices with FileProvider issues
                        Toast.makeText(this, "Camera not available on this device: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Error opening camera: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    }
                }
            } else {
                Toast.makeText(this, "No camera app found on this device", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Camera error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Create image file for camera capture
     */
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
            
            // Save a file: path for use with ACTION_VIEW intents
            currentPhotoPath = image.getAbsolutePath();
            return image;
        } catch (IOException e) {
            throw new IOException("Failed to create image file: " + e.getMessage());
        }
    }
    
    /**
     * Check permissions and pick image from gallery
     */
    private void checkPermissionAndPickImage() {
        try {
            String permission;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permission = Manifest.permission.READ_MEDIA_IMAGES;
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                permission = Manifest.permission.READ_EXTERNAL_STORAGE;
            } else {
                permission = Manifest.permission.READ_EXTERNAL_STORAGE;
            }
            
            if (ContextCompat.checkSelfPermission(this, permission) 
                    != PackageManager.PERMISSION_GRANTED) {
                // Show permission dialog with explanation
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, permission)) {
                    // User previously denied permission, show explanation
                    Toast.makeText(this, "Storage permission is needed to select photos for anemia detection", Toast.LENGTH_LONG).show();
                }
                
                // Request storage permission
                ActivityCompat.requestPermissions(this, 
                        new String[]{permission}, 
                        PERMISSION_REQUEST_CODE);
            } else {
                // Permission already granted, open gallery
                openGallery();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error checking storage permission: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Open gallery to pick an image
     */
    private void openGallery() {
        try {
            Intent intent = new Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
            intent.setType("image/*");
            startActivityForResult(intent, PICK_IMAGE_REQUEST);
        } catch (Exception e) {
            Toast.makeText(this, "Error opening gallery: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            Log.e(TAG, "openGallery failed", e);
        }
    }
    
    /**
     * Load bitmap from URI using ContentResolver (fixes gallery import issues)
     */
    private Bitmap loadBitmapFromUri(Uri uri) {
        try {
            InputStream inputStream = getContentResolver().openInputStream(uri);
            if (inputStream == null) {
                Toast.makeText(this, "Error opening image file", Toast.LENGTH_SHORT).show();
                return null;
            }
            
            // Decode image size first
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeStream(inputStream, null, options);
            inputStream.close();
            
            // Reopen stream for actual decoding
            inputStream = getContentResolver().openInputStream(uri);
            if (inputStream == null) {
                return null;
            }
            
            // Decode at full resolution; TensorImage will resize for the model
            options.inSampleSize = 1;
            options.inJustDecodeBounds = false;
            options.inPreferredConfig = Bitmap.Config.ARGB_8888;
            
            Bitmap bitmap = BitmapFactory.decodeStream(inputStream, null, options);
            inputStream.close();
            
            return bitmap;
        } catch (OutOfMemoryError e) {
            Toast.makeText(this, "Image too large for device memory", Toast.LENGTH_SHORT).show();
            Log.e(TAG, "OOM decoding image uri=" + uri, e);
            return null;
        } catch (Exception e) {
            Toast.makeText(this, "Error loading image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            Log.e(TAG, "loadBitmapFromUri failed uri=" + uri, e);
            return null;
        }
    }
    
    /**
     * Calculate sample size for bitmap decoding
     */
    private int calculateInSampleSize(BitmapFactory.Options options, int reqWidth, int reqHeight) {
        final int height = options.outHeight;
        final int width = options.outWidth;
        int inSampleSize = 1;
        
        if (height > reqHeight || width > reqWidth) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        
        return inSampleSize;
    }
    
    /**
     * Check image brightness and provide AI assistance
     */
    private void checkImageBrightness(Bitmap bitmap) {
        try {
            double brightness = calculateBrightness(bitmap);
            
            if (brightness < BRIGHTNESS_THRESHOLD) {
                // Image is too dark
                aiGuideText.setText(R.string.ai_guide_dark_image);
                aiAssistanceOverlay.setVisibility(View.VISIBLE);
            } else {
                // Image brightness is good
                aiAssistanceOverlay.setVisibility(View.GONE);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error checking image brightness: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    /**
     * Calculate average brightness of an image
     */
    private double calculateBrightness(Bitmap bitmap) {
        try {
            // Resize bitmap for faster processing
            Bitmap resizedBitmap = Bitmap.createScaledBitmap(bitmap, 100, 100, true);
            
            long totalBrightness = 0;
            int pixelCount = 0;
            
            for (int x = 0; x < resizedBitmap.getWidth(); x++) {
                for (int y = 0; y < resizedBitmap.getHeight(); y++) {
                    int pixel = resizedBitmap.getPixel(x, y);
                    int red = Color.red(pixel);
                    int green = Color.green(pixel);
                    int blue = Color.blue(pixel);
                    
                    // Calculate brightness using luminance formula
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
    
    /**
     * Get bitmap from ImageView
     */
    private Bitmap getBitmapFromImageView(ImageView imageView) {
        try {
            imageView.setDrawingCacheEnabled(true);
            imageView.buildDrawingCache();
            Bitmap bitmap = Bitmap.createBitmap(imageView.getDrawingCache());
            imageView.setDrawingCacheEnabled(false);
            return bitmap;
        } catch (Exception e) {
            Toast.makeText(this, "Error getting image from view: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            return null;
        }
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, 
                                         @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        try {
            if (requestCode == PERMISSION_REQUEST_CODE) {
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    openGallery();
                } else {
                    Toast.makeText(this, R.string.storage_permission_required, Toast.LENGTH_SHORT).show();
                }
            } else if (requestCode == CAMERA_PERMISSION_REQUEST) {
                if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    openCamera();
                } else {
                    Toast.makeText(this, R.string.camera_permission_required, Toast.LENGTH_SHORT).show();
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Permission error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        try {
            if (resultCode == RESULT_OK) {
                if (requestCode == PICK_IMAGE_REQUEST && data != null) {
                    // Gallery image selected
                    Uri imageUri = data.getData();
                    if (imageUri != null) {
                        // Launch crop activity with the selected image URI
                        Intent crop = new Intent(this, CropActivity.class);
                        crop.putExtra(CropActivity.EXTRA_IMAGE_URI, imageUri.toString());
                        startActivityForResult(crop, CROP_REQUEST);
                    } else {
                        Toast.makeText(this, "No image selected", Toast.LENGTH_SHORT).show();
                        Log.w(TAG, "PICK_IMAGE_REQUEST returned null uri");
                    }
                } else if (requestCode == CAMERA_REQUEST) {
                    // Camera photo taken
                    try {
                        if (currentPhotoPath != null) {
                            // Launch crop activity with the captured image path
                            Intent crop = new Intent(this, CropActivity.class);
                            crop.putExtra(CropActivity.EXTRA_IMAGE_PATH, currentPhotoPath);
                            startActivityForResult(crop, CROP_REQUEST);
                        } else {
                            Toast.makeText(this, "Error: No photo path available", Toast.LENGTH_SHORT).show();
                            Log.w(TAG, "CAMERA_REQUEST with null currentPhotoPath");
                        }
                    } catch (OutOfMemoryError e) {
                        Toast.makeText(this, "Image too large for device memory", Toast.LENGTH_SHORT).show();
                        Log.e(TAG, "OOM handling camera result", e);
                    } catch (Exception e) {
                        Toast.makeText(this, "Error processing camera image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                        Log.e(TAG, "Error processing camera image", e);
                    }
                } else if (requestCode == CROP_REQUEST && data != null) {
                    // Cropped image returned
                    String croppedPath = data.getStringExtra(CropActivity.EXTRA_CROPPED_PATH);
                    if (croppedPath != null) {
                        lastCroppedPath = croppedPath;
                        Bitmap bitmap = BitmapFactory.decodeFile(croppedPath);
                        if (bitmap != null) {
                            processSelectedImage(bitmap);
                        } else {
                            Toast.makeText(this, "Failed to load cropped image", Toast.LENGTH_SHORT).show();
                            resultTextView.setText("Error: failed to load cropped bitmap");
                            Log.e(TAG, "decodeFile returned null for path=" + croppedPath);
                        }
                    } else {
                        Toast.makeText(this, "Crop failed", Toast.LENGTH_SHORT).show();
                        resultTextView.setText("Error: crop failed");
                        Log.w(TAG, "CROP_REQUEST missing EXTRA_CROPPED_PATH");
                    }
                }
            } else if (resultCode == RESULT_CANCELED) {
                Toast.makeText(this, "Operation cancelled", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Activity result error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            Log.e(TAG, "onActivityResult failed", e);
        }
    }
    
    /**
     * Process selected image (from camera or gallery)
     */
    private void processSelectedImage(Bitmap bitmap) {
        try {
            // Display the image
            imageView.setImageBitmap(bitmap);
            
            // Check brightness and show AI assistance
            checkImageBrightness(bitmap);
            
            // Run inference
            runInference(bitmap);
            
            // Show predict again button
            predictAgainButton.setVisibility(View.VISIBLE);
            
            // If coming from gallery, redirect to ResultActivity
            if (getIntent().getBooleanExtra("from_gallery", false)) {
                try {
                    String pathForResult = lastCroppedPath != null ? lastCroppedPath : saveBitmapToFile(bitmap);
                    Intent intent = new Intent(MainActivity.this, ResultActivity.class);
                    intent.putExtra("photo_path", pathForResult);
                    startActivity(intent);
                    finish();
                } catch (IOException e) {
                    Toast.makeText(this, "Error processing image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                    Log.e(TAG, "Error saving bitmap for result", e);
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error processing image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            Log.e(TAG, "processSelectedImage failed", e);
        }
    }
    
    /**
     * Save bitmap to temporary file
     */
    private String saveBitmapToFile(Bitmap bitmap) throws IOException {
        try {
            File tempFile = File.createTempFile("gallery_image_", ".jpg", getCacheDir());
            java.io.FileOutputStream out = new java.io.FileOutputStream(tempFile);
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out);
            out.close();
            return tempFile.getAbsolutePath();
        } catch (IOException e) {
            throw new IOException("Failed to save bitmap: " + e.getMessage());
        }
    }
    
    /**
     * Run TensorFlow Lite inference on the input image
     */
    private void runInference(Bitmap bitmap) {
        if (classifier == null) {
            Toast.makeText(this, "Classifier not ready", Toast.LENGTH_SHORT).show();
            return;
        }
        resultTextView.setText("Analyzing...");
        classifier.predictAsync(bitmap, probabilities -> {
            String resultText = classifier.interpretResults(probabilities);
            runOnUiThread(() -> resultTextView.setText(resultText));
        });
    }

    // Palm detection removed
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (classifier != null) {
                classifier.close();
            }
        } catch (Exception e) {
            // Ignore cleanup errors
        }
    }
}
