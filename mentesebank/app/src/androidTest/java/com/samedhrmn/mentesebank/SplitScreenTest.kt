package com.samedhrmn.mentesebank

import android.content.Intent
import android.provider.Settings
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Behaviour 5: the whole transfer works next to another app. */
@RunWith(AndroidJUnit4::class)
class SplitScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private lateinit var app: AppRobot

    @Before
    fun setUp() {
        app = AppRobot(compose)
        app.unfoldBeforeLaunch()
    }

    @After
    fun tearDown() {
        app.shell("am force-stop com.android.settings")
        app.cleanUp()
    }

    @Test
    fun transferIsCompletedInSplitScreen() {
        app.launch()
        app.openForm()
        app.fillForm()

        app.scenario.onActivity {
            it.startActivity(
                Intent(Settings.ACTION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT),
            )
        }
        compose.waitUntil("the app is in split screen", AppRobot.TIMEOUT) {
            var split = false
            app.scenario.onActivity { split = it.isInMultiWindowMode }
            split
        }
        Thread.sleep(1_000)

        assertEquals(AppRobot.AMOUNT, app.field("amount"))
        app.tap("continue")
        app.type("code", app.codeFromSms())
        app.tap("confirm")
        app.waitFor("completed")
        app.scenario.onActivity { assertTrue(it.isInMultiWindowMode) }
        assertEquals(1, app.payments().size)
    }
}
