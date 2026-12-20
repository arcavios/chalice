package com.arcavios.chalice

import android.os.Bundle
import org.junit.runner.Description
import org.junit.runner.manipulation.Filter

/**
 * Runs one part of the tests, such as the first half for `-Ppart=1/2`. The tests take turns, so that the parts are the same
 * size and new tests are always in one of them. The order is the same on every phone.
 */
class PartFilter(arguments: Bundle) : Filter() {
    private val part = arguments.getString("part")!!
    private val number = part.substringBefore("/").toInt()
    private val parts = part.substringAfter("/").toInt()
    private val turns = mutableMapOf<String, Int>()

    override fun shouldRun(description: Description): Boolean =
        if (description.isTest) {
            turns.getOrPut(description.displayName) { turns.size } % parts == number - 1
        } else {
            description.children.any(::shouldRun)
        }

    override fun describe() = "part $part"
}
