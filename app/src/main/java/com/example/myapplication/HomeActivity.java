package com.example.myapplication;



import android.content.Intent;

import android.os.Bundle;

import android.widget.Button;



import androidx.appcompat.app.AppCompatActivity;



public class HomeActivity extends AppCompatActivity {



    private Button capturePhotoButton;

    private Button uploadFromGalleryButton;

    private Button howItWorksButton;



    @Override

    protected void onCreate(Bundle savedInstanceState) {

        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_home);



        initializeUI();

        setupButtonListeners();

    }



    private void initializeUI() {

        capturePhotoButton = findViewById(R.id.capturePhotoButton);

        uploadFromGalleryButton = findViewById(R.id.uploadFromGalleryButton);

        howItWorksButton = findViewById(R.id.howItWorksButton);

    }



    private void setupButtonListeners() {

        // 📸 Capture Photo → goes to CaptureActivity

        capturePhotoButton.setOnClickListener(v -> {

            Intent intent = new Intent(HomeActivity.this, CaptureActivity.class);

            startActivity(intent);

        });



        // 🖼 Upload from Gallery → goes to MainActivity with flag

        uploadFromGalleryButton.setOnClickListener(v -> {

            Intent intent = new Intent(HomeActivity.this, MainActivity.class);

            intent.putExtra("from_gallery", true);

            startActivity(intent);

        });



        // ❓ How It Works → goes to HelpActivity

        howItWorksButton.setOnClickListener(v -> {

            Intent intent = new Intent(HomeActivity.this, HelpActivity.class);

            startActivity(intent);

        });

    }

}