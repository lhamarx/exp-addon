package dev.expaddon.features.impl.experiments

internal class Chronomatron(host: SolverHost, fresh: Boolean) : Solver(host, Game.CHRONOMATRON) {
    private data class Note(val color: String, val slot: Int)

    private enum class Phase { UNKNOWN, REMEMBER, TIMER, OVER }

    private enum class State { WATCH, AWAIT_NEW, ANSWER, DONE }

    private enum class Late { NO, YES, UNLESS_ANOTHER }

    private var chain: List<Note> = emptyList()

    private var trusted = false

    private var freshStart = fresh
    private var phase = Phase.UNKNOWN
    private var state = State.DONE
    private var roundFromStart = false
    private var answered = false
    private var overSince = -1L

    private val litSince = HashMap<String, Long>()
    private var lastOn: Note? = null
    private var lastOnAt = 0L

    private val replay = ArrayList<Note>()
    private var rememberAt = 0L

    private val startGlow = HashSet<String>()

    private var timerAt = 0L

    private var timerLength = -1
    private var heldNote: Note? = null
    private var lateNote: Note? = null

    private var newNote: Note? = null
    private var newNoteAt = 0L
    private var answer: List<Note> = emptyList()
    private var index = 0
    private var armed = false

    override val blocksInput: Boolean
        get() = (state == State.WATCH && trusted) || state == State.AWAIT_NEW || state == State.ANSWER ||
            (state == State.DONE && answered)

    override fun update(board: Board, now: Long) {
        val status = board.status
        val seen = phaseOf(status)
        if (seen == Phase.OVER) {
            if (overSince < 0) overSince = now
            if (now - overSince >= OVER_AFTER_MS && phase != Phase.OVER) gameOver()
            return
        }
        overSince = -1

        watchNotes(board, now)

        if (seen != Phase.UNKNOWN && seen != phase) {
            val before = phase
            phase = seen
            when {
                seen == Phase.REMEMBER && freshStart -> newGame(now)
                before == Phase.UNKNOWN -> joined(seen, now)
                seen == Phase.REMEMBER -> nextRound(now)
                else -> timerStarted(status, now)
            }
            if (stopped) return
        }

        when (state) {
            State.AWAIT_NEW -> {
                val held = heldNote
                val late = lateNote
                if (held != null && now - timerAt >= HELD_NOTE_MS) {
                    accept(held, now)
                } else if (now - timerAt >= NEW_NOTE_TIMEOUT_MS) {
                    if (late != null) {
                        if (replay.lastOrNull() === late) replay.removeAt(replay.lastIndex)
                        accept(late, now)
                    } else {
                        skipRound()
                    }
                }
            }

            State.ANSWER -> if (!armed && (newNote?.color !in litSince || now - newNoteAt >= FIRST_CLICK_WAIT_MS)) {
                armed = true
                clickNow = true
            }

            else -> Unit
        }
    }

    override fun nextClick(): Int? {
        if (state != State.ANSWER || !armed || phase != Phase.TIMER) return null
        val note = answer[index++]
        if (index >= answer.size) {
            state = State.DONE
            answered = true
        }
        return note.slot
    }

    private fun watchNotes(board: Board, now: Long) {
        val lit = LinkedHashMap<String, Int>()
        for (slot in BOARD) {
            val color = board.litColor(slot) ?: continue
            lit.putIfAbsent(color, slot)
        }
        litSince.keys.retainAll(lit.keys)
        for ((color, slot) in lit) {
            if (color in litSince) continue
            litSince[color] = now
            noteOn(Note(color, slot), now)
        }
    }

    private fun noteOn(note: Note, now: Long) {
        lastOn = note
        lastOnAt = now
        if (state == State.AWAIT_NEW) {
            accept(note, now)
        } else if (phase == Phase.REMEMBER && state == State.WATCH) {
            if (now - rememberAt < GLOW_GRACE_MS) startGlow += note.color else replay += note
        }
    }

    private fun newGame(now: Long) {
        freshStart = false
        chain = emptyList()
        trusted = true
        answered = false
        beginRound(fromStart = true, now)
    }

    private fun joined(seen: Phase, now: Long) {
        freshStart = false
        trusted = false
        answered = false
        if (seen == Phase.REMEMBER) beginRound(fromStart = false, now) else state = State.DONE
    }

    private fun nextRound(now: Long) {
        if (state != State.DONE || !answered) trusted = false
        if (answered && host.reachedTarget(game, chain.size)) return stop()
        answered = false
        beginRound(fromStart = true, now)
    }

    private fun beginRound(fromStart: Boolean, now: Long) {
        state = State.WATCH
        roundFromStart = fromStart
        rememberAt = now
        replay.clear()
        startGlow.clear()
        startGlow += litSince.keys
        newNote = null
        heldNote = null
        lateNote = null
        answer = emptyList()
        index = 0
        armed = false
    }

    private fun timerStarted(status: String, now: Long) {
        timerAt = now
        timerLength = status.removePrefix(Board.TIMER).trim().removeSuffix("s").toIntOrNull()?.minus(2) ?: -1
        if (state != State.WATCH) return

        val candidate = lastOn ?: run {
            state = State.AWAIT_NEW
            return
        }
        val lit = candidate.color in litSince
        if (lit && now - lastOnAt <= NEW_NOTE_WINDOW_MS) {
            if (replay.lastOrNull() === candidate) replay.removeAt(replay.lastIndex)
            return accept(candidate, now)
        }
        val late = lateNew(candidate, now)
        if (late == Late.YES) {
            replay.removeAt(replay.lastIndex)
            return accept(candidate, now)
        }
        if (lit) heldNote = candidate else if (late == Late.UNLESS_ANOTHER) lateNote = candidate
        state = State.AWAIT_NEW
    }

    private fun lateNew(note: Note, now: Long): Late {
        if (replay.lastOrNull() !== note || now - lastOnAt > LATE_NEW_NOTE_MS) return Late.NO
        val before = replay.subList(0, replay.lastIndex)
        if (!trusted) return if (timerLength > 0 && before.size == timerLength - 1) Late.YES else Late.NO
        if (sameColors(chain, before)) return Late.YES

        if (chain.isEmpty() || chain[0].color !in startGlow || !sameColors(chain.drop(1), before)) return Late.NO
        return if (sameColors(chain, replay)) Late.UNLESS_ANOTHER else Late.YES
    }

    private fun accept(note: Note, now: Long) {
        newNote = note
        newNoteAt = now
        heldNote = null
        lateNote = null

        val known = if (trusted) chain + note else null
        val replayed = replay + note
        val replayValid = if (timerLength > 0) replayed.size == timerLength else roundFromStart

        val pick = when {
            known != null && sameColors(known, replayed) -> known
            known != null && replayValid && timerLength > 0 && known.size != timerLength -> replayed
            known != null -> known
            replayValid -> replayed
            else -> null
        }
        if (pick == null) return skipRound()

        chain = pick
        trusted = true
        answer = pick
        index = 0
        armed = false
        state = State.ANSWER
    }

    private fun skipRound() {
        val tell = state != State.DONE
        trusted = false
        answered = false
        state = State.DONE
        if (tell) host.roundSkipped(game)
    }

    private fun gameOver() {
        phase = Phase.OVER
        freshStart = true
        chain = emptyList()
        trusted = false
        answered = false
        state = State.DONE
    }

    private fun phaseOf(status: String): Phase = when {
        status.isEmpty() -> Phase.UNKNOWN
        status == Board.REMEMBER -> Phase.REMEMBER
        status.startsWith(Board.TIMER) -> Phase.TIMER
        else -> Phase.OVER
    }

    private fun sameColors(a: List<Note>, b: List<Note>): Boolean =
        a.size == b.size && a.indices.all { a[it].color == b[it].color }

    private companion object {
        val BOARD = 10..43

        const val OVER_AFTER_MS = 2000L

        const val GLOW_GRACE_MS = 300L

        const val NEW_NOTE_WINDOW_MS = 300L

        const val LATE_NEW_NOTE_MS = 750L

        const val HELD_NOTE_MS = 500L

        const val NEW_NOTE_TIMEOUT_MS = 1500L

        const val FIRST_CLICK_WAIT_MS = 1000L
    }
}
