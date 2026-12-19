package com.arcavios.chalice

/** Where the settings and the timer are saved between launches: a small key-value store that each platform provides. */
interface GameStore {
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun getString(key: String, default: String?): String?

    /** Saves everything written in [block] together. */
    fun edit(block: Editor.() -> Unit)

    interface Editor {
        fun putInt(key: String, value: Int)
        fun putLong(key: String, value: Long)
        fun putString(key: String, value: String)
        fun remove(key: String)
    }
}
