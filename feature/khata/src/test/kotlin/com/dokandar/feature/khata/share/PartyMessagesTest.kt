package com.dokandar.feature.khata.share

import androidx.test.core.app.ApplicationProvider
import com.dokandar.core.domain.model.PartyType
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val res get() = ApplicationProvider.getApplicationContext<android.content.Context>().resources

private fun customer(bangla: Boolean, previous: Long, gave: Long, got: Long, balance: Long) = ReceiptFacts(
    shop = if (bangla) "সজীব স্টোর" else "Sojib Store",
    date = if (bangla) "১৬ ডিসেম্বর, ২০২৬" else "16 December, 2026",
    time = if (bangla) "বিকাল ৪:১০" else "4:10 pm",
    name = if (bangla) "সাদিক" else "Sadiq",
    type = PartyType.CUSTOMER,
    previous = previous,
    gave = gave,
    got = got,
    balance = balance,
    bangla = bangla,
)

/** PRD "Messages sent to parties", Bangla (the default resources). */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "bn")
class PartyMessagesBanglaTest {
    @Test
    fun customerReceiptMatchesThePrd() {
        assertEquals(
            """
            সজীব স্টোর
            ১৬ ডিসেম্বর, ২০২৬, বিকাল ৪:১০
            সাদিক, আপনার হিসাব:
            আগের বাকি: ৳৫০০
            আজ নিলেন: ৳২০০
            আজ দিলেন: ৳৩০০
            বর্তমান বাকি: ৳৪০০
            ধন্যবাদ।
            """.trimIndent(),
            receiptMessage(res, customer(true, previous = -50_000, gave = 20_000, got = 30_000, balance = -40_000)),
        )
    }

    @Test
    fun customerLastLineForAdvanceAndSettled() {
        val advance = receiptMessage(res, customer(true, previous = 0, gave = 0, got = 50_000, balance = 50_000))
        assertEquals(listOf("আজ দিলেন: ৳৫০০", "আপনার জমা: ৳৫০০", "ধন্যবাদ।"), advance.lines().takeLast(3))
        val settled = receiptMessage(res, customer(true, previous = -50_000, gave = 0, got = 50_000, balance = 0))
        assertEquals("আপনার হিসাব পরিশোধ হয়েছে", settled.lines()[5])
        // No দিলাম line for a zero amount.
        assertEquals(7, settled.lines().size)
    }

    @Test
    fun supplierReceiptMatchesThePrd() {
        val facts = customer(true, previous = 10_000, gave = 100_000, got = 120_000, balance = 30_000)
            .copy(name = "প্রাণ", type = PartyType.SUPPLIER)
        assertEquals(
            """
            সজীব স্টোর
            ১৬ ডিসেম্বর, ২০২৬, বিকাল ৪:১০
            প্রাণ, লেনদেনের হিসাব:
            আগের পাওনা: ৳১০০
            মাল পেলাম: ৳১,২০০
            টাকা দিলাম: ৳১,০০০
            আপনার বর্তমান পাওনা: ৳৩০০
            """.trimIndent(),
            receiptMessage(res, facts),
        )
    }

    @Test
    fun reminderWithAndWithoutPaymentNumber() {
        assertEquals(
            """
            সম্মানিত সাদিক, সজীব স্টোর-এ আপনার বাকি ৳৩০০। সুবিধামতো পরিশোধের অনুরোধ রইল।
            বিকাশ/নগদ: 01000000000
            ধন্যবাদ।
            """.trimIndent(),
            reminderMessage(res, "সাদিক", "সজীব স্টোর", 30_000, "01000000000", bangla = true),
        )
        assertEquals(
            "সম্মানিত সাদিক, সজীব স্টোর-এ আপনার বাকি ৳৩০০। সুবিধামতো পরিশোধের অনুরোধ রইল।\nধন্যবাদ।",
            reminderMessage(res, "সাদিক", "সজীব স্টোর", 30_000, " ", bangla = true),
        )
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en")
class PartyMessagesEnglishTest {
    @Test
    fun customerReceiptInEnglish() {
        assertEquals(
            """
            Sojib Store
            16 December, 2026, 4:10 pm
            Sadiq, your account:
            Previous due: ৳500
            Taken today: ৳200
            Paid today: ৳300
            Current due: ৳400
            Thank you.
            """.trimIndent(),
            receiptMessage(res, customer(false, previous = -50_000, gave = 20_000, got = 30_000, balance = -40_000)),
        )
    }

    @Test
    fun supplierAndReminderInEnglish() {
        val facts = customer(false, previous = -90_000, gave = 0, got = 120_000, balance = 30_000)
            .copy(name = "Pran", type = PartyType.SUPPLIER)
        assertEquals(
            listOf("Our earlier advance: ৳900", "Goods received: ৳1,200", "Now owed to you: ৳300"),
            receiptMessage(res, facts).lines().drop(3),
        )
        assertEquals(
            "Dear Sadiq, your due at Sojib Store is ৳1,250.50. Please pay when convenient.\n" +
                "bKash/Nagad: 01000000000\nThank you.",
            reminderMessage(res, "Sadiq", "Sojib Store", 125_050, "01000000000", bangla = false),
        )
    }
}
