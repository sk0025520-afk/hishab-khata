package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

object BengaliFormat {
    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val bengaliMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল",
        "মে", "জুন", "জুলাই", "আগস্ট",
        "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val bengaliWeekdaysShort = arrayOf(
        "রবি", "সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি"
    )

    private val bengaliWeekdaysFull = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun localizeDigits(input: String, useBengali: Boolean): String =
        if (useBengali) toBengaliDigits(input) else input

    fun formatNumber(value: Double, useBengali: Boolean, decimals: Boolean = false): String {
        val pattern = if (decimals && value % 1.0 != 0.0) "#,##0.##" else "#,##0"
        val formatter = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
        val formatted = formatter.format(abs(value))
        return localizeDigits(formatted, useBengali)
    }

    fun formatTaka(
        amount: Double,
        useBengali: Boolean,
        includeSign: Boolean = false,
        isExpense: Boolean = false
    ): String {
        val numberStr = formatNumber(amount, useBengali, decimals = true)
        val sign = when {
            includeSign && isExpense -> "− "
            includeSign && !isExpense -> "+ "
            amount < 0 -> "− "
            else -> ""
        }
        return "${sign}৳ $numberStr"
    }

    fun formatPercent(value: Int, useBengali: Boolean): String =
        "${localizeDigits(value.toString(), useBengali)}%"

    fun toDateKey(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val d = cal.get(Calendar.DAY_OF_MONTH)
        return String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
    }

    fun todayDateKey(): String = toDateKey(System.currentTimeMillis())

    fun startOfDayMillis(epochMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = epochMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun monthKey(year: Int, monthZeroBased: Int): String =
        String.format(Locale.US, "%04d-%02d", year, monthZeroBased + 1)

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun shiftMonth(year: Int, monthZeroBased: Int, delta: Int): Pair<Int, Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            add(Calendar.MONTH, delta)
        }
        return cal.get(Calendar.YEAR) to cal.get(Calendar.MONTH)
    }

    fun formatMonthYear(year: Int, monthZeroBased: Int, useBengali: Boolean): String {
        val monthName = bengaliMonths[monthZeroBased.coerceIn(0, 11)]
        val yearStr = localizeDigits(year.toString(), useBengali)
        return "$monthName $yearStr"
    }

    fun formatShortWeekday(epochMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = epochMillis }
        val dow = (cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)
        return bengaliWeekdaysShort[dow]
    }

    fun formatDateLabel(dateKey: String, useBengali: Boolean): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val y = parts[0].toIntOrNull() ?: return dateKey
        val m = (parts[1].toIntOrNull() ?: return dateKey) - 1
        val d = parts[2].toIntOrNull() ?: return dateKey
        val monthName = bengaliMonths[m.coerceIn(0, 11)]
        return "${localizeDigits(d.toString(), useBengali)} $monthName ${localizeDigits(y.toString(), useBengali)}"
    }

    fun formatRelativeDayHeader(dateKey: String, useBengali: Boolean): String {
        val today = todayDateKey()
        if (dateKey == today) {
            return "আজ • ${formatShortDayMonth(dateKey, useBengali)}"
        }
        val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = toDateKey(yesterdayCal.timeInMillis)
        if (dateKey == yesterdayKey) {
            return "গতকাল • ${formatShortDayMonth(dateKey, useBengali)}"
        }
        val parts = dateKey.split("-")
        if (parts.size == 3) {
            val cal = Calendar.getInstance().apply {
                set(parts[0].toInt(), parts[1].toInt() - 1, parts[2].toInt())
            }
            val weekday = bengaliWeekdaysFull[(cal.get(Calendar.DAY_OF_WEEK) - 1).coerceIn(0, 6)]
            return "$weekday • ${formatDateLabel(dateKey, useBengali)}"
        }
        return formatDateLabel(dateKey, useBengali)
    }

    fun formatShortDayMonth(dateKey: String, useBengali: Boolean): String {
        val parts = dateKey.split("-")
        if (parts.size != 3) return dateKey
        val m = (parts[1].toIntOrNull() ?: return dateKey) - 1
        val d = parts[2].toIntOrNull() ?: return dateKey
        return "${localizeDigits(d.toString(), useBengali)} ${bengaliMonths[m.coerceIn(0, 11)]}"
    }

    fun isInLastDays(epochMillis: Long, days: Int): Boolean {
        val now = Calendar.getInstance()
        now.set(Calendar.HOUR_OF_DAY, 23)
        now.set(Calendar.MINUTE, 59)
        now.set(Calendar.SECOND, 59)
        now.set(Calendar.MILLISECOND, 999)
        val start = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -(days - 1))
        }
        return epochMillis in start.timeInMillis..now.timeInMillis
    }

    fun normalizeAmountInput(raw: String): String {
        val mapped = buildString {
            for (ch in raw) {
                val bnIdx = bengaliDigits.indexOf(ch)
                if (bnIdx >= 0) {
                    append(('0' + bnIdx))
                } else if (ch in '0'..'9' || ch == '.') {
                    append(ch)
                }
            }
        }
        val dotIndex = mapped.indexOf('.')
        return if (dotIndex == -1) {
            mapped.take(10)
        } else {
            val intPart = mapped.substring(0, dotIndex).take(9)
            val decPart = mapped.substring(dotIndex + 1).replace(".", "").take(2)
            "$intPart.$decPart"
        }
    }
}
