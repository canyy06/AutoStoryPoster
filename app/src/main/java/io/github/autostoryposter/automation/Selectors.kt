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

    /** Instagram intermediate buttons that lead to the "Your story" button. */
    val IG_NEXT = listOf("İleri", "Sonraki", "Next", "Paylaş", "Share")

    /** Instagram share chooser (fallback path): the "Story" destination. */
    val IG_STORY_TARGET = listOf("Hikaye", "Hikayeler", "Hikâye", "Story", "Stories")

    /** Instagram final confirmation that some versions show after "Your story". */
    val IG_SHARE_CONFIRM = listOf("Paylaş", "Share")
}
