package app.unreel.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/** Screen bounds, independent of android.graphics so detection can be unit-tested on the JVM. */
data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width get() = (right - left).coerceAtLeast(0)
    val height get() = (bottom - top).coerceAtLeast(0)
    val area get() = width.toLong() * height

    fun intersect(o: Box): Box? {
        val l = maxOf(left, o.left); val t = maxOf(top, o.top)
        val r = minOf(right, o.right); val b = minOf(bottom, o.bottom)
        return if (l < r && t < b) Box(l, t, r, b) else null
    }
}

/** Minimal view of an accessibility node: what the detector needs and nothing more. */
interface UiNode {
    val viewId: String?
    val text: CharSequence?
    val contentDescription: CharSequence?
    val className: CharSequence?
    val isVisible: Boolean
    val bounds: Box
    val childCount: Int
    fun child(i: Int): UiNode?

    /** Nodes with this full resource id ("pkg:id/name"). Default: tree walk; real nodes use the framework. */
    fun findById(fullId: String): List<UiNode> {
        val out = ArrayList<UiNode>()
        val stack = ArrayDeque<UiNode>().apply { addLast(this@UiNode) }
        var visited = 0
        while (stack.isNotEmpty() && visited++ < 3000) {
            val n = stack.removeLast()
            if (n.viewId == fullId) out += n
            for (i in 0 until n.childCount) n.child(i)?.let(stack::addLast)
        }
        return out
    }
}

/** Adapter over the real framework node. */
class A11yNode(private val n: AccessibilityNodeInfo) : UiNode {
    override val viewId: String? get() = n.viewIdResourceName
    override val text: CharSequence? get() = n.text
    override val contentDescription: CharSequence? get() = n.contentDescription
    override val className: CharSequence? get() = n.className
    override val isVisible: Boolean get() = n.isVisibleToUser
    override val bounds: Box
        get() = Rect().also { n.getBoundsInScreen(it) }.let { Box(it.left, it.top, it.right, it.bottom) }
    override val childCount: Int get() = n.childCount
    override fun child(i: Int): UiNode? = n.getChild(i)?.let(::A11yNode)
    override fun findById(fullId: String): List<UiNode> =
        try { n.findAccessibilityNodeInfosByViewId(fullId).map(::A11yNode) } catch (_: Exception) { emptyList() }
}
