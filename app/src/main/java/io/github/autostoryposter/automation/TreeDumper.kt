package io.github.autostoryposter.automation

/** Plain-text dump of a screen, used to find new labels for [Selectors] when an app changes its UI. */
object TreeDumper {
    fun render(root: NodeView): String = buildString {
        fun walk(n: NodeView, depth: Int) {
            if (depth > 40) return
            append("  ".repeat(depth))
            append("text=").append(n.text?.let { "\"$it\"" } ?: "-")
            append(" desc=").append(n.contentDescription?.let { "\"$it\"" } ?: "-")
            if (n.isClickable) append(" [clickable]")
            if (!n.isEnabled) append(" [disabled]")
            append(" ").append(n.bounds)
            append('\n')
            n.children.forEach { walk(it, depth + 1) }
        }
        walk(root, 0)
    }
}
