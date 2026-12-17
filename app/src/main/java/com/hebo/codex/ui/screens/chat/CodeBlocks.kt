@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import android.content.ClipData
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.hebo.codex.domain.ChangedFile
import com.hebo.codex.domain.FileChangeKind
import com.hebo.codex.ui.formatCount
import com.hebo.codex.ui.theme.statusColors
import dev.snipme.highlights.Highlights
import dev.snipme.highlights.model.BoldHighlight
import dev.snipme.highlights.model.ColorHighlight
import dev.snipme.highlights.model.SyntaxLanguage
import dev.snipme.highlights.model.SyntaxThemes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ShellCommandBlock(command: String) {
    val darkTheme = isSystemInDarkTheme()
    val displayCommand = remember(command) { shellCommandForDisplay(command) }
    val highlightedCommand by produceState(
        initialValue = AnnotatedString(displayCommand),
        key1 = displayCommand,
        key2 = darkTheme,
    ) {
        value = withContext(Dispatchers.Default) {
            buildShellHighlightedText(displayCommand, darkTheme)
        }
    }
    CodeTextSurface(highlightedCommand, title = appText(R.string.label_command))
}

@Composable
internal fun TerminalOutputBlock(output: String) {
    val text = remember(output) { AnnotatedString(output) }
    CodeTextSurface(text, title = appText(R.string.label_full_terminal_output), previewFromEnd = true)
}

@Composable
internal fun FileDiffBlock(change: ChangedFile) {
    val additionColor = MaterialTheme.statusColors.success
    val deletionColor = MaterialTheme.colorScheme.error
    val hunkColor = MaterialTheme.colorScheme.primary
    val metadataColor = MaterialTheme.colorScheme.onSurfaceVariant
    val text = remember(
        change.kind,
        change.diff,
        additionColor,
        deletionColor,
        hunkColor,
        metadataColor,
    ) {
        buildDiffAnnotatedString(
            change = change,
            additionColor = additionColor,
            deletionColor = deletionColor,
            hunkColor = hunkColor,
            metadataColor = metadataColor,
        )
    }
    CodeTextSurface(text, title = appText(R.string.label_full_diff))
}

@Composable
private fun CodeTextSurface(
    text: AnnotatedString,
    title: String,
    previewFromEnd: Boolean = false,
) {
    var showFullText by remember(text) { mutableStateOf(false) }
    val lineCount = remember(text) { text.text.count { it == '\n' } + 1 }
    val isTruncated = lineCount > INLINE_CODE_LINE_LIMIT
    val visibleText = remember(text, previewFromEnd, isTruncated) {
        if (isTruncated) text.previewLines(INLINE_CODE_LINE_LIMIT, previewFromEnd) else text
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                CopyTextIconButton(text.text, appText(R.string.format_copy, title))
            }
            SelectionContainer {
                Text(
                    text = visibleText,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    softWrap = false,
                )
            }
            if (isTruncated) {
                TextButton(onClick = { showFullText = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.format_show_all_lines, formatCount(lineCount.toLong())))
                }
            }
        }
    }
    if (showFullText) {
        FullCodeDialog(title = title, text = text, onDismiss = { showFullText = false })
    }
}

@Composable
internal fun FullCodeDialog(title: String, text: AnnotatedString, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize().navigationBarsPadding()) {
                TopAppBar(
                    title = { Text(title) },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.label_close))
                        }
                    },
                    actions = {
                        CopyTextIconButton(text.text, appText(R.string.format_copy, title))
                    },
                )
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    SelectionContainer {
                        Text(
                            text = text,
                            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(16.dp),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                            softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun CopyTextIconButton(text: String, contentDescription: String) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    IconButton(
        onClick = {
            scope.launch {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(contentDescription, text)))
            }
        },
    ) {
        Icon(Icons.Rounded.ContentCopy, contentDescription = contentDescription)
    }
}

internal fun AnnotatedString.previewLines(maxLines: Int, fromEnd: Boolean): AnnotatedString {
    if (!fromEnd) {
        var newlineCount = 0
        val end = text.indexOfFirst { character ->
            if (character == '\n') newlineCount += 1
            newlineCount == maxLines
        }.let { if (it == -1) length else it }
        return buildAnnotatedString {
            append(subSequence(0, end))
            append("\n…")
        }
    }
    var newlineCount = 0
    var start = 0
    for (index in text.indices.reversed()) {
        if (text[index] == '\n') {
            newlineCount += 1
            if (newlineCount == maxLines) {
                start = index + 1
                break
            }
        }
    }
    val end = length
    return buildAnnotatedString {
        append("…\n")
        append(this@previewLines.subSequence(start, end))
    }
}

internal fun buildShellHighlightedText(command: String, darkTheme: Boolean): AnnotatedString {
    return buildHighlightedText(command, SyntaxLanguage.SHELL, darkTheme)
}

internal fun buildHighlightedText(
    code: String,
    language: SyntaxLanguage,
    darkTheme: Boolean,
): AnnotatedString {
    val highlights = Highlights.Builder()
        .code(code)
        .language(language)
        .theme(SyntaxThemes.default(darkMode = darkTheme))
        .build()
        .getHighlights()
    return buildAnnotatedString {
        append(code)
        highlights.forEach { highlight ->
            val start = highlight.location.start
            val end = highlight.location.end
            if (start < 0 || start >= end || end > code.length) return@forEach
            val style = when (highlight) {
                is ColorHighlight -> SpanStyle(color = Color(highlight.rgb).copy(alpha = 1f))
                is BoldHighlight -> SpanStyle(fontWeight = FontWeight.Bold)
            }
            addStyle(
                style = style,
                start = start,
                end = end,
            )
        }
    }
}

private fun buildDiffAnnotatedString(
    change: ChangedFile,
    additionColor: Color,
    deletionColor: Color,
    hunkColor: Color,
    metadataColor: Color,
): AnnotatedString = buildAnnotatedString {
    var lineStart = 0
    while (lineStart < change.diff.length) {
        val newlineIndex = change.diff.indexOf('\n', startIndex = lineStart)
        val lineEnd = if (newlineIndex == -1) change.diff.length else newlineIndex
        val segmentEnd = if (newlineIndex == -1) change.diff.length else newlineIndex + 1
        val line = change.diff.substring(lineStart, lineEnd)
        val spanStart = length
        append(change.diff.substring(lineStart, segmentEnd))
        val color = when (classifyDiffLine(change.kind, line)) {
            DiffLineKind.ADDITION -> additionColor
            DiffLineKind.DELETION -> deletionColor
            DiffLineKind.HUNK -> hunkColor
            DiffLineKind.METADATA -> metadataColor
            DiffLineKind.CONTEXT -> null
        }
        if (color != null) {
            addStyle(SpanStyle(color = color), spanStart, length)
        }
        lineStart = segmentEnd
    }
}

internal fun classifyDiffLine(kind: FileChangeKind, line: String): DiffLineKind = when (kind) {
    FileChangeKind.Add -> DiffLineKind.ADDITION
    FileChangeKind.Delete -> DiffLineKind.DELETION
    is FileChangeKind.Update -> when {
        line.startsWith("@@") -> DiffLineKind.HUNK
        line.startsWith("diff --git ") ||
            line.startsWith("index ") ||
            line.startsWith("+++") ||
            line.startsWith("---") ||
            line.startsWith("Moved to: ") -> DiffLineKind.METADATA
        line.startsWith('+') -> DiffLineKind.ADDITION
        line.startsWith('-') -> DiffLineKind.DELETION
        else -> DiffLineKind.CONTEXT
    }
}

internal enum class DiffLineKind {
    ADDITION,
    DELETION,
    HUNK,
    METADATA,
    CONTEXT,
}

private const val INLINE_CODE_LINE_LIMIT = 80
