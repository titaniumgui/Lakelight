package io.github.lakelight.ui

import android.content.res.Resources
import androidx.annotation.PluralsRes
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import io.github.lakelight.R
import io.github.lakelight.backup.BadBackup
import io.github.lakelight.future.Outlook
import io.github.lakelight.log.ENTRIES
import io.github.lakelight.log.OTHER
import io.github.lakelight.log.Period
import io.github.lakelight.sound.Ambience
import io.github.lakelight.trophy.Trophy

/*
 * Text that depends on a number or a value from the rules. The rules themselves stay free of
 * wording, so every sentence shown comes from the resources of the chosen language.
 */

/**
 * For words you typed or said: the direction follows the text itself, so a German or English
 * sentence keeps its full stop at the right end on an Arabic screen.
 */
@Composable
fun ownWords(): TextStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Content)

/** The resources in the app's current language. The screen is rebuilt when it changes. */
@Composable
fun words(): Resources = LocalContext.current.resources

/** A counted phrase. Numbers are passed as text so digits look the same everywhere. */
fun Resources.count(@PluralsRes id: Int, number: Int): String = getQuantityString(id, number, number.toString())

/** Built-in units are translated; a unit you typed yourself is shown as typed. */
fun Resources.unitName(unit: String): String = when (unit) {
    "minutes" -> getString(R.string.unit_minutes)
    "pages" -> getString(R.string.unit_pages)
    "words" -> getString(R.string.unit_words)
    "times" -> getString(R.string.unit_times)
    ENTRIES -> getString(R.string.unit_entries)
    else -> unit
}

fun Resources.amountText(value: Long, unit: String): String {
    val plural = when (unit) {
        "minutes" -> R.plurals.minutes
        "pages" -> R.plurals.pages
        "words" -> R.plurals.words
        "times" -> R.plurals.times
        ENTRIES -> R.plurals.entries
        else -> return getString(R.string.amount_custom, value.toString(), unit)
    }
    // The quantity only picks the wording, so very large totals can safely be capped.
    return getQuantityString(plural, value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), value.toString())
}

fun Resources.sliceName(name: String): String = if (name == OTHER) getString(R.string.other) else name

/** "This week", "1 week ago", "5 weeks ago". */
fun Resources.weekName(index: Int, count: Int): String {
    val ago = count - 1 - index
    return if (ago == 0) getString(R.string.week_ago_this) else count(R.plurals.weeks_ago, ago)
}

fun Resources.periodName(period: Period): String = getString(
    when (period) {
        Period.WEEK -> R.string.week
        Period.MONTH -> R.string.month
        Period.YEAR -> R.string.year
    }
)

fun Resources.soundName(sound: Ambience): String = getString(
    when (sound) {
        Ambience.HOME -> R.string.a_home
        Ambience.WORKSHOP -> R.string.a_workshop
        Ambience.GARDEN -> R.string.a_garden
        Ambience.SNOW_GLOBE -> R.string.a_snow
        Ambience.LIBRARY -> R.string.a_library
        Ambience.ART_STUDIO -> R.string.a_art
        Ambience.MUSIC_ROOM -> R.string.a_music
        Ambience.TRAIL -> R.string.a_trail
        Ambience.KITCHEN -> R.string.a_kitchen
        Ambience.OBSERVATORY -> R.string.a_observatory
        Ambience.DEEP_SEA -> R.string.a_sea
        Ambience.VOYAGE -> R.string.a_voyage
        Ambience.CLOCKWORK -> R.string.a_clockwork
    }
)

fun Resources.trophyTitle(trophy: Trophy): String = getString(
    when (trophy) {
        Trophy.FIRST_STEP -> R.string.t_first_step
        Trophy.COLLECTOR -> R.string.t_collector
        Trophy.TRAILBLAZER -> R.string.t_trailblazer
        Trophy.HALFWAY -> R.string.t_halfway
        Trophy.FINISHER -> R.string.t_finisher
        Trophy.WARMING_UP -> R.string.t_warming
        Trophy.FIVE_WEEKS -> R.string.t_five
        Trophy.UNSTOPPABLE -> R.string.t_unstoppable
        Trophy.COMEBACK -> R.string.t_comeback
        Trophy.OUT_LOUD -> R.string.t_out_loud
        Trophy.WISE_WORDS -> R.string.t_wise
    }
)

fun Resources.trophyHow(trophy: Trophy): String = getString(
    when (trophy) {
        Trophy.FIRST_STEP -> R.string.t_first_step_how
        Trophy.COLLECTOR -> R.string.t_collector_how
        Trophy.TRAILBLAZER -> R.string.t_trailblazer_how
        Trophy.HALFWAY -> R.string.t_halfway_how
        Trophy.FINISHER -> R.string.t_finisher_how
        Trophy.WARMING_UP -> R.string.t_warming_how
        Trophy.FIVE_WEEKS -> R.string.t_five_how
        Trophy.UNSTOPPABLE -> R.string.t_unstoppable_how
        Trophy.COMEBACK -> R.string.t_comeback_how
        Trophy.OUT_LOUD -> R.string.t_out_loud_how
        Trophy.WISE_WORDS -> R.string.t_wise_how
    }
)

fun Resources.outlookMessage(outlook: Outlook): String {
    val window = outlook.windowWeeks.toString()
    return when (outlook.status) {
        Outlook.Status.NO_MILESTONES -> getString(R.string.outlook_no_milestones)
        Outlook.Status.ALL_DONE -> getString(R.string.outlook_all_done)
        Outlook.Status.OVERDUE -> getString(R.string.outlook_overdue)
        Outlook.Status.TOO_NEW -> getString(R.string.outlook_too_new)
        Outlook.Status.NO_RECENT -> getString(R.string.outlook_no_recent, window)
        Outlook.Status.PACE, Outlook.Status.ON_TRACK, Outlook.Status.LATE -> {
            val pace = getString(R.string.outlook_pace, window, outlook.weeksLeft.toString())
            when (outlook.status) {
                Outlook.Status.ON_TRACK -> "$pace ${getString(R.string.outlook_on_track)}"
                Outlook.Status.LATE -> "$pace ${getString(R.string.outlook_late)}"
                else -> pace
            }
        }
    }
}

fun Resources.backupProblem(reason: BadBackup.Reason): String = getString(
    when (reason) {
        BadBackup.Reason.WRONG_PASSWORD -> R.string.bad_wrong_password
        BadBackup.Reason.TOO_LARGE -> R.string.bad_too_large
        BadBackup.Reason.FILE_TOO_LARGE -> R.string.bad_file_too_large
        BadBackup.Reason.NOT_A_BACKUP -> R.string.bad_not_backup
        BadBackup.Reason.NEWER_VERSION -> R.string.bad_newer
        BadBackup.Reason.DAMAGED -> R.string.bad_damaged
    }
)
