package com.example.myapplication;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.DataType;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.common.ops.NormalizeOp;
import org.tensorflow.lite.support.image.ops.ResizeOp;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Locale;

public class ResultActivity extends AppCompatActivity {

    private ImageView resultImageView;
    private TextView predictionText;
    private TextView confidenceText;
    private TextView suggestionsText;
    // Removed Detect Palm
    private LinearLayout resultContainer;
    private Button newTestButton;
    private Button homeButton;
   // private TextView resultTextView;
    // TensorFlow Lite components
    private Interpreter tflite;
    private List<String> labels;
    private ImageProcessor imageProcessor;
    private PalmDetector palmDetector;
    
    // Model input parameters
    private static final int INPUT_SIZE = 224; // fallback if tensor query fails
    private static final int NUM_CLASSES = 2; // fallback if tensor query fails

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_result);

        initializeUI();
        setupButtonListeners();
        
        // Initialize TensorFlow Lite
        initializeTensorFlowLite();
        
        // Process the image
        processImage();
    }
    
    private void initializeUI() {
        resultImageView = findViewById(R.id.resultImageView);
        predictionText = findViewById(R.id.predictionText);
        confidenceText = findViewById(R.id.confidenceText);
        suggestionsText = findViewById(R.id.suggestionsText);
        resultContainer = findViewById(R.id.resultContainer);
        newTestButton = findViewById(R.id.newTestButton);
        homeButton = findViewById(R.id.homeButton);
        // Palm UI removed
    }
    
    private void setupButtonListeners() {
        newTestButton.setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, CaptureActivity.class);
            startActivity(intent);
            finish();
        });
        
        homeButton.setOnClickListener(v -> {
            Intent intent = new Intent(ResultActivity.this, HomeActivity.class);
            intent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
        });

        // Removed Detect Palm button from result screen
    }
    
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
            
        } catch (IOException e) {
            Toast.makeText(this, "Error loading model: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
        }

        // Palm model removed
    }
    
    private ByteBuffer loadModelFile() throws IOException {
        return FileUtil.loadMappedFile(this, "model.tflite");
    }
    
    private void processImage() {
        String photoPath = getIntent().getStringExtra("photo_path");
        if (photoPath != null) {
            try {
                Bitmap bitmap = BitmapFactory.decodeFile(photoPath);
                if (bitmap != null) {
                    // Display the image
                    resultImageView.setImageBitmap(bitmap);
                    
                    // Run inference
                    runInference(bitmap);
                } else {
                    showError("Error loading image - file may be corrupted");
                }
            } catch (OutOfMemoryError e) {
                showError("Image too large for device memory");
            } catch (Exception e) {
                showError("Error processing image: " + e.getMessage());
            }
        } else {
            showError("No image path provided");
        }
    }
    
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
            
            // Do not recycle the original bitmap here
            
        } catch (OutOfMemoryError e) {
            showError("Not enough memory for analysis");
        } catch (Exception e) {
            showError("Error during inference: " + e.getMessage());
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
                boolean isAnemia = anemiaPercentage > nonAnemiaPercentage;
                float confidence = Math.max(anemiaPercentage, nonAnemiaPercentage);
                
                // Update UI based on result
                if (isAnemia) {
                    // Anemia detected
                    predictionText.setText("⚠️ Anemia Detected");
                    predictionText.setTextColor(Color.parseColor("#FF5722"));
                    confidenceText.setText(String.format(Locale.US, "%.1f%% confidence", confidence));
                    confidenceText.setTextColor(Color.parseColor("#FF5722"));
                    
                    // Set background color
                    resultContainer.setBackgroundColor(Color.parseColor("#FFFFFF"));
                    
                    // Show suggestions for anemia
                    suggestionsText.setText("💡 Suggestions:\n" +
                            "• Consult a healthcare professional\n" +
                            "• Consider iron-rich foods\n" +
                            "• Get a complete blood count test\n" +
                            "• Monitor your symptoms");
                    
                } else {
                    // No anemia detected
                    predictionText.setText("✅ No Anemia Detected");
                   // resultTextView.setText("Test message — if you see this, TextView is fine");
                    predictionText.setTextColor(Color.parseColor("#4CAF50"));
                    confidenceText.setText(String.format(Locale.US, "%.1f%% confidence", confidence));
                    confidenceText.setTextColor(Color.parseColor("#4CAF50"));
                    
                    // Set background color
                    resultContainer.setBackgroundColor(Color.parseColor("#FFFFFF"));
                    
                    // Show suggestions for healthy lifestyle
                    suggestionsText.setText("💡 Suggestions:\n" +
                            "• Maintain a balanced diet\n" +
                            "• Continue regular health checkups\n" +
                            "• Stay hydrated\n" +
                            "• Get adequate sleep");
                }
                
            } else {
                showError("Invalid model output");
            }
        } catch (Exception e) {
            showError("Error displaying results: " + e.getMessage());
        }
    }

    private float[][][][] preprocessTo224RgbFloat(Bitmap src) {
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
    
    private void showError(String message) {
        try {
            predictionText.setText("❌ Error");
            predictionText.setTextColor(Color.parseColor("#F44336"));
            confidenceText.setText("");
            suggestionsText.setText("Please try again with a different image.");
            resultContainer.setBackgroundColor(Color.parseColor("#FFEBEE"));
            // Palm UI removed
            
            // Show toast with error details
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            // Fallback error display
            Toast.makeText(this, "An error occurred", Toast.LENGTH_SHORT).show();
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (tflite != null) {
            tflite.close();
        }
        // Palm detector removed
    }

    // Palm detection removed
}
