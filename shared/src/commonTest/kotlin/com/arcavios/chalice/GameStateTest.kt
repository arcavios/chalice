package com.arcavios.chalice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The rules of the game and what is saved, without any screens. [AppTest] in the app module covers those. */
class GameStateTest {
    private val store = MemoryStore()
    private var now = 1_000_000L
    private var game = launch()

    /** Opens the app on what has been saved so far. */
    private fun launch() = GameState(store, clock = { now })

    @Test
    fun startsWithTwoPlayersAtTwenty() {
        assertEquals(2, game.playerCount)
        assertEquals(listOf(20, 20), game.players.take(2).map { it.life })
        assertEquals("Player 1", game.players[0].name)
    }

    @Test
    fun lifeStaysWithinItsLimits() {
        game.changeLife(0, 100_000)
        assertEquals(999, game.players[0].life)
        game.changeLife(0, -100_000)
        assertEquals(-999, game.players[0].life)
    }

    @Test
    fun quickChangesShareAHistoryLine() {
        repeat(3) { game.changeLife(0, -1) }
        assertEquals(listOf(-3 to 17), game.history.map { it.amount to it.valueAfter })
        now += 1500
        game.changeLife(0, -1)
        assertEquals(listOf(-3, -1), game.history.map { it.amount })
    }

    @Test
    fun playersChangingLifeAtTheSameTimeEachGetOneLine() {
        // A hit for 20 with lifelink.
        repeat(20) {
            game.changeLife(0, -1)
            now += 100
            game.changeLife(1, 1)
            now += 100
        }
        assertEquals(listOf(Triple(0, -20, 0), Triple(1, 20, 40)), game.history.map { Triple(it.seat, it.amount, it.valueAfter) })
        assertEquals(game.history.map { it.time }.sorted(), game.history.map { it.time })

        // Another player still tapping doesn't keep a line open.
        now += 1350
        game.changeLife(1, 1)
        now += 100
        game.changeLife(0, -1)
        assertEquals(listOf(-20, 21, -1), game.history.map { it.amount })
    }

    @Test
    fun aPlayersOtherChangesDoNotSplitTheirLines() {
        game.changeLife(0, -1)
        game.changeCounter(0, Counter.Poison, 1)
        game.changeLife(0, -1)
        assertEquals(listOf("Poison" to 1, "life" to -2), game.history.map { it.kind to it.amount })
    }

    @Test
    fun quickChangesThatCancelOutLeaveNoHistory() {
        game.changeLife(0, 1)
        now += 1499
        game.changeLife(0, -1)
        assertTrue(game.history.isEmpty())
    }

    @Test
    fun undoingAnEarlierChangeKeepsBothInTheHistory() {
        game.changeLife(0, -1)
        now += 1500
        game.changeLife(0, 1)
        assertEquals(listOf(-1 to 19, 1 to 20), game.history.map { it.amount to it.valueAfter })
    }

    @Test
    fun historyHasTheTimeLeftOnlyWhileTheTimerRuns() {
        game.changeLife(0, -1)
        game.startTimer()
        now += 10 * MINUTE
        game.changeLife(0, -2)
        now += 1000
        game.changeLife(0, -1)
        game.pauseTimer()
        now += MINUTE
        game.changeLife(0, -4)
        // The one in the middle has the time of its last change.
        val expected = listOf(-1 to null, -3 to 40 * MINUTE - 1000, -4 to null)
        assertEquals(expected, game.history.map { it.amount to it.timeLeft })
        assertEquals(expected, launch().history.map { it.amount to it.timeLeft })
    }

    @Test
    fun manaHasAHistoryLineForEachColor() {
        repeat(3) {
            game.changeMana(Mana.Red, 1)
            game.changeMana(Mana.Storm, 1)
        }
        game.changeMana(Mana.Blue, -1)
        assertEquals(listOf(Mana.Red to 3, Mana.Storm to 3), game.history.map { it.mana to it.amount })
        assertTrue(game.history.all { it.seat == null && !it.isLife })

        // A reset isn't a line, and the next change doesn't join one from before it.
        game.resetMana()
        game.changeMana(Mana.Red, 1)
        assertEquals(listOf(3 to 3, 3 to 3, 1 to 1), game.history.map { it.amount to it.valueAfter })
    }

    @Test
    fun historyHasWhatPlayersGainAndLose() {
        fun lines() = game.history.map { Triple(it.seat, game.describe(it.kind), it.amount) }
        game.toggleMarker(Marker.Monarch, 0)
        now += 2000
        // Passing it on is one line.
        game.giveMarker(Marker.Monarch, 1)
        game.giveMarker(Marker.Monarch, 1)
        now += 2000
        game.giveMarker(Marker.Monarch, null)
        game.toggleMarker(Marker.Initiative, 0)
        game.toggleCitysBlessing(1)
        val expected = listOf(
            Triple(0, "Monarch", 1), Triple(1, "Monarch", 1), Triple(1, "Monarch", -1),
            Triple(0, "Initiative", 1), Triple(1, "City's Blessing", 1),
        )
        assertEquals(expected, lines())
        // A tap by mistake leaves nothing.
        game.toggleCitysBlessing(1)
        assertEquals(expected.dropLast(1), lines())
        assertTrue(game.history.all { it.isStatus })
    }

    @Test
    fun eachPartOfTheHistoryHasItsOwnLimit() {
        game.changeLife(0, -1)
        repeat(400) {
            now += 2000
            game.changeMana(Mana.Red, 1)
        }
        assertEquals(listOf(1, 300), listOf(true, false).map { life -> game.history.count { it.isLife == life } })
        assertEquals(400, game.history.last().valueAfter)
    }

    @Test
    fun historyNamesWhatChanged() {
        assertEquals("Life", game.describe("life"))
        assertEquals("Commander Tax", game.describe("CommanderTax"))
        assertEquals("Commander damage from Player 2", game.describe("cmd:1"))
    }

    @Test
    fun countersStopAtZero() {
        game.changeCounter(0, Counter.Energy, -1)
        assertEquals(0, game.players[0].counter(Counter.Energy))
        assertTrue(game.history.isEmpty())
    }

    @Test
    fun commanderDamageLeavesLifeAlone() {
        game.changeCommanderDamage(0, 1, 5)
        game.changeCommanderDamage(0, 1, -2)
        assertEquals(3, game.players[0].commanderDamageFrom(1))
        game.changeCommanderDamage(0, 1, -5)
        assertEquals(0, game.players[0].commanderDamageFrom(1))
        assertEquals(20, game.players[0].life)
    }

    @Test
    fun playersCanCarryOnBelowZeroLife() {
        game.changeLife(0, -20)
        assertEquals(0, game.players[0].life)
        game.changeLife(0, -5)
        assertEquals(-5, game.players[0].life)
        game.changeLife(0, 7)
        assertEquals(2, game.players[0].life)
    }

    @Test
    fun onePlayerAtATimeHoldsAMarker() {
        for (marker in Marker.entries) {
            game.toggleMarker(marker, 0)
            game.toggleMarker(marker, 1)
            assertEquals(1, game.holder(marker))
            game.toggleMarker(marker, 1)
            assertNull(game.holder(marker))
        }
    }

    @Test
    fun anyStartingLifeCanBeTypedAndIsRemembered() {
        game.newGame(startingLife = 55)
        assertEquals(55, game.players[0].life)
        assertEquals(55, launch().startingLife)
        // Also after a game with another starting life.
        game.newGame(startingLife = 20)
        assertEquals(55, launch().customLife)
        game.newGame(startingLife = 0)
        assertEquals(1, game.players[0].life)
        game.newGame(startingLife = 5000)
        assertEquals(999, game.players[0].life)
    }

    @Test
    fun aNewGameClearsTheGameButKeepsThePlayers() {
        game.renamePlayer(0, "Ada")
        game.changeColor(0, 4)
        game.changeLife(0, -5)
        game.changeCounter(0, Counter.Poison, 3)
        game.changeCommanderDamage(0, 1, 2)
        game.toggleMarker(Marker.Monarch, 0)
        game.toggleCitysBlessing(0)
        game.newGame(playerCount = 4, startingLife = 40)

        assertEquals(4, game.playerCount)
        assertEquals(Player(name = "Ada", life = 40, colorIndex = 4), game.players[0])
        assertNull(game.monarch)
        assertTrue(game.history.isEmpty())
    }

    @Test
    fun settingsAreKeptAfterAColdStart() {
        game.newGame(playerCount = 3, startingLife = 30)
        game.changeOrientation(Orientation.Landscape)
        game.changeTapOrientation(TapOrientation.Landscape)
        assertTrue(game.animations, "on until they are turned off")
        game.changeAnimations(false)
        game.changeTimerMinutes(5)

        val again = launch()
        assertEquals(3, again.playerCount)
        assertEquals(30, again.startingLife)
        assertEquals(Orientation.Landscape, again.orientation)
        assertEquals(TapOrientation.Landscape, again.tapOrientation)
        assertFalse(again.animations)
        assertEquals(55, again.timerMinutes)
    }

    @Test
    fun aColdStartCarriesOnWithTheGame() {
        game.newGame(playerCount = 3, startingLife = 30)
        game.renamePlayer(1, "Ada\t\uD83D\uDC09, =1")
        game.changeColor(1, 6)
        game.changeLife(1, -4)
        game.changeCounter(1, Counter.Experience, 2)
        game.changeCounter(1, Counter.CommanderTax, 4)
        game.changeCommanderDamage(1, 0, 3)
        game.changeCommanderDamage(1, 2, 5)
        game.toggleMarker(Marker.Monarch, 0)
        game.toggleMarker(Marker.Initiative, 1)
        game.toggleCitysBlessing(1)
        game.changeMana(Mana.Red, 3)
        game.changeMana(Mana.Storm, 7)
        now += 60 * MINUTE

        val again = launch()
        assertEquals(
            Player(
                name = "Ada \uD83D\uDC09, =1",
                life = 26,
                colorIndex = 6,
                counters = mapOf(Counter.Experience to 2, Counter.CommanderTax to 4),
                commanderDamage = mapOf(0 to 3, 2 to 5),
                citysBlessing = true,
            ),
            again.players[1],
        )
        assertEquals(Player(name = "Player 1", life = 30, colorIndex = 0), again.players[0])
        assertEquals(0, again.monarch)
        assertEquals(1, again.initiative)
        assertEquals(listOf(3, 7, 0), listOf(Mana.Red, Mana.Storm, Mana.Blue).map(again::manaCount))
        assertEquals(10, again.history.size)
        assertEquals(game.history.toList(), again.history.toList())
    }

    @Test
    fun aNewGameRightAfterAColdStartKeepsOnlyTheColors() {
        game.renamePlayer(0, "Ada")
        game.changeColor(0, 4)
        game.changeLife(0, -5)
        val again = launch()
        // A name that was typed since the app opened is for the new game.
        again.renamePlayer(1, "Ben")
        again.newGame()
        assertEquals(Player(name = "Player 1", life = 20, colorIndex = 4), again.players[0])
        assertEquals("Ben", again.players[1].name)
        assertTrue(again.history.isEmpty())
        assertEquals("Player 1", launch().players[0].name, "also after another cold start")
    }

    @Test
    fun aNewGameAfterCarryingOnKeepsTheNames() {
        game.renamePlayer(0, "Ada")
        val again = launch()
        again.continueGame()
        again.newGame()
        assertEquals("Ada", again.players[0].name)
    }

    @Test
    fun aSavedGameThatCannotBeReadIsAFreshGame() {
        game.changeLife(0, -5)
        val saved = store.getString("game", null)!!
        for (broken in listOf("", "none", "2" + saved.drop(1), saved.replace("player\t15", "player\tx"), saved.lines().drop(1).joinToString("\n"))) {
            store.edit { putString("game", broken) }
            assertEquals(Player(name = "Player 1", life = 20, colorIndex = 0), launch().players[0], broken)
        }
    }

    @Test
    fun aGameSavedByAnOlderVersionIsDeleted() {
        val old = listOf("p0_name", "p0_life", "p0_color", "p0_blessing", "p0_c_Poison", "p0_cmd_1", "monarch", "history")
        store.edit { old.forEach { putString(it, "old") } }
        assertEquals(Player(name = "Player 1", life = 20, colorIndex = 0), launch().players[0])
        for (key in old) assertNull(store.getString(key, null), key)
    }

    @Test
    fun onlyTwoPlayersTurnToLandscape() {
        game.changeOrientation(Orientation.Landscape)
        assertTrue(game.landscape)
        game.newGame(playerCount = 3)
        assertFalse(game.landscape)
    }

    @Test
    fun manaCountsFromZeroTo999AndIsSaved() {
        game.changeMana(Mana.Storm, -1)
        assertEquals(0, game.manaCount(Mana.Storm))
        game.changeMana(Mana.Storm, 4)
        assertEquals(4, game.manaCount(Mana.Storm))
        assertEquals(4, launch().manaCount(Mana.Storm))
        game.changeMana(Mana.Storm, 2000)
        assertEquals(999, game.manaCount(Mana.Storm))
        game.resetMana()
        assertEquals(0, game.manaCount(Mana.Storm))
        assertEquals(0, launch().manaCount(Mana.Storm))
        game.changeMana(Mana.Storm, 1)
        game.newGame()
        assertEquals(0, game.manaCount(Mana.Storm))
    }

    @Test
    fun timerMinutesStayWithinTheirLimits() {
        game.changeTimerMinutes(-1000)
        assertEquals(1, game.timerMinutes)
        game.changeTimerMinutes(1000)
        assertEquals(240, game.timerMinutes)
        game.enterTimerMinutes(0)
        assertEquals(1, game.timerMinutes)
        game.enterTimerMinutes(999)
        assertEquals(240, game.timerMinutes)
        game.enterTimerMinutes(90)
        assertEquals(90, launch().timerMinutes)
    }

    @Test
    fun timerPausesAndResumes() {
        game.startTimer()
        now += 10 * MINUTE
        assertEquals(40 * MINUTE, game.timerRemaining())
        game.pauseTimer()
        now += 10 * MINUTE
        assertEquals(40 * MINUTE, game.timerRemaining())
        game.startTimer()
        now += MINUTE
        assertEquals(39 * MINUTE, game.timerRemaining())
        game.resetTimer()
        assertNull(game.timerRemaining())
    }

    @Test
    fun timeCanBeAddedToTheTimer() {
        game.addTimerMinutes(5)
        assertNull(game.timerRemaining(), "there is no timer to add to")

        game.startTimer()
        now += 10 * MINUTE
        game.addTimerMinutes(5)
        assertEquals(45 * MINUTE, game.timerRemaining())
        assertEquals(45 * MINUTE, launch().timerRemaining())
        assertEquals(50, game.timerMinutes, "the next timer is as long as before")

        // A paused one stays paused.
        game.pauseTimer()
        game.addTimerMinutes(3)
        now += MINUTE
        assertEquals(48 * MINUTE, game.timerRemaining())
        assertNull(game.timerEndsAt)

        game.addTimerMinutes(240)
        assertEquals(240 * MINUTE, game.timerRemaining())
    }

    @Test
    fun timerKeepsRunningWhileTheAppIsClosed() {
        game.startTimer()
        now += 20 * MINUTE
        assertEquals(30 * MINUTE, launch().timerRemaining())
    }

    @Test
    fun timerWarnsWhenItRunsOut() {
        game.startTimer()
        now += 50 * MINUTE - 1
        game.checkTimer()
        assertNull(game.timerExpiredAt)
        now += 1
        game.checkTimer()
        assertEquals(now, game.timerExpiredAt)
        assertNull(game.timerRemaining())
        game.dismissTimerWarning()
        assertNull(launch().timerExpiredAt)
    }

    @Test
    fun timerDoesNotWarnLongAfterItRanOut() {
        game.startTimer()
        now += 56 * MINUTE
        game.checkTimer()
        assertNull(game.timerExpiredAt)
        assertNull(game.timerRemaining())
    }

    @Test
    fun anUnseenTimerWarningIsDropped() {
        game.startTimer()
        now += 50 * MINUTE
        game.checkTimer()
        now += 4 * MINUTE
        game.dropOldTimerWarning()
        assertNotNull(game.timerExpiredAt)
        now += 2 * MINUTE
        game.dropOldTimerWarning()
        assertNull(game.timerExpiredAt)
    }

    private companion object {
        const val MINUTE = 60_000L
    }
}

internal class MemoryStore : GameStore {
    private val values = mutableMapOf<String, Any>()

    override fun getInt(key: String, default: Int) = values[key] as Int? ?: default
    override fun getLong(key: String, default: Long) = values[key] as Long? ?: default
    override fun getString(key: String, default: String?) = values[key] as String? ?: default

    override fun edit(block: GameStore.Editor.() -> Unit) = object : GameStore.Editor {
        override fun putInt(key: String, value: Int) { values[key] = value }
        override fun putLong(key: String, value: Long) { values[key] = value }
        override fun putString(key: String, value: String) { values[key] = value }
        override fun remove(key: String) { values.remove(key) }
    }.block()
}
