package io.github.lakelight.voice

/**
 * Cleans up dictated text: joins the pieces left by pauses and drops filler sounds.
 * Only ever applied to speech, never to typed text.
 */
object TranscriptTidier {
    // Fillers differ by language: "um" and "er" are ordinary words in German.
    private val english = fillers("u+m+|u+h+m*|e+r+m+|er|h+m+|m{2,}")
    private val german = fillers("ä+h+m*|ö+h+m*|e+h+m+|h+m+|m{2,}")
    // Only unmistakable hesitations: "آه" and "اه" can mean yes, so they stay.
    // For other languages, only sounds that are not words anywhere: "er" means "he" in Dutch.
    private val other = fillers("h+m{2,}|m{3,}")
    private val arabic = fillers("[اأإآ]م{2,}|م{3,}|ا+هم+")

    /** A filler stands alone: not part of a word, and not a unit after a number ("5 mm"). */
    private fun fillers(words: String) = Regex(
        "(?<![\\p{L}\\p{N}'’-])(?<!\\p{N}\\s)(?:$words)(?![\\p{L}\\p{N}'’-])[,.…،]*",
        RegexOption.IGNORE_CASE
    )

    fun tidy(segments: List<String>, languageTag: String): String {
        val pattern = when {
            languageTag.startsWith("de") -> german
            languageTag.startsWith("ar") -> arabic
            languageTag.startsWith("en") -> english
            else -> other
        }
        // A filler set off by commas ("want, uh, to") takes both commas with it.
        val enclosed = Regex(",\\s*(?:${pattern.pattern.removeSuffix("[,.…]*")}),", RegexOption.IGNORE_CASE)
        val cleaned = segments.joinToString(" ")
            .replace(enclosed, "")
            .replace(pattern) { match ->
                // All capitals means an abbreviation such as "ER", so keep it.
                val letters = match.value.filter { it.isLetter() }
                if (letters.length > 1 && letters.all { it.isUpperCase() }) match.value else " "
            }
            .replace(Regex("\\s+"), " ")
            .replace(Regex(" ([,.!?;:])"), "$1")
            .replace(Regex("([,;:])(?=[,.!?;:])"), "")
            .trim()
            .trimStart(',', '.', ';', ':', ' ')
        return cleaned.replaceFirstChar { it.uppercase() }
    }
}
