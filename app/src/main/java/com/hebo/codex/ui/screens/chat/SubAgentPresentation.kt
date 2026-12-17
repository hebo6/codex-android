package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.AgentState
import com.hebo.codex.domain.AgentStatus
import com.hebo.codex.domain.AgentTool
import com.hebo.codex.domain.ConversationItem
import com.hebo.codex.domain.SubAgentActivityKind
import com.hebo.codex.domain.targetThreadIds

internal fun AgentTool.title(): String = when (this) {
    AgentTool.SPAWN -> appText(R.string.label_create_subagent)
    AgentTool.SEND_INPUT, AgentTool.SEND_MESSAGE -> appText(R.string.label_message_subagent)
    AgentTool.RESUME -> appText(R.string.label_resume_subagent)
    AgentTool.WAIT -> appText(R.string.label_wait_for_subagent)
    AgentTool.CLOSE -> appText(R.string.label_close_subagent)
    AgentTool.FOLLOWUP_TASK -> appText(R.string.label_assign_follow_up)
    AgentTool.INTERRUPT -> appText(R.string.label_interrupt_subagent)
    AgentTool.LIST -> appText(R.string.label_view_subagent)
}

internal fun SubAgentActivityKind.title(): String = when (this) {
    SubAgentActivityKind.STARTED -> appText(R.string.label_subagent_started)
    SubAgentActivityKind.INTERACTED -> appText(R.string.label_subagent_responded)
    SubAgentActivityKind.INTERRUPTED -> appText(R.string.label_subagent_interrupted)
    SubAgentActivityKind.COMPLETED -> appText(R.string.label_subagent_finished)
}

internal fun AgentStatus.label(): String = when (this) {
    AgentStatus.PENDING_INIT -> appText(R.string.label_preparing)
    AgentStatus.RUNNING -> appText(R.string.label_running)
    AgentStatus.INTERRUPTED -> appText(R.string.label_interrupted)
    AgentStatus.COMPLETED -> appText(R.string.label_completed)
    AgentStatus.ERRORED -> appText(R.string.label_error_alt)
    AgentStatus.SHUTDOWN -> appText(R.string.label_closed)
    AgentStatus.NOT_FOUND -> appText(R.string.label_not_found)
}

@Composable
internal fun AgentCollaborationDetails(
    item: ConversationItem.AgentCollaboration,
    cwd: String,
    onOpenRemoteFile: (RemoteFileTarget) -> Unit,
    onLinkError: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
) {
    item.prompt?.takeIf(String::isNotBlank)?.let { prompt ->
        Text(
            if (item.tool == AgentTool.SPAWN || item.tool == AgentTool.FOLLOWUP_TASK) appText(R.string.label_task) else appText(R.string.label_message),
            style = MaterialTheme.typography.labelLarge,
        )
        SelectionContainer {
            ChatMarkdown(prompt, cwd, onOpenRemoteFile, onLinkError)
        }
    }
    val modelDescription = listOfNotNull(item.model, item.reasoningEffort).joinToString(" · ")
    if (modelDescription.isNotBlank()) {
        Text(
            modelDescription,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    item.targetThreadIds.forEach { threadId ->
        AgentTargetCard(
            threadId = threadId,
            label = appText(R.string.format_subagent, threadId.takeLast(8)),
            agentState = item.agentsStates[threadId],
            cwd = cwd,
            onOpenRemoteFile = onOpenRemoteFile,
            onLinkError = onLinkError,
            onOpenConversation = onOpenConversation,
        )
    }
}

@Composable
internal fun SubAgentActivityDetails(
    item: ConversationItem.SubAgentActivity,
    onOpenConversation: (String) -> Unit,
) {
    Text(item.agentPath, style = MaterialTheme.typography.bodyMedium)
    TextButton(onClick = { onOpenConversation(item.agentThreadId) }) {
        Text(stringResource(R.string.label_open_subthread))
    }
}

@Composable
private fun AgentTargetCard(
    threadId: String,
    label: String,
    agentState: AgentState?,
    cwd: String,
    onOpenRemoteFile: (RemoteFileTarget) -> Unit,
    onLinkError: (String) -> Unit,
    onOpenConversation: (String) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                TextButton(onClick = { onOpenConversation(threadId) }) {
                    Text(stringResource(R.string.label_open_subthread))
                }
            }
            Text(
                text = agentState?.let { appText(R.string.format_recorded_status, it.status.label()) } ?: appText(R.string.label_no_status_reported),
                style = MaterialTheme.typography.labelMedium,
                color = if (agentState?.status == AgentStatus.ERRORED) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            agentState?.message?.takeIf(String::isNotBlank)?.let { message ->
                SelectionContainer {
                    ChatMarkdown(message, cwd, onOpenRemoteFile, onLinkError)
                }
            }
        }
    }
}
