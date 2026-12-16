package dev.expaddon.features.impl.experiments

import org.blackaddons.api.Platform
import org.blackaddons.api.world.ItemInfo

internal enum class Game(val title: String) {
    CHRONOMATRON("Chronomatron"),
    ULTRASEQUENCER("Ultrasequencer");

    val label: String get() = title

    companion object {
        fun ofGameWindow(title: String): Game? = entries.firstOrNull { title.startsWith(it.title + " (") }

        fun ofStakeMenu(title: String): Game? =
            if (title.endsWith("Stakes")) entries.firstOrNull { title.startsWith(it.title) } else null
    }
}

internal class Board(private val raw: List<String?>) {
    private val described = HashMap<Int, ItemInfo?>()

    fun item(slot: Int): ItemInfo? {
        if (slot in described) return described[slot]
        val info = raw.getOrNull(slot)?.let(Platform.items::describe)
        described[slot] = info
        return info
    }

    val status: String get() = item(STATUS_SLOT)?.name?.trim().orEmpty()

    fun name(slot: Int): String = item(slot)?.name?.trim().orEmpty()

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

        fun read(): Board? {
            val captured = Platform.container.capture() ?: return null
            if (captured.rows != 6) return null
            return Board(captured.raw)
        }

        fun isRoundStatus(status: String): Boolean = status == REMEMBER || status.startsWith(TIMER)
    }
}

internal interface SolverHost {
    fun reachedTarget(game: Game, size: Int): Boolean

    fun targetReached(game: Game)

    fun roundSkipped(game: Game)
}

internal abstract class Solver(protected val host: SolverHost, val game: Game) {
    abstract val blocksInput: Boolean

    var clickNow = false

    var stopped = false
        private set

    abstract fun update(board: Board, now: Long)

    abstract fun nextClick(): Int?

    protected fun stop() {
        stopped = true
        host.targetReached(game)
    }
}
