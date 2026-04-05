package com.example.myapplication.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Manages user session state using SharedPreferences.
 * Stores the logged-in user's email so the dashboard can
 * display it after the login screen finishes.
 */
object SessionManager {

    private const val PREFS_NAME = "anemia_session"
    private const val KEY_EMAIL = "logged_in_email"
    private const val KEY_DISPLAY_NAME = "display_name"

    private fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Save user info after successful login or signup. */
    fun saveSession(context: Context, email: String) {
        val displayName = email.substringBefore("@").replaceFirstChar { it.uppercaseChar() }
        prefs(context).edit()
            .putString(KEY_EMAIL, email)
            .putString(KEY_DISPLAY_NAME, displayName)
            .apply()
    }

    /** Returns the display name (e.g. "Alice" from "alice@email.com"), or "User" as fallback. */
    fun getDisplayName(context: Context): String =
        prefs(context).getString(KEY_DISPLAY_NAME, "User") ?: "User"

    /** Returns the full saved email, or null if not logged in. */
    fun getEmail(context: Context): String? =
        prefs(context).getString(KEY_EMAIL, null)

    /** Clears the session (logout). */
    fun clearSession(context: Context) {
        prefs(context).edit().clear().apply()
    }

    /** Whether a session exists (used to skip login). */
    fun isLoggedIn(context: Context): Boolean =
        getEmail(context) != null
}
