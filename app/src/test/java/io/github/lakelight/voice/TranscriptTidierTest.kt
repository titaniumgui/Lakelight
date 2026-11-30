package io.github.lakelight.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptTidierTest {
    private fun en(vararg parts: String) = TranscriptTidier.tidy(parts.toList(), "en-US")
    private fun de(vararg parts: String) = TranscriptTidier.tidy(parts.toList(), "de-DE")

    @Test fun joinsPausesAndDropsEmptyPieces() =
        assertEquals("Hello I love drawing", en("hello", "", " I love", "  ", " drawing "))

    @Test fun removesEnglishFillers() =
        assertEquals("I want to play football", en("Um I want, uh, to", "Hmm", "umm play erm football"))

    @Test fun keepsWordsThatContainFillers() =
        assertEquals("The drummer hummed under her umbrella", en("the drummer hummed under her umbrella"))

    @Test fun keepsUnitsAndAbbreviations() =
        assertEquals("Cut 5 mm off near the ER", en("cut 5 mm off near the ER"))

    @Test fun keepsGermanWordsThatLookLikeEnglishFillers() =
        assertEquals("Er kommt um fünf Uhr", de("ähm er kommt äh um fünf Uhr"))

    @Test fun removesArabicHesitationsButKeepsRealWords() =
        assertEquals("آه أريد أن أتعلم", TranscriptTidier.tidy(listOf("امم آه أريد", "اممم أن أتعلم"), "ar-SA"))

    @Test fun otherLanguagesKeepWordsThatLookLikeFillers() =
        assertEquals("Er is um mm", TranscriptTidier.tidy(listOf("hmm er is um mm", "mmm"), "nl-NL"))

    @Test fun onlyFillersGivesNothing() = assertEquals("", en("um", "hmm.", "uh"))
}
