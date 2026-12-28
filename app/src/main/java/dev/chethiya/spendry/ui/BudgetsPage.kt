package dev.chethiya.spendry.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.chethiya.spendry.Model
import dev.chethiya.spendry.UiState
import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.logic.Left

@Composable
fun BudgetsPage(state: UiState, model: Model) {
    var whole by remember { mutableStateOf(false) }
    var single by remember { mutableStateOf<Category?>(null) }
    val spent = state.month.byCategory(state.categories).associate { it.first.id to it.second }
    val (with, without) = state.categories.filter { !it.income && !it.hidden }.partition { it.budget != null }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item { MonthTop(state, model) }
        item {
            Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { whole = true }.padding(20.dp, 10.dp, 20.dp, 18.dp)) {
                val budget = state.budget
                if (budget == null) {
                    Text("Set a budget for the month", style = MaterialTheme.typography.headlineLarge)
                    Spacer(Modifier.height(6.dp))
                    Text("Spendry then shows how much you can still spend each day.", color = Quiet)
                } else {
                    val left = Left.of(budget, state.month, state.today)
                    Text(if (left.amount >= 0) "${state.money(left.amount)} left" else "${state.money(-left.amount)} over", style = MaterialTheme.typography.headlineLarge, color = if (left.amount >= 0) Color.White else Over)
                    Spacer(Modifier.height(14.dp))
                    Meter(left.share, Color.White, height = 12.dp)
                    Spacer(Modifier.height(8.dp))
                    Text("${state.money(state.month.spent)} of ${state.money(budget)}", color = Quiet)
                }
            }
        }
        if (with.isNotEmpty()) item { SectionTitle("By category") }
        items(with, { it.id }) { one ->
            val used = spent[one.id] ?: 0
            Column(Modifier.clickable(role = Role.Button) { single = one }) {
                Line(one.name, under = "${state.money(used)} of ${state.money(one.budget!!)}", front = { CategoryDot(one) }) {
                    val rest = one.budget - used
                    Text(if (rest >= 0) "${state.money(rest)} left" else "${state.money(-rest)} over", style = MaterialTheme.typography.titleSmall, color = if (rest >= 0) Color.White else Over)
                }
                Meter(used.toFloat() / one.budget, Color(one.color), Modifier.padding(start = 76.dp, end = 20.dp, bottom = 10.dp))
            }
        }
        if (without.isNotEmpty()) item { SectionTitle(if (with.isEmpty()) "Or a budget for one category" else "Without a budget") }
        items(without, { it.id }) { one -> Line(one.name, front = { CategoryDot(one) }, onClick = { single = one }) { Text("Set", style = MaterialTheme.typography.titleSmall, color = Quiet) } }
    }
    if (whole) AmountDialog("Budget for everything", state.budget, state, { whole = false }) { model.setBudget(it) }
    single?.let { one -> AmountDialog("Budget for ${one.name}", one.budget, state, { single = null }) { model.setBudget(one, it) } }
}
