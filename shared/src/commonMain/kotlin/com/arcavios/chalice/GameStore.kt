package com.arcavios.chalice

/** Where the game is saved between launches: a small key-value store that each platform provides. */
interface GameStore {
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getString(key: String, default: String?): String?

    /** Saves everything written in [block] together. */
    fun edit(block: Editor.() -> Unit)

    interface Editor {
        fun putInt(key: String, value: Int)
        fun putLong(key: String, value: Long)
        fun putBoolean(key: String, value: Boolean)
        fun putString(key: String, value: String)
        fun remove(key: String)
    }
}
