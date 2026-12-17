package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.FeatureEntry
import com.hebo.codex.domain.FeatureKind
import com.hebo.codex.domain.DraftAttachment
import com.hebo.codex.domain.UserInputPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ComposerToken(
    val start: Int,
    val end: Int,
    val trigger: Char,
    val query: String,
)

internal data class ShellCommandTarget(
    val serverName: String,
    val cwd: String,
)

internal enum class ComposerCommand(val label: String, private val descriptionRes: Int) {
    SHELL("/shell", R.string.label_run_a_shell_command_directly_on_the_server),
    PHRASE("/phrase", R.string.label_insert_or_manage_quick_phrases),
    GOAL("/goal", R.string.label_create_or_manage_a_persistent_goal),
    REVIEW("/review", R.string.label_review_code_changes),
    COMPACT("/compact", R.string.label_compact_conversation_context),
    SETTINGS("/settings", R.string.label_configure_model_and_permissions_for_the_next_turn),
    ATTACH("/attach", R.string.label_add_an_image_skill_or_mention);

    val description: String get() = appText(descriptionRes)
}

internal fun isShellCommandInput(message: String): Boolean = message.startsWith('!')

internal fun shellCommandFromInput(message: String): String? = message
    .takeIf(::isShellCommandInput)
    ?.drop(1)
    ?.trim()
    ?.takeIf(String::isNotEmpty)

internal fun shellModeEntryBlockReason(message: String, attachmentCount: Int): String? = when {
    message.isNotBlank() -> appText(R.string.label_clear_the_composer_before_entering_shell_mode)
    attachmentCount > 0 -> appText(R.string.label_remove_attachments_before_entering_shell_mode)
    else -> null
}

internal fun messageAfterExitingShellMode(message: String): String {
    require(isShellCommandInput(message)) { appText(R.string.label_not_in_shell_mode) }
    return message.drop(1)
}

internal fun shellCommandBlockReason(
    message: String,
    attachmentCount: Int,
    isRunning: Boolean,
): String? {
    if (!isShellCommandInput(message)) return null
    return when {
        isRunning -> appText(R.string.label_wait_for_the_task_to_finish_before_running_a)
        attachmentCount > 0 -> appText(R.string.label_shell_commands_cannot_include_attachments)
        else -> null
    }
}

internal sealed interface ComposerPaletteEntry {
    val key: String
    val title: String
    val description: String

    data class Command(val command: ComposerCommand) : ComposerPaletteEntry {
        override val key: String = "command:${command.name}"
        override val title: String = command.label
        override val description: String = command.description
    }

    data class Resource(
        override val key: String,
        val input: UserInputPart,
        override val title: String,
        override val description: String,
    ) : ComposerPaletteEntry
}

internal fun activeComposerToken(text: String, cursor: Int = text.length): ComposerToken? {
    val end = cursor.coerceIn(0, text.length)
    if (end == 0) return null
    val start = text.substring(0, end).indexOfLast(Char::isWhitespace) + 1
    if (start >= end) return null
    val trigger = text[start]
    if (trigger != '/' && trigger != '$' && trigger != '@') return null
    return ComposerToken(
        start = start,
        end = end,
        trigger = trigger,
        query = text.substring(start + 1, end),
    )
}

internal fun removeActiveComposerToken(text: String, token: ComposerToken): String =
    text.removeRange(token.start, token.end).let { result ->
        if (token.end == text.length) result.trimEnd() else result
    }

internal fun insertComposerTrigger(value: TextFieldValue, trigger: Char): TextFieldValue {
    require(trigger == '$' || trigger == '@') { appText(R.string.format_unsupported_trigger, trigger) }
    val selectionStart = value.selection.min.coerceIn(0, value.text.length)
    val selectionEnd = value.selection.max.coerceIn(selectionStart, value.text.length)
    val before = value.text.substring(0, selectionStart)
    val after = value.text.substring(selectionEnd)
    val insertion = buildString {
        if (before.lastOrNull()?.isWhitespace() == false) append(' ')
        append(trigger)
    }
    val cursor = before.length + insertion.length
    return TextFieldValue(
        text = before + insertion + after,
        selection = TextRange(cursor),
    )
}

internal fun composerPaletteEntries(
    token: ComposerToken?,
    resources: List<FeatureEntry>,
    commands: List<ComposerCommand> = ComposerCommand.entries,
): List<ComposerPaletteEntry> {
    token ?: return emptyList()
    val query = token.query.trim()
    return when (token.trigger) {
        '/' -> commands
            .filter { query.isEmpty() || it.label.removePrefix("/").contains(query, ignoreCase = true) }
            .map(ComposerPaletteEntry::Command)

        '$' -> resources
            .asSequence()
            .filter { it.kind == FeatureKind.SKILL }
            .filter { query.isEmpty() || it.matchesComposerQuery(query) }
            .map {
                ComposerPaletteEntry.Resource(
                    key = "skill:${it.id}",
                    input = UserInputPart.Skill(it.title, it.path ?: it.id),
                    title = it.title,
                    description = it.description.ifBlank { "Skill" },
                )
            }
            .take(PALETTE_RESULT_LIMIT)
            .toList()

        '@' -> resources
            .asSequence()
            .filter { it.kind == FeatureKind.APP || it.kind == FeatureKind.PLUGIN }
            .filter { query.isEmpty() || it.matchesComposerQuery(query) }
            .map {
                ComposerPaletteEntry.Resource(
                    key = "${it.kind.name.lowercase()}:${it.id}",
                    input = UserInputPart.Mention(
                        it.title,
                        it.metadata["mentionPath"] ?: it.path ?: it.id,
                    ),
                    title = it.title,
                    description = it.description.ifBlank {
                        if (it.kind == FeatureKind.APP) "App" else "Plugin"
                    },
                )
            }
            .take(PALETTE_RESULT_LIMIT)
            .toList()

        else -> emptyList()
    }
}

@Composable
internal fun ComposerPalette(
    entries: List<ComposerPaletteEntry>,
    isLoading: Boolean,
    onSelect: (ComposerPaletteEntry) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 3.dp,
    ) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
            if (isLoading && entries.isEmpty()) {
                item("loading") {
                    Box(
                        Modifier.fillMaxWidth().padding(18.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    }
                }
            }
            items(entries, key = ComposerPaletteEntry::key) { entry ->
                Surface(onClick = { onSelect(entry) }, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            when (entry) {
                                is ComposerPaletteEntry.Command -> Icons.Rounded.Description
                                is ComposerPaletteEntry.Resource -> when (entry.input) {
                                    is UserInputPart.Skill -> Icons.Rounded.AutoAwesome
                                    else -> Icons.Rounded.Apps
                                }
                            },
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(Modifier.weight(1f).padding(start = 10.dp)) {
                            Text(entry.title, style = MaterialTheme.typography.labelLarge)
                            Text(
                                entry.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        }
    }
}

@Composable
internal fun DraftAttachmentChip(
    attachment: DraftAttachment,
    imageLoader: ChatImageLoader,
    onPreviewImage: (ChatImageSource) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    removeEnabled: Boolean = true,
) {
    val imageSource = attachment.input.chatImageSource()
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .then(
                        if (imageSource != null) {
                            Modifier.clickable(onClickLabel = appText(R.string.label_preview_image), role = Role.Button) {
                                onPreviewImage(imageSource)
                            }
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (imageSource != null) {
                    ChatImageThumbnail(
                        source = imageSource,
                        imageLoader = imageLoader,
                        modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Icon(
                        when (attachment.input) {
                            is UserInputPart.Image, is UserInputPart.UploadedImage, is UserInputPart.LocalImage -> Icons.Rounded.Image
                            is UserInputPart.Audio, is UserInputPart.LocalAudio -> Icons.Rounded.Description
                            is UserInputPart.Skill -> Icons.Rounded.AutoAwesome
                            is UserInputPart.Mention -> Icons.Rounded.Apps
                            is UserInputPart.Text -> Icons.Rounded.Description
                        },
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Text(
                    attachment.input.composerLabel,
                    modifier = Modifier.padding(horizontal = 7.dp),
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove, enabled = removeEnabled, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.format_remove, attachment.input.composerLabel))
            }
        }
    }
}

internal suspend fun Uri.toImageDataUrl(context: Context): String = withContext(Dispatchers.IO) {
    val mimeType = requireNotNull(context.contentResolver.getType(this@toImageDataUrl)) {
        appText(R.string.label_unrecognized_image_type)
    }
    require(mimeType.startsWith("image/")) { appText(R.string.label_the_selection_is_not_an_image) }
    val bytes = context.contentResolver.openInputStream(this@toImageDataUrl)?.use { it.readBytes() }
        ?: error(appText(R.string.label_cannot_read_image))
    "data:$mimeType;base64,${Base64.encodeToString(bytes, Base64.NO_WRAP)}"
}

private fun FeatureEntry.matchesComposerQuery(query: String): Boolean =
    listOfNotNull(title, description, parentId, path).any { it.contains(query, ignoreCase = true) }

private val UserInputPart.composerLabel: String
    get() = when (this) {
        is UserInputPart.Text -> text.take(24)
        is UserInputPart.Image -> appText(R.string.label_on_device_image)
        is UserInputPart.UploadedImage -> appText(R.string.label_uploaded_image)
        is UserInputPart.LocalImage -> appText(R.string.label_server_image)
        is UserInputPart.Audio -> appText(R.string.label_audio)
        is UserInputPart.LocalAudio -> appText(R.string.label_server_audio)
        is UserInputPart.Skill -> "Skill · $name"
        is UserInputPart.Mention -> appText(R.string.format_mention_alt, name)
    }

private const val PALETTE_RESULT_LIMIT = 8
