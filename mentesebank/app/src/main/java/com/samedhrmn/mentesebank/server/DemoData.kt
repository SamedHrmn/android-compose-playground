package com.samedhrmn.mentesebank.server

import com.samedhrmn.mentesebank.model.Account
import com.samedhrmn.mentesebank.model.AccountKind
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.Movement
import com.samedhrmn.mentesebank.model.MovementKind
import com.samedhrmn.mentesebank.model.Recipient

/** Invented people, shops and accounts. The IBANs have check digits 00, so none of them can be real. */
object DemoData {
    const val EVERYDAY = "everyday"
    const val SAVINGS = "savings"
    const val HOUSEHOLD = "household"

    val recipients = listOf(
        Recipient("defne", "Defne Aras", "TR00 0000 0000 0000 0000 0010 01"),
        Recipient("kerem", "Kerem Soylu", "TR00 0000 0000 0000 0000 0010 02"),
        Recipient("ipek", "İpek Tuna", "TR00 0000 0000 0000 0000 0010 03"),
        Recipient("ozan", "Ozan Yücel", "TR00 0000 0000 0000 0000 0010 04"),
        Recipient("lale", "Lale Çınar", "TR00 0000 0000 0000 0000 0010 05"),
        Recipient("umut", "Umut Şahinkaya", "TR00 0000 0000 0000 0000 0010 06"),
    )

    private val accounts = listOf(
        Account(EVERYDAY, AccountKind.EVERYDAY, "TR00 0000 0000 0000 0000 0000 01", Money(48_250_75)),
        Account(SAVINGS, AccountKind.SAVINGS, "TR00 0000 0000 0000 0000 0000 02", Money(312_400_00)),
        Account(HOUSEHOLD, AccountKind.HOUSEHOLD, "TR00 0000 0000 0000 0000 0000 03", Money(9_815_40)),
    )

    private val shops = listOf(
        Triple("Kardelen Market", -842_35L, MovementKind.SHOPPING),
        Triple("Rüzgâr Kitabevi", -415_00L, MovementKind.SHOPPING),
        Triple("Liman Kahve", -185_00L, MovementKind.FOOD),
        Triple("Ada Vapur", -64_50L, MovementKind.TRAVEL),
        Triple("Çınaraltı Lokantası", -1_260_00L, MovementKind.FOOD),
        Triple("Pusula Eczanesi", -327_80L, MovementKind.HEALTH),
        Triple("Fener Sineması", -480_00L, MovementKind.LEISURE),
        Triple("Yelken Spor", -2_150_00L, MovementKind.SHOPPING),
    )

    private val bills = listOf(
        "Şehir Su İdaresi" to -412_60L,
        "Kuzey Elektrik" to -1_034_90L,
        "Bulut İnternet" to -599_00L,
    )

    fun ledger(now: Long): FakeBankServer.Ledger {
        val everyday = List(36) { index ->
            val payday = index % 12 == 11
            val (shop, amount, kind) = shops[(index * 5) % shops.size]
            Movement(
                id = "seed-e$index",
                accountId = EVERYDAY,
                title = if (payday) "Atölye Yazılım" else shop,
                amount = Money(if (payday) 68_500_00 else amount - index * 7L),
                at = now - index * 20 * HOUR - 3 * HOUR,
                kind = if (payday) MovementKind.SALARY else kind,
            )
        }
        val savings = List(14) { index ->
            Movement(
                id = "seed-s$index",
                accountId = SAVINGS,
                title = "Kumbara",
                amount = Money(12_500_00),
                at = now - index * 30 * DAY - 2 * DAY,
                kind = MovementKind.SAVINGS,
            )
        }
        val household = List(18) { index ->
            val (title, amount) = bills[index % bills.size]
            Movement(
                id = "seed-h$index",
                accountId = HOUSEHOLD,
                title = title,
                amount = Money(amount - index * 11L),
                at = now - index * 10 * DAY - DAY,
                kind = MovementKind.HOME,
            )
        }
        return FakeBankServer.Ledger(accounts, everyday + savings + household)
    }

    private const val HOUR = 3_600_000L
    private const val DAY = 24 * HOUR
}
