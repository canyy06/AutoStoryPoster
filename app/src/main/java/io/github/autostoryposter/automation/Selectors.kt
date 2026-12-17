package io.github.autostoryposter.automation

/**
 * Every label the automation looks for, in one place.
 *
 * WhatsApp and Instagram change their UI from time to time. When a run ends with
 * "needs manual sharing", enable Settings → "Save screen tree", run again, open the dump in
 * filesDir/debug/ and add the new label here (Turkish and English). Order matters: earlier
 * entries win when several match exactly.
 */
object Selectors {
    /** WhatsApp share sheet: the "My status" row at the top of the contact list. */
    val WA_MY_STATUS = listOf("Durumum", "My status", "Durum", "Status")

    /** WhatsApp send button (contact picker and media editor). Usually a content description. */
    val WA_SEND = listOf("Gönder", "Send")

    /** Instagram story editor: the button that posts to your own story. */
    val IG_YOUR_STORY = listOf("Hikayen", "Hikayene ekle", "Hikâyen", "Your story", "Your stories", "Add to story")

    /**
     * Only on Instagram's story editor (its bottom bar), never on the feed. While one of these is
     * on screen the story was not posted; the feed's story tray also says "Your story", so that
     * label cannot tell whether the editor closed.
     */
    val IG_EDITOR_OPEN = listOf("Yakın Arkadaşlar", "Close Friends", "Close friends")

    /** Instagram intermediate buttons that lead to the "Your story" button. */
    val IG_NEXT = listOf("İleri", "Sonraki", "Next", "Paylaş", "Share")

    /** Instagram share chooser (fallback path): the "Story" destination. */
    val IG_STORY_TARGET = listOf("Hikaye", "Hikayeler", "Hikâye", "Story", "Stories")
}
