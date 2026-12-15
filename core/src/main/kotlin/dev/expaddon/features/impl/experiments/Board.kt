package dev.expaddon.features.impl.experiments

import org.blackaddons.api.Platform
import org.blackaddons.api.world.ItemInfo

/** The three add-on games of the Experimentation Table, by the start of their window title. */
internal enum class Game(val title: String) {
    CHRONOMATRON("Chronomatron"),
    ULTRASEQUENCER("Ultrasequencer");

    val label: String get() = title

    companion object {
        /** The game played in a window titled [title], e.g. "Chronomatron (High)". Stake and reward menus don't count. */
        fun ofGameWindow(title: String): Game? = entries.firstOrNull { title.startsWith(it.title + " (") }

        /** The game whose "➜ Stakes" menu is titled [title]. */
        fun ofStakeMenu(title: String): Game? =
            if (title.endsWith("Stakes")) entries.firstOrNull { title.startsWith(it.title) } else null
    }
}

/**
 * One look at the open 6-row menu. Items are described only when a solver asks for them, once per slot, so a tick
 * costs a few dozen lookups at most.
 */
internal class Board(private val raw: List<String?>) {
    private val described = HashMap<Int, ItemInfo?>()

    fun item(slot: Int): ItemInfo? {
        if (slot in described) return described[slot]
        val info = raw.getOrNull(slot)?.let(Platform.items::describe)
        described[slot] = info
        return info
    }

    /** Plain name of the item in slot 49: "Remember the pattern!", "Timer: 5s", or the end-of-game text. */
    val status: String get() = item(STATUS_SLOT)?.name?.trim().orEmpty()

    fun name(slot: Int): String = item(slot)?.name?.trim().orEmpty()

    /** Colour of a lit Chronomatron note (dyed terracotta), or null when the slot holds no lit note. */
    fun litColor(slot: Int): String? {
        val id = item(slot)?.id ?: return null
        if (!id.endsWith(TERRACOTTA) || id.endsWith("glazed$TERRACOTTA")) return null
        val color = id.removePrefix("minecraft:").removeSuffix(TERRACOTTA)
        return color.ifEmpty { null }
    }

    companion object {
        const val STATUS_SLOT = 49
        const val REMEMBER = "Remember the pattern!"
        const val TIMER = "Timer:"

        private const val TERRACOTTA = "_terracotta"

        /** The open menu, or null when none is open or it isn't a 6-row chest like the games use. */
        fun read(): Board? {
            val captured = Platform.container.capture() ?: return null
            if (captured.rows != 6) return null
            return Board(captured.raw)
        }

        fun isRoundStatus(status: String): Boolean = status == REMEMBER || status.startsWith(TIMER)
    }
}

/** What a solver needs from the feature. */
internal interface SolverHost {
    /** True when [size] rounds (Chronomatron) or a sequence of [size] (Ultrasequencer) is past what you want. */
    fun reachedTarget(game: Game, size: Int): Boolean

    /** The target was reached: say so and close the game. */
    fun targetReached(game: Game)

    /** The solver lost track and leaves this round to you. At most once per round. */
    fun roundSkipped(game: Game)
}

internal abstract class Solver(protected val host: SolverHost, val game: Game) {
    /** True while the solver answers by itself; your own clicks are then ignored. */
    abstract val blocksInput: Boolean

    /** Set when an answer begins, so its first click goes out without waiting for the click delay. */
    var clickNow = false

    var stopped = false
        private set

    /** Reads the board, once per tick. Never clicks. */
    abstract fun update(board: Board, now: Long)

    /** The slot to click now, or null. The solver moves on as if it was clicked. */
    abstract fun nextClick(): Int?

    protected fun stop() {
        stopped = true
        host.targetReached(game)
    }
}
