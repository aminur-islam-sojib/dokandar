package com.dokandar.core.domain.format

import com.dokandar.core.domain.model.MILLI_PER_UNIT
import com.dokandar.core.domain.model.PAISA_PER_TAKA
import kotlin.math.abs
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * Numbers, money and dates for screens, receipts and PDFs (R-M2, F20).
 * Hand-written rather than ICU, so output is identical on every Android version and testable on the JVM.
 */
object BnFormat {
    private val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val monthsBn = listOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর",
    )
    private val monthsBnShort = listOf(
        "জানু", "ফেব্রু", "মার্চ", "এপ্রি", "মে", "জুন",
        "জুলাই", "আগ", "সেপ্টে", "অক্টো", "নভে", "ডিসে",
    )

    /** Monday first, as kotlinx DayOfWeek. */
    private val weekdaysBn = listOf("সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার", "রবিবার")
    private val weekdaysEn = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    private val monthsEn = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /** Western digits to Bangla digits when [bangla] is on (F20 digits setting). */
    fun digits(s: String, bangla: Boolean): String = if (!bangla) {
        s
    } else {
        buildString(s.length) {
            s.forEach {
                append(
                    if (it in
                        '0'..'9'
                    ) {
                        bnDigits[it - '0']
                    } else {
                        it
                    },
                )
            }
        }
    }

    /** Lakh grouping: 1234567 → "12,34,567". */
    fun groupLakh(n: Long): String {
        require(n >= 0) { "groupLakh takes a non-negative number" }
        val s = n.toString()
        if (s.length <= 3) return s
        val head = s.dropLast(3).reversed().chunked(2).joinToString(",").reversed()
        return "$head,${s.takeLast(3)}"
    }

    /**
     * R-M2: "৳১,২০০.০০" in ledgers, receipts and PDFs ([alwaysDecimals] = true);
     * "৳১,২০০" on cards and list rows when the paisa part is zero.
     * The sign is never shown: the পাবো / দেবো word and colour carry it.
     */
    fun money(paisa: Long, bangla: Boolean = true, alwaysDecimals: Boolean = false): String {
        val abs = abs(paisa)
        val frac = abs % PAISA_PER_TAKA
        val body = groupLakh(abs / PAISA_PER_TAKA) +
            if (alwaysDecimals || frac != 0L) "." + frac.toString().padStart(2, '0') else ""
        return "৳" + digits(body, bangla)
    }

    /** R-S5: 2500 milli → "২.৫", 10000 → "১০", 1234567890 → "১২,৩৪,৫৬৭.৮৯". Trailing zeros dropped. */
    fun quantity(milli: Long, bangla: Boolean = true): String {
        val abs = abs(milli)
        val frac = (abs % MILLI_PER_UNIT).toString().padStart(3, '0').trimEnd('0')
        val body = groupLakh(abs / MILLI_PER_UNIT) + if (frac.isEmpty()) "" else ".$frac"
        return digits(if (milli < 0) "-$body" else body, bangla)
    }

    /** 2026-12-15 → "১৫ ডিসেম্বর, ২০২৬" (Bangla) or "15 December, 2026". */
    fun date(d: LocalDate, bangla: Boolean = true): String {
        val month = (if (bangla) monthsBn else monthsEn)[d.month.number - 1]
        return digits("${d.day}", bangla) + " " + month + ", " + digits("${d.year}", bangla)
    }

    /** 2026-12-15 → "১৫ ডিসেম্বর, মঙ্গলবার" (Bangla) or "15 December, Tuesday", for the S10 date switcher. */
    fun dayMonthWeekday(d: LocalDate, bangla: Boolean = true): String =
        dayMonth(d, bangla) + ", " + (if (bangla) weekdaysBn else weekdaysEn)[d.dayOfWeek.ordinal]

    /** 2026-12-15 → "১৫ ডিসেম্বর" (Bangla) or "15 December", for the খাতা header date. */
    fun dayMonth(d: LocalDate, bangla: Boolean = true): String {
        val month = (if (bangla) monthsBn else monthsEn)[d.month.number - 1]
        return digits("${d.day}", bangla) + " " + month
    }

    /**
     * S06 entry time: "সকাল ১১:০০", "দুপুর ১:০৫", "বিকাল ৪:১০", "সন্ধ্যা ৬:৩০", "রাত ৯:১৫"
     * (12-hour clock with the part of the day), or "11:00 am" / "4:10 pm" in English.
     */
    fun time(hour: Int, minute: Int, bangla: Boolean = true): String {
        require(hour in 0..23 && minute in 0..59) { "Not a time of day: $hour:$minute" }
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        val clock = "$h12:" + minute.toString().padStart(2, '0')
        if (!bangla) return clock + if (hour < 12) " am" else " pm"
        val part = when (hour) {
            in 5..11 -> "সকাল"
            in 12..14 -> "দুপুর"
            in 15..17 -> "বিকাল"
            in 18..19 -> "সন্ধ্যা"
            else -> "রাত"
        }
        return part + " " + digits(clock, true)
    }

    /** 01711000000 → "০১৭১১-০০০০০০"; anything that is not 11 digits is shown as saved. */
    fun phone(phone: String, bangla: Boolean = true): String = digits(
        if (phone.length == 11 &&
            phone.all { it in '0'..'9' }
        ) {
            phone.take(5) + "-" + phone.drop(5)
        } else {
            phone
        },
        bangla,
    )

    /** 2026-12-15 → "১৫ ডিসে" for list rows, without the year. */
    fun shortDate(d: LocalDate, bangla: Boolean = true): String {
        val i = d.month.number - 1
        val short = if (bangla) monthsBnShort[i] else monthsEn[i].take(3)
        return digits("${d.day}", bangla) + " " + short
    }
}
