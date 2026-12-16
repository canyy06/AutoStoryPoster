package io.github.autostoryposter.automation

/** In-memory accessibility tree for JVM tests. */
class FakeNode(
    override val text: String? = null,
    override val contentDescription: String? = null,
    override val isClickable: Boolean = false,
    override val isEnabled: Boolean = true,
    override val bounds: IntRect = IntRect(0, 0, 100, 100),
    kids: List<FakeNode> = emptyList(),
) : NodeView {
    override var parent: NodeView? = null
        private set
    override val children: List<NodeView> = kids

    init {
        kids.forEach { it.parent = this }
    }

    override fun toString() = text ?: contentDescription ?: "node"
}

fun screen(vararg nodes: FakeNode) = FakeNode(kids = nodes.toList())

fun button(label: String, desc: Boolean = false) =
    if (desc) FakeNode(contentDescription = label, isClickable = true) else FakeNode(text = label, isClickable = true)
