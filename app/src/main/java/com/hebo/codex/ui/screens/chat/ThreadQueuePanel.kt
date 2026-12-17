package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.RuntimeInputQueue

@Composable
internal fun ThreadQueuePanel(
    threadId: String,
    queue: RuntimeInputQueue?,
    connected: Boolean,
    enabled: Boolean,
    canRestoreToComposer: Boolean,
    operationId: String?,
    onWithdraw: (String, Boolean) -> Unit,
    onRetry: () -> Unit,
) {
    if (queue == null || (queue.entries.isEmpty() && queue.error == null)) return
    var expanded by remember(threadId) { mutableStateOf(true) }
    val ready = connected && !queue.loading && !queue.stale && queue.error == null && enabled
    ComposerAccessoryPanel(
        title = appText(R.string.format_queued, queue.entries.size),
        icon = Icons.AutoMirrored.Rounded.List,
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 240.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (!connected || queue.stale) Text(stringResource(R.string.label_queue_sync_pending), style = MaterialTheme.typography.bodySmall)
            if (queue.loading) Text(stringResource(R.string.label_refreshing_queue), style = MaterialTheme.typography.bodySmall)
            queue.error?.let {
                Text(it.summary, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onRetry, enabled = connected && !queue.loading) { Text(stringResource(R.string.label_retry)) }
            }
            queue.entries.forEachIndexed { index, entry ->
                key(entry.id) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                        Text("${index + 1}. ${entry.description}", maxLines = 3, style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                            TextButton(onClick = { onWithdraw(entry.id, true) }, enabled = ready && canRestoreToComposer) { Text(stringResource(R.string.label_move_to_composer)) }
                            TextButton(onClick = { onWithdraw(entry.id, false) }, enabled = ready) {
                                Text(if (operationId == entry.id) appText(R.string.label_working_alt) else appText(R.string.label_undo))
                            }
                        }
                    }
                }
            }
        }
    }
}
