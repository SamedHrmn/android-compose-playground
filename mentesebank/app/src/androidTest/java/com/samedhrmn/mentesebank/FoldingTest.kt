package com.samedhrmn.mentesebank

import android.app.UiAutomation
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.Lifecycle
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.samedhrmn.mentesebank.AppRobot.Companion.AMOUNT
import com.samedhrmn.mentesebank.AppRobot.Companion.NOTE
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.server.DemoData
import com.samedhrmn.mentesebank.server.NetworkScenario
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Folds and unfolds the device at every step of a transfer. Skipped on devices that cannot fold. */
@RunWith(AndroidJUnit4::class)
class FoldingTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var app: AppRobot

    @Before
    fun setUp() {
        app = AppRobot(compose)
        app.unfoldBeforeLaunch()
    }

    @After
    fun tearDown() = app.cleanUp()

    @Test
    fun accountsAndDetailAreSideBySideOnlyWhenOpen() {
        app.launch()
        app.tap("account_${DemoData.SAVINGS}")
        app.waitFor("detail")
        assertTrue(app.isShown("accounts"))

        app.fold()
        app.waitFor("detail")
        compose.waitUntil(5_000) { !app.isShown("accounts") }

        app.unfold()
        app.waitFor("accounts")
        assertTrue(app.isShown("detail"))
        assertTrue(app.isSelected("account_${DemoData.SAVINGS}"))
    }

    @Test
    fun activityListKeepsItsScrollPosition() {
        app.launch()
        app.tap("account_${DemoData.EVERYDAY}")
        app.waitFor("movements")
        compose.onNodeWithTag("movements").performScrollToIndex(12)
        val before = app.scrollPosition("movements")
        assertTrue(before > 0)

        app.fold()
        assertEquals(before, app.scrollPosition("movements"), 1f)
        app.unfold()
        assertEquals(before, app.scrollPosition("movements"), 1f)
    }

    @Test
    fun formKeepsEveryFieldAndItsScrollPosition() {
        // Large text makes the form taller than both screens, so there is a position to lose.
        app.shell("settings put system font_scale 1.5")
        app.launch()
        app.openForm()
        app.fillForm()
        Espresso.closeSoftKeyboard()
        app.waitForKeyboard(open = false)
        compose.onNode(hasTestTag("form_scroll")).performTouchInput { swipeUp() }
        val scroll = app.scrollPosition("form_scroll")
        assertTrue(scroll > 0)

        fun assertKept() {
            assertEquals(AMOUNT, app.field("amount"))
            assertEquals(NOTE, app.field("note"))
            assertTrue(app.isSelected("recipient_kerem"))
            assertTrue("the field in use has changed", app.isFocused("note"))
        }
        app.fold()
        assertKept()
        app.unfold()
        assertKept()
        assertEquals(scroll, app.scrollPosition("form_scroll"), 1f)
        app.scenario.recreate()
        assertKept()
        assertEquals(scroll, app.scrollPosition("form_scroll"), 1f)
    }

    @Test
    fun rotatingAndThenFoldingKeepsTheTransfer() {
        app.launch()
        app.openForm()
        app.fillForm()

        app.rotate(UiAutomation.ROTATION_FREEZE_90)
        assertEquals(AMOUNT, app.field("amount"))
        app.fold()
        assertEquals(AMOUNT, app.field("amount"))
        app.rotate(UiAutomation.ROTATION_FREEZE_0)
        app.unfold()
        assertEquals(NOTE, app.field("note"))

        app.tap("continue")
        app.type("code", app.codeFromSms())
        app.rotate(UiAutomation.ROTATION_FREEZE_90)
        app.tap("confirm")
        app.waitFor("completed")
        assertPaidOnce()
    }

    @Test
    fun keyboardComesBackOnlyIfItWasOpen() {
        app.launch()
        app.openForm()
        app.type("amount", AMOUNT)
        app.waitForKeyboard(open = true)

        app.fold()
        app.waitForKeyboard(open = true)
        app.unfold()
        app.waitForKeyboard(open = true)

        Espresso.closeSoftKeyboard()
        app.waitForKeyboard(open = false)
        app.fold()
        Thread.sleep(1_000)
        app.waitForKeyboard(open = false)
    }

    @Test
    fun codeSurvivesAndItsDeadlineDoesNotMove() {
        app.launch()
        app.openCode()
        val code = app.codeFromSms()
        app.type("code", code.take(4))
        val started = System.currentTimeMillis()
        val before = app.secondsLeft()

        app.fold()
        assertEquals(code.take(4), app.field("code"))
        assertCountdown(before, started)

        app.unfold()
        app.scenario.recreate()
        assertEquals(code.take(4), app.field("code"))
        assertCountdown(before, started)

        app.type("code", code.drop(4))
        app.tap("confirm")
        app.waitFor("completed")
        assertPaidOnce()
    }

    @Test
    fun foldingWhileTheMoneyIsBeingSentPaysOnce() {
        app.next(NetworkScenario.SLOW)
        app.launch()
        app.openCode()
        app.type("code", app.codeFromSms())
        app.tap("confirm")
        app.waitFor("sending")

        app.fold()
        app.unfold()

        app.waitFor("completed")
        assertPaidOnce()
        app.fold()
        app.waitFor("completed")
        app.tap("done")
        app.waitFor("detail")
        assertFalse(app.isShown("transfer_form"))
    }

    @Test
    fun foldingWhileTheResultIsUnknownPaysOnce() {
        app.next(NetworkScenario.ANSWER_LOST)
        app.launch()
        app.openCode()
        app.type("code", app.codeFromSms())
        app.tap("confirm")
        app.waitFor("unknown")

        app.fold()

        app.waitFor("completed")
        assertPaidOnce()
    }

    @Test
    fun lockedFoldPausesTheAppAndTheTransferContinues() {
        app.launch()
        app.openCode()
        val code = app.codeFromSms()
        app.type("code", code)
        val started = System.currentTimeMillis()
        val before = app.secondsLeft()

        app.foldAndLock()
        Thread.sleep(4_000)
        assertFalse(app.scenario.state.isAtLeast(Lifecycle.State.STARTED))
        app.unlock()

        assertEquals(code, app.field("code"))
        assertCountdown(before, started)
        app.tap("confirm")
        app.waitFor("completed")
        assertPaidOnce()
    }

    /** The countdown must have lost exactly the time that really passed, give or take rendering. */
    private fun assertCountdown(before: Int, startedAt: Long) {
        val shown = app.secondsLeft()
        val expected = before - ((System.currentTimeMillis() - startedAt) / 1000).toInt()
        assertTrue("expected about $expected seconds, saw $shown", shown in expected - 2..expected + 2)
    }

    private fun assertPaidOnce() {
        assertEquals(listOf(Money(-1250_50)), app.payments().map { it.amount })
    }

    @Test
    fun quickSendOpensTheFormAndSurvivesAFold() {
        app.launch()
        app.fold()
        app.tap("quick_send")
        app.waitFor("transfer_form")
        app.fillForm()
        app.unfold()
        assertEquals(AppRobot.AMOUNT, app.field("amount"))
        assertTrue(app.isSelected("recipient_kerem"))
        assertTrue(app.isShown("accounts"))
    }
}
