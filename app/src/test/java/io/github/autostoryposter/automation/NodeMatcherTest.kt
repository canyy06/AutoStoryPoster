package io.github.autostoryposter.automation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class NodeMatcherTest {
    @Test
    fun exactBeatsPrefix() {
        val updates = FakeNode(text = "Durum güncellemeleri")
        val mine = FakeNode(text = "Durumum")
        val root = screen(updates, mine)
        assertSame(mine, NodeMatcher.find(root, listOf("Durumum", "Durum")))
    }

    @Test
    fun prefixUsedWhenNoExactMatch() {
        val row = FakeNode(text = "My status (2)")
        assertSame(row, NodeMatcher.find(screen(FakeNode(text = "Chats"), row), listOf("My status")))
    }

    @Test
    fun matchesContentDescription() {
        val send = button("Send", desc = true)
        assertSame(send, NodeMatcher.find(screen(FakeNode(text = "x"), send), listOf("Gönder", "Send")))
    }

    @Test
    fun caseAndSpaceInsensitive() {
        val n = FakeNode(text = "  YOUR   story ")
        assertSame(n, NodeMatcher.find(screen(n), listOf("Your story")))
    }

    @Test
    fun turkishDottedCapitalI_matches() {
        val n = FakeNode(text = "İLERİ")
        assertSame(n, NodeMatcher.find(screen(n), listOf("İleri")))
    }

    @Test
    fun selectorOrderDecidesBetweenExactMatches() {
        val a = FakeNode(text = "Durum")
        val b = FakeNode(text = "Durumum")
        assertSame(b, NodeMatcher.find(screen(a, b), listOf("Durumum", "Durum")))
    }

    @Test
    fun clickTarget_climbsToClickableParent() {
        val label = FakeNode(text = "Durumum")
        val row = FakeNode(isClickable = true, kids = listOf(FakeNode(kids = listOf(label))))
        screen(row)
        assertSame(row, NodeMatcher.clickTarget(label))
    }

    @Test
    fun clickTarget_noneClickable_returnsNull() {
        val label = FakeNode(text = "x")
        screen(label)
        assertNull(NodeMatcher.clickTarget(label))
    }

    @Test
    fun noMatch_returnsNull() = assertNull(NodeMatcher.find(screen(FakeNode(text = "Chats")), listOf("Send")))

    @Test
    fun normalize_collapsesWhitespace() = assertEquals("my status", NodeMatcher.normalize("  My \n Status "))
}
