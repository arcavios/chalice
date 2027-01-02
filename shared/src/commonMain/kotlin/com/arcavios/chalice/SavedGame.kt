package com.arcavios.chalice

/**
 * Everything in a game that is kept while the app is closed, as one text in the [GameStore]. The player count and starting
 * life are kept with the settings, and the timer has keys of its own.
 *
 * Each line is one thing, such as a player or a line of the history, with tabs between its values.
 */
internal data class SavedGame(
    val players: List<Player>,
    val markers: Map<Marker, Int>,
    val mana: Map<Mana, Int>,
    val history: List<HistoryEntry>,
) {
    fun encode(): String = buildList {
        add(VERSION)
        for (player in players) {
            add(
                line(
                    PLAYER,
                    player.life,
                    player.colorIndex,
                    player.citysBlessing,
                    player.counters.entries.joinToString(",") { (counter, value) -> "${counter.name}=$value" },
                    player.commanderDamage.entries.joinToString(",") { (source, value) -> "$source=$value" },
                    // A pasted name could have the characters that separate the values.
                    player.name.replace('\t', ' ').replace('\n', ' '),
                )
            )
        }
        for ((marker, seat) in markers) add(line(MARKER, marker.name, seat))
        for ((mana, count) in mana) add(line(MANA, mana.name, count))
        for (entry in history) add(line(HISTORY, entry.seat ?: "", entry.kind, entry.amount, entry.valueAfter, entry.time, entry.timeLeft ?: ""))
    }.joinToString("\n")

    companion object {
        private const val VERSION = "1"
        private const val PLAYER = "player"
        private const val MARKER = "marker"
        private const val MANA = "mana"
        private const val HISTORY = "history"

        private fun line(vararg values: Any) = values.joinToString("\t")

        /** The game in [text], or null if there is none or it can't be read, such as one from a newer version of the app. */
        fun decode(text: String?): SavedGame? = runCatching { read(text!!.split('\n').map { it.split('\t') }) }.getOrNull()

        private fun read(lines: List<List<String>>): SavedGame {
            require(lines.first().single() == VERSION)
            fun all(type: String) = lines.drop(1).filter { it[0] == type }
            val players = all(PLAYER).map { (_, life, color, blessing, counters, damage, name) ->
                Player(
                    name = name,
                    life = life.toInt(),
                    colorIndex = color.toInt(),
                    counters = pairs(counters).associate { (counter, value) -> Counter.valueOf(counter) to value.toInt() },
                    commanderDamage = pairs(damage).associate { (source, value) -> seat(source) to value.toInt() },
                    citysBlessing = blessing.toBooleanStrict(),
                )
            }
            require(players.size == GameState.MAX_PLAYERS)
            return SavedGame(
                players = players,
                markers = all(MARKER).associate { (_, marker, holder) -> Marker.valueOf(marker) to seat(holder) },
                mana = all(MANA).associate { (_, mana, count) -> Mana.valueOf(mana) to count.toInt() },
                history = all(HISTORY).map {
                    HistoryEntry(
                        seat = it[1].ifEmpty { null }?.let(::seat),
                        kind = it[2],
                        amount = it[3].toInt(),
                        valueAfter = it[4].toInt(),
                        time = it[5].toLong(),
                        timeLeft = it[6].ifEmpty { null }?.toLong(),
                    )
                },
            )
        }

        private fun pairs(text: String) = if (text.isEmpty()) emptyList() else text.split(',').map { it.split('=') }

        private fun seat(text: String) = text.toInt().also { require(it in 0 until GameState.MAX_PLAYERS) }

        private operator fun <T> List<T>.component6() = this[5]
        private operator fun <T> List<T>.component7() = this[6]
    }
}
