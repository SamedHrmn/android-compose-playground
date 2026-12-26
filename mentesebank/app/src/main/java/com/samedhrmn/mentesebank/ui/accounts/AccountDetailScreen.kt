package com.samedhrmn.mentesebank.ui.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.model.Movement
import com.samedhrmn.mentesebank.model.Money
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.ui.components.AppIcon
import com.samedhrmn.mentesebank.ui.components.Leaf
import com.samedhrmn.mentesebank.ui.components.LeafCard
import com.samedhrmn.mentesebank.ui.components.MovementIcon
import com.samedhrmn.mentesebank.ui.components.Pane
import com.samedhrmn.mentesebank.ui.components.PaneTitle
import com.samedhrmn.mentesebank.ui.components.accountName
import com.samedhrmn.mentesebank.ui.components.dateText
import com.samedhrmn.mentesebank.ui.components.signedText
import com.samedhrmn.mentesebank.ui.components.styled
import com.samedhrmn.mentesebank.ui.theme.Brand

/** [onSend] receives the unresolved transfer, if any: that one is settled before a new one can begin. */
@Composable
fun AccountDetailScreen(
    accountId: String,
    viewModel: AccountsViewModel,
    onBack: (() -> Unit)?,
    onSend: (OperationId?) -> Unit,
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val unresolved by viewModel.unresolved.collectAsStateWithLifecycle()
    val account = overview?.account(accountId)

    Pane(
        title = { PaneTitle(account?.let { accountName(it.kind) }.orEmpty()) },
        onBack = onBack,
        modifier = Modifier.testTag("detail"),
    ) { insets ->
        if (account == null) {
            Loading(insets)
            return@Pane
        }
        val movements = remember(overview, accountId) { overview?.movementsOf(accountId).orEmpty() }
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = insets.calculateTopPadding() + 8.dp,
                bottom = insets.calculateBottomPadding() + 16.dp,
            ),
            modifier = Modifier.fillMaxSize().testTag("movements"),
        ) {
            item("header") {
                Column {
                    LeafCard(Leaf.BRASS) {
                        Text(stringResource(R.string.balance), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            account.balance.styled(),
                            style = MaterialTheme.typography.displaySmall,
                            modifier = Modifier.testTag("balance"),
                        )
                        Text(account.iban, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = { onSend(unresolved) },
                            colors = ButtonDefaults.buttonColors(Brand.Aubergine, Color.White),
                            modifier = Modifier.heightIn(min = 52.dp).testTag("send_money"),
                        ) {
                            AppIcon(R.drawable.ic_send, description = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.send_money))
                        }
                    }
                    Spacer(Modifier.height(28.dp))
                    Text(stringResource(R.string.activity), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                }
            }
            items(movements, key = { it.id }) { movement ->
                MovementRow(movement)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
private fun MovementRow(movement: Movement) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .testTag("movement_${movement.id}")
            .heightIn(min = 64.dp)
            .padding(vertical = 10.dp),
    ) {
        MovementIcon(movement.kind)
        Column(Modifier.weight(1f)) {
            Text(movement.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            val date = dateText(movement.at)
            Text(
                if (movement.note.isEmpty()) date else "$date · ${movement.note}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val incoming = movement.amount > Money.Zero
        Text(
            movement.amount.signedText(),
            style = MaterialTheme.typography.titleMedium,
            color = if (incoming) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
