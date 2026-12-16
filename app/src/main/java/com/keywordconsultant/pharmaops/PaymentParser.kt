package com.keywordconsultant.pharmaops

import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.regex.Pattern

data class Payment(val code: String, val amount: Double, val timeMs: Long)

/**
 * Reads M-Pesa "money received" messages (Pochi la Biashara and Paybill formats).
 * Messages about money SENT are deliberately not matched.
 * Same patterns as the web app's checkout paste, so both behave the same way.
 */
object PaymentParser {
    private const val AMT = "([\\d,]+(?:\\.\\d{1,2})?)"

    // UJO4O0A1X2 Confirmed.You have received Ksh10.00 from NAME on 24/10/26 at 7:05 PM ...
    private val POCHI = Pattern.compile(
        "\\b([A-Z0-9]{10})\\s+Confirmed\\.?\\s*(?:You have\\s+)?received\\s+Ksh\\s?$AMT\\s+from\\s*(.+?)\\s+on\\s+(\\d{1,2})/(\\d{1,2})/(\\d{2,4})\\s+at\\s+(\\d{1,2}):(\\d{2})\\s?(AM|PM)",
        Pattern.CASE_INSENSITIVE
    )

    // Confirmed. KES. 10.00 from NAME received via M-Pesa Ref. UJQ8RBTPMR on 26-10-2026 at 15:37. Thank you.
    private val PAYBILL = Pattern.compile(
        "Confirmed\\.?\\s*KES\\.?\\s*$AMT\\s+from\\s+(.+?)\\s+received via M-?PESA\\s+Ref\\.?\\s*([A-Z0-9]{10})\\s+on\\s+(\\d{1,2})[-/](\\d{1,2})[-/](\\d{2,4})\\s+at\\s+(\\d{1,2}):(\\d{2})(?:\\s?(AM|PM))?",
        Pattern.CASE_INSENSITIVE
    )

    private const val DT = "(\\d{1,2})/(\\d{1,2})/(\\d{2,4})\\s+at\\s+(\\d{1,2}):(\\d{2})\\s?(AM|PM)"

    // GH78KT901 Confirmed. Ksh500.00 paid to SHOP from NAME 0722000000 on 15/1/25 at 10:15 AM.
    // Only accepted when the PAYER's name and phone number follow "from", which marks it as a merchant-side message.
    private val TILL = Pattern.compile(
        "\\b([A-Z0-9]{9,10})\\s+Confirmed\\.?\\s*Ksh\\s?$AMT\\s+paid to\\s+(.+?)\\s+from\\s+(.+?)\\s+(\\d{9,12})\\s+on\\s+$DT",
        Pattern.CASE_INSENSITIVE
    )

    // GH78KT902 Confirmed. Ksh2,500.00 received for account ACCOUNT from NAME 0733000000 on 15/1/25 at 11:30 AM.
    private val PAYBILL_ACCOUNT = Pattern.compile(
        "\\b([A-Z0-9]{9,10})\\s+Confirmed\\.?\\s*Ksh\\s?$AMT\\s+received for account\\s+(.+?)\\s+from\\s+(.+?)\\s+(\\d{9,12})\\s+on\\s+$DT",
        Pattern.CASE_INSENSITIVE
    )

    fun parse(raw: String): List<Payment> {
        val s = raw.replace(Regex("\\s+"), " ").trim()
        val out = ArrayList<Payment>()

        val a = POCHI.matcher(s)
        while (a.find()) {
            val t = toMillis(a.group(4).toInt(), a.group(5).toInt(), a.group(6).toInt(), a.group(7).toInt(), a.group(8).toInt(), a.group(9)) ?: continue
            out.add(Payment(a.group(1).uppercase(), a.group(2).replace(",", "").toDouble(), t))
        }

        val b = PAYBILL.matcher(s)
        while (b.find()) {
            val t = toMillis(b.group(4).toInt(), b.group(5).toInt(), b.group(6).toInt(), b.group(7).toInt(), b.group(8).toInt(), b.group(9)) ?: continue
            out.add(Payment(b.group(3).uppercase(), b.group(1).replace(",", "").toDouble(), t))
        }
        for (pat in listOf(TILL, PAYBILL_ACCOUNT)) {
            val c = pat.matcher(s)
            while (c.find()) {
                val ts = toMillis(c.group(6).toInt(), c.group(7).toInt(), c.group(8).toInt(), c.group(9).toInt(), c.group(10).toInt(), c.group(11)) ?: continue
                out.add(Payment(c.group(1).uppercase(), c.group(2).replace(",", "").toDouble(), ts))
            }
        }
        return out
    }

    private fun toMillis(day: Int, month: Int, year0: Int, hour0: Int, minute: Int, ampm: String?): Long? = try {
        val year = if (year0 < 100) 2000 + year0 else year0
        var hour = hour0
        if (ampm != null) {
            hour %= 12
            if (ampm.equals("PM", ignoreCase = true)) hour += 12
        }
        LocalDateTime.of(year, month, day, hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    } catch (e: DateTimeException) {
        null
    }
}
