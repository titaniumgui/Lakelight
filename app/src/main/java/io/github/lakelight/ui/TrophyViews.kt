package io.github.lakelight.ui

import io.github.lakelight.R
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.lakelight.data.Goal
import io.github.lakelight.data.Milestone
import io.github.lakelight.trophy.Trophy
import kotlin.random.Random

private val Gold = Color(0xFFF2A91E)
private val Plum = Color(0xFF4A3A8C)
private val Ink = Color(0xFF2A2140)

private val starPath by lazy {
    PathParser().parsePathString("M12 2l2.900 6l6.600 .900l-4.800 4.600l1.200 6.500L12 16.900L6.100 20l1.200-6.500L2.500 8.900L9.100 8z").toPath()
}

@Composable
fun Star(color: Color, size: Dp, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, pivot = Offset.Zero) { drawPath(starPath, color) }
    }
}

/** Shown when something is earned: a milestone, one or more trophies, or both. */
data class Celebration(val milestone: String?, val reward: String, val trophies: List<Trophy>)

@Composable
fun CelebrationDialog(celebration: Celebration, dismiss: () -> Unit) {
    val pop = remember(celebration) { Animatable(0.3f) }
    val fall = remember(celebration) { Animatable(0f) }
    LaunchedEffect(celebration) { pop.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
    LaunchedEffect(celebration) { fall.animateTo(1f, tween(1600)) }
    val res = words()
    val confetti = remember(celebration) { List(40) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextInt(4)) } }

    Dialog(onDismissRequest = dismiss) {
        Box(Modifier.background(Color(0xFFFFFAF0), RoundedCornerShape(30.dp))) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Star(Gold, 110.dp, Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value })
                Text(
                    res.getString(if (celebration.milestone != null) R.string.milestone_reached else R.string.trophy_earned),
                    color = Ink, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold
                )
                celebration.milestone?.let { Text(it, color = Ink, textAlign = TextAlign.Center) }
                if (celebration.reward.isNotEmpty()) {
                    Text(res.getString(R.string.your_reward, celebration.reward), color = Ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
                celebration.trophies.forEach {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Star(Plum, 24.dp)
                        Text(res.getString(R.string.new_trophy, res.trophyTitle(it)), color = Plum, fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    dismiss, Modifier.fillMaxWidth().height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Plum)
                ) { Text(res.getString(R.string.keep_going), fontWeight = FontWeight.Bold) }
            }
            Canvas(Modifier.matchParentSize()) {
                if (fall.value < 1f) {
                    val colors = listOf(Gold, Plum, Color(0xFFE8705F), Color(0xFF2E7D6B))
                    confetti.forEach { (x, delay, color) ->
                        val y = (fall.value * 1.8f - delay * 0.8f) * size.height
                        if (y in 0f..size.height) {
                            drawRect(colors[color], Offset(x * size.width, y), Size(6.dp.toPx(), 10.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrophyScreen(
    earned: Set<Trophy>,
    goals: List<Goal>,
    milestones: List<Milestone>,
    contentPadding: PaddingValues,
    back: () -> Unit
) {
    val res = words()
    LazyColumn(
        Modifier.fillMaxSize().background(Night),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) {
                TextButton(back, colors = ButtonDefaults.textButtonColors(contentColor = Glow)) {
                    Text(res.getString(R.string.back), fontWeight = FontWeight.Bold)
                }
                Text(res.getString(R.string.trophy_cabinet), color = Cream, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text(res.getString(R.string.earned_count, earned.size.toString(), Trophy.entries.size.toString()), color = Color(0xFFD9D0F5))
            }
        }
        items(Trophy.entries.chunked(2)) { pair ->
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                pair.forEach { TrophyTile(it, it in earned, Modifier.weight(1f).fillMaxHeight()) }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        item {
            Text(
                res.getString(R.string.milestone_collection), Modifier.padding(start = 20.dp, top = 12.dp),
                color = Cream, fontSize = 20.sp, fontWeight = FontWeight.Bold
            )
        }
        items(goals, key = { it.id }) { goal ->
            val reached = milestones.filter { it.goalId == goal.id && it.doneAt != null }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    .background(World.of(goal.world).card, RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val ink = World.of(goal.world).ink
                Text(res.getString(R.string.goal_stars, goal.name, reached.size.toString()), color = ink, fontWeight = FontWeight.Bold)
                if (reached.isEmpty()) Text(res.getString(R.string.first_star), color = ink, fontSize = 13.sp)
                reached.forEach {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Star(Gold, 22.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(it.title, color = ink, fontSize = 13.sp)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun TrophyTile(trophy: Trophy, earned: Boolean, modifier: Modifier) {
    val res = words()
    val ink = if (earned) Ink else Color(0xFFE4DDFB)
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.background(if (earned) Color(0xFFFFFAF0) else Color(0xFF3A3066), shape)
            .border(2.dp, if (earned) Gold else Color(0xFF6A5DA8), shape).padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Star(if (earned) Gold else Color(0xFF7C70B5), 48.dp)
        Text(res.trophyTitle(trophy), color = ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(res.trophyHow(trophy), color = ink, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
        Text(res.getString(if (earned) R.string.earned else R.string.locked), color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}
