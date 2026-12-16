package io.github.autostoryposter.data.model

/** Where a story can be posted. Order of declaration is the posting order. */
enum class Target(val packageName: String) {
    WHATSAPP_BUSINESS("com.whatsapp.w4b"),
    WHATSAPP("com.whatsapp"),
    INSTAGRAM("com.instagram.android"),
}

/** Outcome of posting to one target in one run. */
enum class RunResult {
    SUCCESS,
    NEEDS_MANUAL,
    FAILED,
    SKIPPED_TEST,

    /** The phone was off (or the alarm did not fire) on the scheduled day. */
    MISSED,
}

enum class ShareMode { NOTIFY, FULL_AUTO }

enum class InstagramMethod { INTENT, GRAPH_API }
