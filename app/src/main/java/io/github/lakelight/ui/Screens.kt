package io.github.lakelight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lakelight.data.Goal
import io.github.lakelight.data.LogEntry
import io.github.lakelight.log.Period
import io.github.lakelight.log.amountText
import io.github.lakelight.log.range
import io.github.lakelight.log.total
import io.github.lakelight.log.units
import io.github.lakelight.log.within
import androidx.compose.material3.Button
import io.github.lakelight.data.Milestone
import io.github.lakelight.data.Note
import io.github.lakelight.streak.Streak
import io.github.lakelight.trophy.Trophy
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import io.github.lakelight.future.Outlook
import io.github.lakelight.future.outlook

/** The seven days, Monday first, of the week holding today. */
fun currentWeek(today: LocalDate = LocalDate.now()): List<LocalDate> {
    val monday = today.with(DayOfWeek.MONDAY)
    return (0L..6L).map { monday.plusDays(it) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    goals: List<Goal>,
    milestones: List<Milestone>,
    practised: Map<Long, Set<Long>>,
    streaks: Map<Long, Streak>,
    contentPadding: PaddingValues,
    open: (Goal) -> Unit,
    newGoal: () -> Unit,
    trophiesEarned: Int,
    openTrophies: () -> Unit,
    openSound: () -> Unit,
    openBackup: () -> Unit,
    logs: List<LogEntry>,
    logProgress: (Goal) -> Unit,
    openStats: () -> Unit,
    bigPicture: String,
    bigDay: Long,
    bigOutlook: Outlook,
    editBigPicture: () -> Unit
) {
    val week = currentWeek().map { it.toEpochDay() }
    LazyColumn(
        Modifier.fillMaxSize().background(Night),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp)) {
                Text("Lakelight", color = Cream, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (goals.isEmpty()) "Start your first world below." else "Your worlds. Pick one up where you left off.",
                    color = Color(0xFFD9D0F5)
                )
                // Wraps onto a second line on narrow screens or with large text.
                FlowRow(
                    Modifier.padding(top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val colors = ButtonDefaults.outlinedButtonColors(contentColor = Glow)
                    if (goals.isNotEmpty()) {
                        OutlinedButton(openStats, Modifier.height(48.dp), colors = colors) {
                            Text("Stats", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(openTrophies, Modifier.height(48.dp), colors = colors) {
                            Star(Color(0xFFF2A91E), 22.dp)
                            Text("  Trophies: $trophiesEarned of ${Trophy.entries.size}", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(openSound, Modifier.height(48.dp), colors = colors) {
                        Text("Sound", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(openBackup, Modifier.height(48.dp), colors = colors) {
                        Text("Backup", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        if (goals.isNotEmpty()) {
            item {
                FutureCard(
                    heading = "My big picture",
                    invitation = "What is all of this adding up to for you?",
                    text = bigPicture,
                    targetDay = bigDay,
                    outlook = bigOutlook,
                    detail = "${bigOutlook.reached} of ${bigOutlook.total} milestones reached across ${goals.size} ${if (goals.size == 1) "goal" else "goals"}.",
                    card = Color(0xFFFFFAF0),
                    ink = Color(0xFF2A2140),
                    accent = Color(0xFF4A3A8C),
                    edit = editBigPicture
                )
            }
        }
        items(goals, key = { it.id }) { goal ->
            val world = World.of(goal.world)
            val own = milestones.filter { it.goalId == goal.id }
            val done = own.count { it.doneAt != null }
            val days = week.count { it in practised[goal.id].orEmpty() }
            Card(
                onClick = { open(goal) },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = world.card, contentColor = world.ink)
            ) {
                world.Scene(Modifier.fillMaxWidth().height(110.dp))
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(goal.name, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    LinearProgressIndicator(
                        progress = { if (own.isEmpty()) 0f else done.toFloat() / own.size },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = world.accent,
                        trackColor = Color(0x1A000000),
                        drawStopIndicator = {}
                    )
                    val next = own.firstOrNull { it.doneAt == null }?.title
                    Text(
                        when {
                            next != null -> "Next: $next"
                            own.isEmpty() -> "Add your first milestone"
                            else -> "All milestones reached"
                        },
                        fontSize = 14.sp
                    )
                    Text(
                        // Past the target, "4 of 3" reads oddly.
                        if (days > goal.weeklyTarget) "$days practice days this week, target ${goal.weeklyTarget}"
                        else "$days of ${goal.weeklyTarget} practice days this week",
                        fontSize = 13.sp, fontWeight = FontWeight.Bold
                    )
                    val todays = logs.count { it.goalId == goal.id && it.epochDay == LocalDate.now().toEpochDay() }
                    OutlinedButton(
                        { logProgress(goal) }, Modifier.fillMaxWidth().height(48.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = world.ink)
                    ) {
                        Text(
                            if (todays == 0) "+ Log today's progress" else "+ Log more ($todays today)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                    streaks[goal.id]?.let {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Flame(it.weeks > 0, 20.dp)
                            Text(streakLabel(it), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            OutlinedButton(
                onClick = newGoal,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(56.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Cream)
            ) { Text("+ New goal", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun GoalScreen(
    goal: Goal,
    milestones: List<Milestone>,
    notes: List<Note>,
    practised: Set<Long>,
    streak: Streak?,
    contentPadding: PaddingValues,
    back: () -> Unit,
    editGoal: () -> Unit,
    togglePractice: (Long, Boolean) -> Unit,
    toggleMilestone: (Milestone) -> Unit,
    editMilestone: (Milestone?) -> Unit,
    editNote: (Note?) -> Unit,
    play: (String) -> Unit,
    logs: List<LogEntry>,
    logProgress: () -> Unit,
    editLog: (LogEntry) -> Unit,
    openStats: () -> Unit,
    editFuture: () -> Unit
) {
    val world = World.of(goal.world)
    val today = LocalDate.now()
    var showLastWeek by rememberSaveable(goal.id) { mutableStateOf(false) }
    LazyColumn(
        Modifier.fillMaxSize().background(world.background),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box {
                world.Scene(Modifier.fillMaxWidth().height(170.dp))
                Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    val colors = ButtonDefaults.textButtonColors(containerColor = world.card, contentColor = world.ink)
                    TextButton(back, colors = colors) { Text("Back", fontWeight = FontWeight.Bold) }
                    TextButton(editGoal, colors = colors) { Text("Edit goal", fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(goal.name, color = world.ink, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 34.sp)
                Text("${world.label} world", color = world.ink, fontSize = 13.sp)
            }
        }

        streak?.let { item { StreakCard(it, world) } }

        item { Heading("Today's progress", world) }
        val todays = logs.filter { it.epochDay == today.toEpochDay() }
        items(todays, key = { "l${it.id}" }) { entry ->
            Box(Modifier.padding(horizontal = 20.dp)) {
                LogRow(entry, "Today", world.card, world.ink) { editLog(entry) }
            }
        }
        item {
            val week = logs.within(range(Period.WEEK, 0, today))
            val unit = logs.units().first()
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(
                    logProgress, Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = world.accent, contentColor = Color.White)
                ) { Text("+ Log progress", fontWeight = FontWeight.Bold) }
                Text("This week: ${amountText(week.total(unit), unit)}", color = world.ink, fontWeight = FontWeight.Bold)
                OutlinedButton(
                    openStats, Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = world.ink)
                ) { Text("See stats and charts", fontWeight = FontWeight.Bold) }
            }
        }

        item { Heading("This week", world) }
        item {
            val week = currentWeek(today)
            val lastWeek = week.map { it.minusWeeks(1) }
            Column(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth()
                    .background(world.card, RoundedCornerShape(20.dp)).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DayRow(week, today, practised, world, togglePractice)
                val count = week.count { it.toEpochDay() in practised }
                Text(
                    if (count >= goal.weeklyTarget) "Target reached for this week." else "$count of ${goal.weeklyTarget} practice days. Tap a day to mark it.",
                    color = world.ink, fontSize = 13.sp
                )
                TextButton(
                    { showLastWeek = !showLastWeek },
                    colors = ButtonDefaults.textButtonColors(contentColor = world.ink)
                ) { Text(if (showLastWeek) "Hide last week" else "Forgot a day? Show last week", fontWeight = FontWeight.Bold) }
                if (showLastWeek) {
                    DayRow(lastWeek, today, practised, world, togglePractice)
                    val earlier = lastWeek.count { it.toEpochDay() in practised }
                    Text("Last week: $earlier practice days.", color = world.ink, fontSize = 13.sp)
                }
            }
        }

        item { Heading("Milestones", world) }
        itemsIndexed(milestones, key = { _, it -> "m${it.id}" }) { index, milestone ->
            val done = milestone.doneAt != null
            // The gentle left and right sway turns the list into a winding path.
            val sway = listOf(0, 24, 40, 24)[index % 4]
            Row(
                Modifier.fillMaxWidth().padding(start = (20 + sway).dp, end = (60 - sway).dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape)
                        .background(if (done) world.accent else world.card)
                        .border(4.dp, world.accent, CircleShape)
                        .clickable { toggleMilestone(milestone) }
                        .semantics { contentDescription = (if (done) "Mark not reached: " else "Mark reached: ") + milestone.title },
                    contentAlignment = Alignment.Center
                ) {
                    if (done) Text("✓", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(world.card)
                        .clickable { editMilestone(milestone) }.padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(milestone.title, color = world.ink, fontWeight = FontWeight.Bold)
                    Text(if (done) "Reached" else "Tap to edit", color = world.ink, fontSize = 12.sp)
                    milestone.audioFile?.let { PlayButton(world.ink) { play(it) } }
                }
            }
        }
        item { AddButton("+ Add a milestone", world) { editMilestone(null) } }

        item { Heading("Where this leads", world) }
        item {
            val reachedDays = milestones.mapNotNull { milestone ->
                milestone.doneAt?.let { Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay() }
            }
            val road = outlook(
                reachedDays, milestones.size,
                Instant.ofEpochMilli(goal.createdAt).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay(),
                goal.futureDay.takeIf { it != 0L }, today
            )
            val next = milestones.firstOrNull { it.doneAt == null }?.title
            FutureCard(
                heading = "Future goal",
                invitation = "What are these milestones leading to?",
                text = goal.future,
                targetDay = goal.futureDay,
                outlook = road,
                detail = "${road.reached} of ${road.total} milestones reached." + (next?.let { " Next: $it" } ?: ""),
                card = world.card,
                ink = world.ink,
                accent = world.accent,
                edit = editFuture
            )
        }

        item { Heading("Notes and hints", world) }
        items(notes, key = { "n${it.id}" }) { note ->
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 18.dp))
                    .background(if (note.isHint) Color(0xFFFFE48A) else Color(0xFFFFD3C4))
                    .clickable { editNote(note) }.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val ink = Color(0xFF33280F)
                Text(if (note.isHint) "Hint" else "Note", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(note.text, color = ink)
                note.audioFile?.let { PlayButton(ink) { play(it) } }
            }
        }
        item {
            AddButton("+ Add a note or hint", world) { editNote(null) }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun DayRow(
    week: List<LocalDate>,
    today: LocalDate,
    practised: Set<Long>,
    world: World,
    toggle: (Long, Boolean) -> Unit
) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
    week.forEach { date ->
        val day = date.toEpochDay()
        val on = day in practised
        val future = date.isAfter(today)
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (on) world.accent else Color.Transparent)
                .border(2.dp, if (future) world.accent.copy(alpha = 0.3f) else world.accent, CircleShape)
                .clickable(enabled = !future) { toggle(day, !on) }
                .semantics { contentDescription = "$date ${if (on) "practised" else "not practised"}" },
            contentAlignment = Alignment.Center
        ) {
            Text(date.dayOfWeek.name.take(1), color = if (on) Color.White else world.ink, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Heading(text: String, world: World) =
    Text(text, Modifier.padding(start = 20.dp, top = 8.dp), color = world.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)

@Composable
private fun AddButton(label: String, world: World, action: () -> Unit) =
    OutlinedButton(
        onClick = action,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(48.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = world.ink)
    ) { Text(label, fontWeight = FontWeight.Bold) }

@Composable
private fun PlayButton(color: Color, play: () -> Unit) =
    TextButton(play, contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.textButtonColors(contentColor = color)) {
        Text("▶ Play voice clip", fontWeight = FontWeight.Bold)
    }
