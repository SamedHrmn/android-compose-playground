package com.samedhrmn.mentesebank.model

import kotlinx.serialization.Serializable
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

/** The app speaks Turkish on every phone, so amounts and dates do too. */
val Turkish: Locale = Locale.forLanguageTag("tr-TR")

/** Turkish lira in kuruş. Whole numbers only: money never touches floating point. */
@JvmInline
@Serializable
value class Money(val kurus: Long) : Comparable<Money> {
    operator fun plus(other: Money) = Money(kurus + other.kurus)
    operator fun minus(other: Money) = Money(kurus - other.kurus)
    operator fun unaryMinus() = Money(-kurus)
    override fun compareTo(other: Money) = kurus.compareTo(other.kurus)

    fun format(): String = NumberFormat.getCurrencyInstance(Turkish).format(BigDecimal.valueOf(kurus, 2))

    companion object {
        val Zero = Money(0)

        private val typedAmount = Regex("""(\d{1,9})(?:[.,](\d{0,2}))?""")

        /**
         * Reads what a person typed. Both separators mean "decimal" and grouping is refused:
         * "1.000" is a thousand in Turkish and one in English, and a bank must not guess.
         */
        fun parse(text: String): Money? {
            val (lira, kurus) = typedAmount.matchEntire(text.trim())?.destructured ?: return null
            return Money(lira.toLong() * 100 + kurus.padEnd(2, '0').toLong())
        }
    }
}
