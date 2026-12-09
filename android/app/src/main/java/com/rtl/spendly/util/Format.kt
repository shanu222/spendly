package com.rtl.spendly.util

import java.text.DecimalFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

val CURRENCIES = listOf(
    "PKR" to "Pakistani rupee", "USD" to "US dollar", "EUR" to "Euro", "GBP" to "British pound", "AED" to "UAE dirham", "SAR" to "Saudi riyal",
    "INR" to "Indian rupee", "BDT" to "Bangladeshi taka", "CAD" to "Canadian dollar", "AUD" to "Australian dollar", "MYR" to "Malaysian ringgit", "TRY" to "Turkish lira",
)

val PAYMENT_METHODS = listOf("cash" to "Cash", "card" to "Card", "bank_transfer" to "Bank transfer", "wallet" to "Mobile wallet")

fun currencySymbol(code: String): String = when (code) {
    "PKR" -> "Rs"
    "USD", "CAD", "AUD" -> "$"
    "EUR" -> "€"
    "GBP" -> "£"
    "INR" -> "₹"
    "BDT" -> "৳"
    "TRY" -> "₺"
    "MYR" -> "RM"
    else -> code
}

private val whole = DecimalFormat("#,##0")
private val twoDp = DecimalFormat("#,##0.00")
private val oneDp = DecimalFormat("#,##0.#")

/** Formats an amount held in minor units (paisa / cents), the way the web app does. */
fun money(minor: Long, currency: String, compact: Boolean = false, signed: Boolean = false): String {
    val v = minor / 100.0
    val sym = currencySymbol(currency)
    val sep = if (sym.length > 1) " " else ""
    val a = abs(v)
    val num = when {
        compact && a >= 1_000_000_000 -> oneDp.format(a / 1_000_000_000) + "B"
        compact && a >= 1_000_000 -> oneDp.format(a / 1_000_000) + "M"
        compact && a >= 10_000 -> oneDp.format(a / 1_000) + "K"
        a >= 1000 || currency == "PKR" || v == Math.floor(v) -> whole.format(a.roundToLong())
        else -> twoDp.format(a)
    }
    val sign = if (v < 0) "−" else if (signed && v > 0) "+" else ""
    return "$sign$sym$sep$num"
}

/** Minor units to a plain editable number, e.g. 125000 -> "1250". */
fun toMajor(minor: Long?): String {
    if (minor == null || minor == 0L) return ""
    val v = minor / 100.0
    return if (v == Math.floor(v)) v.toLong().toString() else "%.2f".format(Locale.US, v)
}

fun cleanAmount(s: String): String {
    val t = s.replace(",", "").filter { it.isDigit() || it == '.' }
    val i = t.indexOf('.')
    return if (i < 0) t.take(12) else t.substring(0, i + 1).take(13) + t.substring(i + 1).replace(".", "").take(2)
}

fun today(): LocalDate = LocalDate.now()
fun todayIso(): String = today().toString()
fun thisMonth(): String = YearMonth.now().toString()

fun shiftMonth(m: String, delta: Long): String = YearMonth.parse(m).plusMonths(delta).toString()

fun monthLabel(m: String, short: Boolean = false): String = runCatching {
    YearMonth.parse(m).format(DateTimeFormatter.ofPattern(if (short) "MMM" else "MMMM yyyy", Locale.ENGLISH))
}.getOrDefault(m)

fun prettyDate(iso: String, full: Boolean = false): String = runCatching {
    val d = LocalDate.parse(iso)
    val t = today()
    if (!full && d == t) return "Today"
    if (!full && d == t.minusDays(1)) return "Yesterday"
    val pattern = if (full || d.year != t.year) "d MMM yyyy" else "EEE, d MMM"
    d.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
}.getOrDefault(iso)

fun daysUntil(iso: String): Long = runCatching { ChronoUnit.DAYS.between(today(), LocalDate.parse(iso)) }.getOrDefault(0)

fun dueText(iso: String): String {
    val d = daysUntil(iso)
    return when {
        d < 0 -> "Overdue since ${prettyDate(iso)}"
        d == 0L -> "Due today"
        d == 1L -> "Due tomorrow"
        else -> "Due in $d days"
    }
}

fun pctText(v: Double?): String = if (v == null) "—" else "${if (v == Math.floor(v)) v.toLong().toString() else oneDp.format(v)}%"

fun greeting(): String {
    val h = java.time.LocalTime.now().hour
    return if (h < 12) "Good morning" else if (h < 17) "Good afternoon" else "Good evening"
}
