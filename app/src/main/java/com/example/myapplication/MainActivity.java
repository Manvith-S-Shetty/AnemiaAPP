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
    private Interpreter tflite;
    private List<String> labels;
    private ImageProcessor imageProcessor;
    
    // Camera and file handling
    private String currentPhotoPath;
    private Uri photoURI;
    private String lastCroppedPath; // remembers last cropped file path from CropActivity
    
    // Model input parameters
    private static final int INPUT_SIZE = 224; // fallback if tensor query fails
    private static final int NUM_CLASSES = 2; // fallback if tensor query fails
    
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
    
    /**
     * Initialize TensorFlow Lite model and labels
     */
    private void initializeTensorFlowLite() {
        try {
            // Load the model
            tflite = new Interpreter(loadModelFile());
            
            // Load labels
            labels = FileUtil.loadLabels(this, "labels.txt");
            
            // Initialize image processor for resizing and normalization
            int[] inputShape = tflite.getInputTensor(0).shape();
            int modelHeight = inputShape.length >= 2 ? inputShape[1] : INPUT_SIZE;
            int modelWidth = inputShape.length >= 3 ? inputShape[2] : INPUT_SIZE;

            imageProcessor = new ImageProcessor.Builder()
                    .add(new ResizeOp(modelHeight, modelWidth, ResizeOp.ResizeMethod.BILINEAR))
                    .add(new NormalizeOp(0f, 255f))
                    .build();
            
            Toast.makeText(this, "Model loaded successfully!", Toast.LENGTH_SHORT).show();
            
        } catch (IOException e) {
            Toast.makeText(this, "Error loading model: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        } catch (Exception e) {
            Toast.makeText(this, "Error initializing TensorFlow Lite: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }
        
        // Palm detection removed
    }
    
    /**
     * Load the TensorFlow Lite model from assets
     */
    private ByteBuffer loadModelFile() throws IOException {
        // Prefer memory-mapped load for reliability and speed
        return FileUtil.loadMappedFile(this, "model.tflite");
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
            return null;
        } catch (Exception e) {
            Toast.makeText(this, "Error loading image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
                        }
                    } catch (OutOfMemoryError e) {
                        Toast.makeText(this, "Image too large for device memory", Toast.LENGTH_SHORT).show();
                    } catch (Exception e) {
                        Toast.makeText(this, "Error processing camera image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        e.printStackTrace();
                    }
                } else if (requestCode == CROP_REQUEST && data != null) {
                    // Cropped image returned
                    String croppedPath = data.getStringExtra(CropActivity.EXTRA_CROPPED_PATH);
                    if (croppedPath != null) {
                        lastCroppedPath = croppedPath;
                        Bitmap bitmap = BitmapFactory.decodeFile(croppedPath);
                        if (bitmap != null) {
                            processSelectedImage(bitmap);
                            // Ensure prediction runs and shows immediately
                            runModel(bitmap);
                        } else {
                            Toast.makeText(this, "Failed to load cropped image", Toast.LENGTH_SHORT).show();
                            resultTextView.setText("Error: failed to load cropped bitmap");
                        }
                    } else {
                        Toast.makeText(this, "Crop failed", Toast.LENGTH_SHORT).show();
                        resultTextView.setText("Error: crop failed");
                    }
                }
            } else if (resultCode == RESULT_CANCELED) {
                Toast.makeText(this, "Operation cancelled", Toast.LENGTH_SHORT).show();
            }
        } catch (Exception e) {
            Toast.makeText(this, "Activity result error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
                }
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error processing image: " + e.getMessage(), Toast.LENGTH_SHORT).show();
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
        try {
            // Ensure ARGB_8888 and preprocess to [1,224,224,3] RGB floats 0-1
            Bitmap workingBitmap = ensureArgb8888(bitmap);
            // Branch by model input type (support FLOAT32 and UINT8 models)
            DataType inputType = tflite.getInputTensor(0).dataType();

            // Prepare output buffer from model output tensor
            int[] outputShape = tflite.getOutputTensor(0).shape();
            DataType outputType = tflite.getOutputTensor(0).dataType();
            TensorBuffer outputBuffer = TensorBuffer.createFixedSize(outputShape, outputType);

            long startTime = System.currentTimeMillis();

            if (inputType == DataType.UINT8) {
                // Teachable Machine-style UINT8 input (no normalization)
                TensorBuffer inputBuffer = preprocessTo224RgbUint8(workingBitmap);
                tflite.run(inputBuffer.getBuffer(), outputBuffer.getBuffer());
            } else {
                // Default FLOAT32 path with normalization [0,1]
                float[][][][] input = preprocessTo224RgbFloat(workingBitmap);
                tflite.run(input, outputBuffer.getBuffer());
            }

            long inferenceTime = System.currentTimeMillis() - startTime;
            
            // Check if inference took too long (device performance issue)
            if (inferenceTime > 5000) { // 5 seconds
                Toast.makeText(this, "Analysis completed (slow device detected)", Toast.LENGTH_SHORT).show();
            }
            
            // Get results
            float[] confidenceScores = outputBuffer.getFloatArray();
            
            // Display results
            displayResults(confidenceScores);
            
            // No bitmap recycling here to avoid recycling user images
            
        } catch (OutOfMemoryError e) {
            Toast.makeText(this, "Not enough memory for analysis", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "Error during inference: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            e.printStackTrace();
        }
    }

    private Bitmap ensureArgb8888(Bitmap src) {
        if (src == null) return null;
        if (src.getConfig() == Bitmap.Config.ARGB_8888) return src;
        Bitmap converted = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(converted);
        canvas.drawBitmap(src, 0f, 0f, null);
        return converted;
    }
    
    /**
     * Display the inference results
     */
    private void displayResults(float[] confidenceScores) {
        try {
            if (confidenceScores.length >= 2 && labels.size() >= 2) {
                float anemiaScore = confidenceScores[0];
                float nonAnemiaScore = confidenceScores[1];
                
                // Convert to percentages
                float total = anemiaScore + nonAnemiaScore;
                float anemiaPercentage = (anemiaScore / total) * 100;
                float nonAnemiaPercentage = (nonAnemiaScore / total) * 100;
                
                // Determine the prediction
                String prediction;
                if (anemiaPercentage > nonAnemiaPercentage) {
                    prediction = String.format(Locale.US, "Prediction: Anemia (%.1f%%)", anemiaPercentage);
                } else {
                    prediction = String.format(Locale.US, "Prediction: Non-Anemia (%.1f%%)", nonAnemiaPercentage);
                }
                
                // Display detailed results
                String resultText = String.format(Locale.US, "%s\n\nAnemia: %.1f%%\nNon-Anemia: %.1f%%", 
                        prediction, anemiaPercentage, nonAnemiaPercentage);
                
                resultTextView.setText(resultText);
                
            } else {
                resultTextView.setText(R.string.error_invalid_output);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Error displaying results: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            resultTextView.setText("Error processing results");
        }
    }

    private float[][][][] preprocessTo224RgbFloat(Bitmap src) {
        // Resize to 224x224 and convert to normalized RGB floats (0..1)
        Bitmap scaled = Bitmap.createScaledBitmap(src, 224, 224, true);
        int width = 224;
        int height = 224;
        int[] pixels = new int[width * height];
        scaled.getPixels(pixels, 0, width, 0, 0, width, height);

        float[][][][] input = new float[1][height][width][3];
        int idx = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = pixels[idx++];
                float r = ((pixel >> 16) & 0xFF) / 255.0f;
                float g = ((pixel >> 8) & 0xFF) / 255.0f;
                float b = (pixel & 0xFF) / 255.0f;
                input[0][y][x][0] = r;
                input[0][y][x][1] = g;
                input[0][y][x][2] = b;
            }
        }
        return input;
    }

    private TensorBuffer preprocessTo224RgbUint8(Bitmap src) {
        Bitmap scaled = Bitmap.createScaledBitmap(src, 224, 224, true);
        int width = 224;
        int height = 224;
        int[] pixels = new int[width * height];
        scaled.getPixels(pixels, 0, width, 0, 0, width, height);

        TensorBuffer input = TensorBuffer.createFixedSize(new int[]{1, 224, 224, 3}, DataType.UINT8);
        java.nio.ByteBuffer byteBuffer = java.nio.ByteBuffer.allocateDirect(width * height * 3);
        byteBuffer.order(java.nio.ByteOrder.nativeOrder());

        int idx = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = pixels[idx++];
                byteBuffer.put((byte) ((pixel >> 16) & 0xFF)); // R
                byteBuffer.put((byte) ((pixel >> 8) & 0xFF));  // G
                byteBuffer.put((byte) (pixel & 0xFF));         // B
            }
        }
        input.loadBuffer(byteBuffer);
        return input;
    }

    // Palm detection removed

    // Runs the main model and shows the top label in resultTextView
    private void runModel(Bitmap bitmap) {
        try {
            if (bitmap == null) {
                resultTextView.setText("Error: bitmap is null");
                return;
            }
            if (tflite == null || labels == null || labels.isEmpty()) {
                resultTextView.setText("Error: model or labels not ready");
                return;
            }

            // Resize to 224x224 for model input
            Bitmap resized224 = Bitmap.createScaledBitmap(ensureArgb8888(bitmap), 224, 224, true);

            // Branch by model input type
            DataType inputType = tflite.getInputTensor(0).dataType();
            int[] outputShape = tflite.getOutputTensor(0).shape();
            DataType outputType = tflite.getOutputTensor(0).dataType();
            TensorBuffer outputBuffer = TensorBuffer.createFixedSize(outputShape, outputType);

            if (inputType == DataType.UINT8) {
                TensorBuffer input = TensorBuffer.createFixedSize(new int[]{1, 224, 224, 3}, DataType.UINT8);
                java.nio.ByteBuffer byteBuffer = java.nio.ByteBuffer.allocateDirect(224 * 224 * 3);
                byteBuffer.order(java.nio.ByteOrder.nativeOrder());

                int[] pixels = new int[224 * 224];
                resized224.getPixels(pixels, 0, 224, 0, 0, 224, 224);
                int idx = 0;
                for (int y = 0; y < 224; y++) {
                    for (int x = 0; x < 224; x++) {
                        int p = pixels[idx++];
                        byteBuffer.put((byte)((p >> 16) & 0xFF));
                        byteBuffer.put((byte)((p >> 8) & 0xFF));
                        byteBuffer.put((byte)(p & 0xFF));
                    }
                }
                input.loadBuffer(byteBuffer);
                tflite.run(input.getBuffer(), outputBuffer.getBuffer());
            } else {
                float[][][][] input = preprocessTo224RgbFloat(resized224);
                tflite.run(input, outputBuffer.getBuffer());
            }

            float[] scores = outputBuffer.getFloatArray();
            if (scores == null || scores.length == 0) {
                resultTextView.setText("Error: empty model output");
                return;
            }
            int bestIdx = 0;
            float bestScore = scores[0];
            for (int i = 1; i < scores.length; i++) {
                if (scores[i] > bestScore) { bestScore = scores[i]; bestIdx = i; }
            }
            String label = bestIdx < labels.size() ? labels.get(bestIdx) : ("Class " + bestIdx);
            resultTextView.setText(String.format(java.util.Locale.US, "%s (%.2f)", label, bestScore));
        } catch (Exception e) {
            resultTextView.setText("Error: " + e.getMessage());
        }
    }

    // Palm detection removed
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        try {
            if (tflite != null) {
                tflite.close();
            }
            // Palm detection removed
        } catch (Exception e) {
            // Ignore cleanup errors
        }
    }
}
