package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import com.hebo.codex.appText

import com.hebo.codex.domain.ConversationItem
import com.hebo.codex.domain.ConversationTurn
import com.hebo.codex.domain.UserMessagePart

internal data class ForkTurn(
    val turnId: String,
    val title: String,
    val attachmentCount: Int,
)

internal fun buildForkTurns(
    turns: List<ConversationTurn>,
    activeTurnId: String?,
): List<ForkTurn> = turns
    .filter { it.id != "pending" && it.id != activeTurnId }
    .map { turn ->
        val input = turn.items
            .filterIsInstance<ConversationItem.UserMessage>()
            .flatMap(ConversationItem.UserMessage::content)
        val shellCommand = turn.items.filterIsInstance<ConversationItem.UserShellCommand>().lastOrNull()
        ForkTurn(
            turnId = turn.id,
            title = if (input.isNotEmpty()) {
                input.forkTurnTitle()
            } else {
                shellCommand?.let { "!${shellCommandForDisplay(it.command)}" } ?: input.forkTurnTitle()
            },
            attachmentCount = input.count { it !is UserMessagePart.Text },
        )
    }

internal fun forkAnnouncement(title: String, turn: ForkTurn?): String = if (turn == null) {
    appText(R.string.format_forked_latest_state_of, title)
} else {
    appText(R.string.format_forked_selected_turn_of, title)
}

private fun List<UserMessagePart>.forkTurnTitle(): String {
    val text = filterIsInstance<UserMessagePart.Text>()
        .joinToString(" ", transform = UserMessagePart.Text::text)
        .replace(Regex("\\s+"), " ")
        .trim()
    if (text.isNotEmpty()) return text
    return when (val attachment = firstOrNull { it !is UserMessagePart.Text }) {
        is UserMessagePart.Image -> appText(R.string.label_image_message)
        is UserMessagePart.LocalImage -> appText(R.string.format_image, attachment.path.substringAfterLast('/'))
        is UserMessagePart.Audio -> appText(R.string.label_audio_message)
        is UserMessagePart.LocalAudio -> appText(R.string.format_audio, attachment.path.substringAfterLast('/'))
        is UserMessagePart.Skill -> appText(R.string.format_skill, attachment.name)
        is UserMessagePart.Mention -> appText(R.string.format_mention_alt_alt, attachment.name)
        is UserMessagePart.Text, null -> appText(R.string.label_no_user_input_recorded)
    }
}
