package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.RuntimeDiff

@Composable
internal fun TurnDiffSummary(diff: RuntimeDiff) {
    val parsed = remember(diff.diff) { parseTurnDiff(diff.diff) }
    val partial = diff.truncated || parsed.incomplete
    var selectedPath by remember(diff.turnId) { mutableStateOf<String?>(null) }
    val selectedFile = parsed.files.firstOrNull { it.path == selectedPath }
    LaunchedEffect(selectedPath, parsed.files) {
        if (selectedPath != null && selectedFile == null) selectedPath = null
    }
    var showRawDiff by remember(diff.turnId) { mutableStateOf(false) }
    val additions = parsed.files.sumOf { it.additions }
    val deletions = parsed.files.sumOf { it.deletions }

    Text(
        text = when {
            parsed.files.isEmpty() && !partial -> appText(R.string.label_no_file_changes)
            else -> (if (partial) appText(R.string.label_recognized) else "") + appText(R.string.format_files_lines, parsed.files.size, additions, deletions)
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (partial) {
        Text(
            text = if (diff.truncated) appText(R.string.label_truncated_counts_include_retained_content_only) else appText(R.string.label_counts_include_recognized_files_only),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    parsed.files.forEach { file ->
        Surface(
            onClick = { selectedPath = file.path },
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (file.previousPath == null) file.path else "${file.previousPath} → ${file.path}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = appText(R.string.format_lines, file.kind.label, file.additions, file.deletions),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = stringResource(R.string.label_view_diff),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    if (partial) {
        TextButton(onClick = { showRawDiff = true }) {
            Text(stringResource(R.string.label_view_retained_patch), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    selectedFile?.let { file ->
        FullCodeDialog(
            title = file.path,
            text = remember(file.diff) { AnnotatedString(file.diff) },
            onDismiss = { selectedPath = null },
        )
    }
    if (showRawDiff) {
        FullCodeDialog(
            title = appText(R.string.label_retained_patch),
            text = remember(diff.diff) { AnnotatedString(diff.diff) },
            onDismiss = { showRawDiff = false },
        )
    }
}

private val TurnDiffKind.label: String
    get() = when (this) {
        TurnDiffKind.ADD -> appText(R.string.label_add)
        TurnDiffKind.UPDATE -> appText(R.string.label_modify)
        TurnDiffKind.DELETE -> appText(R.string.label_delete)
        TurnDiffKind.RENAME -> appText(R.string.label_rename)
    }
