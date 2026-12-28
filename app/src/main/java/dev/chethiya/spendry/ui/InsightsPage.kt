package dev.chethiya.spendry.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.chethiya.spendry.Model
import dev.chethiya.spendry.UiState
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun InsightsPage(state: UiState, model: Model) {
    val month = state.month
    val spent = month.byCategory(state.categories)
    val earned = month.byCategory(state.categories, income = true)
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { MonthTop(state, model) }
        item {
            Text(compare(state), Modifier.padding(20.dp, 10.dp, 20.dp, 0.dp), style = MaterialTheme.typography.headlineLarge)
            Trend(state, model)
        }
        item { SectionTitle("Where it went") }
        if (spent.isEmpty()) item { Text("Nothing spent in ${monthName(month.month, state.today)}.", Modifier.padding(20.dp, 4.dp), color = Quiet) }
        items(spent, { "out${it.first.id}" }) { (category, amount) ->
            Column {
                Line(category.name, front = { CategoryDot(category) }) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(state.money(amount), style = MaterialTheme.typography.titleMedium)
                        Text(percent(amount, month.spent), style = MaterialTheme.typography.bodySmall, color = Quiet)
                    }
                }
                // Compared with the largest one, so the shortest bars can still be told apart.
                Meter(amount.toFloat() / spent.first().second, Color(category.color), Modifier.padding(start = 76.dp, end = 20.dp, bottom = 6.dp), 5.dp)
            }
        }
        if (earned.isNotEmpty()) {
            item { SectionTitle("What came in") }
            items(earned, { "in${it.first.id}" }) { (category, amount) -> Line(category.name, front = { CategoryDot(category) }) { Text("+${state.money(amount)}", style = MaterialTheme.typography.titleMedium, color = Good) } }
            item {
                val rest = month.earned - month.spent
                Line(if (rest >= 0) "Left over" else "Spent more than earned") { Text(state.money(abs(rest)), style = MaterialTheme.typography.titleMedium, color = if (rest >= 0) Good else Over) }
            }
        }
    }
}

private fun percent(part: Long, all: Long): String = (100.0 * part / all).let { if (it < 1) "under 1%" else "${it.roundToInt()}%" }

/** Compares with the month before, but only up to the same day: half a month against a whole one would always look good. */
private fun compare(state: UiState): String {
    val (before, month) = state.months.takeLast(2)
    val running = month.month == YearMonth.from(state.today)
    val old = if (running) before.spentUntil(state.today.dayOfMonth) else before.spent
    val now = if (running) month.spentUntil(state.today.dayOfMonth) else month.spent
    val name = monthName(before.month, state.today)
    val until = if (running) " by this day" else ""
    return when {
        now == 0L && old == 0L -> "Nothing to compare yet"
        old == 0L -> "${state.money(now)} spent"
        now == old -> "The same as in $name$until"
        else -> "${state.money(abs(now - old))} ${if (now < old) "less" else "more"} than in $name$until"
    }
}

@Composable
private fun Trend(state: UiState, model: Model) {
    val top = state.months.maxOf { it.spent }.coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().padding(16.dp, 24.dp, 16.dp, 0.dp), Arrangement.spacedBy(6.dp), Alignment.Bottom) {
        state.months.forEach { one ->
            val here = one === state.month
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).clickable(!here) { model.show(one.month) }.semantics(mergeDescendants = true) { contentDescription = "${monthName(one.month, state.today)}: ${state.money(one.spent)}" }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(130.dp).fillMaxWidth().padding(horizontal = 6.dp), Alignment.BottomCenter) {
                    Box(Modifier.fillMaxWidth().height((130f * one.spent / top).coerceAtLeast(3f).dp).clip(RoundedCornerShape(6.dp)).background(if (here) Color.White else Color(0xFF4A4A4A)))
                }
                Spacer(Modifier.height(8.dp))
                Text(one.month.format(DateTimeFormatter.ofPattern("MMM")), style = MaterialTheme.typography.labelMedium, color = if (here) Color.White else Quiet)
            }
        }
    }
}
