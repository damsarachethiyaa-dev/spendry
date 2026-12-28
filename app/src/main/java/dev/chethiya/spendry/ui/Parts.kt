package dev.chethiya.spendry.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chethiya.spendry.R
import dev.chethiya.spendry.UiState
import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.logic.Typed
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

val ICONS: Map<String, Int> = linkedMapOf(
    "basket" to R.drawable.ic_basket, "food" to R.drawable.ic_food, "coffee" to R.drawable.ic_coffee, "bus" to R.drawable.ic_bus, "car" to R.drawable.ic_car, "fuel" to R.drawable.ic_fuel,
    "home" to R.drawable.ic_home, "bolt" to R.drawable.ic_bolt, "phone" to R.drawable.ic_phone, "wifi" to R.drawable.ic_wifi, "health" to R.drawable.ic_health, "pill" to R.drawable.ic_pill,
    "shirt" to R.drawable.ic_shirt, "bag" to R.drawable.ic_bag, "gift" to R.drawable.ic_gift, "film" to R.drawable.ic_film, "game" to R.drawable.ic_game, "music" to R.drawable.ic_music,
    "book" to R.drawable.ic_book, "school" to R.drawable.ic_school, "sport" to R.drawable.ic_sport, "plane" to R.drawable.ic_plane, "pet" to R.drawable.ic_pet, "baby" to R.drawable.ic_baby,
    "tool" to R.drawable.ic_tool, "cash" to R.drawable.ic_cash, "work" to R.drawable.ic_work, "chart" to R.drawable.ic_chart, "piggy" to R.drawable.ic_piggy, "other" to R.drawable.ic_other,
)

private val LONG = DateTimeFormatter.ofPattern("EEEE d MMMM")
private val SHORT = DateTimeFormatter.ofPattern("EEE d MMM")
private val WITH_YEAR = DateTimeFormatter.ofPattern("d MMM yyyy")
private val MONTH = DateTimeFormatter.ofPattern("MMMM")
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy")

fun dayName(date: LocalDate, today: LocalDate): String = when {
    date == today -> "Today"
    date == today.minusDays(1) -> "Yesterday"
    date == today.plusDays(1) -> "Tomorrow"
    date.year == today.year -> date.format(LONG)
    else -> date.format(WITH_YEAR)
}

fun shortDay(date: LocalDate, today: LocalDate): String = when {
    date == today -> "Today"
    date == today.minusDays(1) -> "Yesterday"
    date.year == today.year -> date.format(SHORT)
    else -> date.format(WITH_YEAR)
}

fun monthName(month: YearMonth, today: LocalDate): String = month.format(if (month.year == today.year) MONTH else MONTH_YEAR)

@Composable
fun Glyph(@DrawableRes icon: Int, label: String?, size: Dp = 24.dp, tint: Color = Color.White) = Icon(painterResource(icon), label, Modifier.size(size), tint)

@Composable
fun GlyphButton(@DrawableRes icon: Int, label: String, enabled: Boolean = true, onClick: () -> Unit) =
    IconButton(onClick, enabled = enabled) { Glyph(icon, label, tint = if (enabled) Color.White else Color(0xFF555555)) }

@Composable
fun CategoryDot(category: Category?, size: Dp = 42.dp) = Box(Modifier.size(size).clip(CircleShape).background(Color(category?.color ?: 0xFFB9B2A8.toInt())), Alignment.Center) {
    Glyph(ICONS[category?.icon] ?: R.drawable.ic_other, null, size * 0.5f, Color.Black)
}

/** The top of every page that lies over the main ones. */
@Composable
fun PageTop(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) = Row(Modifier.fillMaxWidth().padding(4.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) {
    GlyphButton(R.drawable.ic_ui_back, "Back", onClick = onBack)
    Text(title, Modifier.weight(1f).padding(start = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
    actions()
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(20.dp, 26.dp, 20.dp, 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge)

/** One line that can be pressed: something in front, two texts, something at the end. */
@Composable
fun Line(title: String, modifier: Modifier = Modifier, under: String = "", front: (@Composable () -> Unit)? = null, onClick: (() -> Unit)? = null, end: @Composable RowScope.() -> Unit = {}) = Row(
    modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 62.dp).padding(20.dp, 9.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    if (front != null) {
        front()
        Spacer(Modifier.width(14.dp))
    }
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (under.isNotEmpty()) Text(under, style = MaterialTheme.typography.bodyMedium, color = Quiet, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    Spacer(Modifier.width(12.dp))
    end()
}

@Composable
fun EntryLine(entry: Entry, state: UiState, showDay: Boolean = false, onClick: () -> Unit) {
    val category = state.category(entry.category)
    val name = category?.name ?: "Other"
    val under = listOfNotNull(name.takeIf { entry.note.isNotEmpty() }, shortDay(entry.date, state.today).takeIf { showDay }).joinToString(", ")
    Line(entry.note.ifEmpty { name }, under = under, front = { CategoryDot(category) }, onClick = onClick) {
        if (entry.repeat != null) {
            Glyph(R.drawable.ic_ui_repeat, "Repeats", 15.dp, Quiet)
            Spacer(Modifier.width(8.dp))
        }
        Text((if (entry.income) "+" else "") + state.money(entry.amount), style = MaterialTheme.typography.titleMedium, color = if (entry.income) Good else Color.White)
    }
}

/** How full something is. More than full turns red. */
@Composable
fun Meter(share: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) = Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(Edge)) {
    if (share > 0f) Box(Modifier.fillMaxHeight().fillMaxWidth(share.coerceIn(0.015f, 1f)).clip(CircleShape).background(if (share > 1f) Over else color))
}

@Composable
fun Empty(title: String, text: String, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth().padding(20.dp, 28.dp)) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(6.dp))
    Text(text, color = Quiet)
}

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color.White, unfocusedBorderColor = Color(0xFF6A6A6A), focusedLabelColor = Color.White, unfocusedLabelColor = Quiet, cursorColor = Color.White)

/** Asks for an amount, for budgets. Empty means none. */
@Composable
fun AmountDialog(title: String, amount: Long?, state: UiState, onClose: () -> Unit, onSave: (Long?) -> Unit) {
    val start = amount?.let { Typed.of(it, state.decimals).text }.orEmpty()
    var text by remember { mutableStateOf(TextFieldValue(start, TextRange(0, start.length))) }
    val focus = remember { FocusRequester() }
    val typed = text.text.replace(',', '.').fold(Typed("", state.decimals)) { typed, key -> if (key == '.') typed.point() else if (key in '0'..'9') typed.digit(key) else typed }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            LaunchedEffect(Unit) { focus.requestFocus() }
            OutlinedTextField(
                text, { new -> if (new.text.all { it.isDigit() || it in ".," } && new.text.length <= 12) text = new }, Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text("Each month, in ${state.currency}") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), colors = fieldColors(), textStyle = MaterialTheme.typography.titleLarge,
            )
        },
        confirmButton = { TextButton({ onSave(typed.amount.takeIf { it > 0 }); onClose() }) { Text("Save") } },
        dismissButton = { if (amount != null) TextButton({ onSave(null); onClose() }) { Text("Remove", color = Over) } else TextButton(onClose) { Text("Close") } },
    )
}
