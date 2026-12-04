package com.nijatva.launcher.ui

/**
 * The accent presets offered in Style.
 *
 * Index 0 means "follow the system", which the theme reads from the signature resources;
 * the rest are plain colours chosen to stay readable on a black background.
 */
object AccentPalettes {

    /** Name and colour for each preset, in the order the chips appear. */
    val entries: List<Pair<String, Int>> = listOf(
        "Coastal" to 0xFF1E6FFF.toInt(),
        "Alpine" to 0xFF2E9E4F.toInt(),
        "Trendy" to 0xFF00B3A4.toInt(),
        "Elegant" to 0xFF8E7CC3.toInt(),
        "Fresh" to 0xFF4CAF50.toInt(),
        "Active" to 0xFF2196F3.toInt(),
        "Bright" to 0xFFFF9800.toInt(),
        "Mono" to 0xFF9AA0A6.toInt(),
    )

    /** The colour for a palette index, or null to follow the system. */
    fun forIndex(index: Int): Int? = entries.getOrNull(index - 1)?.second
}
