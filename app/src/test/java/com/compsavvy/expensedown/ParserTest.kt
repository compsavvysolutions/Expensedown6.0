package com.compsavvy.expensedown

import com.compsavvy.expensedown.core.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

/**
 * Line data below is taken from real OCR output of the supplied PhonePe screenshots, including the typical
 * misreads of the rupee sign (₹145 -> "7145", ₹220 -> "~220", ₹100 dropped).
 */
class ScreenshotParserTest {
    private val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 27, 10, 0, 0) }.timeInMillis
    private fun l(t: String, left: Int, top: Int, right: Int, bottom: Int) =
        OcrLine(t, left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat())

    private val screen = listOf(
        l("History", 24, 94, 102, 116),
        l("Paid to", 114, 312, 166, 325), l("SADGURU DAIRY", 114, 337, 295, 354), l("7145", 525, 337, 575, 354),
        l("Debited from", 448, 375, 546, 388), l("20 Nov", 114, 376, 168, 388),
        l("Paid to", 114, 621, 166, 634), l("JASLOK SWEET DRYFRUIT AND N...", 114, 646, 497, 663),
        l("Debited from", 448, 684, 546, 697), l("20 Nov", 114, 685, 168, 697),
        l("Paid to", 114, 775, 166, 788), l("Asha Ravi Kulkarni", 115, 800, 331, 822), l("~220", 520, 801, 575, 817),
        l("Debited from", 448, 839, 546, 852), l("20 Nov", 114, 839, 168, 852),
        l("Paid to", 114, 930, 166, 943), l("Rupesh super", 115, 955, 260, 976), l("market", 269, 955, 340, 972),
        l("100", 524, 955, 575, 972), l("Debited from", 448, 993, 546, 1006), l("20 Nov", 114, 994, 168, 1006),
        l("Payment to", 114, 1085, 200, 1101), l("Rupesh super market", 115, 1110, 340, 1131), l("~100", 524, 1110, 575, 1126),
        l("Failed", 503, 1148, 546, 1161), l("20 Nov", 114, 1148, 168, 1161),
        l("Home", 39, 1251, 84, 1264), l("Search", 156, 1251, 209, 1264), l("History", 520, 1251, 578, 1267)
    )

    @Test fun readsAllRowsAndSkipsFailed() {
        val r = ScreenshotParser.parse(screen, 610, 1356, now)
        assertEquals(1, r.failedSkipped)
        assertEquals(4, r.entries.size)
        assertTrue(r.entries.all { !it.income })
    }

    @Test fun repairsMisreadRupeeSign() {
        val e = ScreenshotParser.parse(screen, 610, 1356, now).entries
        assertEquals(145.0, e[0].amount!!, 0.001)    // "7145" -> 145
        assertNull(e[1].amount)                        // not read -> flagged, never invented
        assertTrue(e[1].uncertain)
        assertEquals(220.0, e[2].amount!!, 0.001)    // "~220" -> 220
        assertEquals(100.0, e[3].amount!!, 0.001)    // "100" (₹ dropped) stays 100
    }

    @Test fun joinsWrappedNamesAndDates() {
        val e = ScreenshotParser.parse(screen, 610, 1356, now).entries
        assertEquals("Rupesh super market", e[3].merchant)
        val c = Calendar.getInstance().apply { timeInMillis = e[0].dateMillis }
        assertEquals(Calendar.NOVEMBER, c.get(Calendar.MONTH))
        assertEquals(20, c.get(Calendar.DAY_OF_MONTH))
        assertEquals(2026, c.get(Calendar.YEAR))
    }

    @Test fun receivedMoneyIsIncomeNotExpense() {
        val lines = listOf(
            l("Received from", 114, 600, 230, 625), l("RAHUL MOHAN DESAI", 114, 630, 450, 652),
            l("+ ₹7,400", 470, 630, 575, 652), l("23 Nov", 114, 670, 168, 685), l("Credited to", 460, 670, 546, 685),
            l("Paid to", 114, 760, 166, 775), l("Pema Ram", 114, 790, 230, 810), l("₹30", 530, 790, 575, 810),
            l("21 Nov", 114, 830, 168, 845), l("Debited from", 448, 830, 546, 845)
        )
        val r = ScreenshotParser.parse(lines, 610, 1356, now).entries
        assertTrue(r[0].income); assertEquals(7400.0, r[0].amount!!, 0.001)
        assertFalse(r[1].income); assertEquals(30.0, r[1].amount!!, 0.001)
    }

    @Test fun relativeDates() {
        val d = ScreenshotParser.resolveDate("1 day ago", now)
        val c = Calendar.getInstance().apply { timeInMillis = d }
        assertEquals(26, c.get(Calendar.DAY_OF_MONTH))
    }
}

class TextParserTest {
    private val now = System.currentTimeMillis()

    @Test fun notificationExpense() {
        val d = UpiTextParser.parse("Paid ₹500 to Nandini Super Mart", now)!!
        assertEquals(500.0, d.amount, 0.001); assertEquals("EXPENSE", d.type); assertEquals("Nandini Super Mart", d.merchant)
    }

    @Test fun notificationIncome() {
        val d = UpiTextParser.parse("Received ₹7,400 from RAHUL DESAI", now)!!
        assertEquals("INCOME", d.type); assertEquals(7400.0, d.amount, 0.001)
    }

    @Test fun bankSms() {
        val d = UpiTextParser.parse("Rs.250.00 debited from A/c XX1234 on 18-11-26 to VPA nandini@okhdfc (UPI Ref 123456).", now)!!
        assertEquals("EXPENSE", d.type); assertEquals(250.0, d.amount, 0.001)
    }

    @Test fun failedPaymentsIgnored() {
        assertNull(UpiTextParser.parse("Payment of ₹306 to Naaj failed", now))
    }

    @Test fun englishMessage() {
        val d = FreeTextParser.parse("spent ₹250 on lunch", now).single()
        assertEquals(250.0, d.amount, 0.001); assertEquals("EXPENSE", d.type)
        assertEquals("Food & Dining", Categorizer.guess(d.merchant, d.type))
    }

    @Test fun hindiDevanagariDigits() {
        val d = FreeTextParser.parse("आज चाय पर ₹२० खर्च किए", now).single()
        assertEquals(20.0, d.amount, 0.001); assertEquals("EXPENSE", d.type)
    }

    @Test fun marathiSalaryIsIncome() {
        val d = FreeTextParser.parse("पगार 50000 मिळाले", now).single()
        assertEquals("INCOME", d.type); assertEquals("Salary", Categorizer.guess(d.merchant, d.type))
    }

    @Test fun multipleLines() {
        assertEquals(3, FreeTextParser.parse("lunch 200\nauto 50\ntea 20", now).size)
    }

    @Test fun categories() {
        assertEquals("Groceries", Categorizer.guess("NANDINI SUPER MART", "EXPENSE"))
        assertEquals("Fuel", Categorizer.guess("HP Highway Services", "EXPENSE"))
        assertEquals("Medical", Categorizer.guess("Paras medical", "EXPENSE"))
        assertEquals("Transfers", Categorizer.guess("Asha Ravi Kulkarni", "EXPENSE"))
        assertEquals("Food & Dining", Categorizer.guess("Burger King", "EXPENSE"))
    }
}
