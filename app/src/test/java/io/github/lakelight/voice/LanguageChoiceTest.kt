package io.github.lakelight.voice

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class LanguageChoiceTest {
    private val support = SpeechSupport(setOf("en-US"), setOf("de-DE"), setOf("fr-FR", "en-GB", "es-ES"))
    private val name = { tag: String -> languageName(tag, Locale.ENGLISH) }

    @Test fun statuses() = assertEquals(
        listOf(LanguageStatus.READY, LanguageStatus.DOWNLOADING, LanguageStatus.CAN_DOWNLOAD, LanguageStatus.CLIP_ONLY),
        listOf("en-US", "de-DE", "fr-FR", "ar-SA").map(support::statusOf)
    )

    @Test fun closestPrefersTheSameCountry() {
        assertEquals("en-GB", closestTag("en-GB", support.all))
        assertEquals("fr-FR", closestTag("fr-CA", support.all))
        assertEquals(null, closestTag("ar-EG", support.all))
    }

    @Test fun suggestionsFollowThePhoneAndKeepUnsupportedOnes() {
        assertEquals(listOf("fr-FR", "ar-EG", "en-US"), suggestedLanguages(listOf("fr-CA", "ar-EG"), support))
        assertEquals(listOf("en-US"), suggestedLanguages(emptyList(), null))
    }

    @Test fun groupsCoverEveryLanguageOnce() {
        val world = listOf("ar-SA", "ar-EG", "en-US", "en-ZA", "sw-KE", "ar-EG")
        val groups = languageGroups(listOf("fr-FR", "ar-EG"), support, world, name)
        assertEquals(listOf("fr-FR", "ar-EG"), groups.chosen)
        // Already on the phone comes before names earlier in the alphabet.
        assertEquals("en-US", groups.transcribable.first())
        // Every Arabic country is offered; other English countries are not, as English is covered.
        assertEquals(listOf("ar-SA", "sw-KE"), groups.recordingOnly)
    }

    @Test fun searchFindsEnglishNativeAndLocalNames() {
        val arabic = Locale.forLanguageTag("ar")
        listOf("korean", "한국어", "ko-KR", "الكورية").forEach { assertEquals(it, true, matchesLanguage("ko-KR", it, arabic)) }
        assertEquals(false, matchesLanguage("ko-KR", "japan", Locale.ENGLISH))
    }

    @Test fun worldListsEveryArabicCountry() {
        val arabic = worldLanguages().filter { it.startsWith("ar-") }
        assertEquals(true, "ar-EG" in arabic && "ar-SA" in arabic && arabic.size > 5)
    }

    @Test fun storedListsIgnoreRubbish() {
        assertEquals(listOf("en-US", "cmn-Hans-CN"), decodeLanguages("en-US,,../x,cmn-Hans-CN,en-US"))
        assertEquals(emptyList<String>(), decodeLanguages(""))
    }
}
