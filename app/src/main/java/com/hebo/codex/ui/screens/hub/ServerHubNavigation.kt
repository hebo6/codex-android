package com.hebo.codex.ui.screens.hub

import com.hebo.codex.R
import com.hebo.codex.appText

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Webhook
import androidx.compose.ui.graphics.vector.ImageVector

data class HubSectionGroup(
    val title: String,
    val sections: List<HubSection>,
)

val HubSection.title: String
    get() = when (this) {
        HubSection.MODELS -> appText(R.string.label_available_models)
        HubSection.PERMISSIONS -> appText(R.string.label_permission_policies)
        HubSection.SKILLS -> "Skills"
        HubSection.HOOKS -> "Hooks"
        HubSection.APPS -> "Apps"
        HubSection.PLUGINS -> "Plugins"
        HubSection.MCP -> "MCP"
        HubSection.SHARED_PLUGINS -> appText(R.string.label_shared_plugins)
        HubSection.ACCOUNT -> appText(R.string.label_codex_account)
        HubSection.CONFIG -> appText(R.string.label_configuration_and_diagnostics)
    }

val HubSection.description: String
    get() = when (this) {
        HubSection.MODELS -> appText(R.string.label_view_available_models_and_reasoning_capabilities)
        HubSection.PERMISSIONS -> appText(R.string.label_view_permitted_settings_for_this_scope)
        HubSection.SKILLS -> appText(R.string.label_manage_reusable_workflows_and_sources)
        HubSection.HOOKS -> appText(R.string.label_view_lifecycle_hooks_and_trust_status)
        HubSection.APPS -> appText(R.string.label_manage_app_access_and_authorization)
        HubSection.PLUGINS -> appText(R.string.label_browse_install_and_share_plugins)
        HubSection.MCP -> appText(R.string.label_view_third_party_servers_tools_and_resources)
        HubSection.SHARED_PLUGINS -> appText(R.string.label_manage_shared_plugins)
        HubSection.ACCOUNT -> appText(R.string.label_sign_in_plan_usage_and_limits)
        HubSection.CONFIG -> appText(R.string.label_inspect_layers_and_edit_advanced_settings)
    }

val HubSection.icon: ImageVector
    get() = when (this) {
        HubSection.MODELS -> Icons.Rounded.SmartToy
        HubSection.PERMISSIONS -> Icons.Rounded.Policy
        HubSection.SKILLS -> Icons.Rounded.AutoAwesome
        HubSection.HOOKS -> Icons.Rounded.Webhook
        HubSection.APPS -> Icons.Rounded.Apps
        HubSection.PLUGINS, HubSection.SHARED_PLUGINS -> Icons.Rounded.Extension
        HubSection.MCP -> Icons.Rounded.Hub
        HubSection.ACCOUNT -> Icons.Rounded.AccountCircle
        HubSection.CONFIG -> Icons.Rounded.Code
    }

fun hubSectionGroups(projectScoped: Boolean): List<HubSectionGroup> = if (projectScoped) {
    listOf(
        HubSectionGroup(
            title = appText(R.string.label_project_capabilities),
            sections = listOf(
                HubSection.PERMISSIONS,
                HubSection.SKILLS,
                HubSection.PLUGINS,
                HubSection.HOOKS,
                HubSection.CONFIG,
            ),
        ),
    )
} else {
    listOf(
        HubSectionGroup(
            title = appText(R.string.label_connection_and_account),
            sections = listOf(HubSection.ACCOUNT, HubSection.MODELS),
        ),
        HubSectionGroup(
            title = appText(R.string.label_features_and_extensions),
            sections = listOf(HubSection.SKILLS, HubSection.PLUGINS, HubSection.APPS, HubSection.MCP),
        ),
        HubSectionGroup(
            title = appText(R.string.label_policies_and_advanced_settings),
            sections = listOf(HubSection.PERMISSIONS, HubSection.HOOKS, HubSection.CONFIG),
        ),
    )
}
