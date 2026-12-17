@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.hub

import com.hebo.codex.appText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.hebo.codex.R
import com.hebo.codex.domain.FeatureAction
import com.hebo.codex.domain.FeatureActionResult
import com.hebo.codex.domain.FeatureEntry
import com.hebo.codex.ui.featureScopeLabel
import com.hebo.codex.ui.featureTrustLabel
import com.hebo.codex.ui.hookEventLabel
import com.hebo.codex.ui.mcpAuthStatusLabel
import com.hebo.codex.ui.pluginDiscoverabilityLabel

data class FeatureDetails(val entry: FeatureEntry)

data class ConfirmationRequest(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit,
)

sealed interface HubDialog {
    data object SkillRoots : HubDialog
    data object AddMarketplace : HubDialog
    data object SharePlugin : HubDialog
    data object ReloadMcp : HubDialog
    data object ConfigValue : HubDialog
    data object ConfigBatch : HubDialog
    data object Feedback : HubDialog
    data object ApiKeyLogin : HubDialog
    data object RateLimitReset : HubDialog
    data object CreditsNudge : HubDialog
    data class McpTool(val entry: FeatureEntry) : HubDialog
    data class PluginSkill(val entry: FeatureEntry) : HubDialog
    data class SharedTargets(val entry: FeatureEntry) : HubDialog
}

@Composable
fun HubInputDialog(
    value: HubDialog,
    onDismiss: () -> Unit,
    onSubmit: (first: String, second: String, enabled: Boolean) -> Unit,
) {
    var first by remember(value) { mutableStateOf(value.defaultFirst) }
    var second by remember(value) { mutableStateOf(value.defaultSecond) }
    var enabled by remember(value) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(value.dialogTitle) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                value.description?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                when (value) {
                    is HubDialog.SharedTargets -> ChoiceField(
                        title = appText(R.string.label_visibility),
                        choices = listOf(
                            "UNLISTED" to pluginDiscoverabilityLabel("UNLISTED"),
                            "PRIVATE" to pluginDiscoverabilityLabel("PRIVATE"),
                        ),
                        selected = first,
                        onSelect = { first = it },
                    )

                    HubDialog.CreditsNudge -> ChoiceField(
                        title = appText(R.string.label_credits_requested),
                        choices = listOf(
                            "credits" to appText(R.string.label_extra_credits),
                            "usage_limit" to appText(R.string.label_usage_limits),
                        ),
                        selected = first,
                        onSelect = { first = it },
                    )

                    else -> Unit
                }
                if (value !is HubDialog.SharedTargets && value != HubDialog.CreditsNudge) {
                    value.firstLabel?.let { label ->
                        OutlinedTextField(
                            value = first,
                            onValueChange = { first = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(label) },
                            minLines = if (
                                value is HubDialog.McpTool ||
                                value == HubDialog.ConfigValue ||
                                value == HubDialog.ConfigBatch
                            ) 3 else 1,
                            visualTransformation = if (value == HubDialog.ApiKeyLogin) {
                                PasswordVisualTransformation()
                            } else {
                                VisualTransformation.None
                            },
                        )
                    }
                }
                value.secondLabel?.let { label ->
                    OutlinedTextField(
                        value = second,
                        onValueChange = { second = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(label) },
                        minLines = if (value is HubDialog.SharedTargets) 3 else 1,
                    )
                }
                if (value == HubDialog.Feedback || value == HubDialog.ConfigBatch || value == HubDialog.ConfigValue) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = when (value) {
                                HubDialog.Feedback -> appText(R.string.label_include_logs)
                                HubDialog.ConfigBatch -> appText(R.string.label_reload_user_configuration_after_saving)
                                else -> appText(R.string.label_keep_unspecified_settings)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Switch(checked = enabled, onCheckedChange = { enabled = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(first, second, enabled) },
                enabled = value.isValid(first, second),
            ) {
                Text(value.confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.label_cancel)) } },
    )
}

@Composable
private fun ChoiceField(
    title: String,
    choices: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        choices.forEach { (value, label) ->
            FilterChip(
                selected = selected == value,
                onClick = { onSelect(value) },
                label = { Text(label) },
            )
        }
    }
}

@Composable
fun FeatureDetailsDialog(details: FeatureDetails, onDismiss: () -> Unit) {
    val entry = details.entry
    var showTechnicalDetails by remember(entry.id) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entry.title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                entry.description.takeIf(String::isNotBlank)?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                entry.parentId?.let { DetailValue(appText(R.string.label_source_alt), it) }
                entry.path?.let { DetailValue(appText(R.string.label_path), it) }
                entry.metadata
                    .filterKeys { it in FEATURE_DETAIL_LABELS }
                    .filterValues(String::isNotBlank)
                    .forEach { (key, value) ->
                        DetailValue(FEATURE_DETAIL_LABELS.getValue(key), featureDetailValue(key, value))
                    }
                TextButton(onClick = { showTechnicalDetails = !showTechnicalDetails }) {
                    Text(
                        stringResource(
                            if (showTechnicalDetails) R.string.common_hide_technical_details
                            else R.string.common_show_technical_details,
                        ),
                    )
                }
                if (showTechnicalDetails) JsonBlock(entry.rawJson)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.label_done)) } },
    )
}

@Composable
fun RawResultDialog(result: FeatureActionResult, onDismiss: () -> Unit) {
    var showTechnicalDetails by remember(result.rawJson) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(result.message) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
            ) {
                Text(stringResource(R.string.label_done_see_technical_details_for_the_server_response))
                TextButton(onClick = { showTechnicalDetails = !showTechnicalDetails }) {
                    Text(
                        stringResource(
                            if (showTechnicalDetails) R.string.common_hide_technical_details
                            else R.string.common_show_technical_details,
                        ),
                    )
                }
                if (showTechnicalDetails) JsonBlock(result.rawJson)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.label_done)) } },
    )
}

@Composable
fun ConfirmationDialog(
    request: ConfirmationRequest,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(request.title) },
        text = { Text(request.message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                ),
            ) {
                Text(request.confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.label_cancel)) } },
    )
}

@Composable
fun JsonBlock(json: String) {
    Card(
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.inverseSurface),
    ) {
        SelectionContainer {
            Text(
                text = json,
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                color = MaterialTheme.colorScheme.inverseOnSurface,
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

@Composable
private fun DetailValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium)
        SelectionContainer {
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

val HubDialog.actionKey: String
    get() = when (this) {
        HubDialog.SkillRoots -> "skills:roots"
        HubDialog.AddMarketplace -> "plugins:add-marketplace"
        HubDialog.SharePlugin -> "plugins:share"
        HubDialog.ReloadMcp -> "mcp:reload"
        HubDialog.ConfigValue -> "config:value"
        HubDialog.ConfigBatch -> "config:batch"
        HubDialog.Feedback -> "feedback:upload"
        HubDialog.ApiKeyLogin -> ServerHubViewModel.ACCOUNT_LOGIN_ACTION_KEY
        HubDialog.RateLimitReset -> ServerHubViewModel.RATE_LIMIT_ACTION_KEY
        HubDialog.CreditsNudge -> ServerHubViewModel.CREDITS_NUDGE_ACTION_KEY
        is HubDialog.McpTool -> "mcp:tool:${entry.id}"
        is HubDialog.PluginSkill -> "plugin:skill:${entry.id}"
        is HubDialog.SharedTargets -> "shared:targets:${entry.id}"
    }

val HubDialog.refreshSection: HubSection?
    get() = when (this) {
        HubDialog.SkillRoots -> HubSection.SKILLS
        HubDialog.AddMarketplace -> HubSection.PLUGINS
        HubDialog.SharePlugin, is HubDialog.SharedTargets -> HubSection.SHARED_PLUGINS
        HubDialog.ReloadMcp -> HubSection.MCP
        HubDialog.ConfigValue, HubDialog.ConfigBatch -> HubSection.CONFIG
        HubDialog.RateLimitReset, HubDialog.CreditsNudge, HubDialog.ApiKeyLogin -> HubSection.ACCOUNT
        HubDialog.Feedback, is HubDialog.McpTool, is HubDialog.PluginSkill -> null
    }

val HubDialog.resultPresentation: ActionResultPresentation
    get() = when (this) {
        is HubDialog.McpTool, is HubDialog.PluginSkill -> ActionResultPresentation.DETAILS
        else -> ActionResultPresentation.MESSAGE
    }

private val HubDialog.dialogTitle: String
    get() = when (this) {
        HubDialog.SkillRoots -> appText(R.string.label_skill_source_directory)
        HubDialog.AddMarketplace -> appText(R.string.label_add_plugin_source)
        HubDialog.SharePlugin -> appText(R.string.label_share_local_plugin)
        HubDialog.ReloadMcp -> appText(R.string.label_reload_mcp)
        HubDialog.ConfigValue -> appText(R.string.label_write_configuration)
        HubDialog.ConfigBatch -> appText(R.string.label_batch_edit_configuration)
        HubDialog.Feedback -> appText(R.string.label_send_feedback)
        HubDialog.ApiKeyLogin -> appText(R.string.label_sign_in_with_api_key)
        HubDialog.RateLimitReset -> appText(R.string.label_use_a_reset)
        HubDialog.CreditsNudge -> appText(R.string.label_request_credits)
        is HubDialog.McpTool -> appText(R.string.format_call, entry.title)
        is HubDialog.PluginSkill -> appText(R.string.format_read_skill_from, entry.title)
        is HubDialog.SharedTargets -> appText(R.string.format_sharing_settings_for, entry.title)
    }

private val HubDialog.description: String?
    get() = when (this) {
        HubDialog.SkillRoots -> appText(R.string.label_one_absolute_server_path_per_line)
        HubDialog.AddMarketplace -> appText(R.string.label_use_a_git_repository_as_a_plugin_source)
        HubDialog.SharePlugin -> appText(R.string.label_publish_a_local_server_plugin_for_sharing)
        HubDialog.ReloadMcp -> appText(R.string.label_reload_mcp_settings_and_refresh_open_sessions)
        HubDialog.ConfigValue, HubDialog.ConfigBatch -> appText(R.string.label_this_changes_the_server_configuration_check_the_scope_of)
        HubDialog.Feedback -> appText(R.string.label_feedback_is_uploaded_by_this_server)
        HubDialog.ApiKeyLogin -> appText(R.string.label_the_api_key_will_be_sent_to_this_server)
        HubDialog.RateLimitReset -> appText(R.string.label_this_uses_one_available_reset_selected_by_the_server)
        HubDialog.CreditsNudge -> appText(R.string.label_select_a_limit_to_request_more_credits_from_the)
        is HubDialog.McpTool -> appText(R.string.label_supply_valid_json_and_a_conversation_id)
        is HubDialog.PluginSkill -> appText(R.string.label_read_a_skill_in_a_remote_plugin)
        is HubDialog.SharedTargets -> appText(R.string.label_choose_visibility_and_sharing_targets)
    }

private val HubDialog.confirmLabel: String
    get() = when (this) {
        HubDialog.ReloadMcp -> appText(R.string.label_reload)
        HubDialog.ApiKeyLogin -> appText(R.string.label_sign_in)
        HubDialog.Feedback -> appText(R.string.label_commit)
        is HubDialog.McpTool -> appText(R.string.label_call)
        else -> appText(R.string.label_confirm)
    }

private val HubDialog.firstLabel: String?
    get() = when (this) {
        HubDialog.SkillRoots -> appText(R.string.label_absolute_path)
        HubDialog.AddMarketplace -> appText(R.string.label_git_url_or_owner_repo)
        HubDialog.SharePlugin -> appText(R.string.label_absolute_plugin_path)
        HubDialog.ConfigValue -> appText(R.string.label_configuration_key_path)
        HubDialog.ConfigBatch -> appText(R.string.label_configuration_edits_json_array)
        HubDialog.Feedback -> appText(R.string.label_category)
        HubDialog.ApiKeyLogin -> "API Key"
        HubDialog.RateLimitReset -> null
        HubDialog.CreditsNudge -> null
        is HubDialog.McpTool -> appText(R.string.label_arguments_json)
        is HubDialog.PluginSkill -> appText(R.string.label_skill_name)
        is HubDialog.SharedTargets -> null
        HubDialog.ReloadMcp -> null
    }

private val HubDialog.secondLabel: String?
    get() = when (this) {
        HubDialog.AddMarketplace -> appText(R.string.label_optional_branch_or_tag_on_the_first_line_then)
        HubDialog.SharePlugin -> appText(R.string.label_sharing_options_json_object)
        HubDialog.ConfigValue -> appText(R.string.label_json_value)
        HubDialog.Feedback -> appText(R.string.label_reason)
        is HubDialog.McpTool -> appText(R.string.label_conversation_id)
        is HubDialog.SharedTargets -> appText(R.string.label_sharing_targets_json)
        else -> null
    }

private val HubDialog.defaultFirst: String
    get() = when (this) {
        HubDialog.ConfigValue -> "model"
        HubDialog.ConfigBatch -> "[]"
        HubDialog.Feedback -> "bug"
        HubDialog.CreditsNudge -> "credits"
        is HubDialog.McpTool -> "{}"
        is HubDialog.SharedTargets -> entry.metadata["discoverability"]
            ?.takeIf { it == "UNLISTED" || it == "PRIVATE" }
            ?: "UNLISTED"

        else -> ""
    }

private val HubDialog.defaultSecond: String
    get() = when (this) {
        HubDialog.ConfigValue -> "null"
        HubDialog.SharePlugin -> "{}"
        is HubDialog.SharedTargets -> entry.metadata["shareTargets"].orEmpty().ifBlank { "[]" }
        else -> ""
    }

private fun HubDialog.isValid(first: String, second: String): Boolean {
    val firstValid = when {
        this is HubDialog.SharedTargets -> first == "UNLISTED" || first == "PRIVATE"
        this == HubDialog.CreditsNudge -> first == "credits" || first == "usage_limit"
        firstLabel == null || this == HubDialog.RateLimitReset -> true
        else -> first.isNotBlank()
    }
    val secondRequired = this == HubDialog.SharePlugin ||
        this == HubDialog.ConfigValue ||
        this is HubDialog.McpTool ||
        this is HubDialog.SharedTargets
    return firstValid && (!secondRequired || second.isNotBlank())
}

fun HubDialog.toAction(first: String, second: String, enabled: Boolean): FeatureAction? = when (this) {
    HubDialog.SkillRoots -> FeatureAction.SetSkillExtraRoots(
        first.lineSequence().map(String::trim).filter(String::isNotEmpty).toList(),
    )

    HubDialog.AddMarketplace -> second.lineSequence().map(String::trim).filter(String::isNotEmpty).toList().let {
        FeatureAction.AddMarketplace(first.trim(), it.firstOrNull(), it.drop(1))
    }

    HubDialog.SharePlugin -> FeatureAction.SaveSharedPlugin(first.trim(), second)
    HubDialog.ReloadMcp -> FeatureAction.ReloadMcpServers
    HubDialog.ConfigValue -> FeatureAction.WriteConfigValue(
        keyPath = first.trim(),
        valueJson = second,
        mergeStrategy = if (enabled) "upsert" else "replace",
    )

    HubDialog.ConfigBatch -> FeatureAction.WriteConfigBatch(first, enabled)
    HubDialog.Feedback -> FeatureAction.UploadFeedback(first.trim(), second.trim().ifBlank { null }, null, enabled)
    is HubDialog.McpTool -> FeatureAction.CallMcpTool(
        server = entry.metadata.getValue("server"),
        tool = entry.metadata.getValue("tool"),
        argumentsJson = first,
        threadId = second.trim(),
    )

    is HubDialog.PluginSkill -> FeatureAction.ReadPluginSkill(
        marketplaceName = entry.metadata.getValue("marketplaceName"),
        pluginId = entry.metadata.getValue("remotePluginId"),
        skillName = first.trim(),
    )

    is HubDialog.SharedTargets -> FeatureAction.UpdateSharedPluginTargets(
        remotePluginId = entry.id,
        discoverability = first.trim(),
        shareTargetsJson = second,
    )

    HubDialog.ApiKeyLogin, HubDialog.RateLimitReset, HubDialog.CreditsNudge -> null
}

private val FEATURE_DETAIL_LABELS = mapOf(
    "scope" to appText(R.string.label_scope),
    "event" to appText(R.string.label_trigger),
    "trust" to appText(R.string.label_trust),
    "authStatus" to appText(R.string.label_authentication_alt),
    "accessible" to appText(R.string.label_accessible),
    "marketplaceName" to appText(R.string.label_plugin_sources),
    "discoverability" to appText(R.string.label_discoverability),
)

private fun featureDetailValue(key: String, value: String): String = when (key) {
    "scope" -> featureScopeLabel(value)
    "event" -> hookEventLabel(value)
    "trust" -> featureTrustLabel(value)
    "authStatus" -> mcpAuthStatusLabel(value)

    "accessible" -> when (value) {
        "true" -> appText(R.string.label_accessible)
        "false" -> appText(R.string.label_inaccessible)
        else -> appText(R.string.label_unknown_status)
    }

    "discoverability" -> pluginDiscoverabilityLabel(value)

    else -> value
}
