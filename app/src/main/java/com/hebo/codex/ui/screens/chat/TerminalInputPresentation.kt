package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import com.hebo.codex.appText

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import com.hebo.codex.domain.ConversationItem
import com.hebo.codex.domain.RuntimeTerminalInput

@Composable
internal fun TerminalInputDetails(input: RuntimeTerminalInput, command: ConversationItem.CommandExecution?) {
    Text(
        text = command?.let { appText(R.string.format_command, shellCommandForDisplay(it.command)) } ?: appText(R.string.label_command_history_unavailable),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Text(
        text = appText(R.string.format_process, input.processId),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    SelectionContainer {
        Text(
            text = formatTerminalInput(input.stdin),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun terminalInputCommand(
    input: RuntimeTerminalInput,
    items: List<ConversationItem>,
): ConversationItem.CommandExecution? = items.asSequence()
    .filterIsInstance<ConversationItem.CommandExecution>()
    // 后续回合的终端输入仍指向启动命令的 itemId
    .firstOrNull { it.id == input.itemId }

/** 只格式化展示，保留运行记录中的原始输入，不推断进程执行结果 */
internal fun formatTerminalInput(input: String): String = TERMINAL_CONTROL_CHARACTERS.replace(input) { match ->
    val control = match.value
    val label = when (control) {
        "\u0003" -> appText(R.string.label_ctrl_c_interrupt)
        "\u0004" -> appText(R.string.label_ctrl_d_end_input)
        "\b", "\u007f" -> appText(R.string.label_backspace)
        "\t" -> appText(R.string.label_tab)
        "\n" -> appText(R.string.label_enter_line_feed)
        "\r" -> appText(R.string.label_enter_return)
        "\r\n" -> appText(R.string.label_enter_crlf)
        "\u001a" -> appText(R.string.label_ctrl_z_suspend)
        "\u001b" -> "Esc"
        else -> "U+${control.first().code.toString(16).uppercase().padStart(4, '0')}"
    }
    "⟦$label⟧${if (control.endsWith('\n')) "\n" else ""}"
}

private val TERMINAL_CONTROL_CHARACTERS = Regex("\r\n|[\u0000-\u001f\u007f-\u009f]")
