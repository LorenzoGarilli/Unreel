package app.unreel.service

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

    /**
     * @param deep also walk the whole tree for keyword matches. The exact-id fast path is cheap
     *        and runs every time; the walk is throttled by the caller to save battery while a
     *        video is playing and the app fires content changes continuously.
     */
    fun detect(root: UiNode, app: TargetApp, pkg: String, deep: Boolean = true): Match? {
        val rule = app.rule
        val window = root.bounds
        val windowArea = window.area
        if (windowArea <= 0) return null

        fun coverage(n: UiNode): Float =
            (n.bounds.intersect(window)?.area ?: 0L).toFloat() / windowArea

        // 1) Fast path: exact ids, resolved natively by the framework.
        for (id in rule.viewIds) {
            for (n in root.findById("$pkg:id/$id")) {
                if (n.isVisible && coverage(n) >= rule.minCoverage) return Match("id=$id")
            }
        }

        if (!deep || (rule.idKeywords.isEmpty() && rule.descKeywords.isEmpty() && rule.descExact.isEmpty())) return null

        // 2) Fallback: walk the tree looking for keyword ids / descriptions on a large node.
        var visited = 0
        val stack = ArrayDeque<Pair<UiNode, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty() && visited < MAX_NODES) {
            val (n, depth) = stack.removeLast()
            visited++
            if (!n.isVisible) continue
            // Children sit inside their parent's bounds: below a node too small to be a
            // full-screen viewer nothing can match, so feeds of small items are skipped
            // whole. This keeps the walk to a handful of nodes instead of thousands.
            if (coverage(n) < rule.minCoverage) continue

            val fullId = n.viewId
            if (fullId != null && rule.idKeywords.isNotEmpty()) {
                val id = fullId.substringAfter(":id/").lowercase()
                if (rule.idKeywords.any { it in id } && rule.idExcludes.none { it in id }) return Match("id~$id")
            }
            if (rule.descExact.isNotEmpty()) {
                val desc = n.contentDescription?.toString()?.trim()?.lowercase()
                if (desc != null && desc in rule.descExact) return Match("desc=$desc")
            }
            if (rule.descKeywords.isNotEmpty()) {
                val desc = (n.contentDescription ?: n.text)?.toString()?.lowercase()
                if (desc != null && rule.descKeywords.any { it in desc }) {
                    return Match("desc~$desc")
                }
            }

            if (depth < MAX_DEPTH) {
                for (i in 0 until n.childCount) n.child(i)?.let { stack.addLast(it to depth + 1) }
            }
        }
        return null
    }

    /**
     * Readable dump of the visible, identifiable nodes of a window, for the diagnostics report.
     * By default it contains only structure (class, resource id, screen coverage): on-screen
     * texts can hold usernames or messages, so labels are included only on explicit request.
     */
    fun dump(root: UiNode, includeLabels: Boolean = false, maxLines: Int = 250): List<String> {
        val window = root.bounds
        val windowArea = window.area.coerceAtLeast(1)
        val out = ArrayList<String>()
        var visited = 0
        val stack = ArrayDeque<Pair<UiNode, Int>>()
        stack.addLast(root to 0)
        while (stack.isNotEmpty() && visited < MAX_NODES && out.size < maxLines) {
            val (n, depth) = stack.removeLast()
            visited++
            if (!n.isVisible) continue
            val id = n.viewId?.substringAfter(":id/")
            val label = if (includeLabels) {
                (n.contentDescription ?: n.text)?.toString()?.take(40)?.replace('\n', ' ')
            } else null
            if (id != null || label != null) {
                val cov = (n.bounds.intersect(window)?.area ?: 0L) * 100 / windowArea
                val cls = n.className?.toString()?.substringAfterLast('.') ?: "?"
                out += "  ".repeat(depth.coerceAtMost(12)) + cls +
                    (id?.let { " #$it" } ?: "") +
                    (label?.let { " \"$it\"" } ?: "") +
                    " $cov%"
            }
            if (depth < MAX_DEPTH) {
                for (i in n.childCount - 1 downTo 0) n.child(i)?.let { stack.addLast(it to depth + 1) }
            }
        }
        return out
    }
}
