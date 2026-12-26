package com.samedhrmn.mentesebank.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first

private const val LOSS_CONFIRMATION_MS = 1_000L

/**
 * Brings focus, and with it the keyboard, back after a fold so that the user can keep typing.
 *
 * Android either recreates the activity or only resizes its window. Both drop focus: the first
 * starts from nothing, the second moves the pane into a different layout. A loss that comes with a
 * fold is therefore undone. Any other loss is the user's own choice.
 *
 * The keyboard only returns if it was open. A field applies [modifier] and passes
 * [showKeyboardOnFocus] to its keyboard options.
 */
class FocusAcrossFolds(val modifier: Modifier, val showKeyboardOnFocus: Boolean)

@Composable
fun rememberFocusAcrossFolds(): FocusAcrossFolds {
    val requester = remember { FocusRequester() }
    val window = LocalWindowInfo.current
    val windowSize = window.containerSize
    var wanted by rememberSaveable { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    var settledSize by remember { mutableStateOf<IntSize?>(null) }

    val keyboardInsets = WindowInsets.ime
    val density = LocalDensity.current
    var keyboardOpen by rememberSaveable { mutableStateOf(true) }
    var restoreQuietly by remember { mutableStateOf(false) }
    fun isSettled() = window.isWindowFocused && settledSize == window.containerSize

    LaunchedEffect(focused) {
        if (focused || !wanted || !isSettled()) return@LaunchedEffect
        // An activity that is about to be recreated drops focus too, and looks settled while it does.
        // Only a screen that is still here a moment later has really been left by the user.
        delay(LOSS_CONFIRMATION_MS)
        if (isSettled()) {
            wanted = false
            restoreQuietly = false
        }
    }
    LaunchedEffect(keyboardInsets, density) {
        snapshotFlow { keyboardInsets.getBottom(density) > 0 }.collect { open ->
            if (focused && isSettled()) keyboardOpen = open
        }
    }
    LaunchedEffect(windowSize) {
        // Asking earlier is pointless: a window that gains focus picks its own first element.
        snapshotFlow { window.isWindowFocused }.first { it }
        repeat(2) { withFrameNanos { } }
        if (wanted) {
            restoreQuietly = !keyboardOpen
            if (!focused) requester.requestFocus()
        }
        settledSize = windowSize
    }
    val modifier = Modifier
        .focusRequester(requester)
        .onFocusChanged {
            focused = it.isFocused
            // While panes move, the system hands focus around by itself. Only a settled window counts.
            if (it.isFocused && isSettled()) wanted = true
        }
    val settled = settledSize == windowSize
    return FocusAcrossFolds(
        modifier = modifier,
        showKeyboardOnFocus = if (settled) !restoreQuietly else wanted && keyboardOpen,
    )
}

/**
 * A scroll state that finds its way back after a detour through a smaller range.
 *
 * The same form can be scrolled further on one screen than on the other. An ordinary [ScrollState]
 * is cut down to the shorter range and stays there, so fold and unfold would lose the position.
 */
@Composable
fun rememberScrollStateAcrossFolds(): ScrollState {
    val scroll = rememberScrollState()
    val windowSize = LocalWindowInfo.current.containerSize
    var wanted by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scroll) {
        // Only changes count. Neither a range that grows again nor the first value after a recreation,
        // which may already be cut down, is a choice of the user.
        snapshotFlow { scroll.value }.drop(1).collect { value ->
            val cutDown = value == scroll.maxValue && value < wanted && !scroll.isScrollInProgress
            if (!cutDown) wanted = value
        }
    }
    LaunchedEffect(windowSize) {
        repeat(2) { withFrameNanos { } }
        if (scroll.value < minOf(wanted, scroll.maxValue)) scroll.scrollTo(wanted)
    }
    return scroll
}
