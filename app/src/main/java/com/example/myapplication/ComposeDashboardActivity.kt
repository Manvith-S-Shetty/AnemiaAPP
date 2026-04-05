package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.myapplication.data.SessionManager
import com.example.myapplication.ui.DashboardScreen
import com.example.myapplication.ui.theme.HemocareTheme

class ComposeDashboardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val displayName = SessionManager.getDisplayName(this)

        setContent {
            HemocareTheme {
                DashboardScreen(
                    userName = displayName,
                    onNewScanClick = {
                        startActivity(Intent(this, HomeActivity::class.java))
                    },
                    onLogoutClick = {
                        SessionManager.clearSession(this)
                        val intent = Intent(this, ComposeLoginActivity::class.java)
                        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        startActivity(intent)
                        finish()
                    }
                )
            }
        }
    }
}
