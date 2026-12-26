package com.samedhrmn.mentesebank

import android.app.UiAutomation
import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.samedhrmn.mentesebank.model.Overview
import com.samedhrmn.mentesebank.server.DemoData
import com.samedhrmn.mentesebank.server.NetworkScenario
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import java.io.File

/** Drives the real app, with an empty bank, on a real (emulated) foldable. */
class AppRobot(private val compose: ComposeTestRule) {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val automation: UiAutomation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val directory = File(context.cacheDir, "test-bank").also { it.deleteRecursively() }

    val container = AppContainer(context, directory).also { (context as MentesebankApp).container = it }
    lateinit var scenario: ActivityScenario<MainActivity>

    fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("accounts_list")
    }

    // Posture

    /** Moves the device to its closed state, wakes the outer screen and dismisses the lock screen. */
    fun fold() {
        foldAndLock()
        unlock()
    }

    /** Closing alone puts the phone to sleep, as on a real device with default settings. */
    fun foldAndLock() = setDeviceState("CLOSED")

    /** Every test begins on the inner screen. */
    fun unfoldBeforeLaunch() {
        setDeviceState("OPENED")
        wake()
    }

    fun unlock() {
        wake()
        // Plain waiting: asking Compose to be idle while the display is being switched can hang.
        val deadline = System.currentTimeMillis() + TIMEOUT
        while (scenario.state != Lifecycle.State.RESUMED) {
            check(System.currentTimeMillis() < deadline) { "The app did not come back" }
            Thread.sleep(100)
        }
        Thread.sleep(1_000)
    }

    fun unfold() {
        setDeviceState("OPENED")
        unlock()
    }

    fun rotate(rotation: Int) {
        automation.setRotation(rotation)
        Thread.sleep(2_000)
    }

    private fun wake() {
        shell("input keyevent KEYCODE_WAKEUP")
        shell("wm dismiss-keyguard")
    }

    private fun setDeviceState(name: String) {
        val id = Regex("""identifier=(\d+), name='$name'""").find(shell("cmd device_state print-states"))
        assumeTrue("Needs a foldable device or emulator", id != null)
        shell("cmd device_state state ${id!!.groupValues[1]}")
        Thread.sleep(1_500)
    }

    fun shell(command: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(automation.executeShellCommand(command))
            .bufferedReader().use { it.readText() }

    fun cleanUp() {
        if (::scenario.isInitialized) scenario.close()
        automation.setRotation(UiAutomation.ROTATION_UNFREEZE)
        shell("cmd device_state state reset")
        shell("settings put system font_scale 1.0")
        wake()
        directory.deleteRecursively()
    }

    // Screen

    fun isShown(tag: String): Boolean = try {
        compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    } catch (_: IllegalStateException) {
        false
    }

    fun waitFor(tag: String, timeout: Long = TIMEOUT) = compose.waitUntil("$tag is shown", timeout) { isShown(tag) }

    fun isFocused(tag: String): Boolean {
        waitFor(tag)
        return compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Focused) == true
    }

    fun waitForKeyboard(open: Boolean) = compose.waitUntil("keyboard open: $open", TIMEOUT) {
        shell("dumpsys input_method").contains("mInputShown=$open")
    }

    fun tap(tag: String) {
        waitFor(tag)
        val node = compose.onNodeWithTag(tag)
        try {
            node.performScrollTo()
            // The keyboard may still be sliding in and cover the node again.
            Thread.sleep(500)
            node.performScrollTo()
        } catch (_: AssertionError) {
            // Not inside a scrollable container.
        }
        node.performClick()
    }

    fun type(tag: String, text: String) {
        waitFor(tag)
        compose.onNodeWithTag(tag).performScrollTo().performTextInput(text)
    }

    fun field(tag: String): String {
        waitFor(tag)
        return compose.onNodeWithTag(tag).fetchSemanticsNode().config
            .getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()
    }

    fun text(tag: String): String {
        waitFor(tag)
        return compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString { it.text }
    }

    fun isSelected(tag: String): Boolean {
        waitFor(tag)
        return compose.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected) == true
    }

    fun scrollPosition(tag: String): Float {
        waitFor(tag)
        compose.waitForIdle()
        return compose.onNode(hasTestTag(tag)).fetchSemanticsNode()
            .config[SemanticsProperties.VerticalScrollAxisRange].value()
    }

    fun secondsLeft(): Int {
        val (minutes, seconds) = Regex("""(\d+):(\d\d)""").find(text("countdown"))!!.destructured
        return minutes.toInt() * 60 + seconds.toInt()
    }

    // Steps

    fun openForm() {
        tap("account_${DemoData.EVERYDAY}")
        tap("send_money")
        waitFor("transfer_form")
    }

    fun fillForm() {
        tap("recipient_kerem")
        type("amount", AMOUNT)
        type("note", NOTE)
    }

    fun openCode() {
        openForm()
        fillForm()
        tap("continue")
        waitFor("sms")
    }

    /** The code as it was "sent", read from the screen like a person would. */
    fun codeFromSms(): String = Regex("""\d{6}""").find(text("sms"))!!.value

    fun next(scenario: NetworkScenario) {
        container.connection.scenario.value = scenario
    }

    // Bank

    fun bank(): Overview = runBlocking { container.server.overview() }

    fun payments() = bank().movementsOf(DemoData.EVERYDAY).filter { !it.id.startsWith("seed") }

    companion object {
        const val TIMEOUT = 15_000L
        const val AMOUNT = "1250,50"
        const val NOTE = "Kira"
    }
}
