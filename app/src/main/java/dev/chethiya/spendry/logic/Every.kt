package dev.chethiya.spendry.logic

import java.time.LocalDate

enum class Every(val label: String) {
    WEEK("Every week"), MONTH("Every month"), YEAR("Every year");

    /**
     * The date of the n-th time, always counted from the first one. Counting from the one before would turn
     * a rent paid on the 31st into the 28th for ever, once February has passed.
     */
    fun date(first: LocalDate, n: Int): LocalDate = when (this) {
        WEEK -> first.plusWeeks(n.toLong())
        MONTH -> first.plusMonths(n.toLong())
        YEAR -> first.plusYears(n.toLong())
    }

    /** All dates from the n-th time until today. */
    fun due(first: LocalDate, n: Int, today: LocalDate): List<LocalDate> =
        generateSequence(n) { it + 1 }.map { date(first, it) }.takeWhile { !it.isAfter(today) }.take(2000).toList()
}
