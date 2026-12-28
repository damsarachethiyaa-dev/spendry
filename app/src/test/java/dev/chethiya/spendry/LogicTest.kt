package dev.chethiya.spendry

import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Entry
import dev.chethiya.spendry.data.Repeat
import dev.chethiya.spendry.data.Setting
import dev.chethiya.spendry.logic.Backup
import dev.chethiya.spendry.logic.BadBackup
import dev.chethiya.spendry.logic.Every
import dev.chethiya.spendry.logic.Left
import dev.chethiya.spendry.logic.Money
import dev.chethiya.spendry.logic.Month
import dev.chethiya.spendry.logic.Typed
import dev.chethiya.spendry.logic.writeCsv
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

class LogicTest {
    private fun type(keys: String, decimals: Int = 2) = keys.fold(Typed("", decimals)) { typed, key -> when (key) { '.' -> typed.point(); '<' -> typed.back(); else -> typed.digit(key) } }
    private fun day(text: String) = LocalDate.parse(text)
    private val food = Category(1, "Food", "food", 0)
    private val bus = Category(2, "Bus", "bus", 0)

    @Test fun `typing an amount`() {
        assertEquals(1250L, type("12.5").amount)
        assertEquals(1259L, type("12.599").amount)
        assertEquals(5L, type(".05").amount)
        assertEquals(700L, type("007").amount)
        assertEquals(0L, type("").amount)
        assertEquals(1200L, type("12.").amount)
        assertEquals(1200L, type("12.3<<").amount)
        assertEquals("one point only", 123L, type("1.2.3").amount)
        assertEquals(12300L, type("12.3", decimals = 0).amount)
        assertEquals(99999999900L, type("99999999999").amount)
        assertEquals("1,234,567.5", type("1234567.5").shown(Locale.US))
        assertEquals("1.234,", type("1234.").shown(Locale.GERMANY))
    }

    @Test fun `an amount can be edited again`() {
        for (amount in listOf(5L, 50L, 100L, 1250L, 1259L, 123400L)) assertEquals(amount, Typed.of(amount, 2).amount)
        assertEquals("12.5", Typed.of(1250, 2).text)
        assertEquals("500", Typed.of(50000, 0).text)
    }

    @Test fun `showing money`() {
        assertEquals("LKR\u00A01,250", Money.format(125000, "LKR", Locale.US))
        assertEquals("$12.50", Money.format(1250, "USD", Locale.US))
        assertEquals("¥500", Money.format(50000, "JPY", Locale.US))
        assertEquals("12,05\u00A0€", Money.format(1205, "EUR", Locale.GERMANY))
        assertEquals("LKR", Money.ofLocale(Locale("en", "LK")))
        assertEquals("USD", Money.ofLocale(Locale("en")))
    }

    @Test fun `every month on the 31st comes back to the 31st after February`() {
        assertEquals(listOf("2026-12-31", "2027-01-31", "2027-02-28", "2027-03-31", "2027-04-30").map(::day), Every.MONTH.due(day("2026-12-31"), 0, day("2027-05-01")))
        assertEquals(day("2032-02-29"), Every.YEAR.date(day("2028-02-29"), 4))
        assertEquals(emptyList<LocalDate>(), Every.WEEK.due(day("2027-01-08"), 0, day("2027-01-07")))
        assertEquals(listOf(day("2027-01-08")), Every.WEEK.due(day("2027-01-01"), 1, day("2027-01-08")))
    }

    @Test fun `a month adds up`() {
        val month = Month(YearMonth.of(2027, 2), listOf(Entry(1, 500, 1, day("2027-02-01")), Entry(2, 250, 2, day("2027-02-01")), Entry(3, 1000, 1, day("2027-02-28")), Entry(4, 9900, 2, day("2027-02-28"), income = true)))
        assertEquals(1750L to 9900L, month.spent to month.earned)
        assertEquals(28, month.days.size)
        assertEquals(750L, month.days.first())
        assertEquals(750L, month.spentUntil(27))
        assertEquals(listOf(food to 1500L, bus to 250L), month.byCategory(listOf(bus, food)))
        assertEquals(day("2027-02-28"), month.byDay.first().first)
    }

    @Test fun `what is left of a budget is shared over the days that are left, with today`() {
        val month = Month(YearMonth.of(2027, 1), listOf(Entry(1, 10_000, 1, day("2027-01-05"))))
        assertEquals(1000L, Left.of(20_000, month, day("2027-01-22")).perDay)
        assertEquals("a month that is over has no days left", 0L, Left.of(20_000, month, day("2027-02-01")).perDay)
        assertEquals("too much spent", 0L, Left.of(5_000, month, day("2027-01-22")).perDay)
    }

    @Test fun `a table that Excel reads and does not run`() {
        val csv = writeCsv(listOf(Entry(1, 1205, 1, day("2027-01-05"), "Rice, \"red\""), Entry(2, 500, 2, day("2027-01-06"), "=1+1", income = true)), mapOf(1L to food, 2L to bus), "EUR")
        assertEquals(listOf("\uFEFFDate,Type,Category,Amount,Currency,Note", "2027-01-05,Expense,Food,-12.05,EUR,\"Rice, \"\"red\"\"\"", "2027-01-06,Income,Bus,5.00,EUR,'=1+1", ""), csv.split("\r\n"))
    }

    @Test fun `a backup comes back the same`() {
        val backup = Backup(listOf(food.copy(budget = 5000), bus.copy(hidden = true)), listOf(Entry(1, 1205, 1, day("2027-01-05"), "සහල් \"red\"\n", repeat = 3)), listOf(Repeat(3, 1205, 1, "", false, Every.MONTH, day("2027-01-05"), 1)), listOf(Setting("currency", "LKR")))
        assertEquals(backup, Backup.read(backup.write()))
    }

    @Test fun `a wrong file is refused as a whole`() {
        val good = Backup(listOf(food), listOf(Entry(1, 1205, 1, day("2027-01-05"))), emptyList(), emptyList()).write()
        for (bad in listOf("", "hello", "{}", "[]", good.replace("spendry", "other"), good.replace("2027-01-05", "2027-13-05"), good.replace("1205", "-5"), good.replace("\"category\": 1", "\"category\": 9"), good.dropLast(20))) {
            assertFalse("the test must change something", bad == good)
            assertThrows(bad.take(80), BadBackup::class.java) { Backup.read(bad) }
        }
        assertTrue(Backup.read(good).entries.size == 1)
    }
}
