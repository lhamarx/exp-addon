package dev.expaddon.features.impl.experiments

import java.util.TreeMap

/**
 * Ultrasequencer: while "Remember the pattern!" shows, numbered panes sit on the board; once the timer runs they're
 * hidden and must be clicked from 1 upward. The numbers can come in over several updates, so every tick of the
 * memorize phase adds what it sees.
 */
internal class Ultrasequencer(host: SolverHost) : Solver(host, Game.ULTRASEQUENCER) {
    private enum class State { WATCH, ANSWER, DONE }

    /** Number -> slot. */
    private val order = TreeMap<Int, Int>()
    private var next = 1
    private var state = State.WATCH
    private var skipped = false

    override val blocksInput: Boolean get() = !skipped

    override fun update(board: Board, now: Long) {
        val status = board.status
        if (status.isNotEmpty() && !Board.isRoundStatus(status)) {
            // The game is over; a new one in the same window starts clean.
            order.clear()
            newRound()
            return
        }

        when (state) {
            State.DONE -> if (status == Board.REMEMBER) {
                order.clear()
                newRound()
                read(board)
            }

            State.WATCH -> {
                if (!status.startsWith(Board.TIMER)) {
                    read(board)
                    return
                }
                val complete = order.isNotEmpty() && order.firstKey() == 1 && order.lastKey() == order.size
                if (!complete) {
                    skipped = true
                    state = State.DONE
                    host.roundSkipped(game)
                    return
                }
                if (host.reachedTarget(game, order.size)) return stop()
                next = 1
                clickNow = true
                state = State.ANSWER
            }

            State.ANSWER -> if (!status.startsWith(Board.TIMER)) state = State.DONE
        }
    }

    override fun nextClick(): Int? {
        if (state != State.ANSWER) return null
        val slot = order[next]
        if (slot == null) {
            state = State.DONE
            return null
        }
        val after = order.higherKey(next)
        if (after == null) state = State.DONE else next = after
        return slot
    }

    private fun newRound() {
        state = State.WATCH
        next = 1
        skipped = false
    }

    /** Adds the numbers on the board; stops as soon as one shows past the target, before memorizing it. */
    private fun read(board: Board) {
        for (slot in BOARD) {
            val name = board.name(slot)
            if (name.isEmpty() || name.length > 3 || !name.all(Char::isDigit)) continue
            order[name.toInt()] = slot
        }
        if (order.isNotEmpty() && !stopped && host.reachedTarget(game, order.lastKey())) stop()
    }

    private companion object {
        /** Rows 2-5 of the chest hold the panes. */
        val BOARD = 9..44
    }
}
