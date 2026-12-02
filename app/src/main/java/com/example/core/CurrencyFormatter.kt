package com.example.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

object CurrencyFormatter {

    fun formatPoisha(
        poisha: Long,
        symbol: String = "৳",
        privacyMode: Boolean = false,
        showSign: Boolean = false,
        useSouthAsianGrouping: Boolean = true
    ): String {
        if (privacyMode) {
            return "$symbol •••••"
        }
        val sign = when {
            poisha < 0 -> "-"
            showSign && poisha > 0 -> "+"
            else -> ""
        }
        val absPoisha = abs(poisha)
        val major = absPoisha / 100L
        val minor = absPoisha % 100L
        val majorFormatted = formatWithSeparators(major, useSouthAsianGrouping)
        val minorFormatted = minor.toString().padStart(2, '0')
        return "$sign$symbol$majorFormatted.$minorFormatted"
    }

    fun formatCompact(
        poisha: Long,
        symbol: String = "৳",
        privacyMode: Boolean = false
    ): String {
        if (privacyMode) return "$symbol•••"
        val sign = if (poisha < 0) "-" else ""
        val absTaka = abs(poisha) / 100.0
        return when {
            absTaka >= 10_000_000.0 -> "${sign}$symbol${String.format("%.1fCr", absTaka / 10_000_000.0)}"
            absTaka >= 100_000.0 -> "${sign}$symbol${String.format("%.1fL", absTaka / 100_000.0)}"
            absTaka >= 1_000.0 -> "${sign}$symbol${String.format("%.1fK", absTaka / 1_000.0)}"
            else -> formatPoisha(poisha, symbol = symbol, privacyMode = false)
        }
    }

    fun poishaToEditableString(poisha: Long): String {
        val bd = BigDecimal.valueOf(poisha).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        val stripped = bd.stripTrailingZeros()
        return if (stripped.scale() <= 0) stripped.toPlainString() else bd.toPlainString()
    }

    fun parseInputToPoisha(input: String): Long? {
        val cleaned = input.trim()
            .replace(",", "")
            .replace("৳", "")
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .replace("₹", "")
            .let { convertBengaliDigitsToLatin(it) }
        if (cleaned.isEmpty()) return null
        return try {
            val bd = BigDecimal(cleaned)
            bd.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).longValueExact()
        } catch (_: Exception) {
            null
        }
    }

    fun convertBengaliDigitsToLatin(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '০' -> sb.append('0')
                '১' -> sb.append('1')
                '২' -> sb.append('2')
                '৩' -> sb.append('3')
                '৪' -> sb.append('4')
                '৫' -> sb.append('5')
                '৬' -> sb.append('6')
                '৭' -> sb.append('7')
                '৮' -> sb.append('8')
                '৯' -> sb.append('9')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun formatWithSeparators(value: Long, southAsian: Boolean): String {
        val s = value.toString()
        if (s.length <= 3) return s
        if (!southAsian) {
            return s.reversed().chunked(3).joinToString(",").reversed()
        }
        val lastThree = s.takeLast(3)
        val rest = s.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }
}
