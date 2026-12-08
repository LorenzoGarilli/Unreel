package app.unreel.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import app.unreel.data.TargetApp

/** Why the detector decided a reel is on screen (shown in diagnostics). */
data class Match(val reason: String)

/**
 * Looks at the accessibility tree of the foreground window and decides whether it is a
 * full-screen short-video viewer.
 *
 * The key idea that avoids false positives: a matching node must be *visible* and cover most
 * of the window. Shorts shelves in the YouTube home feed or the Stories tray in Instagram use
 * similar ids but are small, so they are ignored and the rest of the app stays usable.
 */
object ReelDetector {
    private const val MAX_NODES = 2500
    private const val MAX_DEPTH = 60

    fun detect(root: AccessibilityNodeInfo, app: TargetApp, pkg: String): Match? {
        val rule = app.rule
        val window = Rect().also { root.getBoundsInScreen(it) }
        val windowArea = window.width().toLong() * window.height()
        if (windowArea <= 0) return null

        fun coverage(n: AccessibilityNodeInfo): Float {
            val r = Rect()
            n.getBoundsInScreen(r)
            if (!r.intersect(window)) return 0f
            return (r.width().toLong() * r.height()).toFloat() / windowArea
        }

        // 1) Fast path: exact ids, resolved natively by the framework.
        for (id in rule.viewIds) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
            } catch (_: Exception) {
                emptyList()
            }
            for (n in nodes) {
                if (n.isVisibleToUser && coverage(n) >= rule.minCoverage) return Match("id=$id")
            }
        }

        if (rule.idKeywords.isEmpty() && rule.descKeywords.isEmpty()) return null

        // 2) Fallback: walk the tree looking for keyword ids / descriptions on a large node.
        var visited = 0
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val (n, depth) = stack.removeLast()
            visited++
            if (!n.isVisibleToUser) continue

            val fullId = n.viewIdResourceName
            if (fullId != null && rule.idKeywords.isNotEmpty()) {
                val id = fullId.substringAfter(":id/").lowercase()
                if (rule.idKeywords.any { it in id } && rule.idExcludes.none { it in id } &&
                    coverage(n) >= rule.minCoverage
                ) return Match("id~$id")
            }
            if (rule.descKeywords.isNotEmpty()) {
                val desc = (n.contentDescription ?: n.text)?.toString()?.lowercase()
                if (desc != null && rule.descKeywords.any { it in desc } && coverage(n) >= rule.minCoverage) {
                    return Match("desc~$desc")
                }
            }

            if (depth < MAX_DEPTH) {
                for (i in 0 until n.childCount) {
                    n.getChild(i)?.let { stack.addLast(it to depth + 1) }
                }
            }
        }
        return null
    }

    /**
     * Human-readable dump of the visible, identifiable nodes of a window. Used by the
     * diagnostics screen so users can send it and detection rules can be tuned quickly when an
     * app changes its layout.
     */
    fun dump(root: AccessibilityNodeInfo, maxLines: Int = 250): List<String> {
        val window = Rect().also { root.getBoundsInScreen(it) }
        val windowArea = (window.width().toLong() * window.height()).coerceAtLeast(1)
        val out = ArrayList<String>()
        var visited = 0
        val stack = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty() && visited < MAX_NODES && out.size < maxLines) {
            val (n, depth) = stack.removeLast()
            visited++
            if (!n.isVisibleToUser) continue
            val id = n.viewIdResourceName?.substringAfter(":id/")
            val desc = (n.contentDescription ?: n.text)?.toString()?.take(60)?.replace('\n', ' ')
            if (id != null || desc != null) {
                val r = Rect().also { n.getBoundsInScreen(it) }
                val cov = if (r.intersect(window)) r.width().toLong() * r.height() * 100 / windowArea else 0
                val cls = n.className?.toString()?.substringAfterLast('.') ?: "?"
                out += "${"  ".repeat(depth.coerceAtMost(12))}$cls" +
                    (id?.let { " #$it" } ?: "") +
                    (desc?.let { " \"$it\"" } ?: "") +
                    " ${cov}%"
            }
            if (depth < MAX_DEPTH) {
                for (i in n.childCount - 1 downTo 0) {
                    n.getChild(i)?.let { stack.addLast(it to depth + 1) }
                }
            }
        }
        return out
    }
}
