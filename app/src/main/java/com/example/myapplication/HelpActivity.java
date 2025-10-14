package com.example.myapplication;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class HelpActivity extends AppCompatActivity {

    private Button backButton;
    private Button startTestButton;
    private ScrollView scrollView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_help);
        
        initializeUI();
        setupButtonListeners();
    }
    
    private void initializeUI() {
        backButton = findViewById(R.id.backButton);
        startTestButton = findViewById(R.id.startTestButton);
        scrollView = findViewById(R.id.scrollView);
    }
    
    private void setupButtonListeners() {
        backButton.setOnClickListener(v -> finish());
        
        startTestButton.setOnClickListener(v -> {
            Intent intent = new Intent(HelpActivity.this, CaptureActivity.class);
            startActivity(intent);
            finish();
        });
    }
}
