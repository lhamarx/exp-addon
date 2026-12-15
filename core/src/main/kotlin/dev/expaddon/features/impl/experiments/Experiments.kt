package dev.expaddon.features.impl.experiments

import org.blackaddons.api.Platform
import org.blackaddons.api.event.ClientTickEvent
import org.blackaddons.api.event.WorldChangeEvent
import org.blackaddons.api.event.world.ClickKind
import org.blackaddons.api.event.world.ContainerOpenEvent
import org.blackaddons.api.event.world.GuiEvent
import org.blackaddons.api.event.world.InventoryEvent
import org.blackaddons.api.feature.Feature
import kotlin.random.Random

/**
 * Plays Chronomatron and Ultrasequencer at the Experimentation Table. Each game window gets a fresh solver that reads
 * the board every tick and clicks through [Platform.container] with a random delay. The stake you click in a game's
 * "Stakes" menu says how many rounds give the most Superpairs clicks, and the game is closed once they're in.
 */
object Experiments : Feature(
    description = "Plays Chronomatron and Ultrasequencer at the Experimentation Table and closes once the rewards are in.",
    name = "Auto Experiments",
) {

    private val hotkey by keybind("Hotkey")
        .withDescription("Turns Auto Experiments on and off outside menus. Empty until you pick a key.")

    // toggleKey wants a hold setting; this feature only ever toggles, so this one stays hidden and off.
    private val hotkeyHold by boolean("Hotkey Hold", default = false)
        .showIf { false }

    private val toggleMessage by boolean("Toggle Message", default = true)
        .withDescription("Say in chat when Auto Experiments turns on or off.")

    private val chronomatron by boolean("Chronomatron", default = true)
        .withDescription("Play Chronomatron: repeat the chain of notes.")
        .group("Games")

    private val ultrasequencer by boolean("Ultrasequencer", default = true)
        .withDescription("Play Ultrasequencer: click the numbers in order.")
        .group("Games")

    private val clickDelay by number("Click Delay", default = 200.0, min = 100.0, max = 1000.0, step = 10.0, unit = "ms")
        .withDescription("Time between two clicks.")
        .group("Clicks")

    private val delayVariance by number("Delay Variance", default = 60.0, min = 0.0, max = 500.0, step = 10.0, unit = "ms")
        .withDescription("Random extra time, from 0 up to this, added to every click.")
        .group("Clicks")

    private val clickType by mode("Click Type", default = MIDDLE, modes = listOf(MIDDLE, LEFT))
        .withDescription("Middle never puts the item on your cursor. Left is a plain left click.")
        .group("Clicks")

    private val blockClicks by boolean("Block Manual Clicks", default = true)
        .withDescription("Ignore your own clicks in the game while it answers, so you can't break the pattern by accident.")
        .group("Clicks")

    private val stopAtMaxClicks by boolean("Stop At Max Clicks", default = true)
        .withDescription("Read from the stake you click how many rounds give the most Superpairs clicks, and close once they're in. Without a stake the rounds below are used.")
        .group("Stop")
        .showIf { !maxXp.value }

    private val maxXp by boolean("Get Max XP", default = false)
        .withDescription("Keep going for the most Enchanting XP: Chronomatron to 15 rounds, Ultrasequencer to 20.")
        .group("Stop")

    private val chronomatronRounds by number("Chronomatron Rounds", default = 12.0, min = 3.0, max = 20.0, step = 1.0)
        .withDescription("Rounds to answer when no stake was read.")
        .group("Stop")
        .showIf { !maxXp.value }

    private val ultrasequencerRounds by number("Ultrasequencer Rounds", default = 9.0, min = 3.0, max = 20.0, step = 1.0)
        .withDescription("Longest sequence to answer when no stake was read.")
        .group("Stop")
        .showIf { !maxXp.value }

    private val serums by number("Serums Consumed", default = 0.0, min = 0.0, max = 3.0, step = 1.0)
        .withDescription("Metaphysical Serums you consumed; each takes one round off the two numbers above.")
        .group("Stop")
        .showIf { !maxXp.value }

    private val autoClose by boolean("Auto Close", default = true)
        .withDescription("Close the game once the target is reached. Off: stop clicking and leave the rest to you.")
        .group("Stop")

    private val targetAlert by boolean("Target Alert", default = true)
        .withDescription("Play a sound and say in chat when the target is reached.")
        .group("Stop")

    private const val MIDDLE = "Middle"
    private const val LEFT = "Left"

    private const val PREFIX = "§d[Auto Experiments]§r "

    /** A game window found this soon after it opened starts from round 1; later, the solver joins mid-game. */
    private const val FRESH_WINDOW_MS = 1500L

    private const val MAX_XP_CHRONOMATRON = 15
    private const val MAX_XP_ULTRASEQUENCER = 20

    private val STAKE_LINE = Regex("""(?:Chain|Series) of (\d+):""")

    private var solver: Solver? = null
    private var windowId: Int? = null
    private var openedAt = 0L
    private var nextClickAt = 0L

    /** True while our own click goes out, so it isn't blocked as a manual one. */
    private var clicking = false

    /** Rounds that give the most Superpairs clicks, per game, from the stake clicked last. */
    private val stakes = HashMap<Game, Int>()

    private val host = object : SolverHost {
        override fun reachedTarget(game: Game, size: Int): Boolean = size > target(game)
        override fun targetReached(game: Game) = onTargetReached(game)
        override fun roundSkipped(game: Game) {
            Platform.chat.local("$PREFIX§cLost track of the ${game.label} pattern§r, finish this round yourself.")
        }
    }

    override fun init() {
        toggleKey(hotkey, hotkeyHold)
        register<ClientTickEvent.Pre> { onTick() }
        register<ContainerOpenEvent> { openedAt = System.currentTimeMillis() }
        register<InventoryEvent.SlotClick> { onSlotClick(this.event) }
        register<GuiEvent.Close> {
            Game.ofGameWindow(event.title)?.let(stakes::remove)
            resetWindow()
        }
        register<WorldChangeEvent> {
            stakes.clear()
            resetWindow()
        }
    }

    override fun onEnable() {
        super.onEnable()
        if (toggleMessage.value && Platform.player.isInGame) Platform.chat.local("${PREFIX}§aOn")
    }

    override fun onDisable() {
        super.onDisable()
        resetWindow()
        if (toggleMessage.value && Platform.player.isInGame) Platform.chat.local("${PREFIX}§cOff")
    }

    private fun onTick() {
        val title = Platform.container.title()
        val id = Platform.container.interactionId()
        if (title == null || id == null) {
            if (windowId != null) resetWindow()
            return
        }
        val now = System.currentTimeMillis()
        if (id != windowId) attach(title, id, now)

        val current = solver ?: return
        if (current.stopped) return
        val board = Board.read() ?: return
        current.update(board, now)
        if (current.stopped) return

        if (current.clickNow) {
            current.clickNow = false
            nextClickAt = now
        }
        if (now < nextClickAt) return
        val slot = current.nextClick() ?: return
        click(slot)
        nextClickAt = now + delay()
    }

    private fun attach(title: String, id: Int, now: Long) {
        windowId = id
        solver = null
        val game = Game.ofGameWindow(title) ?: return
        if (Board.read() == null) return
        val fresh = now - openedAt <= FRESH_WINDOW_MS
        solver = when (game) {
            Game.CHRONOMATRON -> if (chronomatron.value) Chronomatron(host, fresh) else null
            Game.ULTRASEQUENCER -> if (ultrasequencer.value) Ultrasequencer(host) else null
        }
        nextClickAt = now + clickDelay.value.toLong()
    }

    private fun resetWindow() {
        solver = null
        windowId = null
    }

    private fun onSlotClick(event: InventoryEvent.SlotClick) {
        if (clicking) return
        val title = Platform.container.title() ?: return

        // A stake: its lore names the rounds that give the most Superpairs clicks.
        Game.ofStakeMenu(title)?.let { game ->
            readStake(game, event.slotId)
            return
        }

        val current = solver ?: return
        if (blockClicks.value && !current.stopped && current.blocksInput) event.cancelled = true
    }

    private fun readStake(game: Game, slot: Int) {
        val raw = Platform.container.capture()?.raw?.getOrNull(slot) ?: return
        val lore = Platform.items.describe(raw)?.loreLines ?: return
        if (lore.any { "Practice mode has no rewards" in it }) {
            stakes.remove(game)
            return
        }
        if (lore.any { "Enchanting level too low!" in it || "Not enough experience!" in it }) return
        val rounds = lore.mapNotNull { STAKE_LINE.find(it)?.groupValues?.get(1)?.toIntOrNull() }.lastOrNull() ?: return
        stakes[game] = rounds
    }

    /** Past this many rounds (Chronomatron) or this long a sequence (Ultrasequencer), the game is closed. */
    private fun target(game: Game): Int {
        if (maxXp.value) return if (game == Game.CHRONOMATRON) MAX_XP_CHRONOMATRON else MAX_XP_ULTRASEQUENCER
        val stake = stakes[game].takeIf { stopAtMaxClicks.value }
        val rounds = when (game) {
            Game.CHRONOMATRON -> stake ?: (chronomatronRounds.value - serums.value).toInt()
            Game.ULTRASEQUENCER -> stake ?: (ultrasequencerRounds.value - serums.value).toInt()
        }
        // Chronomatron closes once [rounds] were answered; Ultrasequencer once a longer sequence shows.
        return if (game == Game.CHRONOMATRON) rounds - 1 else rounds
    }

    private fun onTargetReached(game: Game) {
        if (targetAlert.value) {
            val end = if (autoClose.value) "closed." else "finish it yourself."
            Platform.chat.local("$PREFIX${game.label} §atarget reached§r, $end")
            Platform.feedback.playSound("minecraft:block.note_block.pling", 1f, 2f)
        }
        if (autoClose.value) Platform.container.close()
    }

    private fun click(slot: Int) {
        if (slot !in 0 until 54) return
        val kind = if (clickType.value == MIDDLE) ClickKind.CLONE else ClickKind.PICKUP
        clicking = true
        try {
            Platform.container.click(slot, 0, kind)
        } finally {
            clicking = false
        }
    }

    private fun delay(): Long {
        val variance = delayVariance.value.toLong()
        return clickDelay.value.toLong() + if (variance > 0) Random.nextLong(0, variance + 1) else 0
    }
}
