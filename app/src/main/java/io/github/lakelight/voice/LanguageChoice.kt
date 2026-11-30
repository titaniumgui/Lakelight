package io.github.lakelight.voice

import java.util.Locale

/*
 * The rules about spoken languages, kept free of Android so they can be tested. A language is
 * identified by its tag, such as "en-US".
 */

/** What this phone can do with a language. */
enum class LanguageStatus { READY, DOWNLOADING, CAN_DOWNLOAD, CLIP_ONLY, UNKNOWN }

/** What the phone's recognizer reports. */
data class SpeechSupport(val installed: Set<String>, val pending: Set<String>, val downloadable: Set<String>) {
    val all: Set<String> get() = installed + pending + downloadable

    fun statusOf(tag: String): LanguageStatus = when (tag) {
        in installed -> LanguageStatus.READY
        in pending -> LanguageStatus.DOWNLOADING
        in downloadable -> LanguageStatus.CAN_DOWNLOAD
        else -> LanguageStatus.CLIP_ONLY
    }
}

private val validTag = Regex("[A-Za-z]{2,3}(-[A-Za-z0-9]{2,8}){0,3}")

fun isLanguageTag(tag: String) = validTag.matches(tag)

fun decodeLanguages(stored: String): List<String> = stored.split(',').filter(::isLanguageTag).distinct()

fun encodeLanguages(tags: List<String>) = tags.joinToString(",")

/** The recognizer's tag closest to [wanted]: the same tag, or else the same language. */
fun closestTag(wanted: String, available: Collection<String>): String? {
    val language = Locale.forLanguageTag(wanted).language
    return available.firstOrNull { it.equals(wanted, ignoreCase = true) }
        ?: available.firstOrNull { Locale.forLanguageTag(it).language == language }
}

/**
 * A starting choice before any has been made: the phone's own languages, then any already
 * downloaded. One the recognizer does not know is still listed, as its clips can be recorded.
 */
fun suggestedLanguages(phone: List<String>, support: SpeechSupport?): List<String> =
    (phone.filter(::isLanguageTag).map { closestTag(it, support?.all.orEmpty()) ?: it } + support?.installed.orEmpty().sorted())
        .distinct().ifEmpty { listOf("en-US") }

/** The list as shown: what is chosen, what the phone can transcribe, and everything else. */
data class LanguageGroups(val chosen: List<String>, val transcribable: List<String>, val recordingOnly: List<String>)

/**
 * Every language can be recorded, so all of [world] is offered. Where the recognizer knows a
 * language, only its own variants are listed; for the rest every country is.
 */
fun languageGroups(chosen: List<String>, support: SpeechSupport?, world: List<String>, name: (String) -> String): LanguageGroups {
    val known = support?.all.orEmpty()
    val installed = support?.installed.orEmpty()
    val covered = known.map { Locale.forLanguageTag(it).language }.toSet()
    return LanguageGroups(
        chosen,
        (known - chosen.toSet()).sortedWith(compareBy<String> { it !in installed }.thenBy(name)),
        world.distinct().filter { isLanguageTag(it) && it !in chosen && Locale.forLanguageTag(it).language !in covered }.sortedBy(name)
    )
}

/** Matches the name as shown, in English, or as its speakers write it, or the tag. */
fun matchesLanguage(tag: String, query: String, display: Locale): Boolean {
    val wanted = query.trim()
    val own = Locale.forLanguageTag(tag)
    return wanted.isEmpty() || tag.contains(wanted, ignoreCase = true) ||
        listOf(display, Locale.ENGLISH, own).any { languageName(tag, it).contains(wanted, ignoreCase = true) }
}

/** Every language and country this device can name, as "language-COUNTRY" tags. */
fun worldLanguages(locales: Array<Locale> = Locale.getAvailableLocales()): List<String> = locales
    .filter { it.language.length in 2..3 && it.country.length == 2 }
    .map { "${Locale.forLanguageTag(it.toLanguageTag()).language}-${it.country}" }
    .plus("ar-SA")
    .distinct()

/** "German (Germany)", written in the language of [display]. */
fun languageName(tag: String, display: Locale): String =
    Locale.forLanguageTag(tag).getDisplayName(display).replaceFirstChar { it.titlecase(display) }
