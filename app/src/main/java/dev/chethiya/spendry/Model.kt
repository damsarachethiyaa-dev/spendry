package dev.chethiya.spendry

import android.content.ContentResolver
import android.net.Uri
import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.data.Repeat
import dev.chethiya.spendry.data.Setting
import dev.chethiya.spendry.data.Store
import dev.chethiya.spendry.logic.BadBackup
import dev.chethiya.spendry.logic.Backup
import dev.chethiya.spendry.logic.Every
import dev.chethiya.spendry.logic.Money
import dev.chethiya.spendry.logic.Month
import dev.chethiya.spendry.logic.writeCsv
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

sealed interface Screen {
    data class Edit(val entry: Entry?) : Screen
    data object Search : Screen
    data object Settings : Screen
    data object Categories : Screen
    data class EditCategory(val category: Category?, val income: Boolean) : Screen
}

data class UiState(
    val today: LocalDate,
    val currency: String,
    val budget: Long?,
    val categories: List<Category>,
    /** Six months, the last one is the one on the screen. */
    val months: List<Month>,
    val repeats: List<Repeat>,
) {
    val month get() = months.last()
    val decimals get() = java.util.Currency.getInstance(currency).defaultFractionDigits
    fun money(amount: Long) = Money.format(amount, currency)
    fun category(id: Long) = categories.find { it.id == id }
}

@OptIn(ExperimentalCoroutinesApi::class)
class Model(private val store: Store, private val now: () -> LocalDate = LocalDate::now) : ViewModel() {
    private val dao = store.dao
    private val today = MutableStateFlow(now())
    val shown = MutableStateFlow(YearMonth.from(now()))
    val screens = mutableStateListOf<Screen>()

    private val news = Channel<String>(Channel.BUFFERED)
    /** Short messages at the bottom of the screen. */
    val messages: Flow<String> = news.receiveAsFlow()

    private val months = shown.flatMapLatest { last ->
        dao.entries(last.minusMonths(5).atDay(1), last.atEndOfMonth()).map { all ->
            val groups = all.groupBy { YearMonth.from(it.date) }
            List(6) { last.minusMonths(5L - it) }.map { Month(it, groups[it].orEmpty()) }
        }
    }

    /** Null until the first look into the database is finished. */
    val state = combine(today, dao.settings(), dao.categories(), months, dao.repeats()) { today, settings, categories, months, repeats ->
        val values = settings.associate { it.name to it.value }
        UiState(today, values["currency"] ?: Money.ofLocale(Locale.getDefault()), values["budget"]?.toLongOrNull(), categories, months, repeats)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun search(text: String): Flow<List<Entry>> =
        if (text.isBlank()) flowOf(emptyList()) else dao.search(text.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_"))

    /** Called whenever the app comes to the front: it may be another day by now. */
    fun wake() = viewModelScope.launch {
        val before = today.value
        today.value = now()
        if (YearMonth.from(before) != YearMonth.from(today.value) && shown.value == YearMonth.from(before)) shown.value = YearMonth.from(today.value)
        store.catchUp(today.value)
    }

    fun open(screen: Screen) { if (screens.lastOrNull() != screen) screens.add(screen) }
    fun back() { screens.removeLastOrNull() }
    fun show(month: YearMonth) { shown.value = month }

    fun save(entry: Entry, every: Every?) = viewModelScope.launch {
        when {
            entry.id != 0L -> dao.change(entry)
            every != null -> store.addRepeating(entry, every, today.value)
            else -> dao.add(entry)
        }
        shown.value = YearMonth.from(entry.date)
        if (every != null && entry.date.isAfter(today.value)) news.send("It will be added on the day.")
    }

    fun remove(entry: Entry) = viewModelScope.launch { dao.removeEntry(entry.id) }
    fun bringBack(entry: Entry) = viewModelScope.launch { dao.add(entry) }
    fun stop(repeat: Repeat) = viewModelScope.launch { dao.removeRepeat(repeat.id); news.send("Stopped. Entries so far stay.") }

    fun setCurrency(code: String) = viewModelScope.launch { dao.set(Setting("currency", code)) }
    fun setBudget(amount: Long?) = viewModelScope.launch { if (amount == null) dao.unset("budget") else dao.set(Setting("budget", amount.toString())) }
    fun setBudget(category: Category, amount: Long?) = viewModelScope.launch { dao.change(category.copy(budget = amount)) }
    fun save(category: Category) = viewModelScope.launch {
        if (category.id == 0L) dao.add(category.copy(position = (state.value?.categories?.maxOfOrNull { it.position } ?: 0) + 1)) else dao.change(category)
    }
    fun remove(category: Category) = viewModelScope.launch { store.remove(category) }

    fun exportTable(files: ContentResolver, to: Uri) = write(files, to, "Table saved.") {
        writeCsv(dao.allEntries(), dao.allCategories().associateBy { it.id }, state.value!!.currency)
    }

    fun saveBackup(files: ContentResolver, to: Uri) = write(files, to, "Backup saved.") { store.backup().write() }

    private fun write(files: ContentResolver, to: Uri, done: String, content: suspend () -> String) = viewModelScope.launch {
        news.send(try {
            val text = content()
            withContext(Dispatchers.IO) { (files.openOutputStream(to, "wt") ?: throw IOException()).use { it.write(text.toByteArray()) } }
            done
        } catch (_: IOException) {
            "The file could not be saved. Choose another place."
        })
    }

    fun restore(files: ContentResolver, from: Uri) = viewModelScope.launch {
        news.send(try {
            val text = withContext(Dispatchers.IO) { (files.openInputStream(from) ?: throw IOException()).use { it.readBytes().decodeToString() } }
            store.restore(withContext(Dispatchers.Default) { Backup.read(text) })
            store.catchUp(today.value)
            "Backup restored."
        } catch (problem: BadBackup) {
            problem.message!!
        } catch (_: android.database.sqlite.SQLiteConstraintException) {
            BadBackup().message!!
        } catch (_: IOException) {
            "The file could not be opened."
        })
    }
}
