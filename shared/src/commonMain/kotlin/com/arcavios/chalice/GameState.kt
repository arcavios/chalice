package com.arcavios.chalice

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** Extra counters a player can track next to their life total. */
enum class Counter(val label: String, val short: String) {
    Poison("Poison", "Poison"),
    Energy("Energy", "Energy"),
    Experience("Experience", "Exp"),
    CommanderTax("Commander Tax", "Tax"),
}

/** How a two-player game is laid out. Games with more players always use two facing rows. */
enum class Orientation(val label: String) {
    /** The players sit across from each other, so the two panels mirror each other. */
    Portrait("Portrait"),

    /** The players sit next to each other, so the app turns to landscape with both panels upright. */
    Landscape("Landscape"),
}

/** Where on a player's panel to tap to change their life. */
enum class TapOrientation(val label: String) {
    /** Tap the top half to gain life, the bottom half to lose it. */
    Portrait("Portrait"),

    /** Tap the right half to gain life, the left half to lose it. */
    Landscape("Landscape"),
}

/** Designations held by one player at a time, which pass between players during the game. */
enum class Marker(val label: String) {
    Monarch("Monarch"),
    Initiative("Initiative"),
}

/** What the mana dialog counts for the whole table: floating mana of each color, and storm. */
enum class Mana(val label: String) {
    White("White"),
    Blue("Blue"),
    Black("Black"),
    Red("Red"),
    Green("Green"),
    Colorless("Colorless"),
    Storm("Storm"),
}

data class Player(
    val name: String,
    val life: Int,
    val colorIndex: Int,
    val counters: Map<Counter, Int> = emptyMap(),
    /** Commander damage taken, keyed by the seat index of the player whose commander dealt it. */
    val commanderDamage: Map<Int, Int> = emptyMap(),
    val citysBlessing: Boolean = false,
) {
    fun counter(counter: Counter): Int = counters[counter] ?: 0
    fun commanderDamageFrom(seat: Int): Int = commanderDamage[seat] ?: 0
}

/**
 * One line in the game log. A player's rapid taps on the same thing are merged, so three quick taps read as a single "-3"
 * rather than "-1 -1 -1", whatever else is tapped in between. A change made after the badge on the panel has faded gets its
 * own line, even if it undoes the one before.
 */
data class HistoryEntry(
    /** Whose it is, or null for mana, which is the whole table's. */
    val seat: Int?,
    /** "life", a [Counter] name, "cmd:<source seat>", "mana:<[Mana] name>", or "status:<name>" for what a player has or not. */
    val kind: String,
    val amount: Int,
    val valueAfter: Int,
    /** When it was last added to, to tell whether the next change still belongs to it. */
    val time: Long,
    /** The milliseconds that were left on the timer, or null if it wasn't running. */
    val timeLeft: Long? = null,
) {
    val isLife: Boolean get() = kind == GameState.KIND_LIFE

    /** Whether it is about something that a player either has or not, such as the monarch. */
    val isStatus: Boolean get() = kind.startsWith(GameState.KIND_STATUS)

    /** The mana it is about, if any. */
    val mana: Mana? get() = Mana.entries.firstOrNull { kind == GameState.KIND_MANA + it.name }
}

/**
 * The whole game. All of it is kept in the [GameStore], so opening the app after it was closed carries on with the same one.
 *
 * All [MAX_PLAYERS] seats are always kept, so switching the player count keeps names and colors.
 */
class GameState(private val prefs: GameStore, private val clock: () -> Long = ::currentTimeMillis) {

    var playerCount by mutableIntStateOf(prefs.getInt(KEY_COUNT, 2).coerceIn(MIN_PLAYERS, MAX_PLAYERS))
        private set

    var startingLife by mutableIntStateOf(prefs.getInt(KEY_START, 20))
        private set

    /** The last starting life that was typed, to start from the next time. */
    var customLife by mutableIntStateOf(prefs.getInt(KEY_CUSTOM_LIFE, DEFAULT_CUSTOM_LIFE))
        private set

    /** Only used with two players; kept for more so it comes back when switching to two again. */
    var orientation by mutableStateOf(loadOrientation())
        private set

    /** True when two players sit next to each other, so the app turns to landscape. */
    val landscape: Boolean
        get() = playerCount == 2 && orientation == Orientation.Landscape

    /** A setting for every player and game, not part of the game itself. */
    var tapOrientation by mutableStateOf(loadEnum(KEY_TAP_ORIENTATION, TapOrientation.Portrait))
        private set

    /** Whether coins, dice and the player picker take their time, or show their result at once. */
    var animations by mutableStateOf(prefs.getInt(KEY_ANIMATIONS, 1) != 0)
        private set

    /** Seat of the player who is the monarch, if anyone. */
    var monarch by mutableStateOf<Int?>(null)
        private set

    /** Seat of the player who has the initiative, if anyone. */
    var initiative by mutableStateOf<Int?>(null)
        private set

    /** Changes on every new game so the UI can drop transient state such as the recent-change badge. */
    var gameId by mutableIntStateOf(0)
        private set

    /** Whether the counters have peeked out of the panels, which they do once each time the app is opened from closed. */
    var countersPeeked = false

    val players = mutableStateListOf<Player>().apply {
        for (i in 0 until MAX_PLAYERS) add(Player(name = defaultName(i), life = startingLife, colorIndex = i))
    }

    val history = mutableStateListOf<HistoryEntry>()

    init {
        // Version 0.0.1 saved the whole game.
        prefs.edit {
            for (key in listOf("monarch", "initiative", "started_at", "history")) remove(key)
            for (i in 0 until MAX_PLAYERS) {
                for (key in listOf("name", "life", "color", "blessing")) remove("p${i}_$key")
                for (counter in Counter.entries) remove("p${i}_c_${counter.name}")
                for (source in 0 until MAX_PLAYERS) remove("p${i}_cmd_$source")
            }
        }
    }

    private val manaCounts = mutableStateMapOf<Mana, Int>()

    /** Seats that still have a name from before the app was closed, while nobody has carried on with that game. */
    private val oldNames = mutableSetOf<Int>()

    init {
        SavedGame.decode(prefs.getString(KEY_GAME, null))?.let { saved ->
            saved.players.forEachIndexed { seat, player -> players[seat] = player }
            monarch = saved.markers[Marker.Monarch]
            initiative = saved.markers[Marker.Initiative]
            manaCounts.putAll(saved.mana)
            history.addAll(saved.history)
            oldNames.addAll(players.indices)
        }
    }

    /**
     * Carries on with the game from before the app was closed, so a later new game is with the same people and keeps their
     * names. One that is started right away may be with others.
     */
    fun continueGame() = oldNames.clear()

    fun manaCount(mana: Mana): Int = manaCounts[mana] ?: 0

    fun changeMana(mana: Mana, amount: Int) {
        val before = manaCount(mana)
        val value = (before + amount).coerceIn(0, MAX_COUNTER)
        if (value == before) return
        manaCounts[mana] = value
        log(null, KIND_MANA + mana.name, value - before, value)
    }

    /** Not in the history, which only has what was added and used. */
    fun resetMana() {
        manaCounts.clear()
        saveGame()
    }

    /** How long the timer runs for, in minutes. Kept for the next time it is started. */
    var timerMinutes by mutableIntStateOf(
        prefs.getInt(KEY_TIMER_MINUTES, DEFAULT_TIMER_MINUTES).coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES)
    )
        private set

    /** When the running timer reaches 0, or null while it isn't running. Being a time, it holds while the app is closed. */
    var timerEndsAt by mutableStateOf(loadTime(KEY_TIMER_ENDS_AT))
        private set

    /** The milliseconds left on a paused timer, or null if it isn't paused. */
    var timerPausedAt by mutableStateOf(loadTime(KEY_TIMER_PAUSED_AT))
        private set

    /** When the timer reached 0, until the players have dismissed the warning. */
    var timerExpiredAt by mutableStateOf(loadTime(KEY_TIMER_EXPIRED_AT)?.takeIf(::isRecent))
        private set

    /** The milliseconds left on a running or paused timer, or null if there is none. */
    fun timerRemaining(): Long? = timerEndsAt?.let { (it - clock()).coerceAtLeast(0) } ?: timerPausedAt

    fun changeTimerMinutes(amount: Int) = enterTimerMinutes(timerMinutes + amount)

    /** Sets the minutes to what was typed, or to the nearest allowed number. */
    fun enterTimerMinutes(minutes: Int) {
        timerMinutes = minutes.coerceIn(MIN_TIMER_MINUTES, MAX_TIMER_MINUTES)
        save()
    }

    /** Starts the timer, from where it was paused if it was. */
    fun startTimer() {
        timerEndsAt = clock() + (timerPausedAt ?: (timerMinutes * 60_000L))
        timerPausedAt = null
        save()
    }

    fun pauseTimer() {
        timerPausedAt = timerRemaining()
        timerEndsAt = null
        save()
    }

    /** Gives a running or paused timer more time, up to the most it can be set to. */
    fun addTimerMinutes(minutes: Int) {
        val left = ((timerRemaining() ?: return) + minutes * 60_000L).coerceAtMost(MAX_TIMER_MINUTES * 60_000L)
        if (timerEndsAt != null) timerEndsAt = clock() + left else timerPausedAt = left
        save()
    }

    fun resetTimer() {
        timerEndsAt = null
        timerPausedAt = null
        save()
    }

    /**
     * Ends the running timer if its time is up. If that was a while ago, because the app was closed or the phone
     * locked, the game is most likely over, so there is no warning.
     */
    fun checkTimer() {
        val endsAt = timerEndsAt ?: return
        if (clock() < endsAt) return
        timerExpiredAt = endsAt.takeIf(::isRecent)
        resetTimer()
    }

    /** Drops a warning that has been waiting for a while. For when the players come back to the app. */
    fun dropOldTimerWarning() {
        if (timerExpiredAt?.let(::isRecent) == false) dismissTimerWarning()
    }

    private fun isRecent(expiredAt: Long) = clock() - expiredAt <= TIMER_WARNING_WINDOW_MS

    fun dismissTimerWarning() {
        timerExpiredAt = null
        save()
    }

    /** Life can go below zero, as some cards let a player carry on from there. */
    fun changeLife(seat: Int, amount: Int) {
        val player = players[seat]
        val life = (player.life + amount).coerceIn(MIN_LIFE, MAX_LIFE)
        if (life == player.life) return
        players[seat] = player.copy(life = life)
        log(seat, KIND_LIFE, life - player.life, life)
    }

    fun changeCounter(seat: Int, counter: Counter, amount: Int) {
        val player = players[seat]
        val value = (player.counter(counter) + amount).coerceIn(0, MAX_COUNTER)
        if (value == player.counter(counter)) return
        players[seat] = player.copy(counters = player.counters + (counter to value))
        log(seat, counter.name, value - player.counter(counter), value)
    }

    /** Counted on its own, like the other counters. Players change their life for it themselves. */
    fun changeCommanderDamage(seat: Int, sourceSeat: Int, amount: Int) {
        val player = players[seat]
        val before = player.commanderDamageFrom(sourceSeat)
        val value = (before + amount).coerceIn(0, MAX_COUNTER)
        if (value == before) return
        players[seat] = player.copy(commanderDamage = player.commanderDamage + (sourceSeat to value))
        log(seat, "$KIND_COMMANDER$sourceSeat", value - before, value)
    }

    fun holder(marker: Marker): Int? = when (marker) {
        Marker.Monarch -> monarch
        Marker.Initiative -> initiative
    }

    /** Hands [marker] to [seat], taking it from whoever had it; null means nobody has it. */
    fun giveMarker(marker: Marker, seat: Int?) {
        val before = holder(marker)
        if (seat == before) return
        when (marker) {
            Marker.Monarch -> monarch = seat
            Marker.Initiative -> initiative = seat
        }
        // One line when it passes from one player to another.
        if (seat != null) logStatus(seat, marker.label, true) else if (before != null) logStatus(before, marker.label, false)
    }

    fun toggleMarker(marker: Marker, seat: Int) {
        giveMarker(marker, if (holder(marker) == seat) null else seat)
    }

    fun toggleCitysBlessing(seat: Int) {
        val has = !players[seat].citysBlessing
        players[seat] = players[seat].copy(citysBlessing = has)
        logStatus(seat, CITYS_BLESSING, has)
    }

    fun renamePlayer(seat: Int, name: String) {
        players[seat] = players[seat].copy(name = name)
        oldNames -= seat
        saveGame()
    }

    fun changeColor(seat: Int, colorIndex: Int) {
        players[seat] = players[seat].copy(colorIndex = colorIndex)
        saveGame()
    }

    /** Lays out a two-player game differently; takes effect at once and keeps the game going. */
    fun changeOrientation(orientation: Orientation) {
        this.orientation = orientation
        save()
    }

    fun changeTapOrientation(tapOrientation: TapOrientation) {
        this.tapOrientation = tapOrientation
        save()
    }

    fun changeAnimations(animations: Boolean) {
        this.animations = animations
        save()
    }

    /**
     * Starts a fresh game, optionally with a new player count and starting life. It keeps the colors, and the names unless
     * they are from a game that nobody carried on with (see [continueGame]).
     */
    fun newGame(
        playerCount: Int = this.playerCount,
        startingLife: Int = this.startingLife,
    ) {
        this.playerCount = playerCount.coerceIn(MIN_PLAYERS, MAX_PLAYERS)
        this.startingLife = startingLife.coerceIn(CUSTOM_LIFE_RANGE)
        if (this.startingLife !in STARTING_LIVES) customLife = this.startingLife
        for (i in players.indices) {
            players[i] = players[i].copy(
                name = if (i in oldNames) defaultName(i) else players[i].name,
                life = this.startingLife,
                counters = emptyMap(),
                commanderDamage = emptyMap(),
                citysBlessing = false,
            )
        }
        oldNames.clear()
        monarch = null
        initiative = null
        manaCounts.clear()
        history.clear()
        gameId++
        save()
        saveGame()
    }

    /** Human-readable name for a history entry's [HistoryEntry.kind]. */
    fun describe(kind: String): String = when {
        kind == KIND_LIFE -> "Life"
        kind == KIND_MANA + Mana.Storm.name -> "Storm count"
        kind.startsWith(KIND_MANA) -> "Mana"
        kind.startsWith(KIND_STATUS) -> kind.removePrefix(KIND_STATUS)
        kind.startsWith(KIND_COMMANDER) -> {
            val source = kind.removePrefix(KIND_COMMANDER).toIntOrNull()
            "Commander damage from " + (source?.let { players.getOrNull(it)?.name } ?: "?")
        }
        else -> runCatching { Counter.valueOf(kind).label }.getOrDefault(kind)
    }

    private fun defaultName(seat: Int) = "Player ${seat + 1}"

    /** Adds a change to the history, and saves the game with it. */
    private fun log(seat: Int?, kind: String, amount: Int, valueAfter: Int) {
        val now = clock()
        val timeLeft = if (timerEndsAt != null) timerRemaining() else null
        // Looks past other lines, as players may be tapping at the same time.
        val index = history.indexOfLast { it.seat == seat && it.kind == kind }
        val last = history.getOrNull(index)
        // The values don't add up if the mana was reset in between, which has no line.
        if (last != null && now - last.time < RECENT_CHANGE_MS && last.valueAfter + amount == valueAfter) {
            history.removeAt(index)
            val merged = last.amount + amount
            // Goes back in at the end, which keeps the lines in the order of their times.
            if (merged != 0) history.add(last.copy(amount = merged, valueAfter = valueAfter, time = now, timeLeft = timeLeft))
        } else {
            val entry = HistoryEntry(seat, kind, amount, valueAfter, now, timeLeft)
            history.add(entry)
            // Each tab has its own limit, so that much of one doesn't push out the other.
            if (history.count { it.isLife == entry.isLife } > MAX_HISTORY) {
                history.removeAt(history.indexOfFirst { it.isLife == entry.isLife })
            }
        }
        saveGame()
    }

    /** Logs that a player got something that they either have or not, or lost it. */
    private fun logStatus(seat: Int, name: String, has: Boolean) =
        log(seat, "$KIND_STATUS$name", amount = if (has) 1 else -1, valueAfter = if (has) 1 else 0)

    private fun loadTime(key: String): Long? = prefs.getLong(key, -1).takeIf { it >= 0 }

    private inline fun <reified T : Enum<T>> loadEnum(key: String, default: T): T =
        enumValues<T>().firstOrNull { it.name == prefs.getString(key, null) } ?: default

    private fun loadOrientation(): Orientation = when (prefs.getString(KEY_ORIENTATION, null)) {
        // Saved before the orientations were renamed.
        "HeadToHead" -> Orientation.Portrait
        "SideBySide" -> Orientation.Landscape
        else -> loadEnum(KEY_ORIENTATION, Orientation.Portrait)
    }

    private fun saveGame() {
        val markers = Marker.entries.mapNotNull { marker -> holder(marker)?.let { marker to it } }.toMap()
        val game = SavedGame(players.toList(), markers, manaCounts.toMap(), history.toList())
        prefs.edit { putString(KEY_GAME, game.encode()) }
    }

    /** Saves the settings and the timer. */
    private fun save() {
        prefs.edit {
            putInt(KEY_COUNT, playerCount)
            putInt(KEY_START, startingLife)
            putInt(KEY_CUSTOM_LIFE, customLife)
            putString(KEY_ORIENTATION, orientation.name)
            putString(KEY_TAP_ORIENTATION, tapOrientation.name)
            putInt(KEY_ANIMATIONS, if (animations) 1 else 0)
            putInt(KEY_TIMER_MINUTES, timerMinutes)
            putLong(KEY_TIMER_ENDS_AT, timerEndsAt ?: -1)
            putLong(KEY_TIMER_PAUSED_AT, timerPausedAt ?: -1)
            putLong(KEY_TIMER_EXPIRED_AT, timerExpiredAt ?: -1)
        }
    }

    companion object {
        const val MIN_PLAYERS = 2
        const val MAX_PLAYERS = 6

        /** The starting lives to pick from. Any other in [CUSTOM_LIFE_RANGE] can be typed. */
        val STARTING_LIVES = listOf(20, 30, 40)
        val CUSTOM_LIFE_RANGE = 1..999
        private const val DEFAULT_CUSTOM_LIFE = 25
        private const val DEFAULT_TIMER_MINUTES = 50
        const val MIN_TIMER_MINUTES = 1
        const val MAX_TIMER_MINUTES = 240
        private const val TIMER_WARNING_WINDOW_MS = 5 * 60_000L
        private const val MIN_LIFE = -999
        private const val MAX_LIFE = 999
        private const val MAX_COUNTER = 999
        private const val MAX_HISTORY = 300

        /** How long the badge on a panel shows a change, and adds the next one to it. The history does the same. */
        internal const val RECENT_CHANGE_MS = 1500L
        internal const val KIND_LIFE = "life"
        private const val KIND_COMMANDER = "cmd:"
        internal const val KIND_MANA = "mana:"
        internal const val KIND_STATUS = "status:"
        const val CITYS_BLESSING = "City's Blessing"
        private const val KEY_GAME = "game"
        private const val KEY_COUNT = "player_count"
        private const val KEY_START = "starting_life"
        private const val KEY_CUSTOM_LIFE = "custom_life"
        private const val KEY_ORIENTATION = "orientation"
        private const val KEY_TAP_ORIENTATION = "tap_orientation"
        private const val KEY_ANIMATIONS = "animations"
        private const val KEY_TIMER_MINUTES = "timer_minutes"
        private const val KEY_TIMER_ENDS_AT = "timer_ends_at"
        private const val KEY_TIMER_PAUSED_AT = "timer_paused_at"
        private const val KEY_TIMER_EXPIRED_AT = "timer_expired_at"
    }
}

@OptIn(ExperimentalTime::class)
private fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()
