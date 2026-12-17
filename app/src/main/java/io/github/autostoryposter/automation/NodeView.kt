package io.github.autostoryposter.automation

import java.util.Locale

data class IntRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
    val isEmpty: Boolean get() = right <= left || bottom <= top
}

/**
 * Minimal view of an accessibility node. The real implementation wraps
 * AccessibilityNodeInfo; tests use an in-memory tree, so all matching logic runs on the JVM.
 */
interface NodeView {
    val text: String?
    val contentDescription: String?
    val isClickable: Boolean
    val isEnabled: Boolean
    val bounds: IntRect
    val children: List<NodeView>
    val parent: NodeView?
}

/** Finds buttons by visible text / content description (never by view id, which apps obfuscate). */
object NodeMatcher {
    private val spaces = Regex("\\s+")
    private val invisible = Regex("[\\u200B-\\u200F\\u2060\\uFEFF]")

    fun normalize(s: String): String =
        s.replace(invisible, "").trim().replace(spaces, " ").lowercase(Locale.ROOT)

    /**
     * Exact match on text or content description wins (in selector order); only if nothing
     * matches exactly is a prefix match accepted. This keeps "Durum" from hitting "Durum güncellemeleri".
     * With [exact], prefix matches are never accepted (WhatsApp's list title "Gönder…" is not "Gönder").
     */
    fun find(root: NodeView, selectors: List<String>, exact: Boolean = false): NodeView? {
        val nodes = flatten(root)
        val wanted = selectors.map(::normalize).filter { it.isNotEmpty() }
        for (w in wanted) nodes.firstOrNull { n -> labels(n).any { it == w } }?.let { return it }
        if (exact) return null
        for (w in wanted) nodes.firstOrNull { n -> labels(n).any { it.startsWith(w) } }?.let { return it }
        return null
    }

    /** The node itself if clickable, otherwise its nearest clickable ancestor. */
    fun clickTarget(node: NodeView): NodeView? {
        var n: NodeView? = node
        while (n != null) {
            if (n.isClickable && n.isEnabled) return n
            n = n.parent
        }
        return null
    }

    private fun labels(n: NodeView): List<String> =
        listOfNotNull(n.text, n.contentDescription).map(::normalize).filter { it.isNotEmpty() }

    private fun flatten(root: NodeView): List<NodeView> {
        val out = ArrayList<NodeView>()
        val queue = ArrayDeque<NodeView>().apply { add(root) }
        while (queue.isNotEmpty() && out.size < MAX_NODES) {
            val n = queue.removeFirst()
            out += n
            n.children.forEach(queue::addLast)
        }
        return out
    }

    private const val MAX_NODES = 2_000
}
