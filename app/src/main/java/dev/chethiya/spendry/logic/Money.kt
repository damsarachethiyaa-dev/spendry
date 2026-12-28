package dev.chethiya.spendry.logic

import java.text.DecimalFormat
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/** Money is always counted in whole hundredths. Decimal fractions cannot hold 0.1 exactly, and small errors add up. */
object Money {
    /** Every current currency that has at most two decimals. */
    val currencies: List<Currency> by lazy {
        Currency.getAvailableCurrencies().filter { it.defaultFractionDigits in 0..2 && it.numericCode != 0 && it.currencyCode !in OLD }.sortedBy { it.currencyCode }
    }
    private val OLD = setOf("XXX", "XTS", "XAU", "XAG", "XPT", "XPD", "XBA", "XBB", "XBC", "XBD", "XDR", "XSU", "XUA", "XFU", "XFO")

    fun ofLocale(locale: Locale): String =
        runCatching { Currency.getInstance(locale)?.currencyCode }.getOrNull()?.takeIf { code -> currencies.any { it.currencyCode == code } } ?: "USD"

    /** "LKR 1,250" or "€12.50". Zeros after the point are left out, because they say nothing. */
    fun format(amount: Long, currency: String, locale: Locale = Locale.getDefault()): String {
        val format = NumberFormat.getCurrencyInstance(locale) as DecimalFormat
        val unit = Currency.getInstance(currency)
        format.currency = unit
        val digits = if (amount % 100 == 0L) 0 else unit.defaultFractionDigits
        format.minimumFractionDigits = digits
        format.maximumFractionDigits = digits
        val text = format.format(amount / 100.0)
        // Some languages write "LKR1,250": a small space makes it easier to read.
        return text.replace(Regex("(?<=\\p{L})(?=\\d)|(?<=\\d)(?=\\p{L})"), "\u00A0")
    }
}

/** What has been typed on the number pad so far. */
data class Typed(val text: String = "", val decimals: Int = 2) {
    val amount: Long
        get() {
            val (whole, part) = text.split('.').let { it[0] to it.getOrElse(1) { "" } }
            return (whole.ifEmpty { "0" }).toLong() * 100 + part.padEnd(2, '0').toLong()
        }

    fun digit(digit: Char): Typed = when {
        '.' in text -> if (text.substringAfter('.').length < decimals) copy(text = text + digit) else this
        text == "0" -> copy(text = digit.toString())
        text.length < 9 -> copy(text = text + digit)
        else -> this
    }

    fun point(): Typed = if ('.' in text || decimals == 0) this else copy(text = text.ifEmpty { "0" } + ".")
    fun back(): Typed = copy(text = text.dropLast(1))

    /** With thousands separators, and exactly the decimals typed so far: "1,250.5" */
    fun shown(locale: Locale = Locale.getDefault()): String {
        if (text.isEmpty()) return "0"
        val symbols = (NumberFormat.getInstance(locale) as DecimalFormat).decimalFormatSymbols
        val whole = NumberFormat.getIntegerInstance(locale).format(text.substringBefore('.').ifEmpty { "0" }.toLong())
        return if ('.' in text) whole + symbols.decimalSeparator + text.substringAfter('.') else whole
    }

    companion object {
        fun of(amount: Long, decimals: Int): Typed {
            val part = (amount % 100).toString().padStart(2, '0').take(decimals).trimEnd('0')
            return Typed((amount / 100).toString() + if (part.isEmpty()) "" else ".$part", decimals)
        }
    }
}
