package com.hebo.codex.ui.screens.chat

import com.hebo.codex.appText

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.SelectionState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.AudioFile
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.hebo.codex.R
import com.hebo.codex.domain.CommandAction
import com.hebo.codex.domain.ConversationItem
import com.hebo.codex.domain.FileSystemAccessMode
import com.hebo.codex.domain.FileSystemPermissionTarget
import com.hebo.codex.domain.RequestedPermissions
import com.hebo.codex.domain.UserMessagePart

@Composable
internal fun UserMessage(
    item: ConversationItem.UserMessage,
    imageLoader: ChatImageLoader,
    onPreviewImage: (ChatImageSource) -> Unit,
) {
    val text = item.content.filterIsInstance<UserMessagePart.Text>().joinToString("\n") { it.text }
    val attachments = item.content.filterNot { it is UserMessagePart.Text }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 17.dp, vertical = 11.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (text.isNotBlank()) {
                    SelectableUserMessageText(text)
                }
                if (attachments.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        attachments.forEach { part ->
                            val imageSource = part.chatImageSource()
                            if (imageSource != null) {
                                Surface(
                                    onClick = { onPreviewImage(imageSource) },
                                    modifier = Modifier.size(112.dp).semantics {
                                        contentDescription = appText(R.string.label_preview_image)
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    ChatImageThumbnail(
                                        source = imageSource,
                                        imageLoader = imageLoader,
                                    )
                                }
                            } else {
                                MessagePartLabel(part)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableUserMessageText(text: String) {
    val selectionState = remember { SelectionState() }
    LaunchedEffect(selectionState) {
        var initialSelectionExpanded = false
        snapshotFlow { selectionState.selectedTexts }.collect { selectedTexts ->
            if (selectedTexts.isEmpty()) {
                initialSelectionExpanded = false
            } else if (!initialSelectionExpanded) {
                initialSelectionExpanded = true
                selectionState.selectAll()
            }
        }
    }
    SelectionContainer(state = selectionState) {
        Text(text, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun MessagePartLabel(part: UserMessagePart) {
    val (label, icon) = when (part) {
        is UserMessagePart.Image -> stringResource(R.string.message_attachment_image) to Icons.Rounded.Image
        is UserMessagePart.LocalImage -> stringResource(
            R.string.message_attachment_server_image,
            part.path.fileName(),
        ) to Icons.Rounded.Image

        is UserMessagePart.Audio -> stringResource(R.string.message_attachment_audio) to Icons.Rounded.AudioFile
        is UserMessagePart.LocalAudio -> stringResource(
            R.string.message_attachment_server_audio,
            part.path.fileName(),
        ) to Icons.Rounded.AudioFile

        is UserMessagePart.Skill -> stringResource(
            R.string.message_attachment_skill,
            part.name,
        ) to Icons.Rounded.AutoAwesome

        is UserMessagePart.Mention -> stringResource(
            R.string.message_attachment_mention,
            part.name,
        ) to Icons.Rounded.Apps

        is UserMessagePart.Text -> return
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
internal fun CommandActionView(action: CommandAction) {
    val title = when (action) {
        is CommandAction.Read -> appText(R.string.format_read, action.name)
        is CommandAction.ListFiles -> appText(R.string.label_list_directory)
        is CommandAction.Search -> action.query?.let { appText(R.string.format_search, it) } ?: appText(R.string.label_search_contents)
        is CommandAction.Unknown -> appText(R.string.label_run_an_unrecognized_command)
    }
    val detail = when (action) {
        is CommandAction.Read -> action.path
        is CommandAction.ListFiles -> action.path
        is CommandAction.Search -> action.path
        is CommandAction.Unknown -> action.command
    }
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            detail?.takeIf(String::isNotBlank)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun PolicyProposal(title: String, description: String, technicalDetails: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(description, style = MaterialTheme.typography.bodySmall)
            ExpandableTechnicalDetails(technicalDetails)
        }
    }
}

@Composable
internal fun PermissionSummary(permissions: RequestedPermissions) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        permissions.networkEnabled?.let { enabled ->
            PermissionLine(
                title = if (enabled) appText(R.string.label_access_network) else appText(R.string.label_keep_network_isolated),
                detail = if (enabled) appText(R.string.label_allow_external_network_access) else appText(R.string.label_deny_network_access),
            )
        }
        permissions.fileSystem?.entries.orEmpty().forEach { entry ->
            PermissionLine(
                title = when (entry.access) {
                    FileSystemAccessMode.READ -> appText(R.string.label_read_files)
                    FileSystemAccessMode.WRITE -> appText(R.string.label_modify_files)
                    FileSystemAccessMode.DENY -> appText(R.string.label_deny_access)
                },
                detail = entry.target.label(),
            )
        }
        permissions.fileSystem?.globScanMaxDepth?.let {
            PermissionLine(appText(R.string.label_directory_scan_depth), appText(R.string.format_depth, it))
        }
        ExpandableTechnicalDetails(permissions.responseJson)
    }
}

@Composable
private fun PermissionLine(title: String, detail: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun FileSystemPermissionTarget.label(): String = when (this) {
    is FileSystemPermissionTarget.Path -> path
    is FileSystemPermissionTarget.GlobPattern -> appText(R.string.format_match, pattern)
    FileSystemPermissionTarget.Root -> appText(R.string.label_entire_file_system)
    FileSystemPermissionTarget.Minimal -> appText(R.string.label_minimal_runtime_directory)
    is FileSystemPermissionTarget.ProjectRoots -> subpath?.let { appText(R.string.format_in_all_projects, it) } ?: appText(R.string.label_all_projects)
    FileSystemPermissionTarget.TempDirectory -> appText(R.string.label_system_temp_directory)
    FileSystemPermissionTarget.SlashTmp -> "/tmp"
    is FileSystemPermissionTarget.Unknown -> listOfNotNull(path, subpath).joinToString("/")
}

@Composable
internal fun ExpandableTechnicalDetails(value: String) {
    var expanded by rememberSaveable(value) { mutableStateOf(false) }
    Column {
        TextButton(onClick = { expanded = !expanded }) {
            Text(
                stringResource(
                    if (expanded) R.string.common_hide_technical_details
                    else R.string.common_show_technical_details,
                ),
            )
        }
        if (expanded) TechnicalText(value)
    }
}

@Composable
private fun TechnicalText(value: String) {
    SelectionContainer {
        Text(
            value,
            modifier = Modifier.fillMaxWidth().background(
                MaterialTheme.colorScheme.inverseSurface,
                RoundedCornerShape(8.dp),
            ).padding(10.dp),
            color = MaterialTheme.colorScheme.inverseOnSurface,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun String.fileName(): String = substringAfterLast('/').ifBlank { this }
