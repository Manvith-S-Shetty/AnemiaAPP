package com.example.myapplication;

import android.content.Context;
import android.graphics.Bitmap;
import android.util.Log;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.support.common.TensorProcessor;
import org.tensorflow.lite.support.common.ops.NormalizeOp;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.image.ops.ResizeOp;
import org.tensorflow.lite.support.image.ops.TransformToGrayscaleOp;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;

import java.io.IOException;
import java.nio.ByteBuffer;

public class TFLiteAnemiaClassifier {
    private static final String TAG = "TFLiteAnemiaClassifier";
    private static final String MODEL_NAME = "model.tflite";
    private static final int IMAGE_SIZE = 224;
    private static final float PROBABILITY_MEAN = 0.0f;
    private static final float PROBABILITY_STD = 255.0f;
    
    private final Interpreter interpreter;
    private final ImageProcessor imageProcessor;
    
    public TFLiteAnemiaClassifier(Context context) throws IOException {
        try {
            Interpreter.Options options = new Interpreter.Options();
            options.setNumThreads(4);
            interpreter = new Interpreter(FileUtil.loadMappedFile(context, MODEL_NAME), options);
            
            imageProcessor = new ImageProcessor.Builder()
                    .add(new ResizeOp(IMAGE_SIZE, IMAGE_SIZE, ResizeOp.ResizeMethod.BILINEAR))
                    .add(new NormalizeOp(PROBABILITY_MEAN, PROBABILITY_STD))
                    .build();
            
            Log.d(TAG, "TFLite model loaded successfully");
        } catch (IOException e) {
            Log.e(TAG, "Error loading TFLite model", e);
            throw e;
        }
    }
    
    public float[] predict(Bitmap bitmap) {
        try {
            // Convert bitmap to TensorImage
            TensorImage tensorImage = new TensorImage(DataType.FLOAT32);
            tensorImage.load(bitmap);
            
            // Preprocess the image
            tensorImage = imageProcessor.process(tensorImage);
            
            // Prepare output buffer
            TensorBuffer probabilityBuffer = TensorBuffer.createFixedSize(
                    new int[]{1, 2}, // Assuming binary classification
                    DataType.FLOAT32
            );
            
            // Run inference
            interpreter.run(tensorImage.getBuffer(), probabilityBuffer.getBuffer().rewind());
            
            // Get and return the output probabilities
            return probabilityBuffer.getFloatArray();
        } catch (Exception e) {
            Log.e(TAG, "Error during prediction", e);
            return new float[]{0f, 0f}; // Return neutral probabilities on error
        }
    }
    
    public String interpretResults(float[] probabilities) {
        if (probabilities == null || probabilities.length < 2) {
            return "Error: Invalid prediction";
        }
        
        // Assuming output is [probability_anemic, probability_normal]
        float anemicProb = probabilities[0];
        float normalProb = probabilities[1];
        
        // Simple threshold-based classification
        float confidence = Math.abs(anemicProb - normalProb);
        String confidenceLevel = confidence > 0.7 ? "High" : 
                               confidence > 0.4 ? "Medium" : "Low";
        
        if (anemicProb > normalProb) {
            return String.format("Anemic (%.1f%%, %s confidence)", 
                    anemicProb * 100, confidenceLevel);
        } else {
            return String.format("Normal (%.1f%%, %s confidence)", 
                    normalProb * 100, confidenceLevel);
        }
    }
    
    public void close() {
        if (interpreter != null) {
            try {
                interpreter.close();
                Log.d(TAG, "TFLite interpreter closed");
            } catch (Exception e) {
                Log.e(TAG, "Error closing interpreter", e);
            }
        }
    }
}
