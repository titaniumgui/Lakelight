package io.github.lakelight.log

/**
 * Picks an amount out of a sentence such as "I spoke for 20 minutes", in English or German,
 * to fill in the log form. It only suggests: the person confirms it before saving.
 */
object SpokenAmount {
    private val words = mapOf(
        "a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "five" to 5, "ten" to 10, "fifteen" to 15,
        "twenty" to 20, "thirty" to 30, "forty five" to 45,
        "ein" to 1, "eine" to 1, "einer" to 1, "zwei" to 2, "drei" to 3, "fünf" to 5, "zehn" to 10,
        "fünfzehn" to 15, "zwanzig" to 20, "dreißig" to 30,
        "خمس" to 5, "عشر" to 10, "ربع" to 15, "عشرين" to 20, "ثلاثين" to 30
    )
    private val number = "(\\p{Nd}{1,5}|" + words.keys.sortedByDescending { it.length }.joinToString("|") + ")"

    private fun pattern(unit: String) = Regex("(?<![\\p{L}\\p{N}])$number[ -]+(?:$unit)(?![\\p{L}])", RegexOption.IGNORE_CASE)

    private val half = Regex("(?<!\\p{L})(half an hour|eine halbe stunde|نصف ساعة)(?!\\p{L})", RegexOption.IGNORE_CASE)
    private val hours = pattern("hours?|hrs?|stunden?|ساعة|ساعات")
    private val minutes = pattern("minutes?|mins?|minuten?|دقيقة|دقائق")
    private val others = listOf(
        "pages" to pattern("pages?|seiten?|صفحة|صفحات"),
        "words" to pattern("words?|wörter|wörtern|vokabeln?|كلمة|كلمات"),
        "times" to pattern("times?|mal|مرة|مرات")
    )

    private fun value(text: String) = text.toIntOrNull() ?: words.getValue(text.lowercase())

    /** The amount and unit, or null if the sentence names none. */
    fun find(sentence: String): Pair<Int, String>? {
        if (half.containsMatchIn(sentence)) return 30 to "minutes"
        // "1 hour and 30 minutes" adds up to 90.
        val time = hours.findAll(sentence).sumOf { value(it.groupValues[1]) * 60 } +
            minutes.findAll(sentence).sumOf { value(it.groupValues[1]) }
        if (time > 0) return time to "minutes"
        others.forEach { (unit, pattern) ->
            pattern.find(sentence)?.let { return value(it.groupValues[1]) to unit }
        }
        return null
    }
}
