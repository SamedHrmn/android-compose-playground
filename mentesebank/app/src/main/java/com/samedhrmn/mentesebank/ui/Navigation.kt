package com.samedhrmn.mentesebank.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.WindowAdaptiveInfo
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirectiveWithTwoPanesOnMediumWidth
import androidx.compose.material3.adaptive.navigation.BackNavigationBehavior
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.samedhrmn.mentesebank.AppContainer
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.server.DemoData
import com.samedhrmn.mentesebank.ui.accounts.AccountDetailScreen
import com.samedhrmn.mentesebank.ui.accounts.AccountsScreen
import com.samedhrmn.mentesebank.ui.accounts.AccountsViewModel
import com.samedhrmn.mentesebank.ui.accounts.NoAccountChosen
import com.samedhrmn.mentesebank.ui.components.HingeSeam
import com.samedhrmn.mentesebank.ui.components.HingeSwing
import com.samedhrmn.mentesebank.ui.components.rememberHingeSwing
import com.samedhrmn.mentesebank.ui.transfer.TransferFormScreen
import com.samedhrmn.mentesebank.ui.transfer.TransferFormViewModel
import com.samedhrmn.mentesebank.ui.transfer.TransferVerifyScreen
import com.samedhrmn.mentesebank.ui.transfer.TransferVerifyViewModel
import kotlinx.serialization.Serializable

@Serializable
data object AccountsKey : NavKey

@Serializable
data class AccountKey(val accountId: String) : NavKey

@Serializable
data class TransferKey(val accountId: String) : NavKey

/** Carries the id only. The state of the transfer always comes from the bank. */
@Serializable
data class VerifyKey(val operationId: OperationId) : NavKey

/**
 * One back stack, drawn as one or two panes. The choice depends on the size of the window and never
 * on the kind of device, so a fold, a split screen and a tablet all take the same path.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class, ExperimentalComposeUiApi::class)
@Composable
fun MentesebankNavigation(
    container: AppContainer,
    windowInfo: WindowAdaptiveInfo = currentWindowAdaptiveInfoV2(),
) {
    val backStack = rememberNavBackStack(AccountsKey)
    // Two panes from 600dp: the inner screens of many foldables are narrower than 840dp.
    // The gutter is zero because HingeSeam draws it.
    val directive = calculatePaneScaffoldDirectiveWithTwoPanesOnMediumWidth(windowInfo)
        .copy(horizontalPartitionSpacerSize = 0.dp)
    val twoPanes = directive.maxHorizontalPartitions > 1
    val swing = rememberHingeSwing(twoPanes)
    val accounts = viewModel { AccountsViewModel(container.repository) }

    fun back() {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    fun openAccount(id: String) {
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        backStack.add(AccountKey(id))
    }

    /** Leaves the transfer and its form together, so that a finished order cannot be sent from the form. */
    fun closeTransfer() {
        while (backStack.last() is VerifyKey || backStack.last() is TransferKey) back()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .semantics { testTagsAsResourceId = true },
    ) {
        NavDisplay(
            backStack = backStack,
            onBack = ::back,
            sceneStrategies = listOf(
                rememberListDetailSceneStrategy(
                    directive = directive,
                    // The default leaves the app from a two-pane form, because the pane layout would not change.
                    backNavigationBehavior = BackNavigationBehavior.PopLatest,
                ),
            ),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<AccountsKey>(
                    metadata = ListDetailSceneStrategy.listPane(
                        detailPlaceholder = { DetailPane(twoPanes = true, swing) { NoAccountChosen() } },
                    ),
                ) {
                    val top = backStack.last()
                    Box(swing.left()) {
                        AccountsScreen(
                            viewModel = accounts,
                            connection = container.connection,
                            selectedAccountId = if (twoPanes) backStack.accountInUse() else null,
                            // In two panes the list stays visible during a transfer. A stray tap there
                            // must not throw the transfer away.
                            enabled = top !is TransferKey && top !is VerifyKey,
                            onAccount = ::openAccount,
                            onUnresolved = { backStack.add(VerifyKey(it)) },
                            onSend = { unresolved ->
                                openAccount(DemoData.EVERYDAY)
                                backStack.add(unresolved?.let(::VerifyKey) ?: TransferKey(DemoData.EVERYDAY))
                            },
                        )
                    }
                }
                entry<AccountKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                    DetailPane(twoPanes, swing) {
                        AccountDetailScreen(
                            accountId = key.accountId,
                            viewModel = accounts,
                            onBack = ::back.takeUnless { twoPanes },
                            onSend = { unresolved ->
                                backStack.add(unresolved?.let(::VerifyKey) ?: TransferKey(key.accountId))
                            },
                        )
                    }
                }
                entry<TransferKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                    DetailPane(twoPanes, swing) {
                        TransferFormScreen(
                            viewModel = viewModel {
                                TransferFormViewModel(key.accountId, container.repository, createSavedStateHandle())
                            },
                            onBack = ::back,
                            onStarted = { backStack.add(VerifyKey(it)) },
                        )
                    }
                }
                entry<VerifyKey>(metadata = ListDetailSceneStrategy.detailPane()) { key ->
                    DetailPane(twoPanes, swing) {
                        TransferVerifyScreen(
                            viewModel = viewModel {
                                TransferVerifyViewModel(key.operationId, container.repository, container.clock)
                            },
                            clock = container.clock,
                            sms = container.server.lastSms,
                            onEdit = ::back,
                            onLeave = ::closeTransfer,
                        )
                    }
                }
            },
        )
    }
}

private fun List<NavKey>.accountInUse(): String? = asReversed().firstNotNullOfOrNull {
    (it as? AccountKey)?.accountId ?: (it as? TransferKey)?.accountId
}

@Composable
private fun DetailPane(twoPanes: Boolean, swing: HingeSwing, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxSize()) {
        if (twoPanes) HingeSeam()
        Box(Modifier.weight(1f).then(swing.right())) { content() }
    }
}
