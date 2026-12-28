package dev.chethiya.spendry.logic

import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.data.Repeat
import dev.chethiya.spendry.data.Setting
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.DateTimeException
import java.time.LocalDate

class BadBackup : Exception("This file is not a Spendry backup, or it is damaged. Nothing was changed.")

/** Everything in the app as one readable file. */
data class Backup(val categories: List<Category>, val entries: List<Entry>, val repeats: List<Repeat>, val settings: List<Setting>) {
    fun write(): String = JSONObject().put("app", "spendry").put("version", 1)
        .put("categories", list(categories) {
            put("id", it.id).put("name", it.name).put("icon", it.icon).put("color", it.color).put("income", it.income).put("position", it.position).put("hidden", it.hidden).put("budget", it.budget ?: JSONObject.NULL)
        })
        .put("entries", list(entries) {
            put("id", it.id).put("amount", it.amount).put("category", it.category).put("date", it.date).put("note", it.note).put("income", it.income).put("repeat", it.repeat ?: JSONObject.NULL)
        })
        .put("repeats", list(repeats) {
            put("id", it.id).put("amount", it.amount).put("category", it.category).put("note", it.note).put("income", it.income).put("every", it.every.name).put("first", it.first).put("count", it.count)
        })
        .put("settings", list(settings) { put("name", it.name).put("value", it.value) })
        .toString(1)

    companion object {
        private fun <T> list(all: List<T>, fill: JSONObject.(T) -> Unit) = JSONArray().apply { all.forEach { one -> put(JSONObject().apply { fill(one) }) } }
        private fun <T> JSONObject.read(name: String, one: JSONObject.() -> T): List<T> = getJSONArray(name).let { all -> List(all.length()) { all.getJSONObject(it).one() } }
        private fun JSONObject.longOrNull(name: String) = if (isNull(name)) null else getLong(name)

        /** Reads and checks the whole file before anything in the app is touched. */
        fun read(text: String): Backup = try {
            val file = JSONObject(text)
            if (file.getString("app") != "spendry" || file.getInt("version") != 1) throw BadBackup()
            val backup = Backup(
                file.read("categories") { Category(getLong("id"), getString("name"), getString("icon"), getInt("color"), getBoolean("income"), getInt("position"), getBoolean("hidden"), longOrNull("budget")) },
                file.read("entries") { Entry(getLong("id"), getLong("amount"), getLong("category"), LocalDate.parse(getString("date")), getString("note"), getBoolean("income"), longOrNull("repeat")) },
                file.read("repeats") { Repeat(getLong("id"), getLong("amount"), getLong("category"), getString("note"), getBoolean("income"), Every.valueOf(getString("every")), LocalDate.parse(getString("first")), getInt("count")) },
                file.read("settings") { Setting(getString("name"), getString("value")) },
            )
            val known = backup.categories.map { it.id }.toSet()
            val amounts = backup.entries.map { it.amount } + backup.repeats.map { it.amount }
            if (known.isEmpty() || amounts.any { it <= 0 } || (backup.entries.map { it.category } + backup.repeats.map { it.category }).any { it !in known }) throw BadBackup()
            if (backup.settings.any { it.name == "currency" && Money.currencies.none { one -> one.currencyCode == it.value } }) throw BadBackup()
            backup
        } catch (_: JSONException) {
            throw BadBackup()
        } catch (_: DateTimeException) {
            throw BadBackup()
        } catch (_: IllegalArgumentException) {
            throw BadBackup()
        }
    }
}

/** A table for Excel and other programs. */
fun writeCsv(entries: List<Entry>, categories: Map<Long, Category>, currency: String): String = buildString {
    // This invisible sign at the start tells Excel that the file is UTF-8.
    append("\uFEFFDate,Type,Category,Amount,Currency,Note\r\n")
    for (one in entries) {
        val amount = "${if (one.income) "" else "-"}${one.amount / 100}.${(one.amount % 100).toString().padStart(2, '0')}"
        append(listOf(one.date.toString(), if (one.income) "Income" else "Expense", cell(categories[one.category]?.name.orEmpty()), amount, currency, cell(one.note)).joinToString(",")).append("\r\n")
    }
}

/** Text that starts like a formula would be run by Excel. An apostrophe keeps it text. */
private fun cell(text: String): String {
    val safe = if (text.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$text" else text
    return if (safe.any { it in ",\"\r\n" }) "\"${safe.replace("\"", "\"\"")}\"" else safe
}
