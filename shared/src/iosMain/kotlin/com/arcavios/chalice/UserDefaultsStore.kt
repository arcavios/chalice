package com.arcavios.chalice

import platform.Foundation.NSNumber
import platform.Foundation.NSUserDefaults
import platform.Foundation.numberWithBool
import platform.Foundation.numberWithInt
import platform.Foundation.numberWithLongLong

class UserDefaultsStore(private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults) : GameStore {
    private fun number(key: String): NSNumber? = defaults.objectForKey(key) as? NSNumber

    override fun getInt(key: String, default: Int): Int = number(key)?.intValue ?: default
    override fun getLong(key: String, default: Long): Long = number(key)?.longLongValue ?: default
    override fun getBoolean(key: String, default: Boolean): Boolean = number(key)?.boolValue ?: default
    override fun getString(key: String, default: String?): String? = defaults.stringForKey(key) ?: default

    override fun edit(block: GameStore.Editor.() -> Unit) {
        object : GameStore.Editor {
            override fun putInt(key: String, value: Int) = defaults.setObject(NSNumber.numberWithInt(value), key)
            override fun putLong(key: String, value: Long) = defaults.setObject(NSNumber.numberWithLongLong(value), key)
            override fun putBoolean(key: String, value: Boolean) = defaults.setObject(NSNumber.numberWithBool(value), key)
            override fun putString(key: String, value: String) = defaults.setObject(value, key)
            override fun remove(key: String) = defaults.removeObjectForKey(key)
        }.block()
    }
}
