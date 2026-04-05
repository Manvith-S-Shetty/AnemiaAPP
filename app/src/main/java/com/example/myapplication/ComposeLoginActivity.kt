package com.example.myapplication

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.example.myapplication.data.SessionManager
import com.example.myapplication.data.UserDatabaseHelper
import com.example.myapplication.ui.LoginScreen
import com.example.myapplication.ui.theme.HemocareTheme

class ComposeLoginActivity : ComponentActivity() {

    private lateinit var dbHelper: UserDatabaseHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If already logged in, skip straight to dashboard
        if (SessionManager.isLoggedIn(this)) {
            startActivity(Intent(this, ComposeDashboardActivity::class.java))
            finish()
            return
        }

        dbHelper = UserDatabaseHelper(this)

        setContent {
            HemocareTheme {
                LoginScreen(
                    onAuthSubmit = { email, password, isSignUp, callback ->
                        if (isSignUp) {
                            if (dbHelper.userExists(email)) {
                                callback("Account already exists with this email")
                            } else {
                                val success = dbHelper.registerUser(email, password)
                                if (success) {
                                    // Save session so dashboard knows the user
                                    SessionManager.saveSession(this@ComposeLoginActivity, email)
                                    callback(null)
                                } else {
                                    callback("Registration failed")
                                }
                            }
                        } else {
                            if (dbHelper.verifyUser(email, password)) {
                                // Save session so dashboard knows the user
                                SessionManager.saveSession(this@ComposeLoginActivity, email)
                                callback(null)
                            } else {
                                callback("Invalid email or password")
                            }
                        }
                    },
                    onLoginSuccess = {
                        startActivity(
                            Intent(this@ComposeLoginActivity, ComposeDashboardActivity::class.java)
                        )
                        finish()
                    }
                )
            }
        }
    }
}
