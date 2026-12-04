package com.nijatva.launcher.data

/**
 * How a query is matched against app names.
 *
 * Two passes, because they answer different questions. A substring hit means the user typed
 * the start of a name, and that should always win. A fuzzy hit means they typed letters that
 * appear in order — "whap" finds WhatsApp — which is the case a plain substring search
 * misses entirely.
 */
object SearchRanking {

    /** Scores one target against a lowercased query. Higher is better, 0 means no match. */
    fun score(query: String, target: String): Int {
        if (query.isEmpty()) return 0
        val haystack = target.lowercase()

        val direct = haystack.indexOf(query)
        if (direct >= 0) {
            // A name that starts with the query beats one that merely contains it, and an
            // exact name beats everything.
            return when {
                haystack == query -> 1000
                direct == 0 -> 900 - haystack.length
                else -> 600 - direct - haystack.length
            }
        }

        val fuzzy = fuzzyScore(query, haystack)
        return if (fuzzy > 0) 300 + fuzzy else 0
    }

    /**
     * Letters of the query in order inside the target, rewarding runs.
     *
     * "whap" against "whatsapp": w-h-a-p all appear in order, and the h-a-p sit next to each
     * other, so the run bonus carries it. Returns 0 when even the letters are not in order.
     */
    private fun fuzzyScore(query: String, target: String): Int {
        var targetIndex = 0
        var matched = 0
        var run = 0
        var bonus = 0
        for (character in query) {
            var found = -1
            var index = targetIndex
            while (index < target.length) {
                if (target[index] == character) {
                    found = index
                    break
                }
                index++
            }
            if (found < 0) return 0
            if (found == targetIndex && matched > 0) {
                run++
                bonus += run * 3
            } else {
                run = 0
                bonus -= (found - targetIndex).coerceAtMost(3)
            }
            matched++
            targetIndex = found + 1
        }
        return bonus + matched * 2
    }
}
