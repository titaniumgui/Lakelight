package io.github.lakelight.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.streak.Streak

// Drawn on a 24 x 24 sheet.
private val outer by lazy {
    PathParser().parsePathString("M12 1C13 6 20 8 20 15a8 8 0 0 1-16 0c0-4 2-6 4-8c0 2 1 3 2 3c1-3 0-6 2-9z").toPath()
}
private val inner by lazy {
    PathParser().parsePathString("M12 12c1 3 4 3 4 6.500a4 4 0 0 1-8 0c0-3 3-3.500 4-6.500z").toPath()
}

/** Burning while a streak is alive, grey when there is none. */
@Composable
fun Flame(alive: Boolean, size: Dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 24f, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(outer, if (alive) Color(0xFFE2571E) else Color(0xFF9A948A))
            drawPath(inner, if (alive) Color(0xFFFFC53D) else Color(0xFFD8D3C9))
        }
    }
}

fun streakLabel(streak: Streak) = when (streak.weeks) {
    0 -> "No streak yet"
    1 -> "1 week streak"
    else -> "${streak.weeks} week streak"
}

@Composable
fun StreakCard(streak: Streak, world: World) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .background(world.card, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Flame(streak.weeks > 0, 52.dp)
        Column {
            Text(streakLabel(streak), color = world.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                when {
                    streak.thisWeekCounted -> "This week is counted."
                    streak.weeks > 0 -> "Meet your target or reach a milestone to add this week."
                    else -> "Meet your target or reach a milestone to start one."
                },
                color = world.ink, fontSize = 13.sp
            )
            val next = streak.weeksToNextFreeze
            Text(
                "Freezes saved: ${streak.freezes}" +
                    if (next == null) "" else ". Next in $next ${if (next == 1) "week" else "weeks"}.",
                color = world.ink, fontSize = 13.sp
            )
            if (streak.best > streak.weeks) {
                Text("Best so far: ${streak.best} weeks", color = world.ink, fontSize = 13.sp)
            }
        }
    }
}
