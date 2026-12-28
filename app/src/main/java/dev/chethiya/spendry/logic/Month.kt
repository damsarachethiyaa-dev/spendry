package dev.chethiya.spendry.logic

import dev.chethiya.spendry.data.Category
import dev.chethiya.spendry.data.Entry
import java.time.LocalDate
import java.time.YearMonth

/** What one month looks like, worked out from its entries. */
class Month(val month: YearMonth, val entries: List<Entry>) {
    val spent = entries.filter { !it.income }.sumOf { it.amount }
    val earned = entries.filter { it.income }.sumOf { it.amount }

    /** Spent on every day, starting with the first. */
    val days: List<Long> = LongArray(month.lengthOfMonth()).also { days -> entries.forEach { if (!it.income) days[it.date.dayOfMonth - 1] += it.amount } }.toList()
    val byDay: List<Pair<LocalDate, List<Entry>>> = entries.groupBy { it.date }.toList().sortedByDescending { it.first }

    fun spentUntil(day: Int): Long = days.take(day).sum()

    fun byCategory(categories: List<Category>, income: Boolean = false): List<Pair<Category, Long>> {
        val sums = entries.filter { it.income == income }.groupBy { it.category }.mapValues { (_, all) -> all.sumOf { it.amount } }
        return categories.mapNotNull { one -> sums[one.id]?.let { one to it } }.sortedByDescending { it.second }
    }
}

/** How much is left of a budget, and what that means for each day that is left. */
data class Left(val budget: Long, val spent: Long, val days: Int) {
    val amount = budget - spent
    val perDay = if (days > 0 && amount > 0) amount / days else 0
    val share = if (budget > 0) (spent.toFloat() / budget) else 0f

    companion object {
        fun of(budget: Long, month: Month, today: LocalDate): Left {
            val days = when {
                month.month == YearMonth.from(today) -> month.month.lengthOfMonth() - today.dayOfMonth + 1
                month.month.isAfter(YearMonth.from(today)) -> month.month.lengthOfMonth()
                else -> 0
            }
            return Left(budget, month.spent, days)
        }
    }
}
