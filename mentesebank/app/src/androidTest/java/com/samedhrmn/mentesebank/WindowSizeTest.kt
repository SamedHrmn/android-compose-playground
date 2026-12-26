package com.samedhrmn.mentesebank

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.adaptive.Posture
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.window.core.layout.WindowSizeClass
import androidx.window.core.layout.computeWindowSizeClass
import com.samedhrmn.mentesebank.server.DemoData
import com.samedhrmn.mentesebank.ui.MentesebankNavigation
import com.samedhrmn.mentesebank.ui.theme.MentesebankTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Behaviour 4: the number of panes follows the window, on any device. */
@RunWith(AndroidJUnit4::class)
class WindowSizeTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var app: AppRobot

    @Before
    fun setUp() {
        app = AppRobot(compose)
    }

    @After
    fun tearDown() = app.cleanUp()

    @Test
    fun phoneWidthShowsOnePane() = assertPanes(width = 411f, listStaysVisible = false)

    @Test
    fun widthJustBelowMediumShowsOnePane() = assertPanes(width = 599f, listStaysVisible = false)

    @Test
    fun smallFoldableWidthShowsTwoPanes() = assertPanes(width = 600f, listStaysVisible = true)

    @Test
    fun largeWidthShowsTwoPanes() = assertPanes(width = 1000f, listStaysVisible = true)

    private fun assertPanes(width: Float, listStaysVisible: Boolean) {
        val size = WindowSizeClass.BREAKPOINTS_V2.computeWindowSizeClass(width, 880f)
        compose.setContent {
            MentesebankTheme {
                Box(Modifier.requiredSize(width.dp, 880.dp)) {
                    MentesebankNavigation(app.container, WindowAdaptiveInfo(size, Posture()))
                }
            }
        }
        app.waitFor("account_${DemoData.EVERYDAY}")
        app.tap("account_${DemoData.EVERYDAY}")
        app.waitFor("detail")
        compose.waitForIdle()
        assertEquals(listStaysVisible, app.isShown("accounts"))
    }
}
