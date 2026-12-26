package com.samedhrmn.mentesebank.ui.accounts

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.model.Account
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.Movement
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.server.SimulatedConnection
import com.samedhrmn.mentesebank.ui.components.HingeMark
import com.samedhrmn.mentesebank.ui.components.Leaf
import com.samedhrmn.mentesebank.ui.components.LeafCard
import com.samedhrmn.mentesebank.ui.components.Pane
import com.samedhrmn.mentesebank.ui.components.QuickAction
import com.samedhrmn.mentesebank.ui.components.accountName
import com.samedhrmn.mentesebank.ui.components.signedText
import com.samedhrmn.mentesebank.ui.components.styled
import com.samedhrmn.mentesebank.ui.theme.Brand

@Composable
fun AccountsScreen(
    viewModel: AccountsViewModel,
    connection: SimulatedConnection,
    selectedAccountId: String?,
    enabled: Boolean,
    onAccount: (String) -> Unit,
    onUnresolved: (OperationId) -> Unit,
    onSend: (OperationId?) -> Unit,
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val unresolved by viewModel.unresolved.collectAsStateWithLifecycle()
    var showDemo by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.refresh() }

    Pane(
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HingeMark()
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.app_name))
            }
        },
        modifier = Modifier.testTag("accounts"),
    ) { insets ->
        val data = overview
        if (data == null) {
            Loading(insets)
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = insets.calculateTopPadding() + 8.dp,
                    bottom = insets.calculateBottomPadding() + 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().testTag("accounts_list"),
            ) {
                item("total") {
                    LeafCard(Leaf.DARK) {
                        Text(stringResource(R.string.total_balance), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            data.accounts.fold(Money.Zero) { sum, account -> sum + account.balance }.styled(),
                            style = MaterialTheme.typography.displaySmall,
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.offset(x = (-12).dp),
                        ) {
                            QuickAction(
                                icon = R.drawable.ic_send,
                                label = stringResource(R.string.send_money),
                                container = Brand.Brass,
                                content = Brand.OnBrass,
                                enabled = enabled,
                                onClick = { onSend(unresolved) },
                                modifier = Modifier.testTag("quick_send"),
                            )
                            QuickAction(
                                icon = R.drawable.ic_tune,
                                label = stringResource(R.string.demo_menu),
                                container = Color.White.copy(alpha = 0.16f),
                                content = Color.White,
                                onClick = { showDemo = true },
                                modifier = Modifier.testTag("demo_menu"),
                            )
                        }
                    }
                }
                unresolved?.takeIf { enabled }?.let { id ->
                    item("unresolved") { UnresolvedNotice(onClick = { onUnresolved(id) }) }
                }
                items(data.accounts, key = { it.id }) { account ->
                    AccountRow(
                        account = account,
                        latest = data.movementsOf(account.id).firstOrNull(),
                        selected = account.id == selectedAccountId,
                        enabled = enabled,
                        onClick = { onAccount(account.id) },
                    )
                }
            }
        }
    }

    if (showDemo) DemoSheet(connection, onDismiss = { showDemo = false })
}

@Composable
private fun UnresolvedNotice(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().testTag("unresolved"),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(R.string.unresolved_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.unresolved_action), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AccountRow(
    account: Account,
    latest: Movement?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primaryContainer else colors.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("account_${account.id}")
            .semantics { this.selected = selected },
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(accountName(account.kind), style = MaterialTheme.typography.titleMedium)
            Text(
                "•••• " + account.iban.filter(Char::isDigit).takeLast(4),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Text(account.balance.styled(), style = MaterialTheme.typography.headlineSmall)
            if (latest != null) {
                HorizontalDivider(
                    color = if (selected) colors.outline.copy(alpha = 0.4f) else colors.outlineVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        latest.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Text(latest.amount.signedText(), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
fun NoAccountChosen() {
    Column(
        Modifier.fillMaxSize().padding(24.dp).testTag("no_account"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HingeMark(size = 56.dp)
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.slogan), style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.pick_account),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun Loading(insets: PaddingValues) {
    Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}
