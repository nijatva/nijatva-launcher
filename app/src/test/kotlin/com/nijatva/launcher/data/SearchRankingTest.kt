package com.nijatva.launcher.data

import org.junit.Assert.assertTrue
import org.junit.Test

/** The search scorer: a substring hit must beat a fuzzy one, and fuzzy must still find it. */
class SearchRankingTest {

    @Test
    fun `exact name wins`() {
        val exact = SearchRanking.score("camera", "Camera")
        val partial = SearchRanking.score("camera", "Camera2 Probe")
        assertTrue("exact should beat partial", exact > partial)
    }

    @Test
    fun `prefix beats contains`() {
        val prefix = SearchRanking.score("what", "WhatsApp")
        val contains = SearchRanking.score("what", "XWhats")
        assertTrue("prefix should beat contains", prefix > contains)
    }

    @Test
    fun `fuzzy finds letters in order`() {
        assertTrue(SearchRanking.score("whap", "WhatsApp") > 0)
        assertTrue(SearchRanking.score("gmap", "Google Maps") > 0)
    }

    @Test
    fun `fuzzy refuses letters out of order`() {
        assertTrue(SearchRanking.score("pahw", "WhatsApp") == 0)
    }

    @Test
    fun `unrelated text does not match`() {
        assertTrue(SearchRanking.score("zzz", "Camera") == 0)
        assertTrue(SearchRanking.score("", "Camera") == 0)
    }

    @Test
    fun `direct match always beats fuzzy`() {
        val direct = SearchRanking.score("note", "Notes")
        val fuzzy = SearchRanking.score("note", "Noughts Online Text Editor")
        assertTrue("direct $direct should beat fuzzy $fuzzy", direct > fuzzy)
    }
}
