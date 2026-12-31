package com.example.mrs_tango.core.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.mrs_tango.core.data.model.UserModel

object UserSessionManager {

    private const val PREF_NAME = "user_pref"
    private const val KEY_IS_LOGGED_IN = "is_logged_in"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_NAME = "name"
    private const val KEY_USER_NAME = "user_name"
    private const val KEY_EMAIL = "email"
    private const val KEY_USER_EMAIL = "user_email"
    private const val KEY_ROLE = "role"
    private const val KEY_USER_ROLE = "user_role"
    private const val KEY_AUTH_PROVIDER = "auth_provider"
    private const val KEY_HAS_PASSWORD = "has_password"

    fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
    }

    fun saveUserSession(
        context: Context,
        userId: String,
        name: String?,
        email: String,
        role: String,
        authProvider: String = "email",
        hasPassword: Boolean = true
    ) {
        val normalizedRole = role.trim().lowercase().let { if (it == "kasir") "cashier" else it }
        val cleanName = name?.trim()?.ifBlank { "Pengguna" } ?: "Pengguna"

        getPrefs(context).edit(commit = true) {
            putBoolean(KEY_IS_LOGGED_IN, true)
            putString(KEY_USER_ID, userId)
            putString(KEY_NAME, cleanName)
            putString(KEY_USER_NAME, cleanName)
            putString(KEY_EMAIL, email.trim().lowercase())
            putString(KEY_USER_EMAIL, email.trim().lowercase())
            putString(KEY_ROLE, normalizedRole)
            putString(KEY_USER_ROLE, normalizedRole)
            putString(KEY_AUTH_PROVIDER, authProvider)
            putBoolean(KEY_HAS_PASSWORD, hasPassword)
        }
    }

    fun saveUserModelSession(context: Context, user: UserModel) {
        saveUserSession(
            context = context,
            userId = user.id,
            name = user.name,
            email = user.email,
            role = user.role,
            authProvider = user.authProvider,
            hasPassword = user.hasPassword
        )
    }

    fun getUserId(context: Context): String {
        return getPrefs(context).getString(KEY_USER_ID, "").orEmpty()
    }

    fun getUserRole(context: Context): String {
        val prefs = getPrefs(context)
        val role = prefs.getString(KEY_USER_ROLE, null) ?: prefs.getString(KEY_ROLE, "customer")
        return role?.trim()?.lowercase()?.let { if (it == "kasir") "cashier" else it } ?: "customer"
    }

    fun getUserName(context: Context): String {
        val prefs = getPrefs(context)
        return prefs.getString(KEY_USER_NAME, null)
            ?: prefs.getString(KEY_NAME, "Pengguna")
            ?: "Pengguna"
    }

    fun getUserEmail(context: Context): String {
        val prefs = getPrefs(context)
        return prefs.getString(KEY_USER_EMAIL, null)
            ?: prefs.getString(KEY_EMAIL, "-")
            ?: "-"
    }

    fun isLoggedIn(context: Context): Boolean {
        return getPrefs(context).getBoolean(KEY_IS_LOGGED_IN, false)
    }

    fun clearSession(context: Context) {
        getPrefs(context).edit(commit = true) {
            clear()
        }
    }
}
