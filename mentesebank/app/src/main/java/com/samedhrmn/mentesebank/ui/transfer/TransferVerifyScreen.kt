package com.samedhrmn.mentesebank.ui.transfer

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.model.Clock
import com.samedhrmn.mentesebank.model.OperationId
import com.samedhrmn.mentesebank.model.RejectReason
import com.samedhrmn.mentesebank.server.FakeBankServer
import com.samedhrmn.mentesebank.ui.components.AppIcon
import com.samedhrmn.mentesebank.ui.components.Pane
import com.samedhrmn.mentesebank.ui.components.PaneTitle
import com.samedhrmn.mentesebank.ui.components.accountName
import com.samedhrmn.mentesebank.ui.components.dateText
import com.samedhrmn.mentesebank.ui.components.rememberFocusAcrossFolds
import com.samedhrmn.mentesebank.ui.components.rememberScrollStateAcrossFolds
import com.samedhrmn.mentesebank.ui.components.styled
import com.samedhrmn.mentesebank.ui.components.text
import com.samedhrmn.mentesebank.ui.theme.Brand
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/** [onEdit] returns to the form, [onLeave] closes the whole transfer. */
@Composable
fun TransferVerifyScreen(
    viewModel: TransferVerifyViewModel,
    clock: Clock,
    sms: StateFlow<FakeBankServer.Sms?>,
    onEdit: () -> Unit,
    onLeave: () -> Unit,
) {
    val stage = viewModel.stage
    // Once the order may have left the phone, going back to an editable form would invite a second one.
    val canEdit = stage is VerifyStage.EnterCode
    BackHandler(enabled = !canEdit, onBack = onLeave)
    LifecycleStartEffect(viewModel) {
        viewModel.checkNow()
        onStopOrDispose { }
    }

    Pane(
        title = { PaneTitle(stringResource(if (canEdit) R.string.verify_title else R.string.result_title)) },
        onBack = if (canEdit) onEdit else onLeave,
        modifier = Modifier.testTag("verify"),
    ) { insets ->
        Box(
            Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollStateAcrossFolds()).testTag("verify_scroll"),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                when (stage) {
                    is VerifyStage.EnterCode -> {
                        OrderSummary(viewModel)
                        Spacer(Modifier.height(24.dp))
                        EnterCode(stage, viewModel, clock, sms)
                    }

                    VerifyStage.Checking -> Status(tag = "checking", title = stringResource(R.string.checking), icon = null)

                    VerifyStage.Sending -> Status(
                        tag = "sending",
                        title = stringResource(R.string.sending),
                        body = stringResource(R.string.sending_hint),
                        icon = null,
                    ) { OrderSummary(viewModel) }

                    is VerifyStage.Unknown -> Status(
                        tag = "unknown",
                        title = stringResource(R.string.unknown_title),
                        body = stringResource(R.string.unknown_body),
                        icon = R.drawable.ic_question,
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        content = MaterialTheme.colorScheme.onTertiaryContainer,
                    ) {
                        OrderSummary(viewModel)
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = viewModel::checkNow,
                            enabled = !stage.isChecking,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("check_status"),
                        ) {
                            Text(stringResource(if (stage.isChecking) R.string.unknown_checking else R.string.check_status))
                        }
                    }

                    is VerifyStage.Completed -> Status(
                        tag = "completed",
                        title = stringResource(R.string.completed_title),
                        icon = R.drawable.ic_check,
                        container = MaterialTheme.colorScheme.primary,
                        content = MaterialTheme.colorScheme.onPrimary,
                    ) {
                        OrderSummary(viewModel)
                        Spacer(Modifier.height(16.dp))
                        Fact(stringResource(R.string.reference), stage.reference, "reference")
                        Fact(stringResource(R.string.date), dateText(stage.at, withTime = true))
                        Leave(onLeave)
                    }

                    is VerifyStage.Failed -> Status(
                        tag = "failed",
                        title = stringResource(R.string.failed_title),
                        body = stringResource(stage.reason.message()),
                        icon = R.drawable.ic_cross,
                        container = MaterialTheme.colorScheme.errorContainer,
                        content = MaterialTheme.colorScheme.onErrorContainer,
                    ) {
                        OrderSummary(viewModel)
                        Leave(onLeave)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

private fun RejectReason?.message() = when (this) {
    RejectReason.INSUFFICIENT_FUNDS -> R.string.failed_funds
    RejectReason.TOO_MANY_WRONG_CODES -> R.string.failed_attempts
    RejectReason.DECLINED_BY_BANK -> R.string.failed_declined
    null -> R.string.failed_missing
}

@Composable
private fun OrderSummary(viewModel: TransferVerifyViewModel) {
    val overview by viewModel.overview.collectAsStateWithLifecycle()
    val order = viewModel.order ?: return
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(order.amount.styled(), style = MaterialTheme.typography.displaySmall)
            overview?.recipient(order.recipientId)?.let {
                Text(stringResource(R.string.to_recipient, it.name), style = MaterialTheme.typography.titleMedium)
            }
            val from = overview?.account(order.fromAccountId)?.let { accountName(it.kind) }
            Text(
                listOfNotNull(from, order.note.ifEmpty { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EnterCode(
    stage: VerifyStage.EnterCode,
    viewModel: TransferVerifyViewModel,
    clock: Clock,
    sms: StateFlow<FakeBankServer.Sms?>,
) {
    val focus = LocalFocusManager.current
    // Recomputed from the deadline on every tick and after every recreation; there is no counter to reset.
    val secondsLeft by produceState(secondsLeft(stage.expiresAt, clock.now()), stage.expiresAt) {
        while (true) {
            val remaining = stage.expiresAt - clock.now()
            value = secondsLeft(stage.expiresAt, clock.now())
            if (remaining <= 0) break
            delay((remaining - 1) % 1000 + 1)
        }
    }
    val expired = secondsLeft == 0

    when (val notice = stage.notice) {
        CodeNotice.NeverArrived -> Notice(stringResource(R.string.never_arrived), "never_arrived")
        CodeNotice.CouldNotResend -> Notice(stringResource(R.string.could_not_resend), "could_not_resend")
        is CodeNotice.WrongCode -> Notice(
            pluralStringResource(R.plurals.wrong_code, notice.attemptsLeft, notice.attemptsLeft),
            "wrong_code",
        )
        null -> Unit
    }

    if (!expired) SmsCard(viewModel.id, sms)

    Text(stringResource(R.string.enter_code), style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(12.dp))
    CodeField(viewModel.code, enabled = !expired, onDone = viewModel::submit)
    Spacer(Modifier.height(16.dp))

    if (expired) {
        Problem(stringResource(R.string.code_expired))
    } else {
        Countdown(secondsLeft)
    }
    Spacer(Modifier.height(24.dp))

    if (expired) {
        Button(
            onClick = viewModel::resendCode,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("resend"),
        ) { Text(stringResource(R.string.send_new_code)) }
    } else {
        Button(
            onClick = {
                focus.clearFocus()
                viewModel.submit()
            },
            enabled = viewModel.code.text.length == CODE_LENGTH,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("confirm"),
        ) {
            Text(stringResource(R.string.confirm_send, viewModel.order?.amount?.text().orEmpty()))
        }
    }
}

@Composable
private fun Countdown(secondsLeft: Int) {
    val fraction = secondsLeft * 1000f / FakeBankServer.CODE_LIFETIME_MS
    LinearProgressIndicator(
        progress = { fraction.coerceIn(0f, 1f) },
        color = MaterialTheme.colorScheme.tertiary,
        trackColor = MaterialTheme.colorScheme.surfaceVariant,
        drawStopIndicator = {},
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    Text(
        stringResource(
            R.string.code_expires_in,
            String.format(Locale.ROOT, "%d:%02d", secondsLeft / 60, secondsLeft % 60),
        ),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("countdown"),
    )
}

@Composable
private fun SmsCard(id: OperationId, sms: StateFlow<FakeBankServer.Sms?>) {
    val message by sms.collectAsStateWithLifecycle()
    val code = message?.takeIf { it.id == id }?.code ?: return
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(R.drawable.ic_message, description = null)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(R.string.sms_sender), style = MaterialTheme.typography.bodyMedium)
                Text(
                    stringResource(R.string.sms_body, code),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.testTag("sms"),
                )
            }
        }
    }
}

private val digitsOnly = InputTransformation {
    if (asCharSequence().any { it !in '0'..'9' }) revertAllChanges()
}

/** One text field drawn as six cells, three on each side of a hinge. */
@Composable
private fun CodeField(state: TextFieldState, enabled: Boolean, onDone: () -> Unit) {
    val label = stringResource(R.string.enter_code)
    val focus = rememberFocusAcrossFolds()
    BasicTextField(
        state = state,
        enabled = enabled,
        inputTransformation = InputTransformation.maxLength(CODE_LENGTH).then(digitsOnly),
        lineLimits = TextFieldLineLimits.SingleLine,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = ImeAction.Done,
            showKeyboardOnFocus = focus.showKeyboardOnFocus,
        ),
        onKeyboardAction = { onDone() },
        cursorBrush = SolidColor(Color.Transparent),
        textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .then(focus.modifier)
            .testTag("code")
            .semantics {
                contentDescription = label
                contentType = ContentType.SmsOtpCode
            },
        decorator = { inner ->
            Box {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(CODE_LENGTH) { index ->
                        if (index == CODE_LENGTH / 2) {
                            Surface(
                                color = Brand.Brass,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.size(width = 6.dp, height = 28.dp),
                            ) {}
                        }
                        CodeCell(
                            digit = state.text.getOrNull(index),
                            active = enabled && index == state.text.length,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Box(Modifier.matchParentSize()) { inner() }
            }
        },
    )
}

@Composable
private fun CodeCell(digit: Char?, active: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        color = colors.surfaceContainerLow,
        border = BorderStroke(if (active) 2.dp else 1.dp, if (active) colors.primary else colors.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.height(56.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(digit?.toString().orEmpty(), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun Notice(text: String, tag: String) {
    Surface(
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 16.dp)
            .testTag(tag)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
    }
}

/** The shared shape of every state after the code: what happened, what it means, what to do. */
@Composable
private fun Status(
    tag: String,
    title: String,
    @DrawableRes icon: Int?,
    body: String? = null,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    details: @Composable () -> Unit = {},
) {
    Column(Modifier.testTag(tag)) {
        Surface(color = container, contentColor = content, shape = MaterialTheme.shapes.large, modifier = Modifier.size(64.dp)) {
            Box(contentAlignment = Alignment.Center) {
                if (icon != null) {
                    AppIcon(icon, description = null, modifier = Modifier.size(32.dp))
                } else {
                    CircularProgressIndicator(Modifier.size(28.dp), strokeWidth = 3.dp)
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            title,
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (body != null) {
            Spacer(Modifier.height(8.dp))
            Text(body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(24.dp))
        details()
    }
}

@Composable
private fun Fact(label: String, value: String, tag: String = label) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun Leave(onLeave: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    OutlinedButton(
        onClick = onLeave,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("done"),
    ) { Text(stringResource(R.string.done)) }
}
