package com.samedhrmn.mentesebank

import com.samedhrmn.mentesebank.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {
    @Test
    fun `both decimal separators are read the same way`() {
        assertEquals(Money(1250_50), Money.parse("1250,50"))
        assertEquals(Money(1250_50), Money.parse("1250.5"))
        assertEquals(Money(1250_00), Money.parse("1250"))
        assertEquals(Money(1250_00), Money.parse("1250,"))
    }

    @Test
    fun `an amount that could mean two things is refused`() {
        assertNull(Money.parse("1.000"))
        assertNull(Money.parse("1.250,50"))
        assertNull(Money.parse(""))
        assertNull(Money.parse("-5"))
    }
}
