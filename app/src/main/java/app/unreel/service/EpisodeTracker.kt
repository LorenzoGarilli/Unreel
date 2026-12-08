package app.unreel.service

/**
 * Turns the stream of "reel viewer on screen / not on screen" checks into actions.
 *
 * An *episode* is one opening of the viewer. Within an episode Unreel presses Back, waits for the
 * transition, and presses Back again only if the viewer is still there; after [MAX_BACKS] failed
 * Backs (e.g. Shorts opened from a deep link) it falls back to Home.
 *
 * The viewer leaving and coming back is a *new* episode (the user reopened it): it is counted
 * again and its Back count starts from zero, so reopening a few times never ends in Home.
 * A disappearance shorter than [REOPEN_GAP_MS] is just the closing animation, not a reopen.
 *
 * Pure logic, no Android: unit-tested.
 */
class EpisodeTracker {
    enum class Action { WAIT, BACK, HOME }

    /** @param newEpisode count it as one more reel blocked. @param attempt Back/Home number in the episode. */
    data class Decision(val action: Action, val newEpisode: Boolean, val attempt: Int)

    private var active = false
    private var lastActionAt = 0L
    private var attempts = 0
    private var goneSince = 0L

    /** When the current episode started (for logs). */
    var startedAt = 0L
        private set

    val actions: Int get() = attempts

    /** The viewer is not on screen. @return true the first time its leaving is noticed. */
    fun onNoMatch(now: Long): Boolean {
        if (!active) return false
        var firstNotice = false
        if (goneSince == 0L) {
            goneSince = now
            firstNotice = true
        }
        if (now - lastActionAt > EPISODE_END_MS) active = false
        return firstNotice
    }

    /** The viewer is on screen: what to do. */
    fun onMatch(now: Long): Decision {
        val reopened = active && goneSince != 0L && now - goneSince >= REOPEN_GAP_MS
        if (!reopened) {
            goneSince = 0L  // a brief flicker: still the same viewer
            // Let the previous Back finish its transition before trying again.
            if (active && now - lastActionAt < SETTLE_MS) return Decision(Action.WAIT, false, attempts)
        }
        val newEpisode = !active || reopened || now - lastActionAt > EPISODE_END_MS
        if (newEpisode) {
            active = true
            attempts = 0
            startedAt = now
        }
        goneSince = 0L
        attempts++
        lastActionAt = now
        return Decision(if (attempts > MAX_BACKS) Action.HOME else Action.BACK, newEpisode, attempts)
    }

    companion object {
        const val SETTLE_MS = 700L
        const val REOPEN_GAP_MS = 500L
        const val EPISODE_END_MS = 4000L
        const val MAX_BACKS = 3
    }
}
