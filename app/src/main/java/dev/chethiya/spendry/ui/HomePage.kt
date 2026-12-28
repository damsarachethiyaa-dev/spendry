package dev.chethiya.spendry.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chethiya.spendry.Model
import dev.chethiya.spendry.R
import dev.chethiya.spendry.Screen
import dev.chethiya.spendry.UiState
import dev.chethiya.spendry.logic.Left
import dev.chethiya.spendry.logic.Month
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.sqrt

@Composable
fun HomePage(state: UiState, model: Model) {
    val month = state.month
    var picked by remember(month.month) { mutableStateOf<Int?>(null) }
    val list = rememberLazyListState()
    LaunchedEffect(month.month) { list.scrollToItem(0) }
    // Only the picked day, or everything.
    val days = picked?.let { day -> month.byDay.filter { it.first.dayOfMonth == day } } ?: month.byDay

    LazyColumn(Modifier.fillMaxSize(), list, contentPadding = PaddingValues(bottom = 108.dp)) {
        item("top") {
            MonthTop(state, model) {
                GlyphButton(R.drawable.ic_ui_search, "Search") { model.open(Screen.Search) }
                GlyphButton(R.drawable.ic_ui_settings, "Settings") { model.open(Screen.Settings) }
            }
        }
        item("sum") { Sum(state, picked) }
        item("days") { Skyline(month, state.today, picked, { state.money(it) }) { picked = it } }
        if (month.entries.isEmpty()) item("none") {
            Empty(if (month.month == YearMonth.from(state.today)) "Nothing yet in ${monthName(month.month, state.today)}" else "Nothing in ${monthName(month.month, state.today)}", "Press the plus to add what you spent.")
        }
        for ((date, entries) in days) {
            item("day$date") {
                Row(Modifier.fillMaxWidth().padding(20.dp, 20.dp, 20.dp, 4.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                    Text(dayName(date, state.today), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = Quiet)
                    val spent = entries.filter { !it.income }.sumOf { it.amount }
                    if (entries.size > 1 && spent > 0) Text(state.money(spent), style = MaterialTheme.typography.titleSmall, color = Quiet)
                }
            }
            items(entries, { it.id }) { entry -> EntryLine(entry, state) { model.open(Screen.Edit(entry)) } }
        }
    }
}

/** The month with arrows, on all three main pages. */
@Composable
fun MonthTop(state: UiState, model: Model, actions: @Composable () -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(6.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
    val month = state.month.month
    GlyphButton(R.drawable.ic_ui_left, "Month before") { model.show(month.minusMonths(1)) }
    // Both arrows stand before the name. After it, a longer name would push the arrow away from under the finger.
    GlyphButton(R.drawable.ic_ui_right, "Next month", month < YearMonth.from(state.today).plusMonths(12)) { model.show(month.plusMonths(1)) }
    Text(monthName(month, state.today), Modifier.padding(start = 6.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
    Row(Modifier.weight(1f), Arrangement.End) { actions() }
}

@Composable
private fun Sum(state: UiState, picked: Int?) {
    val month = state.month
    val amount = if (picked == null) month.spent else month.days[picked - 1]
    Column(Modifier.fillMaxWidth().padding(20.dp, 10.dp, 20.dp, 0.dp)) {
        val text = state.money(amount)
        Text(text, style = MaterialTheme.typography.displayLarge.let { if (text.length > 13) it.copy(fontSize = 36.sp) else if (text.length > 10) it.copy(fontSize = 44.sp) else it }, maxLines = 1, overflow = TextOverflow.Ellipsis)
        val left = state.budget?.let { Left.of(it, month, state.today) }
        val (line, color) = when {
            picked != null -> "spent ${dayName(month.month.atDay(picked), state.today).let { if (it[0] in "TY" && !it.contains(' ')) it.lowercase() else "on $it" }}" to Quiet
            left == null -> (if (month.earned > 0) "spent, ${state.money(month.earned)} earned" else "spent") to Quiet
            left.amount < 0 -> "spent, ${state.money(-left.amount)} over your budget" to Over
            left.perDay > 0 -> "spent. ${state.money(left.amount)} left, that is ${state.money(left.perDay / 100 * 100)} a day" to Quiet
            else -> "spent, ${state.money(left.amount)} under your budget" to Quiet
        }
        Text(line, color = color)
    }
}

/** The month as a row of buildings: every day a bar. Tap one, or slide along them, to see what that day cost. */
@Composable
private fun Skyline(month: Month, today: LocalDate, picked: Int?, money: (Long) -> String, onPick: (Int?) -> Unit) {
    val touch = LocalHapticFeedback.current
    // The finger stays down while the picked day changes. If the day were a key of the touch handling, each new day would end the slide.
    val now by rememberUpdatedState(picked)
    val pick by rememberUpdatedState(onPick)
    val grow = remember(month.month) { Animatable(0f) }
    LaunchedEffect(month.month) { grow.animateTo(1f, tween(500, easing = Smooth)) }
    val count = month.days.size
    val top = (month.days.maxOrNull() ?: 0L).coerceAtLeast(1)
    val current = if (month.month == YearMonth.from(today)) today.dayOfMonth else null
    val words = "Spending by day. " + (month.days.withIndex().maxByOrNull { it.value }?.takeIf { it.value > 0 }?.let { "Most on day ${it.index + 1}: ${money(it.value)}" } ?: "Nothing spent")

    // A slide that starts within 30 dp of the edge means "back" to Android, so the bars keep a little away from it.
    Column(Modifier.fillMaxWidth().padding(32.dp, 22.dp, 32.dp, 4.dp)) {
        Canvas(
            // Phones can be set to a wider edge than that. This asks Android to leave the bars to the app there too.
            Modifier.fillMaxWidth().height(116.dp).systemGestureExclusion().semantics { contentDescription = words }.pointerInput(count) {
                fun day(x: Float) = (x / size.width * count).toInt().coerceIn(0, count - 1) + 1
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var last = now
                    fun choose(x: Float) {
                        val day = day(x)
                        if (day != last) {
                            last = day
                            touch.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            pick(day)
                        }
                    }
                    val drag = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume(); choose(change.position.x) }
                    if (drag != null) horizontalDrag(drag.id) { it.consume(); choose(it.position.x) }
                    else if (!currentEvent.changes.any { it.pressed || it.isConsumed }) day(down.position.x).let { pick(if (it == now) null else it) }
                }
            },
        ) {
            val slot = size.width / count
            val width = slot * 0.62f
            // Heights follow the square root. Otherwise the day of the rent would press all others flat.
            month.days.forEachIndexed { i, amount ->
                val day = i + 1
                val height = if (amount == 0L) 3.dp.toPx() else (size.height * sqrt(amount.toFloat() / top) * grow.value).coerceAtLeast(5.dp.toPx())
                val color = when {
                    picked == day -> Sky
                    picked != null -> Dim
                    amount == 0L -> if (current != null && day > current) Edge else Dim
                    else -> Sky
                }
                drawRoundRect(color, Offset(i * slot + (slot - width) / 2, size.height - height), Size(width, height), CornerRadius(minOf(width / 2, 3.dp.toPx(), height / 2)))
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val slot = maxWidth / count
            for (day in listOf(1, 8, 15, 22, count)) Text("$day", Modifier.width(slot * 3).offset(slot * (day - 2)), Quiet, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
        }
    }
}
