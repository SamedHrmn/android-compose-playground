package com.samedhrmn.mentesebank.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.model.AccountKind
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.Turkish
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Horizontal insets are handled once, around both panes. Each pane only deals with top and bottom. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Pane(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val insets = WindowInsets.safeDrawing
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = title,
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { AppIcon(R.drawable.ic_back, stringResource(R.string.back)) }
                    }
                },
                actions = actions,
                windowInsets = insets.only(WindowInsetsSides.Top),
            )
        },
        contentWindowInsets = insets.only(WindowInsetsSides.Vertical),
        content = content,
    )
}

@Composable
fun AppIcon(@DrawableRes id: Int, description: String?, modifier: Modifier = Modifier) {
    Icon(painterResource(id), contentDescription = description, modifier = modifier)
}

fun Money.text(): String = format()

fun Money.signedText(): String = (if (this > Money.Zero) "+" else "") + text()

@Composable
fun accountName(kind: AccountKind): String = stringResource(
    when (kind) {
        AccountKind.EVERYDAY -> R.string.account_everyday
        AccountKind.SAVINGS -> R.string.account_savings
        AccountKind.HOUSEHOLD -> R.string.account_household
    },
)

@Composable
fun dateText(at: Long, withTime: Boolean = false): String {
    return remember(at, withTime) {
        val format = if (withTime) {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
        } else {
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
        }
        format.withLocale(Turkish).format(Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()))
    }
}

@Composable
fun PaneTitle(text: String) = Text(text)
