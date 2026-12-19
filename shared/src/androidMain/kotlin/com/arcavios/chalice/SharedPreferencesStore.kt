package com.arcavios.chalice

import android.content.SharedPreferences
import androidx.core.content.edit

class SharedPreferencesStore(private val prefs: SharedPreferences) : GameStore {
    override fun getInt(key: String, default: Int): Int = prefs.getInt(key, default)
    override fun getLong(key: String, default: Long): Long = prefs.getLong(key, default)
    override fun getBoolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)
    override fun getString(key: String, default: String?): String? = prefs.getString(key, default)

    override fun edit(block: GameStore.Editor.() -> Unit) = prefs.edit {
        val editor = this
        object : GameStore.Editor {
            override fun putInt(key: String, value: Int) { editor.putInt(key, value) }
            override fun putLong(key: String, value: Long) { editor.putLong(key, value) }
            override fun putBoolean(key: String, value: Boolean) { editor.putBoolean(key, value) }
            override fun putString(key: String, value: String) { editor.putString(key, value) }
            override fun remove(key: String) { editor.remove(key) }
        }.block()
    }
}
