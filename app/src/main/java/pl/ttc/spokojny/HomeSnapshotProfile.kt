package pl.ttc.spokojny

/** One-time local search profile inferred from the owner's home screenshots. */
internal object HomeSnapshotProfile {
    val topics: List<String> get() = if (BuildConfig.MUSIC) listOf(
        "Hamilton musical soundtrack",
        "Hazbin Hotel songs",
        "Broadway musicals",
        "Beetlejuice musical",
        "La La Land soundtrack",
        "classical orchestra",
    ) else listOf(
        "Historia bez cenzury",
        "History Matters",
        "Surviving Mars",
        "Veritasium science",
        "Hamilton musical",
        "LADbible Stories",
    )

    fun merge(existing: List<String>): List<String> = (topics + existing).distinct().take(12)
}
