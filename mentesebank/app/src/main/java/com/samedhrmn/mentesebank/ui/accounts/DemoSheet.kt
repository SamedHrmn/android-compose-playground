package com.samedhrmn.mentesebank.ui.accounts

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samedhrmn.mentesebank.R
import com.samedhrmn.mentesebank.server.NetworkScenario
import com.samedhrmn.mentesebank.server.SimulatedConnection

@OptIn(ExperimentalMaterial3Api::class, ExperimentalComposeUiApi::class)
@Composable
fun DemoSheet(connection: SimulatedConnection, onDismiss: () -> Unit) {
    val current by connection.scenario.collectAsStateWithLifecycle()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            Modifier
                .semantics { testTagsAsResourceId = true }
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                stringResource(R.string.demo_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Text(
                stringResource(R.string.demo_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            Column(Modifier.selectableGroup()) {
                NetworkScenario.entries.forEach { scenario ->
                    ScenarioRow(scenario, selected = scenario == current) {
                        connection.scenario.value = scenario
                        onDismiss()
                    }
                }
            }
        }
    }
}

@Composable
private fun ScenarioRow(scenario: NetworkScenario, selected: Boolean, onClick: () -> Unit) {
    val (title, hint) = when (scenario) {
        NetworkScenario.NORMAL -> R.string.scenario_normal to null
        NetworkScenario.SLOW -> R.string.scenario_slow to R.string.scenario_slow_hint
        NetworkScenario.ANSWER_LOST -> R.string.scenario_answer_lost to R.string.scenario_answer_lost_hint
        NetworkScenario.REQUEST_LOST -> R.string.scenario_request_lost to R.string.scenario_request_lost_hint
        NetworkScenario.DECLINED -> R.string.scenario_declined to null
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .testTag("scenario_${scenario.name}")
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            if (hint != null) {
                Text(
                    stringResource(hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
