package dev.chethiya.spendry.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chethiya.spendry.R
import dev.chethiya.spendry.UiState
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.logic.Every
import dev.chethiya.spendry.logic.Typed
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Adding is what people do most, so the number pad is there at once and nothing has to be opened first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditPage(state: UiState, entry: Entry?, onBack: () -> Unit, onRemove: (Entry) -> Unit, onSave: (Entry, Every?) -> Unit) {
    var income by rememberSaveable { mutableStateOf(entry?.income ?: false) }
    var text by rememberSaveable { mutableStateOf(entry?.let { Typed.of(it.amount, state.decimals).text }.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(entry?.category) }
    var day by rememberSaveable { mutableStateOf((entry?.date ?: state.today.takeIf { state.month.month == java.time.YearMonth.from(it) } ?: state.month.month.atDay(1)).toEpochDay()) }
    var note by rememberSaveable { mutableStateOf(entry?.note.orEmpty()) }
    var every by rememberSaveable { mutableStateOf<Every?>(null) }
    var choosingDate by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val typed = Typed(text, state.decimals)
    val date = LocalDate.ofEpochDay(day)
    val writing = WindowInsets.isImeVisible
    val choices = state.categories.filter { it.income == income && (!it.hidden || it.id == entry?.category) }
    val ready = typed.amount > 0 && choices.any { it.id == category }

    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(R.drawable.ic_ui_close, "Close", onClick = onBack)
            Row(Modifier.weight(1f), Arrangement.Center) {
                Choice("Expense", !income) { if (income) category = null; income = false }
                Spacer(Modifier.width(6.dp))
                Choice("Income", income) { if (!income) category = null; income = true }
            }
            if (entry != null) GlyphButton(R.drawable.ic_ui_trash, "Remove entry") { onRemove(entry) } else Spacer(Modifier.width(48.dp))
        }
        Row(Modifier.fillMaxWidth().padding(20.dp, if (writing) 2.dp else 12.dp), Arrangement.Center, Alignment.Bottom) {
            Text(state.currency, Modifier.padding(bottom = 9.dp, end = 10.dp), style = MaterialTheme.typography.titleMedium, color = Quiet)
            val shown = typed.shown()
            Text(shown, Modifier.semantics { contentDescription = "Amount $shown ${state.currency}" }, style = MaterialTheme.typography.displayLarge.copy(fontSize = if (shown.length > 9) 42.sp else 56.sp), color = if (typed.amount > 0) Color.White else Color(0xFF6A6A6A), maxLines = 1)
        }
        LazyVerticalGrid(GridCells.Adaptive(82.dp), Modifier.fillMaxWidth().weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(choices, { it.id }) { one ->
                val chosen = one.id == category
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(if (chosen) Color.White else Color.Black).clickable { category = one.id }.semantics(mergeDescendants = true) { selected = chosen; role = Role.RadioButton }.padding(4.dp, 10.dp, 4.dp, 8.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CategoryDot(one, 44.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(one.name, style = MaterialTheme.typography.labelMedium, color = if (chosen) Color.Black else Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), Arrangement.spacedBy(8.dp)) {
            Pill(R.drawable.ic_ui_date, shortDay(date, state.today)) { choosingDate = true }
            if (entry == null) RepeatPill(every) { every = it }
            Row(Modifier.weight(1f).heightIn(min = 46.dp).clip(CircleShape).background(Raised).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(
                    note, { note = it.take(200) }, Modifier.fillMaxWidth().semantics { contentDescription = "Note" }, singleLine = true, cursorBrush = SolidColor(Color.White), textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done), keyboardActions = KeyboardActions { focus.clearFocus() },
                    decorationBox = { inner -> Box { if (note.isEmpty()) Text("Note", color = Quiet); inner() } },
                )
            }
        }
        if (!writing) Pad(state.decimals > 0, onKey = { key -> text = (if (key == '.') typed.point() else typed.digit(key)).text }, onBack = { text = typed.back().text }, onClear = { text = "" })
        Box(
            Modifier.fillMaxWidth().padding(16.dp, 8.dp, 16.dp, 12.dp).height(58.dp).clip(CircleShape).background(if (ready) Color.White else Raised)
                .clickable(ready, role = Role.Button) {
                    onSave((entry ?: Entry(amount = 0, category = 0, date = date)).copy(amount = typed.amount, category = category!!, date = date, note = note.trim(), income = income), every)
                },
            Alignment.Center,
        ) {
            Text(if (typed.amount == 0L) "Type an amount" else if (!ready) "Choose a category" else if (entry == null) "Add" else "Save", style = MaterialTheme.typography.labelLarge, color = if (ready) Color.Black else Quiet)
        }
    }
    if (choosingDate) ChooseDate(date, { choosingDate = false }) { day = it.toEpochDay() }
}

@Composable
private fun Choice(name: String, chosen: Boolean, onClick: () -> Unit) = Text(
    name, Modifier.clip(CircleShape).background(if (chosen) Color.White else Color.Black).clickable(onClick = onClick).semantics { selected = chosen; role = Role.Tab }.padding(18.dp, 10.dp),
    style = MaterialTheme.typography.titleSmall, color = if (chosen) Color.Black else Quiet,
)

@Composable
private fun Pill(icon: Int, text: String, onClick: () -> Unit) = Row(
    Modifier.heightIn(min = 46.dp).clip(CircleShape).border(1.dp, Color(0xFF6A6A6A), CircleShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
) {
    Glyph(icon, null, 18.dp)
    if (text.isNotEmpty()) Text(text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
}

@Composable
private fun RepeatPill(every: Every?, onChoose: (Every?) -> Unit) = Box {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.semantics(mergeDescendants = true) { contentDescription = "Repeat: ${every?.label ?: "never"}" }) { Pill(R.drawable.ic_ui_repeat, every?.name?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()) { open = true } }
    DropdownMenu(open, { open = false }, Modifier.background(Raised)) {
        for (one in listOf(null) + Every.entries) DropdownMenuItem({ Text(one?.label ?: "Does not repeat") }, { onChoose(one); open = false }, trailingIcon = { if (one == every) Glyph(R.drawable.ic_ui_check, "Chosen", 18.dp) })
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Pad(point: Boolean, onKey: (Char) -> Unit, onBack: () -> Unit, onClear: () -> Unit) {
    val touch = LocalHapticFeedback.current
    fun press(work: () -> Unit) = { touch.performHapticFeedback(HapticFeedbackType.TextHandleMove); work() }
    val key = Modifier.height(58.dp).clip(RoundedCornerShape(18.dp))
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        for (row in listOf("123", "456", "789")) Row { for (digit in row) Box(Modifier.weight(1f).then(key).clickable(role = Role.Button, onClick = press { onKey(digit) }), Alignment.Center) { Text("$digit", style = MaterialTheme.typography.headlineLarge) } }
        Row {
            if (point) Box(Modifier.weight(1f).then(key).clickable(role = Role.Button, onClick = press { onKey('.') }).semantics { contentDescription = "Decimal point" }, Alignment.Center) { Text("${DecimalFormatSymbols.getInstance().decimalSeparator}", style = MaterialTheme.typography.headlineLarge) }
            else Spacer(Modifier.weight(1f))
            Box(Modifier.weight(1f).then(key).clickable(role = Role.Button, onClick = press { onKey('0') }), Alignment.Center) { Text("0", style = MaterialTheme.typography.headlineLarge) }
            Box(Modifier.weight(1f).then(key).combinedClickable(role = Role.Button, onLongClick = press(onClear), onLongClickLabel = "Clear", onClick = press(onBack)), Alignment.Center) { Glyph(R.drawable.ic_ui_delete, "Delete digit", 27.dp) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChooseDate(date: LocalDate, onClose: () -> Unit, onDate: (LocalDate) -> Unit) {
    // The picker counts in UTC, whatever the phone's time zone is.
    val picker = rememberDatePickerState(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(onClose, confirmButton = {
        TextButton({
            picker.selectedDateMillis?.let { onDate(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
            onClose()
        }) { Text("Choose") }
    }, dismissButton = { TextButton(onClose) { Text("Close") } }) { DatePicker(picker) }
}
