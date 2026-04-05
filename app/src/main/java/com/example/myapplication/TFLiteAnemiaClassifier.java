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

/**
 * TFLiteAnemiaClassifier
 *
 * Core AI abstraction layer that handles loading the TensorFlow Lite model,
 * normalizing input bitmaps to 224x224 RGB tensors, and interpreting the Float array
 * outputs into readable Anemia vs Non-Anemia predictions.
 *
 * It is capable of handling both FLOAT32 and UINT8 quantized models dynamically.
 */
public class TFLiteAnemiaClassifier {
    private static final String TAG = "TFLiteAnemiaClassifier";
    private static final String MODEL_NAME = "model.tflite";
    private static final int IMAGE_SIZE = 224;
    private static final float PROBABILITY_MEAN = 0.0f;
    private static final float PROBABILITY_STD = 255.0f;
    
    private final Interpreter interpreter;
    private final ImageProcessor imageProcessor;
    
    /**
     * Initializes the TFLite Interpreter using the model file located in the assets/ directory.
     * Uses 4 CPU threads by default for optimized inference.
     *
     * @param context the Activity or Application context
     * @throws IOException if the model file is not found in assets or cannot be read
     */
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
    
    public void predictAsync(Bitmap bitmap, PredictionCallback callback) {
        new Thread(() -> {
            float[] result = predict(bitmap);
            callback.onResult(result);
        }).start();
    }

    public interface PredictionCallback {
        void onResult(float[] probabilities);
    }

    /**
     * Synchronously runs inference on the provided Bitmap.
     *
     * @param bitmap The raw image (can be any size, will be resized & cropped to 224x224 internally)
     * @return A float array [anemia_score, non_anemia_score]
     */
    public float[] predict(Bitmap bitmap) {
        try {
            Bitmap workingBitmap = ensureArgb8888(bitmap);
            DataType inputType = interpreter.getInputTensor(0).dataType();
            int[] outputShape = interpreter.getOutputTensor(0).shape();
            DataType outputType = interpreter.getOutputTensor(0).dataType();
            TensorBuffer outputBuffer = TensorBuffer.createFixedSize(outputShape, outputType);

            if (inputType == DataType.UINT8) {
                TensorBuffer inputBuffer = preprocessTo224RgbUint8(workingBitmap);
                interpreter.run(inputBuffer.getBuffer(), outputBuffer.getBuffer());
            } else {
                float[][][][] input = preprocessTo224RgbFloat(workingBitmap);
                interpreter.run(input, outputBuffer.getBuffer());
            }
            return outputBuffer.getFloatArray();
        } catch (Exception e) {
            Log.e(TAG, "Error during prediction", e);
            return new float[]{0f, 0f};
        }
    }

    /**
     * Ensures the bitmap config is ARGB_8888, which is required for predictable byte extraction.
     */
    private Bitmap ensureArgb8888(Bitmap src) {
        if (src == null) return null;
        if (src.getConfig() == Bitmap.Config.ARGB_8888) return src;
        Bitmap converted = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        android.graphics.Canvas canvas = new android.graphics.Canvas(converted);
        canvas.drawBitmap(src, 0f, 0f, null);
        return converted;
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
                byteBuffer.put((byte) ((pixel >> 16) & 0xFF));
                byteBuffer.put((byte) ((pixel >> 8) & 0xFF));
                byteBuffer.put((byte) (pixel & 0xFF));
            }
        }
        input.loadBuffer(byteBuffer);
        return input;
    }

    /**
     * Formats the raw probability scores into a localized String result.
     *
     * @param probabilities Float array of length 2 [anemia_score, non_anemia_score]
     * @return Formatted multi-line string containing the final prediction and confidence levels.
     */
    public String interpretResults(float[] probabilities) {
        if (probabilities == null || probabilities.length < 2) {
            return "Error: Invalid prediction";
        }
        
        float anemiaScore = probabilities[0];
        float nonAnemiaScore = probabilities[1];
        float total = anemiaScore + nonAnemiaScore;
        float anemiaPercentage = (anemiaScore / total) * 100;
        float nonAnemiaPercentage = (nonAnemiaScore / total) * 100;
        
        if (anemiaPercentage > nonAnemiaPercentage) {
            return String.format(java.util.Locale.US, "Prediction: Anemia (%.1f%%)\n\nAnemia: %.1f%%\nNon-Anemia: %.1f%%", anemiaPercentage, anemiaPercentage, nonAnemiaPercentage);
        } else {
            return String.format(java.util.Locale.US, "Prediction: Non-Anemia (%.1f%%)\n\nAnemia: %.1f%%\nNon-Anemia: %.1f%%", nonAnemiaPercentage, anemiaPercentage, nonAnemiaPercentage);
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
