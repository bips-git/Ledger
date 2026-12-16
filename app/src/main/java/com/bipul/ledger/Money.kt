package com.bipul.ledger

import android.icu.text.NumberFormat
import android.icu.util.ULocale
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

object Money {
    private val nf = NumberFormat.getNumberInstance(ULocale("en_IN")).apply {
        minimumFractionDigits = 2; maximumFractionDigits = 2
    }

    /** "1,234.50" → 123450 paise. Null when invalid, zero, negative or more than 2 decimals. */
    fun parse(s: String): Long? = parseSigned(s)?.takeIf { it > 0 }

    /** Like [parse] but allows zero and negatives; blank means 0. */
    fun parseSigned(s: String): Long? {
        val clean = s.trim().replace(",", "")
        if (clean.isEmpty()) return 0
        return try {
            val bd = BigDecimal(clean)
            if (bd.scale() > 2) return null
            bd.movePointRight(2).longValueExact().takeIf { kotlin.math.abs(it) <= Db.MAX_AMOUNT }
        } catch (e: Exception) {
            null
        }
    }

    fun format(paise: Long, symbol: String): String =
        (if (paise < 0) "-" else "") + symbol + nf.format(BigDecimal.valueOf(abs(paise), 2))

    /** For an edit box: 123450 → "1234.50". */
    fun plain(paise: Long): String = BigDecimal.valueOf(paise, 2).toPlainString()
}

object Dates {
    private val sameYear = DateTimeFormatter.ofPattern("EEE, d MMM")
    private val otherYear = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

    fun label(iso: String): String {
        val d = LocalDate.parse(iso)
        val today = LocalDate.now()
        return when (d) {
            today -> "Today"
            today.minusDays(1) -> "Yesterday"
            else -> d.format(if (d.year == today.year) sameYear else otherYear)
        }
    }
}
