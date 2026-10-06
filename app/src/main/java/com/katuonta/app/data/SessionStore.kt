package com.katuonta.app.data

import android.content.Context

class SessionStore(context: Context) {
    private val prefs = context.getSharedPreferences("katuonta_session", Context.MODE_PRIVATE)

    var userId: String?
        get() = prefs.getString(KEY_USER, null)
        set(value) {
            prefs.edit().putString(KEY_USER, value).apply()
        }

    fun clear() {
        prefs.edit().remove(KEY_USER).apply()
    }

    private companion object {
        const val KEY_USER = "user_id"
    }
}
