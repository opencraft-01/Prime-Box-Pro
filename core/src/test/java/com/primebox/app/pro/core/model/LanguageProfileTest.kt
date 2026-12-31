package com.primebox.app.pro.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LanguageProfileTest {

    @Test
    fun normalizesTwoAndThreeLetterCodes() {
        assertEquals("hi", LanguageTags.normalize("hin"))
        assertEquals("hi", LanguageTags.normalize("Hindi"))
        assertEquals("ta", LanguageTags.normalize("tamil"))
        assertEquals("multi", LanguageTags.normalize("Dual Audio"))
        assertEquals(listOf("hi", "bn"), LanguageTags.normalizeAll(listOf("hin", "Bengali", "unknown")))
    }

    @Test
    fun autoTagsFromKeywordsAndFallsBackToMulti() {
        assertTrue(LanguageTags.autoTag("hdhub4u", "HDHub4U", "Bollywood movies").contains("hi"))
        assertTrue(LanguageTags.autoTag("einthusan", "Einthusan", "Tamil cinema").contains("ta"))
        assertEquals(listOf("multi"), LanguageTags.autoTag("random", "Random", "nothing here"))
    }

    @Test
    fun declaredLanguageWinsOverAutoTag() {
        assertEquals(listOf("te"), LanguageTags.languagesOf("x", "Tamil Hub", "tamil", listOf("tel")))
        assertEquals(listOf("hi"), LanguageTags.languagesOf("hdhub", "HDHub", "", null))
    }

    @Test
    fun activeSetFilterMatchesSelectedAndMulti() {
        val profile = LanguageProfile(selected = listOf("hi"))
        assertTrue(LanguageTags.matchesScraper(listOf("hi"), profile))
        assertTrue(LanguageTags.matchesScraper(listOf("multi"), profile))
        assertTrue(LanguageTags.matchesScraper(emptyList(), profile))
        assertFalse(LanguageTags.matchesScraper(listOf("ta"), profile))
    }

    @Test
    fun emptyProfileAllowsEverySource() {
        val profile = LanguageProfile(selected = emptyList())
        assertTrue(LanguageTags.matchesScraper(listOf("ta"), profile))
        assertTrue(LanguageTags.matchesScraper(listOf("hi"), profile))
    }

    @Test
    fun profileHashChangesWithSelection() {
        val a = LanguageProfile(selected = listOf("hi"))
        val b = LanguageProfile(selected = listOf("hi", "bn"))
        assertTrue(a.hash != b.hash)
        assertEquals(a.hash, LanguageProfile(selected = listOf("hi")).hash)
    }
}
