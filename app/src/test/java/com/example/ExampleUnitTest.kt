package com.example

import com.example.data.AiModerationService
import com.example.localization.stringsFor
import com.example.model.AVATAR_CATALOG
import com.example.model.AppLanguage
import com.example.model.INTEREST_TAGS
import com.example.model.generateRandomAnonymousName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun catalogsContainRequiredStrangerlyOptions() {
        assertEquals(8, AVATAR_CATALOG.size)
        assertEquals(15, INTEREST_TAGS.size)
        assertTrue("Late Night Talks" in INTEREST_TAGS)
        assertTrue("Study Partner" in INTEREST_TAGS)
    }

    @Test
    fun randomUsernameGeneratorProducesValidHandle() {
        repeat(10) {
            val handle = generateRandomAnonymousName()
            assertTrue("Expected handle length >= 6: $handle", handle.length >= 6)
            assertTrue("Expected numeric suffix: $handle", handle.last().isDigit())
        }
    }

    @Test
    fun suspiciousLinkDetectionFlagsUrlsOnly() {
        val service = AiModerationService()
        assertTrue(service.containsSuspiciousLink("Check https://example.com/phish"))
        assertTrue(service.containsSuspiciousLink("Visit www.strangerly.app"))
        assertFalse(service.containsSuspiciousLink("Hey, how was your evening?"))
    }

    @Test
    fun localizationSupportsEnglishHindiAndHinglish() {
        assertEquals("Find a Stranger", stringsFor(AppLanguage.ENGLISH).findStranger)
        assertEquals("अजनबी खोजें", stringsFor(AppLanguage.HINDI).findStranger)
        assertEquals("Stranger Dhundho", stringsFor(AppLanguage.HINGLISH).findStranger)
    }

    @Test
    fun languageCodeMapsToReadableTranslationTarget() {
        assertEquals("English", com.example.viewmodel.languageNameFromCode("en"))
        assertEquals("Hindi", com.example.viewmodel.languageNameFromCode("hi"))
        assertEquals("Thai", com.example.viewmodel.languageNameFromCode("th"))
        assertEquals("English", com.example.viewmodel.languageNameFromCode("any"))
    }
}
