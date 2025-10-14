package com.example.myapplication;

import android.content.Context;
import android.graphics.Bitmap;

import org.tensorflow.lite.DataType;
import org.tensorflow.lite.Interpreter;
import org.tensorflow.lite.support.common.FileUtil;
import org.tensorflow.lite.support.common.ops.NormalizeOp;
import org.tensorflow.lite.support.image.ImageProcessor;
import org.tensorflow.lite.support.image.TensorImage;
import org.tensorflow.lite.support.image.ops.ResizeOp;
import org.tensorflow.lite.support.tensorbuffer.TensorBuffer;

import java.io.IOException;

public class PalmDetector {

    private static final String PALM_MODEL_NAME = "palm_model.tflite";
    private static final int IMAGE_SIZE = 224;

    private final Interpreter interpreter;
    private final ImageProcessor imageProcessor;

    public PalmDetector(Context context) throws IOException {
        Interpreter.Options options = new Interpreter.Options();
        options.setNumThreads(4);
        interpreter = new Interpreter(FileUtil.loadMappedFile(context, PALM_MODEL_NAME), options);

        imageProcessor = new ImageProcessor.Builder()
                .add(new ResizeOp(IMAGE_SIZE, IMAGE_SIZE, ResizeOp.ResizeMethod.BILINEAR))
                .add(new NormalizeOp(0f, 255f))
                .build();
    }

    public float[] predict(Bitmap bitmap) {
        // Ensure input is exactly 224x224 RGB float [0,1]
        TensorImage tensorImage = new TensorImage(DataType.FLOAT32);
        tensorImage.load(bitmap);
        tensorImage = imageProcessor.process(tensorImage);

        // Assume a generic classification head; if different, adjust as needed
        int[] outputShape = interpreter.getOutputTensor(0).shape();
        DataType outputType = interpreter.getOutputTensor(0).dataType();
        TensorBuffer outputBuffer = TensorBuffer.createFixedSize(outputShape, outputType);

        interpreter.run(tensorImage.getBuffer(), outputBuffer.getBuffer());
        return outputBuffer.getFloatArray();
    }

    public void close() {
        try {
            interpreter.close();
        } catch (Exception ignored) {}
    }
}


