package io.github.lakelight.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.Records
import io.github.lakelight.data.Goal
import io.github.lakelight.data.LogEntry
import io.github.lakelight.log.ENTRIES
import io.github.lakelight.log.OTHER
import io.github.lakelight.log.Period
import io.github.lakelight.log.amountText
import io.github.lakelight.log.bars
import io.github.lakelight.log.range
import io.github.lakelight.log.slices
import io.github.lakelight.log.total
import io.github.lakelight.log.units
import io.github.lakelight.log.within
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val Paper = Color(0xFFFFFAF0)
private val Ink = Color(0xFF2A2140)
private val Plum = Color(0xFF4A3A8C)


private fun rangeLabel(period: Period, offset: Int, from: LocalDate, to: LocalDate): String {
    fun format(date: LocalDate, pattern: String) = date.format(DateTimeFormatter.ofPattern(pattern))
    return when (period) {
        Period.WEEK -> if (offset == 0) "This week" else "${format(from, "d MMM")} to ${format(to, "d MMM yyyy")}"
        Period.MONTH -> format(from, "MMMM yyyy")
        Period.YEAR -> format(from, "yyyy")
    }
}

/** Stats for one goal, or for all of them when [goal] is null. */
@Composable
fun StatsScreen(
    goal: Goal?,
    goals: List<Goal>,
    logs: List<LogEntry>,
    contentPadding: PaddingValues,
    back: () -> Unit,
    records: Records,
    edit: (LogEntry) -> Unit
) {
    // Which half is showing: the logged entries, or practice, streaks and milestones.
    var tab by rememberSaveable { mutableStateOf("log") }
    var periodName by rememberSaveable { mutableStateOf(Period.WEEK.name) }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var chosenUnit by rememberSaveable { mutableStateOf("") }
    var picked by rememberSaveable(periodName, offset, chosenUnit) { mutableIntStateOf(-1) }

    val period = Period.valueOf(periodName)
    val own = if (goal == null) logs else logs.filter { it.goalId == goal.id }
    val span = range(period, offset, LocalDate.now())
    val shown = own.within(span)
    val units = own.units()
    val unit = chosenUnit.takeIf { it in units } ?: units.first()
    val names = goals.associate { it.id to it.name }
    val slices = shown.slices(unit) { if (goal == null) names[it.goalId].orEmpty() else it.activity }
    val bars = shown.bars(unit, period, span)
    val total = shown.total(unit)

    LazyColumn(
        Modifier.fillMaxSize().background(Night),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) {
                TextButton(back, colors = ButtonDefaults.textButtonColors(contentColor = Glow)) {
                    Text("Back", fontWeight = FontWeight.Bold)
                }
                Text(goal?.name ?: "All goals", color = Cream, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                DarkChips(listOf("log" to "Logged", "progress" to "Streaks and milestones"), tab) { tab = it }
            }
        }
        if (tab == "progress") {
            val today = LocalDate.now()
            if (goal != null) goalCharts(goal, records, today) else allCharts(records, today)
            item { Spacer(Modifier.height(16.dp)) }
            return@LazyColumn
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DarkChips(Period.entries.map { it.name to it.label }, periodName) {
                    periodName = it
                    offset = 0
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val colors = ButtonDefaults.textButtonColors(contentColor = Glow, disabledContentColor = Color(0xFF6A5DA8))
                    TextButton({ offset-- }, colors = colors) { Text("‹ Earlier", fontWeight = FontWeight.Bold) }
                    Text(
                        rangeLabel(period, offset, span.first, span.second),
                        Modifier.weight(1f), color = Cream, fontWeight = FontWeight.Bold,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    TextButton({ offset++ }, enabled = offset < 0, colors = colors) { Text("Later ›", fontWeight = FontWeight.Bold) }
                }
                if (units.size > 1) DarkChips(units.map { it to it }, unit) { chosenUnit = it }
            }
        }
        item {
            ChartPanel {
                Text(amountText(total, unit), color = Ink, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
                val days = shown.map { it.epochDay }.distinct().size
                Text("${amountText(shown.size.toLong(), ENTRIES)} on $days ${if (days == 1) "day" else "days"}", color = Ink)
            }
        }
        if (total > 0) {
            item {
                ChartPanel {
                    Text(if (goal == null) "By goal" else "By activity", color = Ink, fontWeight = FontWeight.Bold)
                    val colors = slices.mapIndexed { index, slice ->
                        if (slice.name == OTHER) otherColor else sliceColors[index % sliceColors.size]
                    }
                    val sum = slices.sumOf { it.value }.coerceAtLeast(1)
                    val described = slices.joinToString { "${it.name} ${amountText(it.value, unit)}" }
                    Canvas(
                        Modifier.size(170.dp).align(Alignment.CenterHorizontally)
                            .semantics { contentDescription = described }
                    ) {
                        val width = 34.dp.toPx()
                        var angle = -90f
                        slices.forEachIndexed { index, slice ->
                            val sweep = slice.value * 360f / sum
                            // A small gap keeps neighbouring slices apart.
                            val gap = if (slices.size > 1) 1.5f else 0f
                            drawArc(
                                colors[index], angle + gap / 2, (sweep - gap).coerceAtLeast(0.5f), false,
                                topLeft = Offset(width / 2, width / 2),
                                size = Size(size.width - width, size.height - width),
                                style = Stroke(width)
                            )
                            angle += sweep
                        }
                    }
                    slices.forEachIndexed { index, slice ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(14.dp).background(colors[index], RoundedCornerShape(4.dp)))
                            Spacer(Modifier.width(8.dp))
                            Text(slice.name, Modifier.weight(1f), color = Ink)
                            Text(
                                "${amountText(slice.value, unit)}  ${(slice.value * 100 + sum / 2) / sum}%",
                                color = Ink, fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            item {
                ChartPanel {
                    Text(if (period == Period.YEAR) "Month by month" else "Day by day", color = Ink, fontWeight = FontWeight.Bold)
                    val labels = DateTimeFormatter.ofPattern(if (period == Period.YEAR) "MMMM" else "EEE d MMM")
                    val highest = bars.maxOf { it.second }.coerceAtLeast(1)
                    val selected = bars.getOrNull(picked)
                    Text(
                        if (selected != null) "${selected.first.format(labels)}: ${amountText(selected.second, unit)}"
                        else "Highest: ${amountText(highest, unit)}. Tap a bar for its value.",
                        color = Ink, fontSize = 13.sp
                    )
                    Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        bars.forEachIndexed { index, (date, value) ->
                            Box(
                                Modifier.weight(1f).fillMaxHeight().clickable { picked = index }
                                    .semantics { contentDescription = "${date.format(labels)}: ${amountText(value, unit)}" },
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                val share = if (value == 0L) 0.01f else (value.toFloat() / highest).coerceAtLeast(0.03f)
                                Box(
                                    Modifier.fillMaxWidth(0.75f).fillMaxHeight(share).background(
                                        if (index == picked) Color(0xFFB8400F) else Plum,
                                        RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                    )
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(bars.first().first.format(labels), color = Ink, fontSize = 12.sp)
                        Text(bars.last().first.format(labels), color = Ink, fontSize = 12.sp)
                    }
                }
            }
        }
        if (shown.isEmpty()) {
            item { ChartPanel { Text("Nothing logged in this period.", color = Ink) } }
        }
        items(shown.sortedWith(compareByDescending<LogEntry> { it.epochDay }.thenByDescending { it.createdAt }), key = { it.id }) {
            val who = if (goal == null) "${names[it.goalId].orEmpty()} · " else ""
            Box(Modifier.padding(horizontal = 20.dp)) {
                LogRow(it, "$who${dayLabel(it.epochDay)}", Paper, Ink) { edit(it) }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

/** One entry, as it appears in a list. */
@Composable
fun LogRow(entry: LogEntry, caption: String, background: Color, ink: Color, open: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().background(background, RoundedCornerShape(16.dp)).clickable(onClick = open).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.activity, color = ink, fontWeight = FontWeight.Bold)
            if (entry.note.isNotEmpty()) Text(entry.note, color = ink, fontSize = 13.sp)
            Text(caption + if (entry.audioFile != null) " · voice clip" else "", color = ink, fontSize = 12.sp)
        }
        if (entry.amount > 0) {
            Text(amountText(entry.amount.toLong(), entry.unit), color = ink, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun DarkChips(options: List<Pair<String, String>>, selected: String, pick: (String) -> Unit) =
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                value == selected, { pick(value) }, { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    labelColor = Cream, selectedContainerColor = Glow, selectedLabelColor = NightBar
                )
            )
        }
    }
