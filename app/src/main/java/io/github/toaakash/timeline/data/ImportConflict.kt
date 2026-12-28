package io.github.toaakash.timeline.data

/** What to do when an imported timeline's id already exists (F24). */
enum class ImportConflict {
    /** Overwrite the existing timeline and its cards. */
    Replace,

    /** Keep the existing timeline and bring the imported one in under a fresh id. */
    KeepBoth,
}
