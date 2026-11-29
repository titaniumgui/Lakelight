package io.github.lakelight.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.Records
import io.github.lakelight.charts.averageSince
import io.github.lakelight.charts.countPerWeek
import io.github.lakelight.charts.recentWeeks
import io.github.lakelight.charts.runningTotal
import io.github.lakelight.charts.weekName
import io.github.lakelight.data.Goal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private val Paper = Color(0xFFFFFAF0)
private val Ink = Color(0xFF2A2140)
private val Plum = Color(0xFF4A3A8C)
private val Rest = Color(0xFFC9C4B6)
private val Baseline = Color(0xFF8A8578)

/** Checked to stay distinct for colour-blind readers; legends also name every slice. */
val sliceColors = listOf(Color(0xFF2A78D6), Color(0xFFEB6834), Color(0xFF1BAF7A), Color(0xFFEDA100))
val otherColor = Color(0xFF8A8578)

private const val SHORT = 8
private const val LONG = 12

@Composable
fun ChartPanel(title: String? = null, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.padding(horizontal = 20.dp).fillMaxWidth().background(Paper, RoundedCornerShape(22.dp)).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp)
) {
    title?.let { Text(it, color = Ink, fontWeight = FontWeight.Bold) }
    content()
}

@Composable
private fun Tiles(values: List<Pair<String, String>>) = Row(
    Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)
) {
    values.forEach { (value, label) ->
        Column(
            Modifier.weight(1f).background(Paper, RoundedCornerShape(16.dp)).padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, color = Ink, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(label, color = Ink, fontSize = 12.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Key(color: Color, text: String) = Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(14.dp).background(color, RoundedCornerShape(4.dp)))
    Spacer(Modifier.width(8.dp))
    Text(text, color = Ink, fontSize = 13.sp)
}

/** A ring of [values], with a small gap between neighbours. */
@Composable
fun Donut(values: List<Long>, colors: List<Color>, description: String, modifier: Modifier = Modifier) {
    Canvas(modifier.size(150.dp).semantics { contentDescription = description }) {
        val width = 30.dp.toPx()
        val sum = values.sum().coerceAtLeast(1)
        var angle = -90f
        val several = values.count { it > 0 } > 1
        values.forEachIndexed { index, value ->
            if (value <= 0) return@forEachIndexed
            val sweep = value * 360f / sum
            val gap = if (several) 1.5f else 0f
            drawArc(
                colors[index], angle + gap / 2, (sweep - gap).coerceAtLeast(0.5f), false,
                topLeft = Offset(width / 2, width / 2),
                size = Size(size.width - width, size.height - width),
                style = Stroke(width)
            )
            angle += sweep
        }
    }
}

/**
 * Bars for a run of weeks. Tapping one shows its value, and "Show numbers" lists them all.
 * [target], if given, is drawn as a dashed line.
 */
@Composable
private fun WeekBars(values: List<Int>, color: Color, unit: (Int) -> String, ceiling: Int, target: Int? = null) {
    var picked by remember { mutableIntStateOf(values.lastIndex) }
    var numbers by remember { mutableStateOf(false) }
    val top = maxOf(ceiling, values.maxOrNull() ?: 0, target ?: 0, 1)
    val chosen = picked.coerceIn(0, values.lastIndex)

    Text("${weekName(chosen, values.size)}: ${unit(values[chosen])}", color = Ink, fontSize = 13.sp)
    Box(Modifier.fillMaxWidth().height(120.dp)) {
        Row(Modifier.fillMaxWidth().fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            values.forEachIndexed { index, value ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable { picked = index }
                        .semantics { contentDescription = "${weekName(index, values.size)}: ${unit(value)}" },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val share = if (value == 0) 0.01f else value.toFloat() / top
                    Box(
                        Modifier.fillMaxWidth(0.7f).fillMaxHeight(share).background(
                            color.copy(alpha = if (index == chosen) 1f else 0.65f),
                            RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                        )
                    )
                }
            }
        }
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            drawLine(Baseline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            target?.let {
                val y = size.height * (1f - it.toFloat() / top)
                drawLine(Ink, Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f)))
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(weekName(0, values.size), color = Ink, fontSize = 12.sp)
        Text("This week", color = Ink, fontSize = 12.sp)
    }
    target?.let { Text("Dashed line: your target of $it days a week", color = Ink, fontSize = 12.sp) }
    TextButton({ numbers = !numbers }, colors = ButtonDefaults.textButtonColors(contentColor = Plum)) {
        Text(if (numbers) "Hide numbers" else "Show numbers", fontWeight = FontWeight.Bold)
    }
    if (numbers) values.forEachIndexed { index, value ->
        Text("${weekName(index, values.size)}: ${unit(value)}", color = Ink, fontSize = 13.sp)
    }
}

@Composable
private fun TotalLine(values: List<Int>, color: Color) {
    val top = maxOf(values.lastOrNull() ?: 0, 1)
    Canvas(
        Modifier.fillMaxWidth().height(90.dp)
            .semantics { contentDescription = "Milestones reached by week: ${values.joinToString()}" }
    ) {
        val inset = 6.dp.toPx()
        fun point(index: Int) = Offset(
            inset + (size.width - 2 * inset) * index / (values.size - 1).coerceAtLeast(1),
            size.height - inset - (size.height - 2 * inset) * values[index] / top
        )
        drawLine(Baseline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        val path = Path()
        values.indices.forEach {
            val p = point(it)
            if (it == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, color, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, 5.dp.toPx(), point(values.lastIndex))
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("${weekName(0, values.size)}: ${values.first()}", color = Ink, fontSize = 12.sp)
        Text("Now: ${values.last()}", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MilestoneRing(reached: Int, total: Int, color: Color) {
    if (total == 0) {
        Text("No milestones yet.", color = Ink)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Donut(listOf(reached.toLong(), (total - reached).toLong()), listOf(color, Rest), "$reached of $total milestones reached")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Key(color, "Reached: $reached")
            Key(Rest, "To go: ${total - reached}")
        }
    }
}

private fun days(count: Int) = "$count ${if (count == 1) "day" else "days"}"
private fun weeksText(count: Int) = "$count ${if (count == 1) "week" else "weeks"}"

/** Practice, streak and milestone charts for one goal. */
fun LazyListScope.goalCharts(goal: Goal, records: Records, today: LocalDate) {
    val short = recentWeeks(SHORT, today)
    val long = recentWeeks(LONG, today)
    val practised = records.practisedDays()[goal.id].orEmpty()
    val reachedDays = records.reachedDays(goal.id)
    val total = records.milestones.count { it.goalId == goal.id }
    val perWeek = countPerWeek(practised, short)
    val runs = records.streakByWeek(goal, today)
    val streak = records.streaks(today)[goal.id]
    val accent = World.of(goal.world).accent
    // From when the goal was made, or earlier if days were filled in afterwards.
    val created = Instant.ofEpochMilli(goal.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()
    val average = averageSince(perWeek, short, (practised + created).min())

    item {
        Tiles(
            listOf(
                "${streak?.weeks ?: 0}" to "week streak now",
                "${streak?.best ?: 0}" to "best streak",
                "%.1f".format(average) to "days a week on average"
            )
        )
    }
    item {
        ChartPanel("Practice days per week") {
            WeekBars(perWeek, accent, ::days, ceiling = 7, target = goal.weeklyTarget)
        }
    }
    item {
        ChartPanel("Streak length") {
            Text("How long your run was at the end of each week", color = Ink, fontSize = 13.sp)
            WeekBars(long.map { runs[it] ?: 0 }, Color(0xFFC2490F), ::weeksText, ceiling = 4)
        }
    }
    item { ChartPanel("Milestones") { MilestoneRing(reachedDays.size, total, accent) } }
    item { ChartPanel("Milestones reached over time") { TotalLine(runningTotal(reachedDays, long), accent) } }
}

/** The same, across every goal. */
fun LazyListScope.allCharts(records: Records, today: LocalDate) {
    val short = recentWeeks(SHORT, today)
    val practised = records.practisedDays()
    val perGoal = records.goals.map { it to countPerWeek(practised[it.id].orEmpty(), short) }
    val combined = List(SHORT) { week -> perGoal.sumOf { it.second[week] } }
    val reachedDays = records.goals.flatMap { records.reachedDays(it.id) }
    val total = records.milestones.size
    val streaks = records.streaks(today)

    item {
        Tiles(
            listOf(
                "${combined.sum()}" to "practice days, last $SHORT weeks",
                "${reachedDays.size}" to "milestones reached",
                "${streaks.values.maxOfOrNull { it.best } ?: 0}" to "week best streak"
            )
        )
    }
    item {
        ChartPanel("Where your practice went") {
            val sorted = perGoal.map { it.first.name to it.second.sum().toLong() }.filter { it.second > 0 }.sortedByDescending { it.second }
            if (sorted.isEmpty()) {
                Text("No practice days in the last $SHORT weeks.", color = Ink)
            } else {
                val shown = if (sorted.size <= 4) sorted else sorted.take(4) + ("Other" to sorted.drop(4).sumOf { it.second })
                val colors = shown.indices.map { if (it < 4) sliceColors[it] else otherColor }
                val sum = shown.sumOf { it.second }
                Donut(shown.map { it.second }, colors, shown.joinToString { "${it.first} ${it.second} days" }, Modifier.align(Alignment.CenterHorizontally))
                shown.forEachIndexed { index, (name, value) ->
                    Key(colors[index], "$name: ${days(value.toInt())} (${(value * 100 + sum / 2) / sum}%)")
                }
            }
        }
    }
    item { ChartPanel("All milestones") { MilestoneRing(reachedDays.size, total, Plum) } }
    item {
        ChartPanel("Consistency map") {
            Text("Days practised each week. Darker means more. Oldest on the left.", color = Ink, fontSize = 13.sp)
            perGoal.forEach { (goal, counts) ->
                Text(goal.name, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    counts.forEach { count ->
                        val shade = when (count) {
                            0 -> Color(0xFFEFEBE0)
                            1 -> Plum.copy(alpha = 0.18f)
                            2 -> Plum.copy(alpha = 0.32f)
                            3 -> Plum.copy(alpha = 0.75f)
                            4 -> Plum.copy(alpha = 0.88f)
                            else -> Plum
                        }
                        Box(Modifier.weight(1f).height(30.dp).background(shade, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                            Text("$count", color = if (count >= 3) Color.White else Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    item { ChartPanel("Practice days per week, all goals") { WeekBars(combined, Plum, ::days, ceiling = 4) } }
    item {
        ChartPanel("Milestones by goal") {
            records.goals.forEach { goal ->
                val own = records.milestones.filter { it.goalId == goal.id }
                val reached = own.count { it.doneAt != null }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(goal.name, Modifier.weight(1f), color = Ink, fontSize = 13.sp)
                    Text("$reached of ${own.size}", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.fillMaxWidth().height(10.dp).background(Color(0xFFE6E0F5), RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))) {
                    val share = if (own.isEmpty()) 0f else reached.toFloat() / own.size
                    Box(Modifier.fillMaxWidth(share).fillMaxHeight().background(Plum, RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp)))
                }
            }
        }
    }
    item {
        ChartPanel("Milestones reached over time") { TotalLine(runningTotal(reachedDays, recentWeeks(LONG, today)), Plum) }
    }
}
