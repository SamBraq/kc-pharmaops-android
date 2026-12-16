package com.keywordconsultant.pharmaops

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentParserTest {
    @Test fun pochiReceived() {
        val r = PaymentParser.parse("UJO4O0A1X2 Confirmed.You have received Ksh10.00 from Jane  Doe on 24/10/26 at 7:05 PM  New Pochi balance is Ksh10.00. To access your funds, Dial *334#.")
        assertEquals(1, r.size)
        assertEquals("UJO4O0A1X2", r[0].code)
        assertEquals(10.0, r[0].amount, 0.001)
    }

    @Test fun paybillReceived() {
        val r = PaymentParser.parse("Confirmed. KES. 1,250.50 from Jane Doe received via M-Pesa Ref. UJQ8RBTPMR on 26-10-2026 at 15:37. Thank you.")
        assertEquals(1, r.size)
        assertEquals("UJQ8RBTPMR", r[0].code)
        assertEquals(1250.5, r[0].amount, 0.001)
    }

    @Test fun moneySentIsIgnored() {
        assertTrue(PaymentParser.parse("UJM8RBCUSL Confirmed. Ksh120.00 sent to Someone Else on 22/10/26 at 7:26 PM. New M-PESA balance is Ksh0.00.").isEmpty())
    }

    @Test fun otherTextIsIgnored() {
        assertTrue(PaymentParser.parse("Your airtime bundle expires tomorrow.").isEmpty())
    }

    @Test fun tillWithPayerDetails() {
        val r = PaymentParser.parse("GH78KT901 Confirmed. Ksh500.00 paid to Shop Name from John Doe 0722000000 on 15/1/25 at 10:15 AM. New M-PESA balance is Ksh3,400.00.")
        assertEquals(1, r.size)
        assertEquals("GH78KT901", r[0].code)
        assertEquals(500.0, r[0].amount, 0.001)
    }

    @Test fun paybillWithAccount() {
        val r = PaymentParser.parse("GH78KT902 Confirmed. Ksh2,500.00 received for account House 4B from Jane Smith 0733000000 on 15/1/25 at 11:30 AM. New M-PESA balance is Ksh15,800.00.")
        assertEquals(1, r.size)
        assertEquals("GH78KT902", r[0].code)
        assertEquals(2500.0, r[0].amount, 0.001)
    }

    @Test fun payerSideTillMessageIsIgnored() {
        assertTrue(PaymentParser.parse("UJM8RBCUSL Confirmed. Ksh500.00 paid to SHOP NAME. on 22/10/26 at 7:26 PM. New M-PESA balance is Ksh0.00.").isEmpty())
    }
}
