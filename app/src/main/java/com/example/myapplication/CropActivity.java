package com.example.myapplication;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.Toast;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * CropActivity shows a fixed-size 224x224 crop box that the user can move
 * slightly over the image. The box cannot be resized. 
 *
 * The underlying image is loaded properly (downsampled if needed to avoid OOM).
 * On confirm, we crop exactly 224x224 in bitmap space (mapped from the displayed position)
 * and return a temporary file path via setResult.
 */
public class CropActivity extends AppCompatActivity {

    public static final String EXTRA_IMAGE_URI = "extra_image_uri"; // content:// or file://
    public static final String EXTRA_IMAGE_PATH = "extra_image_path"; // absolute path
    public static final String EXTRA_CROPPED_PATH = "extra_cropped_path";
    private static final int CROP_SIZE = 224;

    private ImageView imageView;
    private FixedSquareOverlayView overlayView;
    private Uri imageUri;
    private String imagePath;
    private Bitmap sourceBitmap;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crop);

        imageView = findViewById(R.id.cropImageView);
        overlayView = findViewById(R.id.fixedOverlay);
        Button cancelButton = findViewById(R.id.cropCancelButton);
        Button confirmButton = findViewById(R.id.cropConfirmButton);

        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);

        String uriString = getIntent().getStringExtra(EXTRA_IMAGE_URI);
        imagePath = getIntent().getStringExtra(EXTRA_IMAGE_PATH);
        if (uriString != null) {
            imageUri = Uri.parse(uriString);
        }

        try {
            sourceBitmap = loadBitmap();
            if (sourceBitmap == null) {
                Toast.makeText(this, "Failed to load image for cropping", Toast.LENGTH_SHORT).show();
                finish();
                return;
            }
            imageView.setImageBitmap(sourceBitmap);
        } catch (OutOfMemoryError oom) {
            Toast.makeText(this, "Image too large for device memory", Toast.LENGTH_SHORT).show();
            finish();
            return;
        } catch (Exception e) {
            Toast.makeText(this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        cancelButton.setOnClickListener(v -> finish());
        confirmButton.setOnClickListener(this::onConfirmCrop);
    }

    private Bitmap loadBitmap() {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            if (imagePath != null) {
                BitmapFactory.decodeFile(imagePath, options);
            } else if (imageUri != null) {
                InputStream in = getContentResolver().openInputStream(imageUri);
                if (in != null) {
                    BitmapFactory.decodeStream(in, null, options);
                    in.close();
                }
            }
            
            // Calculate inSampleSize
            options.inSampleSize = calculateInSampleSize(options, 1024, 1024);
            options.inJustDecodeBounds = false;
            
            if (imagePath != null) {
                return BitmapFactory.decodeFile(imagePath, options);
            } else if (imageUri != null) {
                InputStream in = getContentResolver().openInputStream(imageUri);
                if (in != null) {
                    Bitmap bmp = BitmapFactory.decodeStream(in, null, options);
                    in.close();
                    return bmp;
                }
            }
        } catch (Exception e) {
            Log.e("CropActivity", "loadBitmap failed", e);
        }
        return null;
    }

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

    private void onConfirmCrop(View v) {
        try {
            if (sourceBitmap == null) {
                Toast.makeText(this, "No image to crop", Toast.LENGTH_SHORT).show();
                return;
            }

            RectF displayedRect = getDisplayedImageRect(imageView);
            if (displayedRect == null) {
                // Fallback: center-crop square from bitmap
                Bitmap fallback = centerCropTo224(sourceBitmap);
                sendResultWithTempFile(fallback);
                return;
            }

            // 1. Get crop box position in view coordinates (on-screen pixels)
            RectF cropInView = overlayView.getCropRectInView();
            // 2. Map the on-screen crop rect from view space to the actual bitmap space coordinates
            RectF cropInBitmap = mapViewRectToBitmapRect(cropInView, displayedRect, sourceBitmap.getWidth(), sourceBitmap.getHeight());

            // Ensure exact 224x224 output by scaling the cropped content to 224 if needed
            Bitmap cropped = Bitmap.createBitmap(sourceBitmap,
                    Math.round(cropInBitmap.left),
                    Math.round(cropInBitmap.top),
                    Math.round(cropInBitmap.width()),
                    Math.round(cropInBitmap.height()));
            Bitmap output224 = Bitmap.createScaledBitmap(cropped, CROP_SIZE, CROP_SIZE, true);
            if (cropped != output224) {
                cropped.recycle();
            }
            sendResultWithTempFile(output224);
        } catch (IllegalArgumentException e) {
            Toast.makeText(this, "Crop area outside image", Toast.LENGTH_SHORT).show();
            Log.e("CropActivity", "Illegal crop area", e);
        } catch (Exception e) {
            Toast.makeText(this, "Crop failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            Log.e("CropActivity", "onConfirmCrop failed", e);
        }
    }

    private void sendResultWithTempFile(Bitmap bmp224) {
        try {
            File tempFile = File.createTempFile("crop_", ".jpg", getCacheDir());
            FileOutputStream out = new FileOutputStream(tempFile);
            bmp224.compress(Bitmap.CompressFormat.JPEG, 95, out);
            out.close();
            Intent result = new Intent();
            result.putExtra(EXTRA_CROPPED_PATH, tempFile.getAbsolutePath());
            setResult(RESULT_OK, result);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Failed to save crop: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private static RectF getDisplayedImageRect(ImageView iv) {
        if (iv.getDrawable() == null) return null;
        Matrix m = iv.getImageMatrix();
        float[] vals = new float[9];
        m.getValues(vals);
        float scaleX = vals[Matrix.MSCALE_X];
        float scaleY = vals[Matrix.MSCALE_Y];
        float transX = vals[Matrix.MTRANS_X];
        float transY = vals[Matrix.MTRANS_Y];
        int dwidth = iv.getDrawable().getIntrinsicWidth();
        int dheight = iv.getDrawable().getIntrinsicHeight();
        float left = transX;
        float top = transY;
        float right = left + dwidth * scaleX;
        float bottom = top + dheight * scaleY;
        return new RectF(left, top, right, bottom);
    }

    private static RectF mapViewRectToBitmapRect(RectF viewRect, RectF displayedRect, int bmpW, int bmpH) {
        float scaleX = (float) bmpW / displayedRect.width();
        float scaleY = (float) bmpH / displayedRect.height();
        float left = (viewRect.left - displayedRect.left) * scaleX;
        float top = (viewRect.top - displayedRect.top) * scaleY;
        float width = viewRect.width() * scaleX;
        float height = viewRect.height() * scaleY;
        // Clamp
        left = Math.max(0, Math.min(left, bmpW - 1));
        top = Math.max(0, Math.min(top, bmpH - 1));
        if (left + width > bmpW) width = bmpW - left;
        if (top + height > bmpH) height = bmpH - top;
        return new RectF(left, top, left + width, top + height);
    }

    private static Bitmap centerCropTo224(Bitmap src) {
        int w = src.getWidth();
        int h = src.getHeight();
        int size = Math.min(w, h);
        int left = (w - size) / 2;
        int top = (h - size) / 2;
        Bitmap square = Bitmap.createBitmap(src, left, top, size, size);
        Bitmap scaled = Bitmap.createScaledBitmap(square, CROP_SIZE, CROP_SIZE, true);
        if (square != scaled) square.recycle();
        return scaled;
    }
}


