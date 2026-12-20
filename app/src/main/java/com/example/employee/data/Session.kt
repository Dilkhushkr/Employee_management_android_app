package com.example.employee.data

import android.content.Context
import org.json.JSONObject

/** Keeps the login token and the user object from the login response (there is no profile API). */
class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("session", Context.MODE_PRIVATE)

    val token: String? get() = prefs.getString(KEY_TOKEN, null)

    val user: User?
        get() = prefs.getString(KEY_USER, null)?.let { runCatching { User.from(JSONObject(it)) }.getOrNull() }

    fun save(token: String, user: User) {
        prefs.edit().putString(KEY_TOKEN, token).putString(KEY_USER, user.toJson().toString()).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    private companion object {
        const val KEY_TOKEN = "token"
        const val KEY_USER = "user"
    }
}
