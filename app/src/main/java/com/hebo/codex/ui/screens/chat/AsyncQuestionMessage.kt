package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.AsyncUserInputQuestion
import com.hebo.codex.domain.ConversationItem
import com.hebo.codex.domain.isAsyncQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AsyncQuestionMessage(
    item: ConversationItem.AgentMessage,
    enabled: Boolean,
    onReply: suspend (String) -> Boolean,
    modifier: Modifier = Modifier,
) {
    if (!item.isAsyncQuestion) return
    val scope = rememberCoroutineScope()
    var sendingIndex by remember(item.turnId, item.id) { mutableStateOf<Int?>(null) }
    var errorIndex by rememberSaveable(item.turnId, item.id) { mutableStateOf<Int?>(null) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item.questions.forEachIndexed { index, question ->
            AsyncQuestion(
                question = question,
                stateKey = "${item.turnId}:${item.id}:$index",
                enabled = enabled && sendingIndex == null,
                sending = sendingIndex == index,
                hasError = errorIndex == index,
                onReply = { text, onAccepted ->
                    if (enabled && sendingIndex == null && text.isNotBlank()) {
                        sendingIndex = index
                        errorIndex = null
                        scope.launch {
                            try {
                                if (onReply(text)) onAccepted() else errorIndex = index
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                errorIndex = index
                            } finally {
                                sendingIndex = null
                            }
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun AsyncQuestion(
    question: AsyncUserInputQuestion,
    stateKey: String,
    enabled: Boolean,
    sending: Boolean,
    hasError: Boolean,
    onReply: (String, () -> Unit) -> Unit,
) {
    var expanded by rememberSaveable(stateKey) { mutableStateOf(true) }
    var showCustomReply by rememberSaveable(stateKey) { mutableStateOf(false) }
    var draft by rememberSaveable(stateKey) { mutableStateOf("") }
    val titleFocusRequester = remember(stateKey) { FocusRequester() }
    var contentHasFocus by remember(stateKey) { mutableStateOf(false) }
    val hasOptions = question.options.isNotEmpty()

    fun collapse() {
        if (contentHasFocus) titleFocusRequester.requestFocus()
        expanded = false
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .focusRequester(titleFocusRequester)
                    .semantics { stateDescription = if (expanded) appText(R.string.label_expanded) else appText(R.string.label_collapsed) }
                    .clickable(
                        role = Role.Button,
                        onClickLabel = if (expanded) appText(R.string.label_collapse_question) else appText(R.string.label_expand_question),
                        onClick = { if (expanded) collapse() else expanded = true },
                    )
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    question.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                Icon(
                    if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (expanded) {
                Column(
                    modifier = Modifier
                        .onFocusChanged { contentHasFocus = it.hasFocus }
                        .focusGroup()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    question.options.forEach { option ->
                        OutlinedButton(
                            onClick = { onReply(option) { collapse() } },
                            enabled = enabled && option.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(option, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (showCustomReply || !hasOptions) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            label = { Text(stringResource(R.string.label_custom_reply)) },
                            enabled = !sending,
                            minLines = 2,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (hasOptions) {
                                TextButton(onClick = { showCustomReply = false }, enabled = !sending) {
                                    Text(stringResource(R.string.label_hide_custom_reply))
                                }
                            }
                            TextButton(
                                onClick = {
                                    onReply(draft) {
                                        draft = ""
                                        collapse()
                                    }
                                },
                                enabled = enabled && draft.isNotBlank(),
                            ) {
                                Text(stringResource(R.string.label_send_reply))
                            }
                        }
                    } else {
                        TextButton(onClick = { showCustomReply = true }, enabled = !sending) {
                            Text(stringResource(R.string.label_custom_reply))
                        }
                        Text(
                            appText(R.string.label_tap_an_option_to_send),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (sending || hasError) {
                        Text(
                            text = if (sending) appText(R.string.label_sending) else appText(R.string.label_delivery_unconfirmed_check_the_conversation_before_retrying),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }
    }
}
