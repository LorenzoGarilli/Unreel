package app.unreel.data

/**
 * Decides how much time a block is worth, so the "time saved" figure stays honest.
 *
 * A block can't have saved more time than has passed since the previous credited block of the
 * same app: reopening Shorts 10 times in a minute saves about a minute, not 10 × 3 minutes.
 * The first block (or one after a long gap) gets the full estimate.
 */
class TimeCredit(private val clock: () -> Long) {
    private val last = HashMap<String, Long>()

    /** @return seconds to credit for a block of [key] whose full estimate is [estimateSec]. */
    fun credit(key: String, estimateSec: Long): Long {
        val now = clock()
        val prev = last[key]
        last[key] = now
        if (prev == null) return estimateSec
        val elapsedSec = (now - prev) / 1000
        return minOf(estimateSec, elapsedSec).coerceAtLeast(0)
    }
}
