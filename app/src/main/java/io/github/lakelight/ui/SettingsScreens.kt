package io.github.lakelight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.R

private val Paper = Color(0xFFFFFAF0)
private val Ink = Color(0xFF2A2140)

/** The languages the app itself is translated into. */
private val appLanguages = listOf("en" to R.string.lang_en, "ar" to R.string.lang_ar)

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(22.dp)).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    content = content
)

/** A tappable panel that opens something. */
@Composable
private fun Row(title: String, note: String?, open: () -> Unit) = Column(
    Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(22.dp)).clickable(onClick = open).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
) {
    Text(title, color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
    note?.let { Text(it, color = Ink, fontSize = 13.sp) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(options: List<Pair<String, Int>>, selected: String, pick: (String) -> Unit) {
    val res = words()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (tag, label) -> FilterChip(tag == selected, { pick(tag) }, { Text(res.getString(label)) }) }
    }
}

@Composable
private fun Page(title: String, contentPadding: PaddingValues, back: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val res = words()
    Column(
        Modifier.fillMaxSize().background(Night).verticalScroll(rememberScrollState())
            .padding(contentPadding).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TextButton(back, colors = ButtonDefaults.textButtonColors(contentColor = Glow)) {
            Text(res.getString(R.string.back), fontWeight = FontWeight.Bold)
        }
        Text(title, color = Cream, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
        content()
    }
}

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    back: () -> Unit,
    appLanguage: String,
    setAppLanguage: (String) -> Unit,
    /** Names of the spoken languages, for the row's second line. */
    spokenNames: String,
    openLanguages: () -> Unit,
    online: Boolean,
    setOnline: (Boolean) -> Unit,
    openSound: () -> Unit,
    openBackup: () -> Unit,
    openBigPicture: () -> Unit,
    openAbout: () -> Unit
) {
    val res = words()
    Page(res.getString(R.string.settings), contentPadding, back) {
        Panel {
            Text(res.getString(R.string.app_language), color = Ink, fontWeight = FontWeight.Bold)
            Choices(appLanguages, appLanguage, setAppLanguage)
        }
        Row(res.getString(R.string.spoken_languages), spokenNames, openLanguages)
        Panel {
            // The whole line is the switch, so it is read out with its name.
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().toggleable(online, role = Role.Switch, onValueChange = setOnline),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(res.getString(R.string.online_title), Modifier.weight(1f), color = Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Switch(online, null)
            }
            Text(res.getString(R.string.online_note), color = Ink, fontSize = 13.sp)
        }
        Row(res.getString(R.string.sound_row), res.getString(R.string.sound_row_note), openSound)
        Row(res.getString(R.string.backup_row), res.getString(R.string.backup_row_note), openBackup)
        Row(res.getString(R.string.big_picture), res.getString(R.string.big_row_note), openBigPicture)
        Text(res.getString(R.string.goal_options_note), color = Cream, fontSize = 13.sp)
        Row(res.getString(R.string.about), null, openAbout)
    }
}

@Composable
fun AboutScreen(contentPadding: PaddingValues, back: () -> Unit, version: String, openLink: (String) -> Unit) {
    val res = words()
    Page(res.getString(R.string.about), contentPadding, back) {
        Panel {
            Text(res.getString(R.string.app_name), color = Ink, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
            Text(res.getString(R.string.about_what), color = Ink)
            Text(res.getString(R.string.version, version), color = Ink, fontSize = 13.sp)
        }
        Panel {
            Text(res.getString(R.string.developed_by), color = Ink, fontWeight = FontWeight.Bold)
            // Names are shown as their owners write them.
            Text("Abdelrahman Fathy", color = Ink)
            Text("Hassan Khallaf", color = Ink)
        }
        Panel {
            Text(res.getString(R.string.privacy), color = Ink, fontWeight = FontWeight.Bold)
            Text(res.getString(R.string.privacy_text), color = Ink)
        }
        Panel {
            Text(res.getString(R.string.license), color = Ink, fontWeight = FontWeight.Bold)
            Text("Copyright © 2026 Abdelrahman Fathy, Hassan Khallaf", color = Ink, fontSize = 13.sp)
            Text(res.getString(R.string.license_text), color = Ink, fontSize = 13.sp)
            OutlinedButton({ openLink("https://www.gnu.org/licenses/gpl-3.0.html") }, Modifier.fillMaxWidth()) {
                Text(res.getString(R.string.view_license))
            }
            OutlinedButton({ openLink("https://github.com/titaniumgui/Lakelight") }, Modifier.fillMaxWidth()) {
                Text(res.getString(R.string.source_code))
            }
        }
    }
}

/** The first welcome step. Picking a language takes effect straight away. */
@Composable
fun WelcomeScreen(appLanguage: String, setAppLanguage: (String) -> Unit, next: () -> Unit) {
    val res = words()
    Column(
        Modifier.fillMaxSize().background(Night).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        World.VOYAGE.Scene(Modifier.fillMaxWidth().height(150.dp))
        Text(
            res.getString(R.string.welcome_title), color = Cream, fontSize = 30.sp, lineHeight = 38.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
        )
        Text(res.getString(R.string.welcome_text), color = Cream, textAlign = TextAlign.Center)
        // In both languages, so it can be read before a choice is made.
        Text("Choose your language  ·  اختر لغتك", color = Glow, fontWeight = FontWeight.Bold)
        appLanguages.forEach { (tag, label) ->
            val chosen = tag == appLanguage
            OutlinedButton(
                { setAppLanguage(tag) },
                Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (chosen) Glow else Color.Transparent,
                    contentColor = if (chosen) NightBar else Cream
                )
            ) { Text(res.getString(label), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
        }
        Panel {
            listOf(R.string.welcome_1, R.string.welcome_2, R.string.welcome_3).forEach {
                Text("★  " + res.getString(it), color = Ink)
            }
        }
        Button(
            next, Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Ember)
        ) { Text(res.getString(R.string.continue_), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
    }
}
