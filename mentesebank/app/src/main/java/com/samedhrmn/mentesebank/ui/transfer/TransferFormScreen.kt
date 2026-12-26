package com.samedhrmn.mentesebank.ui.transfer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.Recipient
import com.samedhrmn.mentesebank.ui.accounts.Loading
import com.samedhrmn.mentesebank.ui.components.Avatar
import com.samedhrmn.mentesebank.ui.components.Pane
import com.samedhrmn.mentesebank.ui.components.PaneTitle
import com.samedhrmn.mentesebank.ui.components.accountName
import com.samedhrmn.mentesebank.ui.components.rememberFocusAcrossFolds
import com.samedhrmn.mentesebank.ui.components.rememberScrollStateAcrossFolds
import com.samedhrmn.mentesebank.ui.components.text

private val amountPattern = Regex("""\d{0,9}([.,]\d{0,2})?""")

private val amountInput = InputTransformation {
    if (!amountPattern.matches(asCharSequence())) revertAllChanges()
}

@Composable
fun TransferFormScreen(
    viewModel: TransferFormViewModel,
    onBack: () -> Unit,
    onStarted: (OperationId) -> Unit,
) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val recipientId by viewModel.recipientId.collectAsStateWithLifecycle()
    val showErrors by viewModel.showErrors.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    val opened = viewModel.opened
    LaunchedEffect(opened) {
        if (opened != null) {
            viewModel.onOpened()
            onStarted(opened)
        }
    }

    Pane(
        title = { PaneTitle(stringResource(R.string.transfer_title)) },
        onBack = onBack,
        modifier = Modifier.testTag("transfer_form"),
    ) { insets ->
        val data = overview
        val account = data?.account(viewModel.accountId)
        if (data == null || account == null) {
            Loading(insets)
            return@Pane
        }
        Box(
            Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollStateAcrossFolds()).testTag("form_scroll"),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 560.dp).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    stringResource(R.string.from_account, accountName(account.kind), account.balance.text()),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(20.dp))

                RecipientPicker(data.recipients, recipientId, viewModel::selectRecipient)
                if (showErrors && recipientId == null) Problem(stringResource(R.string.recipient_missing))
                Spacer(Modifier.height(20.dp))

                val amountError = if (showErrors) viewModel.amountError() else null
                val amountFocus = rememberFocusAcrossFolds()
                OutlinedTextField(
                    state = viewModel.amount,
                    label = { Text(stringResource(R.string.amount)) },
                    prefix = { Text("₺ ") },
                    supportingText = {
                        Text(
                            stringResource(
                                when (amountError) {
                                    null -> R.string.amount_hint
                                    AmountError.MISSING -> R.string.amount_missing
                                    AmountError.NOT_ENOUGH_MONEY -> R.string.amount_too_high
                                },
                            ),
                        )
                    },
                    isError = amountError != null,
                    inputTransformation = amountInput,
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                        showKeyboardOnFocus = amountFocus.showKeyboardOnFocus,
                    ),
                    textStyle = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth().then(amountFocus.modifier).testTag("amount"),
                )
                Spacer(Modifier.height(12.dp))
                val noteFocus = rememberFocusAcrossFolds()
                OutlinedTextField(
                    state = viewModel.note,
                    label = { Text(stringResource(R.string.note)) },
                    inputTransformation = InputTransformation.maxLength(60),
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Done,
                        showKeyboardOnFocus = noteFocus.showKeyboardOnFocus,
                    ),
                    modifier = Modifier.fillMaxWidth().then(noteFocus.modifier).testTag("note"),
                )
                Spacer(Modifier.height(24.dp))
                viewModel.problem?.let {
                    Problem(
                        stringResource(
                            when (it) {
                                FormProblem.OFFLINE -> R.string.form_offline
                                FormProblem.REFUSED -> R.string.form_refused
                            },
                        ),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                Button(
                    onClick = {
                        focus.clearFocus()
                        viewModel.proceed()
                    },
                    enabled = !viewModel.isStarting,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("continue"),
                ) {
                    if (viewModel.isStarting) {
                        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(stringResource(R.string.continue_to_code))
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun RecipientPicker(recipients: List<Recipient>, selectedId: String?, onSelect: (String) -> Unit) {
    Text(
        stringResource(R.string.recipient),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(8.dp))
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
    ) {
        Column(Modifier.selectableGroup()) {
            recipients.forEachIndexed { index, recipient ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = recipient.id == selectedId,
                            role = Role.RadioButton,
                            onClick = { onSelect(recipient.id) },
                        )
                        .testTag("recipient_${recipient.id}")
                        .heightIn(min = 68.dp)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Avatar(recipient, index)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(recipient.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "TR •••• " + recipient.iban.filter(Char::isDigit).takeLast(4),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    RadioButton(selected = recipient.id == selectedId, onClick = null)
                }
            }
        }
    }
}

@Composable
internal fun Problem(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        modifier = Modifier
            .padding(top = 8.dp)
            .testTag("problem")
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}
