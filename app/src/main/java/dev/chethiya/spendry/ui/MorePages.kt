package dev.chethiya.spendry.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.chethiya.spendry.Model
import dev.chethiya.spendry.R
import dev.chethiya.spendry.Screen
import dev.chethiya.spendry.UiState
import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Repeat
import dev.chethiya.spendry.data.Store
import dev.chethiya.spendry.logic.Money
import kotlinx.coroutines.delay

@Composable
fun SearchPage(state: UiState, model: Model) {
    var text by rememberSaveable { mutableStateOf("") }
    val found by remember(text) { model.search(text) }.collectAsStateWithLifecycle(null)
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Page("Search", model::back) {
        OutlinedTextField(text, { text = it.take(100) }, Modifier.fillMaxWidth().padding(20.dp, 4.dp).focusRequester(focus), placeholder = { Text("Note or category", color = Quiet) }, singleLine = true, colors = fieldColors(), shape = CircleShape)
        val list = found.orEmpty()
        val spent = list.filter { !it.income }.sumOf { it.amount }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            if (text.isNotBlank() && found?.isEmpty() == true) item { Text("Nothing found for \"${text.trim()}\".", Modifier.padding(20.dp, 12.dp), color = Quiet) }
            if (spent > 0) item { Text("${state.money(spent)} spent, ${if (list.size == 1) "1 entry" else if (list.size == 300) "the last 300 entries" else "${list.size} entries"}", Modifier.padding(20.dp, 8.dp), color = Quiet) }
            items(list, { it.id }) { entry -> EntryLine(entry, state, showDay = true) { model.open(Screen.Edit(entry)) } }
        }
    }
}

@Composable
fun SettingsPage(state: UiState, model: Model) {
    val files = LocalContext.current.contentResolver
    var choosing by remember { mutableStateOf(false) }
    var asking by remember { mutableStateOf(false) }
    var stopping by remember { mutableStateOf<Repeat?>(null) }
    val table = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let { to -> model.exportTable(files, to) } }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let { to -> model.saveBackup(files, to) } }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { it?.let { from -> model.restore(files, from) } }
    Page("Settings", model::back) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
            item { Line("Currency", under = "${state.currency}, ${java.util.Currency.getInstance(state.currency).displayName}", onClick = { choosing = true }) }
            item { Line("Categories", under = "Names, icons and colours", onClick = { model.open(Screen.Categories) }) }
            if (state.repeats.isNotEmpty()) item { SectionTitle("Repeating") }
            items(state.repeats, { it.id }) { one ->
                val category = state.category(one.category)
                val next = one.every.date(one.first, one.count)
                Line(one.note.ifEmpty { category?.name.orEmpty() }, under = "${one.every.label}, next ${shortDay(next, state.today).replaceFirstChar { if (next == state.today) it.lowercase() else "$it" }}", front = { CategoryDot(category) }, onClick = { stopping = one }) {
                    Text((if (one.income) "+" else "") + state.money(one.amount), style = MaterialTheme.typography.titleMedium, color = if (one.income) Good else Color.White)
                }
            }
            item { SectionTitle("Your data") }
            item { Line("Save a table", under = "All entries as a CSV file, for Excel or Google Sheets", onClick = { table.launch("spendry-${state.today}.csv") }) }
            item { Line("Save a backup", under = "Everything in one file, to keep or to take to a new phone", onClick = { backup.launch("spendry-backup-${state.today}.json") }) }
            item { Line("Restore a backup", under = "Replaces everything in the app", onClick = { asking = true }) }
            item { Text("Spendry has no access to the internet. Your entries are only on this phone, and in Android's own backup if you use it.", Modifier.padding(20.dp, 22.dp), color = Quiet, style = MaterialTheme.typography.bodyMedium) }
        }
    }
    if (choosing) ChooseCurrency(state.currency, { choosing = false }) { model.setCurrency(it) }
    if (asking) Ask("Replace everything?", "The backup replaces all entries, categories and budgets that are in the app now.", "Choose file", { asking = false }) { restore.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }
    stopping?.let { one -> Ask("Stop repeating?", "No new entries are added. The ones so far stay.", "Stop", { stopping = null }) { model.stop(one) } }
}

@Composable
private fun Ask(title: String, text: String, yes: String, onClose: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onClose, { TextButton({ onClose(); onYes() }) { Text(yes, color = Over) } }, dismissButton = { TextButton(onClose) { Text("Keep") } }, title = { Text(title, style = MaterialTheme.typography.titleLarge) }, text = { Text(text) },
)

@Composable
private fun ChooseCurrency(now: String, onClose: () -> Unit, onChoose: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val fitting = Money.currencies.filter { text.isBlank() || it.currencyCode.contains(text.trim(), true) || it.displayName.contains(text.trim(), true) }
    AlertDialog(onClose, { TextButton(onClose) { Text("Close") } }, title = { Text("Currency", style = MaterialTheme.typography.titleLarge) }, text = {
        Column {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search", color = Quiet) }, singleLine = true, colors = fieldColors())
            LazyColumn(Modifier.height(320.dp).padding(top = 8.dp)) {
                items(fitting, { it.currencyCode }) { one ->
                    Column(Modifier.fillMaxWidth().clickable { onChoose(one.currencyCode); onClose() }.padding(4.dp, 10.dp)) {
                        Text(one.currencyCode + if (one.currencyCode == now) ", chosen" else "", style = MaterialTheme.typography.titleMedium)
                        Text(one.displayName, color = Quiet, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    })
}

@Composable
fun CategoriesPage(state: UiState, model: Model) = Page("Categories", model::back) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        for (income in listOf(false, true)) {
            item("title$income") { SectionTitle(if (income) "Income" else "Expenses") }
            items(state.categories.filter { it.income == income && !it.hidden }, { it.id }) { one -> Line(one.name, front = { CategoryDot(one) }, onClick = { model.open(Screen.EditCategory(one, income)) }) }
            item("add$income") {
                Line(if (income) "Add income category" else "Add expense category", front = { Box(Modifier.size(42.dp).border(1.dp, Color(0xFF6A6A6A), CircleShape), Alignment.Center) { Glyph(R.drawable.ic_ui_plus, null, 20.dp) } }, onClick = { model.open(Screen.EditCategory(null, income)) })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditCategoryPage(state: UiState, screen: Screen.EditCategory, model: Model) {
    val old = screen.category
    var name by rememberSaveable { mutableStateOf(old?.name.orEmpty()) }
    var icon by rememberSaveable { mutableStateOf(old?.icon ?: "other") }
    var color by rememberSaveable { mutableIntStateOf(old?.color ?: Store.COLORS[state.categories.size % Store.COLORS.size]) }
    var sure by remember { mutableStateOf(false) }
    LaunchedEffect(sure) { if (sure) { delay(4000); sure = false } }
    val clean = name.trim()
    val taken = state.categories.any { it.id != old?.id && !it.hidden && it.income == screen.income && it.name.equals(clean, ignoreCase = true) }
    val ready = clean.isNotEmpty() && !taken
    Page(if (old == null) "New category" else "Edit category", model::back) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 8.dp), Arrangement.spacedBy(20.dp)) {
            Box(Modifier.fillMaxWidth(), Alignment.Center) { CategoryDot(Category(name = "", icon = icon, color = color), 84.dp) }
            OutlinedTextField(
                name, { name = it.take(30) }, Modifier.fillMaxWidth(), label = { Text("Name") }, singleLine = true, colors = fieldColors(), isError = taken,
                supportingText = if (taken) ({ Text("There is already a category with this name.") }) else null, keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Store.COLORS.forEachIndexed { i, one ->
                    Box(Modifier.size(48.dp).clip(CircleShape).border(2.dp, if (one == color) Color.White else Color.Black, CircleShape).clickable { color = one }.semantics { contentDescription = "Colour ${i + 1}"; selected = one == color; role = Role.RadioButton }.padding(6.dp).clip(CircleShape).background(Color(one)))
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for ((key, drawing) in ICONS) Box(Modifier.size(50.dp).clip(CircleShape).background(if (key == icon) Color.White else Raised).clickable { icon = key }.semantics { contentDescription = key; selected = key == icon; role = Role.RadioButton }, Alignment.Center) { Glyph(drawing, null, tint = if (key == icon) Color.Black else Color.White) }
            }
            Box(
                Modifier.fillMaxWidth().height(58.dp).clip(CircleShape).background(if (ready) Color.White else Raised).clickable(ready, role = Role.Button) {
                    model.save((old ?: Category(name = "", icon = "", color = 0, income = screen.income)).copy(name = clean, icon = icon, color = color))
                    model.back()
                }, Alignment.Center,
            ) { Text("Save category", style = MaterialTheme.typography.labelLarge, color = if (ready) Color.Black else Quiet) }
            if (old != null) TextButton({ if (sure) { model.remove(old); model.back() } else sure = true }, Modifier.fillMaxWidth()) { Text(if (sure) "Remove. Old entries keep it." else "Remove category", color = Over) }
        }
    }
}
