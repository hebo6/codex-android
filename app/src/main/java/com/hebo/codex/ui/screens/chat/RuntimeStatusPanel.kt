package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import com.hebo.codex.appText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.ConversationState
import com.hebo.codex.domain.UserFacingError
import com.hebo.codex.domain.RuntimeActivity
import com.hebo.codex.domain.RuntimeActivityStatus
import com.hebo.codex.domain.RuntimeStatus
import com.hebo.codex.domain.ThreadGoal
import com.hebo.codex.domain.ThreadGoalStatus
import com.hebo.codex.domain.TokenUsage
import com.hebo.codex.ui.components.RemainingLinearProgressIndicator
import com.hebo.codex.ui.displayLabelRes
import com.hebo.codex.ui.formatCompactCount
import com.hebo.codex.ui.formatDurationSeconds
import kotlin.math.roundToInt

@Composable
internal fun RuntimeStatusPanel(
    conversation: ConversationState,
    connected: Boolean,
    runtimeStatus: RuntimeStatus = conversation.runtimeStatus,
) {
    val presentation = runtimeStatusPresentation(conversation, runtimeStatus, connected) ?: return
    var expanded by remember(conversation.threadId) { mutableStateOf(false) }
    ComposerAccessoryPanel(
        title = presentation.summary,
        icon = Icons.Rounded.MonitorHeart,
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        if (!connected) RuntimeText(stringResource(R.string.label_offline_showing_last_synced_state))
        conversation.tokenUsage?.let { usage ->
            RuntimeCard(appText(R.string.label_context_and_tokens)) {
                if (runtimeStatus.tokenUsageStale && connected) RuntimeText(stringResource(R.string.label_usage_pending_showing_last_known_values))
                RuntimeTokenUsage(usage, presentation.contextRemaining)
            }
        }
        presentation.goal?.let { goal ->
            RuntimeCard(appText(R.string.format_conversation_goal, stringResource(goal.status.displayLabelRes))) {
                RuntimeText(goal.objective)
                if (runtimeStatus.goalStale && connected) RuntimeText(stringResource(R.string.label_waiting_for_goal_sync))
                val remaining = runtimeRemainingTokens(goal.tokensUsed, goal.tokenBudget)
                if (remaining != null) {
                    RuntimeRemaining(appText(R.string.label_goal_budget), remaining)
                } else {
                    RuntimeText(stringResource(R.string.format_tokens_used_no_budget, formatCompactCount(goal.tokensUsed)))
                }
                RuntimeText(stringResource(R.string.format_elapsed, formatDurationSeconds(goal.timeUsedSeconds)))
            }
        }
        if (conversation.pendingRequests.isNotEmpty()) {
            RuntimeText(stringResource(R.string.format_pending_requests, conversation.pendingRequests.size))
        }
        runtimeStatus.diffs.forEachIndexed { index, diff ->
            key(diff.turnId) {
                RuntimeCard(if (diff.turnId == conversation.activeTurnId) appText(R.string.label_turn_changes) else appText(R.string.format_changes_for_turn, index + 1)) {
                    if (diff.stale && connected) RuntimeText(stringResource(R.string.label_changes_pending_showing_last_known_values))
                    TurnDiffSummary(diff)
                }
            }
        }
        presentation.error?.let { error ->
            RuntimeCard(appText(R.string.label_request_incomplete), attention = true) {
                RuntimeText(error.summary, attention = true)
                error.technicalDetails?.let { RuntimeDetail(appText(R.string.label_details), it) }
            }
        }
        presentation.records.asReversed().forEach { activity ->
            key(activity.id) {
                val terminalInput = activity.terminalInput
                RuntimeCard(
                    "${activity.title} · ${if (terminalInput == null) activity.status.label else appText(R.string.label_sent)}",
                    attention = activity.status == RuntimeActivityStatus.FAILED || activity.status == RuntimeActivityStatus.WARNING,
                ) {
                    if (terminalInput == null) {
                        if (activity.detail.isNotBlank()) RuntimeText(activity.detail)
                        activity.text?.let { RuntimeDetail(appText(R.string.label_details), it, activity.truncated) }
                        if (activity.truncated && activity.text == null) RuntimeText(stringResource(R.string.label_only_a_retained_excerpt_is_shown))
                    } else {
                        TerminalInputDetails(
                            input = terminalInput,
                            command = terminalInputCommand(terminalInput, conversation.items),
                        )
                        if (activity.truncated) RuntimeText(stringResource(R.string.label_only_part_of_the_input_is_shown))
                    }
                }
            }
        }
        conversation.notices.asReversed().forEach { notice ->
            key(notice.id) {
                RuntimeCard(if (notice.requiresAttention) appText(R.string.label_needs_attention) else appText(R.string.label_notification), attention = notice.requiresAttention) {
                    RuntimeText(notice.message, attention = notice.requiresAttention)
                    notice.technicalDetails?.let { RuntimeDetail(appText(R.string.label_details), it) }
                }
            }
        }
    }
}

@Composable
private fun RuntimeTokenUsage(usage: TokenUsage, remaining: RuntimeRemainingTokens?) {
    if (remaining == null) {
        RuntimeText(stringResource(R.string.label_no_context_window_size_provided))
    } else {
        RuntimeRemaining(appText(R.string.label_context), remaining)
    }
    RuntimeMetric(appText(R.string.label_latest_input), usage.last.inputTokens)
    RuntimeMetric(appText(R.string.label_latest_output), usage.last.outputTokens)
    RuntimeMetric(appText(R.string.label_cached_input), usage.last.cachedInputTokens)
    RuntimeMetric(appText(R.string.label_reasoning_output), usage.last.reasoningOutputTokens)
    RuntimeMetric(appText(R.string.label_total_tokens), usage.total.totalTokens)
}

@Composable
private fun RuntimeMetric(label: String, value: Long) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RuntimeText(formatCompactCount(value))
    }
}

@Composable
private fun RuntimeRemaining(label: String, remaining: RuntimeRemainingTokens) {
    RuntimeText(
        appText(R.string.format_remaining_tokens, label, formatCompactCount(remaining.tokens), formatCompactCount(remaining.total), remaining.percent),
    )
    RemainingLinearProgressIndicator(
        remainingRatio = remaining.ratio,
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}

@Composable
private fun RuntimeCard(
    title: String,
    attention: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                color = if (attention) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
            content()
        }
    }
}

@Composable
private fun RuntimeText(text: String, attention: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (attention) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun RuntimeDetail(title: String, text: String, truncated: Boolean = false, monospace: Boolean = false) {
    var expanded by remember(title) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) {
        Text(
            if (expanded) appText(R.string.format_collapse, title) else title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (expanded) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (truncated) RuntimeText(stringResource(R.string.label_only_a_retained_excerpt_is_shown))
    }
}

internal data class RuntimeStatusPresentation(
    val summary: String,
    val contextRemaining: RuntimeRemainingTokens?,
    val goal: ThreadGoal?,
    val records: List<RuntimeActivity>,
    val error: UserFacingError?,
)

internal data class RuntimeRemainingTokens(val tokens: Long, val total: Long) {
    val ratio: Float get() = (tokens.toDouble() / total).toFloat()
    val percent: Int get() = (tokens.toDouble() / total * 100).roundToInt()
}

internal fun runtimeRemainingTokens(used: Long, total: Long?): RuntimeRemainingTokens? {
    if (total == null || total <= 0L) return null
    return RuntimeRemainingTokens(total - used.coerceIn(0L, total), total)
}

internal fun runtimeStatusPresentation(
    conversation: ConversationState,
    runtimeStatus: RuntimeStatus,
    connected: Boolean,
): RuntimeStatusPresentation? {
    val records = runtimeStatus.records.filter { it.status != RuntimeActivityStatus.COMPLETED }
    val goal = conversation.goal?.takeUnless { it.status == ThreadGoalStatus.COMPLETE }
    if (conversation.tokenUsage == null && goal == null && records.isEmpty() &&
        runtimeStatus.diffs.isEmpty() && conversation.errorMessage == null &&
        conversation.notices.isEmpty() && conversation.pendingRequests.isEmpty()
    ) return null

    val remaining = conversation.tokenUsage?.let { runtimeRemainingTokens(it.last.totalTokens, it.modelContextWindow) }
    val error = conversation.errorMessage?.takeUnless { error ->
        conversation.notices.any { it.message == error.summary && it.technicalDetails == error.technicalDetails }
    }
    val attentionCount = records.count { it.status == RuntimeActivityStatus.FAILED || it.status == RuntimeActivityStatus.WARNING } +
        conversation.pendingRequests.size +
        conversation.notices.count { it.requiresAttention } +
        (if (error != null) 1 else 0)
    val summary = buildList {
        add(appText(R.string.label_runtime_status))
        when {
            !connected -> add(appText(R.string.label_sync_pending))
            runtimeStatus.tokenUsageStale && conversation.tokenUsage != null -> add(appText(R.string.label_context_sync_pending))
            remaining != null -> add(appText(R.string.format_context_remaining, remaining.percent))
        }
        if (attentionCount > 0) add(appText(R.string.format_needs_attention, attentionCount))
    }.joinToString(" · ")
    return RuntimeStatusPresentation(summary, remaining, goal, records, error)
}

private val RuntimeActivityStatus.label: String
    get() = when (this) {
        RuntimeActivityStatus.RUNNING -> appText(R.string.label_in_progress)
        RuntimeActivityStatus.COMPLETED -> appText(R.string.label_completed)
        RuntimeActivityStatus.FAILED -> appText(R.string.label_failed)
        RuntimeActivityStatus.WARNING -> appText(R.string.label_needs_attention)
        RuntimeActivityStatus.UNKNOWN -> appText(R.string.label_status_sync_pending)
        RuntimeActivityStatus.INFO -> appText(R.string.label_updated)
    }
