package com.compsavvy.expensedown.core

import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

/** One recognised line of text with its pixel box (from ML Kit). */
data class OcrLine(val text: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerY: Float get() = (top + bottom) / 2f
}

/** An entry ready to be stored (type is "EXPENSE" or "INCOME"). */
data class Draft(
    val amount: Double,
    val type: String,
    val merchant: String,
    val dateMillis: Long,
    val uncertain: Boolean = false,
    val note: String = ""
)

data class ParsedEntry(
    val merchant: String,
    val amount: Double?,
    val income: Boolean,
    val dateMillis: Long,
    val uncertain: Boolean
)

data class ParseResult(val entries: List<ParsedEntry>, val failedSkipped: Int, val anchorsFound: Int)

/**
 * Reads UPI "History" style screens (PhonePe / GPay / Paytm layouts):
 *
 *   Paid to            ₹39
 *   NANDINI SUPER MART
 *   18 Nov             Debited from [bank]
 *
 * Every row starts with an "anchor" line (Paid to / Payment to / Received from). Everything
 * between one anchor and the next belongs to that row. Direction comes from the anchor and the
 * "Debited / Credited" label, failed payments are dropped, and received money is INCOME so it
 * never counts as an expense.
 *
 * OCR engines very often misread the rupee sign "₹" as 7, 2, %, ~, = or drop it entirely
 * (₹145 -> "7145"). Because the glyph is always drawn in this layout we compare the pixel width of
 * the amount with the number of characters recognised to decide whether the first character is
 * really a digit. Doubtful amounts are flagged so they are never auto-added unchecked.
 */
object ScreenshotParser {
    private val ANCHOR = Regex(
        """^(paid to|payment to|payment from|received from|sent to|money sent|money received|paid|received)\b\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val DATE = Regex(
        """^(\d{1,2})\s*(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\.?(?:\s*,?\s*(\d{4}))?$""",
        RegexOption.IGNORE_CASE
    )
    private val REL = Regex("""^(\d+)\s*(day|hour|hr|min|minute)s?\s*ago$""", RegexOption.IGNORE_CASE)
    private val STATUS = Regex("""debited|credited|failed|pending|refund""", RegexOption.IGNORE_CASE)
    private val NAV = Regex("""^(home|search|alerts|history|scan|pay)$""", RegexOption.IGNORE_CASE)
    private val HAS_WORD = Regex("""[A-Za-z]{3}""")
    private val FALLBACK_AMOUNT = Regex("""(?:₹|Rs\.?)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    /** Average digit width divided by glyph height, measured on real UPI screenshots. */
    private const val DIGIT_WIDTH_RATIO = 0.78f

    fun parse(lines: List<OcrLine>, width: Int, height: Int, now: Long): ParseResult {
        val w = width.toFloat()
        val h = height.toFloat()
        val u = w / 610f   // scale relative to the reference screenshots
        var all = lines.filter { it.text.isNotBlank() }.sortedBy { it.top }

        // Cut off the app's bottom navigation bar (Home / Search / Alerts / History).
        val navTop = all.filter { it.top > h * 0.75f && NAV.matches(it.text.trim()) }.minOfOrNull { it.top }
        if (navTop != null) all = all.filter { it.top < navTop - 50f * u }

        val anchors = all.filter { it.left < w * 0.35f && ANCHOR.matches(it.text.trim()) }
        val gaps = anchors.zipWithNext { a, b -> b.top - a.top }.sorted()
        val typicalGap = if (gaps.isNotEmpty()) gaps[gaps.size / 2] else h * 0.115f

        val out = ArrayList<ParsedEntry>()
        var failed = 0
        for ((i, a) in anchors.withIndex()) {
            val start = a.top - 4f * u
            val end = (if (i + 1 < anchors.size) anchors[i + 1].top else a.top + typicalGap) - 4f * u
            val region = all.filter { it !== a && it.top >= start && it.top < end }
            val m = ANCHOR.matchEntire(a.text.trim()) ?: continue
            val kind = m.groupValues[1].lowercase(Locale.ROOT)
            val rest = m.groupValues[2].trim()
            var income = kind.startsWith("received") || kind == "payment from" || kind == "money received"

            val nameParts = ArrayList<OcrLine>()
            if (rest.isNotEmpty()) nameParts.add(OcrLine(rest, a.left, a.top, a.right, a.bottom))
            var status = ""
            var dateText: String? = null
            var amount: Double? = null
            var uncertain = false
            var amountSeen = false

            for (x in region) {
                val t = x.text.trim()
                val onRight = x.left > w * 0.55f
                if (STATUS.containsMatchIn(t) && (onRight || t.length < 20)) {
                    status += " " + t.lowercase(Locale.ROOT)
                    continue
                }
                if (DATE.matches(t) || REL.matches(t)) {
                    dateText = t
                    continue
                }
                if (!amountSeen && t.any { it.isDigit() } && !HAS_WORD.containsMatchIn(t) && x.left > w * 0.45f) {
                    val (value, doubt) = parseAmount(t, x.width, x.height)
                    amount = value
                    uncertain = doubt
                    amountSeen = true
                    continue
                }
                if (x.left < w * 0.6f && isNameLike(t)) nameParts.add(x)
            }
            if (amount == null) {
                for (x in region) {
                    val f = FALLBACK_AMOUNT.find(x.text) ?: continue
                    amount = f.groupValues[1].replace(",", "").toDoubleOrNull()
                    if (amount != null) break
                }
            }
            if (status.contains("failed")) {
                failed++
                continue
            }
            if (status.contains("credited")) income = true

            out.add(
                ParsedEntry(
                    merchant = joinName(nameParts).ifBlank { "Unknown" },
                    amount = amount,
                    income = income,
                    dateMillis = resolveDate(dateText, now),
                    uncertain = uncertain || amount == null
                )
            )
        }
        return ParseResult(out, failed, anchors.size)
    }

    private fun isNameLike(t: String): Boolean {
        val letters = t.count { it.isLetter() }
        val alnum = t.count { it.isLetterOrDigit() }
        if (letters >= 2 && alnum.toFloat() / t.length >= 0.6f) return true
        return t.length >= 8 && t.all { it.isDigit() }          // a phone-number style payee
    }

    private fun joinName(parts: List<OcrLine>): String {
        val sorted = parts.sortedBy { it.top }
        val rows = ArrayList<MutableList<OcrLine>>()
        for (p in sorted) {
            val row = rows.lastOrNull()
            if (row != null && abs(row[0].centerY - p.centerY) < 0.6f * max(p.height, 1f)) row.add(p)
            else rows.add(mutableListOf(p))
        }
        return rows.joinToString(" ") { r -> r.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }.trim()
    }

    private fun weight(s: String): Float =
        s.fold(0f) { acc, c -> acc + if (c == '.' || c == ',') 0.4f else 1f }

    /** Returns (amount, doubtful). */
    internal fun parseAmount(text: String, boxWidth: Float, boxHeight: Float): Pair<Double?, Boolean> {
        val t = text.trim().replace(Regex("""^[+\-–]\s*"""), "")
        if (t.isEmpty()) return null to false
        val est = boxWidth / (DIGIT_WIDTH_RATIO * boxHeight.coerceAtLeast(1f))
        var core = t.filter { it.isDigit() || it == '.' || it == ',' }
        if (core.isEmpty()) return null to false
        var uncertain = false
        if (!t[0].isDigit()) {
            // clearly a symbol (₹ % ~ = £ ...) -> drop it
            val rest = t.substring(1).filter { it.isDigit() || it == '.' || it == ',' }
            if (rest.isNotEmpty()) core = rest
        } else {
            val gap = est - weight(core)
            if (gap < 0.6f) core = core.substring(1)        // box holds one more glyph than the text -> first digit is a misread ₹
            if (abs(gap) > 0.3f && abs(gap) < 0.9f) uncertain = true
        }
        core = core.trim('.', ',')
        if (core.isEmpty()) return null to true
        val normalized = when {
            Regex(""",\d{3}(\.|$)""").containsMatchIn(core) -> core.replace(",", "")
            Regex(""",\d{1,2}$""").containsMatchIn(core) -> core.replace(",", ".")
            else -> core.replace(",", "")
        }
        return normalized.toDoubleOrNull() to uncertain
    }

    private fun noon(ms: Long): Long {
        val c = Calendar.getInstance()
        c.timeInMillis = ms
        c.set(Calendar.HOUR_OF_DAY, 12); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun resolveDate(text: String?, now: Long): Long {
        if (text == null) return noon(now)
        REL.matchEntire(text)?.let { m ->
            val n = m.groupValues[1].toInt()
            return if (m.groupValues[2].lowercase(Locale.ROOT) == "day") noon(now - n * 86_400_000L) else noon(now)
        }
        DATE.matchEntire(text)?.let { m ->
            val day = m.groupValues[1].toInt().coerceIn(1, 31)
            val mon = MONTHS.indexOf(m.groupValues[2].lowercase(Locale.ROOT)).coerceAtLeast(0)
            val yearText = m.groupValues[3]
            fun make(y: Int): Long {
                val c = Calendar.getInstance()
                c.clear()
                c.set(y, mon, day, 12, 0, 0)
                return c.timeInMillis
            }
            if (yearText.isNotEmpty()) return make(yearText.toInt())
            val currentYear = Calendar.getInstance().also { it.timeInMillis = now }.get(Calendar.YEAR)
            var ms = make(currentYear)
            if (ms > now + 36L * 3_600_000L) ms = make(currentYear - 1)   // "28 Dec" seen in January = last year
            return ms
        }
        return noon(now)
    }
}

/** Payment notifications (PhonePe, GPay, Paytm...) and bank SMS such as "Rs 500 debited from A/c ...". */
object UpiTextParser {
    private val CUR = Regex("""(?:₹|rs\.?|inr)\s*([\d,]+(?:\.\d{1,2})?)""", RegexOption.IGNORE_CASE)
    private val BAD = Regex(
        """\b(failed|declined|unsuccessful|requested|request|otp|will be|reversed|pending|expires?|reminder|due)\b""",
        RegexOption.IGNORE_CASE
    )
    private val INCOME = Regex("""\b(received|credited|paid you|sent you|deposited|refunded)\b""", RegexOption.IGNORE_CASE)
    private val EXPENSE = Regex("""\b(paid|sent|debited|spent|withdrawn|purchase|payment of|transferred)\b""", RegexOption.IGNORE_CASE)
    private val TO = Regex(
        """\b(?:to|at|towards)\s+(?:vpa\s+)?(.+?)(?=\s+(?:on|via|using|ref|from|upi|a/c|ac)\b|[.,]|$)""",
        RegexOption.IGNORE_CASE
    )
    private val FROM = Regex(
        """\b(?:from|by)\s+(?:vpa\s+)?(.+?)(?=\s+(?:on|via|using|ref|to|upi|a/c|ac)\b|[.,]|$)""",
        RegexOption.IGNORE_CASE
    )
    private val PAID_YOU = Regex("""^(.+?)\s+(?:paid|sent)\s+you""", RegexOption.IGNORE_CASE)

    fun parse(text: String, now: Long = System.currentTimeMillis()): Draft? {
        val t = text.replace('\n', ' ').replace(Regex("""\s+"""), " ").trim()
        if (t.isEmpty() || BAD.containsMatchIn(t)) return null
        val m = CUR.find(t) ?: return null
        val amount = m.groupValues[1].replace(",", "").trimEnd('.').toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null
        val income = INCOME.containsMatchIn(t)
        val expense = EXPENSE.containsMatchIn(t)
        if (!income && !expense) return null
        val raw = if (income) {
            PAID_YOU.find(t)?.groupValues?.get(1) ?: FROM.find(t)?.groupValues?.get(1)
        } else {
            TO.find(t)?.groupValues?.get(1)
        }
        val merchant = clean(raw ?: "").ifBlank { if (income) "UPI credit" else "UPI payment" }
        return Draft(amount, if (income) "INCOME" else "EXPENSE", merchant, now, false, t.take(140))
    }

    private fun clean(s: String): String {
        var r = s.replace(Regex("""\(.*?\)"""), "").trim()
        if (r.contains("@")) r = r.substringBefore("@")
        r = r.replace('_', ' ').replace(Regex("""\s+"""), " ").trim(' ', '.', ',', '-')
        if (r.length > 40) r = r.take(40)
        val allLower = r.isNotBlank() && r.all { !it.isLetter() || it.isLowerCase() }
        return if (allLower) r.split(" ").joinToString(" ") { w -> w.replaceFirstChar { c -> c.uppercase() } } else r
    }
}

/**
 * Understands short free-form messages in many languages ("spent 250 on lunch", "आज चाय पर 20 रुपये खर्च किए",
 * "पगार 50000 मिळाले"). Non-ASCII digits are normalised first. For full accuracy in every language the app can
 * additionally ask the Gemini API (see GeminiClient) - this parser is the offline fallback.
 */
object FreeTextParser {
    private val AMT = Regex(
        """(₹|rs\.?|inr|rupees?|रु\.?|रुपये|रुपए|\$|usd|€|eur|£)?\s*(\d[\d,]*(?:\.\d{1,2})?)\s*(₹|rs\b|rupees?|रुपये|रुपए|/-)?""",
        RegexOption.IGNORE_CASE
    )
    private val LEADING_BULLET = Regex("""^\s*(?:\d+[.)]|[-*•])\s+""")
    private val INCOME_WORDS = listOf(
        "received", "got paid", "credited", "salary", "earned", "income", "refund", "bonus", "deposit",
        "मिले", "मिला", "मिली", "प्राप्त", "कमाए", "कमाया", "वेतन", "सैलरी", "तनख्वाह", "जमा", "मिळाले", "मिळाली", "पगार",
        "கிடைத்தது", "சம்பளம்", "లభించింది", "జీతం", "ಸಂಬಳ", "ಬಂದಿದೆ", "পেয়েছি", "বেতন",
        "recibí", "recibido", "salario", "ingreso", "reçu", "salaire", "erhalten", "gehalt",
        "استلمت", "راتب", "получил", "зарплата", "收到", "工资", "受け取", "給料"
    )
    private val YESTERDAY = listOf("yesterday", "ayer", "hier", "gestern", "कल", "काल", "நேற்று", "నిన్న", "ನಿನ್ನೆ", "昨天", "昨日", "вчера", "أمس")
    private val FILLER = Regex(
        """\b(i|spent|spend|paid|pay|for|on|at|to|the|a|an|of|today|yesterday|rupees?|rs|inr|received|got|from|my|me)\b""",
        RegexOption.IGNORE_CASE
    )

    fun normalizeDigits(s: String): String = buildString {
        for (c in s) {
            val d = if (c.isDigit()) Character.digit(c, 10) else -1
            if (d >= 0) append('0' + d) else append(c)
        }
    }

    fun parse(text: String, now: Long = System.currentTimeMillis()): List<Draft> {
        val norm = normalizeDigits(text)
        val lines = norm.split('\n', ';').map { it.replace(LEADING_BULLET, "").trim() }.filter { it.isNotEmpty() }
        val numbered = lines.filter { l -> l.any { it.isDigit() } }
        val units = if (numbered.size > 1) numbered else listOf(norm.trim())
        return units.mapNotNull { parseOne(it, now) }
    }

    private fun parseOne(s: String, now: Long): Draft? {
        val candidates = AMT.findAll(s).filter { m ->
            val after = s.substring(m.range.last + 1).trimStart().lowercase(Locale.ROOT)
            val before = if (m.range.first > 0) s[m.range.first - 1] else ' '
            !(after.startsWith("am") || after.startsWith("pm") || after.startsWith(":") || before == ':')
        }.toList()
        if (candidates.isEmpty()) return null
        val best = candidates.firstOrNull { it.groupValues[1].isNotEmpty() || it.groupValues[3].isNotEmpty() } ?: candidates.first()
        val amount = best.groupValues[2].replace(",", "").toDoubleOrNull() ?: return null
        if (amount <= 0.0) return null

        val lower = s.lowercase(Locale.ROOT)
        val income = INCOME_WORDS.any { lower.contains(it) }
        val date = if (YESTERDAY.any { lower.contains(it) }) now - 86_400_000L else now
        val title = s.removeRange(best.range).replace(FILLER, " ")
            .replace(Regex("""[^\p{L}\p{M}\p{N} &'.-]"""), " ").replace(Regex("""\s+"""), " ").trim()
            .ifBlank { if (income) "Income" else "Expense" }
            .take(40).replaceFirstChar { it.uppercase() }
        val type = if (income) "INCOME" else "EXPENSE"
        return Draft(amount, type, title, date, false, s.take(140))
    }
}

data class Category(val name: String, val emoji: String, val color: Int)

object Categories {
    val expense = listOf(
        Category("Food & Dining", "🍔", 0xFFFF7043.toInt()),
        Category("Groceries", "🛒", 0xFF66BB6A.toInt()),
        Category("Transport", "🚌", 0xFF42A5F5.toInt()),
        Category("Fuel", "⛽", 0xFFFFCA28.toInt()),
        Category("Shopping", "🛍️", 0xFFAB47BC.toInt()),
        Category("Bills & Recharge", "💡", 0xFF26C6DA.toInt()),
        Category("Medical", "💊", 0xFFEF5350.toInt()),
        Category("Entertainment", "🎬", 0xFFEC407A.toInt()),
        Category("Travel", "✈️", 0xFF5C6BC0.toInt()),
        Category("Education", "🎓", 0xFF8D6E63.toInt()),
        Category("Rent & Home", "🏠", 0xFF78909C.toInt()),
        Category("Transfers", "👤", 0xFF26A69A.toInt()),
        Category("Others", "📦", 0xFF9E9E9E.toInt())
    )
    val income = listOf(
        Category("Salary", "💼", 0xFF2E7D32.toInt()),
        Category("Business", "🏢", 0xFF00897B.toInt()),
        Category("Refund", "↩️", 0xFF43A047.toInt()),
        Category("Gift", "🎁", 0xFF7CB342.toInt()),
        Category("Other Income", "💰", 0xFF558B2F.toInt())
    )
    fun forType(type: String) = if (type == "INCOME") income else expense
    fun find(name: String): Category =
        (expense + income).firstOrNull { it.name == name } ?: expense.last()
}

object Categorizer {
    private val rules: List<Pair<String, List<String>>> = listOf(
        "Groceries" to listOf("supermarket", "super market", "super mart", "mart", "grocery", "kirana", "dairy", "milk", "vegetable", "fruit",
            "bigbasket", "blinkit", "zepto", "dmart", "sweet", "dryfruit", "किराना", "दूध", "भाजी"),
        "Fuel" to listOf("petrol", "diesel", "fuel", "highway", "bharat petroleum", "indian oil", "iocl", "bpcl", "hp", "shell", "cng", "पेट्रोल"),
        "Food & Dining" to listOf("swiggy", "zomato", "restaurant", "cafe", "burger", "pizza", "lunch", "dinner", "breakfast", "tea", "chai",
            "coffee", "snack", "biryani", "food", "meal", "dhaba", "canteen", "bakery", "dominos", "kfc", "चाय", "खाना", "नाश्ता", "जेवण", "चहा",
            "comida", "almuerzo", "repas", "essen", "午饭"),
        "Medical" to listOf("medical", "pharmacy", "medicine", "chemist", "hospital", "clinic", "doctor", "diagnostic", "apollo", "pathology", "दवा"),
        "Transport" to listOf("uber", "ola", "rapido", "cab", "taxi", "irctc", "railway", "fastag", "toll", "parking", "redbus", "bus", "auto"),
        "Bills & Recharge" to listOf("recharge", "electricity", "bill", "jio", "airtel", "vodafone", "bsnl", "broadband", "wifi", "gas", "water",
            "hostinger", "hosting", "domain", "insurance", "emi", "loan", "postpaid"),
        "Shopping" to listOf("amazon", "flipkart", "myntra", "ajio", "shopping", "clothes", "shoes", "mall", "meesho", "nykaa"),
        "Entertainment" to listOf("netflix", "prime", "hotstar", "spotify", "movie", "cinema", "pvr", "game", "bookmyshow", "youtube"),
        "Travel" to listOf("flight", "makemytrip", "goibibo", "oyo", "trip", "hotel", "resort", "airlines"),
        "Education" to listOf("school", "college", "tuition", "course", "fees", "udemy", "coaching", "exam"),
        "Rent & Home" to listOf("rent", "maintenance", "society", "furniture", "repair", "plumber", "electrician")
    )
    private val ORG_WORDS = setOf("corporation", "sales", "services", "traders", "enterprises", "store", "stores", "ltd", "pvt", "co",
        "company", "solutions", "agency", "industries", "associates", "ca")
    private val PERSON = Regex("""^[A-Za-z]+( [A-Za-z]+){1,3}$""")

    fun key(merchant: String): String =
        merchant.lowercase(Locale.ROOT).replace(Regex("""[^\p{L}\p{M}\p{N}]+"""), " ").trim()

    fun guess(text: String, type: String): String {
        val lower = text.lowercase(Locale.ROOT)
        if (type == "INCOME") {
            val salary = listOf("salary", "वेतन", "पगार", "सैलरी", "gehalt", "salario", "salaire", "工资", "給料", "bonus")
            return when {
                salary.any { lower.contains(it) } -> "Salary"
                lower.contains("refund") -> "Refund"
                lower.contains("gift") -> "Gift"
                else -> "Other Income"
            }
        }
        val tokens = lower.split(Regex("""[^\p{L}\p{M}\p{N}]+""")).filter { it.isNotEmpty() }.toSet()
        for ((cat, words) in rules) {
            for (w in words) {
                val hit = if (w.length <= 3 && w.all { it.code < 128 }) w in tokens else lower.contains(w)
                if (hit) return cat
            }
        }
        val name = text.trim()
        if (PERSON.matches(name) && tokens.none { it in ORG_WORDS }) return "Transfers"
        return "Others"
    }
}
