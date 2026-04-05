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
import android.util.Log;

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
    private TFLiteAnemiaClassifier classifier;
    
    // Model input parameters
    private static final int INPUT_SIZE = 224; // fallback if tensor query fails
    private static final int NUM_CLASSES = 2; // fallback if tensor query fails
    private static final String TAG = "ResultActivity";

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
            classifier = new TFLiteAnemiaClassifier(this);
        } catch (Exception e) {
            Toast.makeText(this, "Error loading model: " + e.getMessage(), Toast.LENGTH_LONG).show();
            e.printStackTrace();
            Log.e(TAG, "Error loading model", e);
        }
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
                    Log.e(TAG, "decodeFile returned null for path=" + photoPath);
                }
            } catch (OutOfMemoryError e) {
                showError("Image too large for device memory");
                Log.e(TAG, "OOM decoding image path=" + photoPath, e);
            } catch (Exception e) {
                showError("Error processing image: " + e.getMessage());
                Log.e(TAG, "processImage failed", e);
            }
        } else {
            showError("No image path provided");
            Log.w(TAG, "Missing intent extra photo_path");
        }
    }
    
    private void runInference(Bitmap bitmap) {
        if (classifier == null) {
            showError("Classifier not initialized");
            return;
        }
        classifier.predictAsync(bitmap, probabilities -> {
            runOnUiThread(() -> displayResults(probabilities));
        });
    }
    
    private void displayResults(float[] confidenceScores) {
        try {
            if (confidenceScores != null && confidenceScores.length >= 2) {
                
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
            Log.e(TAG, "displayResults failed", e);
        }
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
        if (classifier != null) {
            classifier.close();
        }
    }

    // Palm detection removed
}
