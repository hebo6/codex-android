@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.hub

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Launch
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Source
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hebo.codex.domain.FeatureAction
import com.hebo.codex.domain.FeatureCatalog
import com.hebo.codex.domain.FeatureEntry
import com.hebo.codex.domain.FeatureKind
import com.hebo.codex.ui.components.ExpandableErrorDetails
import com.hebo.codex.ui.mcpAuthStatusLabel

private enum class PluginTab(private val labelRes: Int) {
    BROWSE(R.string.label_browse),
    INSTALLED(R.string.label_installed),
    SOURCES(R.string.label_source_alt),
    SHARED(R.string.label_shared);

    val label: String get() = appText(labelRes)
}

@Composable
fun PluginsContent(
    catalog: FeatureCatalog,
    projectScoped: Boolean,
    sharedState: HubSectionUiState?,
    pendingActions: Set<String>,
    onLoadShared: () -> Unit,
    onRefreshShared: () -> Unit,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDialog: (HubDialog) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
    onConfirmation: (ConfirmationRequest) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by rememberSaveable { mutableStateOf(PluginTab.BROWSE) }
    var query by rememberSaveable { mutableStateOf("") }
    val tabs = remember(projectScoped) {
        if (projectScoped) {
            listOf(PluginTab.BROWSE, PluginTab.INSTALLED)
        } else {
            PluginTab.entries
        }
    }
    LaunchedEffect(selectedTab) {
        if (selectedTab == PluginTab.SHARED) onLoadShared()
    }

    Column(modifier) {
        PrimaryTabRow(selectedTabIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)) {
            tabs.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = { Text(tab.label) },
                )
            }
        }
        when (selectedTab) {
            PluginTab.BROWSE,
            PluginTab.INSTALLED,
            -> {
                val plugins = catalog.entries
                    .filter { it.kind == FeatureKind.PLUGIN }
                    .filter { selectedTab != PluginTab.INSTALLED || it.installed == true }
                    .filter { query.isBlank() || it.searchText().contains(query, ignoreCase = true) }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    item("plugin-search") {
                        Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            CatalogSearchField(query, { query = it }, appText(R.string.label_search_plugins))
                        }
                    }
                    warnings(catalog.warnings)
                    if (plugins.isEmpty()) {
                        item("plugin-empty") {
                            EmptyState(
                                when {
                                    query.isNotBlank() -> appText(R.string.label_no_matching_plugins)
                                    selectedTab == PluginTab.INSTALLED -> appText(R.string.label_no_installed_plugins)
                                    else -> appText(R.string.label_no_plugins_found)
                                },
                            )
                        }
                    }
                    items(plugins, key = FeatureEntry::id) { entry ->
                        PluginRow(
                            entry = entry,
                            pendingActions = pendingActions,
                            onExecute = onExecute,
                            onDialog = onDialog,
                            onDetails = onDetails,
                            onConfirmation = onConfirmation,
                        )
                        HorizontalDivider(Modifier.padding(start = 56.dp))
                    }
                }
            }

            PluginTab.SOURCES -> {
                val sources = catalog.entries.filter { it.kind == FeatureKind.MARKETPLACE }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    warnings(catalog.warnings)
                    if (sources.isEmpty()) item("source-empty") { EmptyState(appText(R.string.label_no_plugin_sources_yet)) }
                    items(sources, key = FeatureEntry::id) { entry ->
                        MarketplaceRow(
                            entry = entry,
                            pendingActions = pendingActions,
                            onExecute = onExecute,
                            onDetails = onDetails,
                            onConfirmation = onConfirmation,
                        )
                        HorizontalDivider(Modifier.padding(start = 56.dp))
                    }
                }
            }

            PluginTab.SHARED -> when {
                sharedState?.data is HubData.Catalog -> SharedPluginsContent(
                    catalog = sharedState.data.value,
                    pendingActions = pendingActions,
                    onExecute = onExecute,
                    onDialog = onDialog,
                    onDetails = onDetails,
                    onConfirmation = onConfirmation,
                    onOpenUrl = onOpenUrl,
                    modifier = Modifier.fillMaxSize(),
                )

                sharedState?.errorMessage != null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.label_cannot_load_shared_plugins))
                        ExpandableErrorDetails(
                            sharedState.errorMessage,
                            modifier = Modifier.padding(12.dp),
                        )
                        TextButton(onClick = onRefreshShared) { Text(stringResource(R.string.label_retry)) }
                    }
                }

                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

@Composable
private fun PluginRow(
    entry: FeatureEntry,
    pendingActions: Set<String>,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDialog: (HubDialog) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
    onConfirmation: (ConfirmationRequest) -> Unit,
) {
    val installKey = "plugin:install:${entry.id}"
    val uninstallKey = "plugin:uninstall:${entry.id}"
    val pending = installKey in pendingActions || uninstallKey in pendingActions
    ListItem(
        onClick = { onDetails(FeatureDetails(entry)) },
        supportingContent = {
            Column {
                if (entry.description.isNotBlank()) {
                    Text(entry.description, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                entry.parentId?.let { Text(stringResource(R.string.format_source, it), style = MaterialTheme.typography.labelSmall) }
            }
        },
        leadingContent = { Icon(Icons.Rounded.Extension, contentDescription = null) },
        trailingContent = {
            when {
                pending -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                entry.installed == true -> PluginActionsMenu(
                    entry = entry,
                    onRead = {
                        val marketplacePath = entry.metadata["marketplacePath"]?.ifBlank { null }
                        val remoteMarketplace = if (marketplacePath == null) entry.metadata["marketplaceName"] else null
                        onExecute(
                            FeatureAction.ReadPlugin(entry.title, marketplacePath, remoteMarketplace),
                            "plugin:read:${entry.id}",
                            null,
                            ActionResultPresentation.DETAILS,
                        )
                    },
                    onReadSkill = entry.metadata["remotePluginId"]
                        ?.takeIf(String::isNotBlank)
                        ?.let { { onDialog(HubDialog.PluginSkill(entry)) } },
                    onUninstall = {
                        onConfirmation(
                            ConfirmationRequest(
                                title = appText(R.string.format_uninstall, entry.title),
                                message = appText(R.string.label_new_tasks_will_lose_access_to_the_skills_and),
                                confirmLabel = appText(R.string.label_uninstall),
                                onConfirm = {
                                    onExecute(
                                        FeatureAction.UninstallPlugin(entry.id),
                                        uninstallKey,
                                        HubSection.PLUGINS,
                                        ActionResultPresentation.MESSAGE,
                                    )
                                },
                            ),
                        )
                    },
                )

                else -> IconButton(
                    onClick = {
                        val marketplacePath = entry.metadata["marketplacePath"]?.ifBlank { null }
                        val remoteMarketplace = if (marketplacePath == null) entry.metadata["marketplaceName"] else null
                        onExecute(
                            FeatureAction.InstallPlugin(entry.title, marketplacePath, remoteMarketplace),
                            installKey,
                            HubSection.PLUGINS,
                            ActionResultPresentation.MESSAGE,
                        )
                    },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.format_install, entry.title))
                }
            }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(entry.title, modifier = Modifier.weight(1f))
            if (entry.installed == true) StatusBadge(appText(R.string.label_installed), StatusTone.POSITIVE)
        }
    }
}

@Composable
private fun PluginActionsMenu(
    entry: FeatureEntry,
    onRead: () -> Unit,
    onReadSkill: (() -> Unit)?,
    onUninstall: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.format_actions_for, entry.title))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.label_read_plugin_definition)) },
                onClick = {
                    expanded = false
                    onRead()
                },
            )
            onReadSkill?.let { action ->
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.label_read_skill)) },
                    onClick = {
                        expanded = false
                        action()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.label_uninstall)) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                onClick = {
                    expanded = false
                    onUninstall()
                },
            )
        }
    }
}

@Composable
private fun MarketplaceRow(
    entry: FeatureEntry,
    pendingActions: Set<String>,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
    onConfirmation: (ConfirmationRequest) -> Unit,
) {
    val upgradeKey = "marketplace:upgrade:${entry.id}"
    val removeKey = "marketplace:remove:${entry.id}"
    val pending = upgradeKey in pendingActions || removeKey in pendingActions
    var expanded by remember { mutableStateOf(false) }
    ListItem(
        onClick = { onDetails(FeatureDetails(entry)) },
        supportingContent = {
            Text(entry.description.ifBlank { appText(R.string.label_plugin_catalog_source) }, maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        leadingContent = { Icon(Icons.Rounded.Source, contentDescription = null) },
        trailingContent = {
            if (pending) {
                CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Box {
                    IconButton(onClick = { expanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.format_source_actions_for, entry.title))
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.label_check_for_updates)) },
                            onClick = {
                                expanded = false
                                onExecute(
                                    FeatureAction.UpgradeMarketplace(entry.id),
                                    upgradeKey,
                                    HubSection.PLUGINS,
                                    ActionResultPresentation.MESSAGE,
                                )
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.label_remove_source)) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                            onClick = {
                                expanded = false
                                onConfirmation(
                                    ConfirmationRequest(
                                        title = appText(R.string.format_remove, entry.title),
                                        message = appText(R.string.label_plugins_from_this_source_will_disappear_from_the_catalog),
                                        confirmLabel = appText(R.string.label_remove),
                                        onConfirm = {
                                            onExecute(
                                                FeatureAction.RemoveMarketplace(entry.id),
                                                removeKey,
                                                HubSection.PLUGINS,
                                                ActionResultPresentation.MESSAGE,
                                            )
                                        },
                                    ),
                                )
                            },
                        )
                    }
                }
            }
        },
    ) {
        Text(entry.title)
    }
}

@Composable
fun SharedPluginsContent(
    catalog: FeatureCatalog,
    pendingActions: Set<String>,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDialog: (HubDialog) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
    onConfirmation: (ConfirmationRequest) -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier, contentPadding = PaddingValues(vertical = 8.dp)) {
        warnings(catalog.warnings)
        if (catalog.entries.isEmpty()) item("shared-empty") { EmptyState(appText(R.string.label_no_shared_plugins)) }
        items(catalog.entries, key = FeatureEntry::id) { entry ->
            val checkoutKey = "shared:checkout:${entry.id}"
            val deleteKey = "shared:delete:${entry.id}"
            val pending = checkoutKey in pendingActions || deleteKey in pendingActions
            var expanded by remember { mutableStateOf(false) }
            ListItem(
                onClick = { onDetails(FeatureDetails(entry)) },
                supportingContent = {
                    Column {
                        Text(entry.description.ifBlank { appText(R.string.label_shared_plugins) })
                        entry.path?.let { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    }
                },
                leadingContent = { Icon(Icons.Rounded.Link, contentDescription = null) },
                trailingContent = {
                    if (pending) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    } else {
                        Box {
                            IconButton(onClick = { expanded = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.format_sharing_actions_for, entry.title))
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                entry.metadata["shareUrl"]?.takeIf(String::isNotBlank)?.let { url ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.label_open_share)) },
                                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Launch, contentDescription = null) },
                                        onClick = {
                                            expanded = false
                                            onOpenUrl(url)
                                        },
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.label_sharing_settings)) },
                                    onClick = {
                                        expanded = false
                                        onDialog(HubDialog.SharedTargets(entry))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.label_check_out_locally)) },
                                    onClick = {
                                        expanded = false
                                        onExecute(
                                            FeatureAction.CheckoutSharedPlugin(entry.id),
                                            checkoutKey,
                                            HubSection.SHARED_PLUGINS,
                                            ActionResultPresentation.MESSAGE,
                                        )
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.label_delete_shared_plugin)) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                                    onClick = {
                                        expanded = false
                                        onConfirmation(
                                            ConfirmationRequest(
                                                title = appText(R.string.format_delete, entry.title),
                                                message = appText(R.string.label_sharing_links_and_targets_will_be_permanently_removed),
                                                confirmLabel = appText(R.string.label_delete),
                                                onConfirm = {
                                                    onExecute(
                                                        FeatureAction.DeleteSharedPlugin(entry.id),
                                                        deleteKey,
                                                        HubSection.SHARED_PLUGINS,
                                                        ActionResultPresentation.MESSAGE,
                                                    )
                                                },
                                            ),
                                        )
                                    },
                                )
                            }
                        }
                    }
                },
            ) {
                Text(entry.title)
            }
            HorizontalDivider(Modifier.padding(start = 56.dp))
        }
    }
}

@Composable
fun McpContent(
    catalog: FeatureCatalog,
    pendingActions: Set<String>,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDialog: (HubDialog) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expandedServers by remember { mutableStateOf(emptySet<String>()) }
    var showDeveloperActions by rememberSaveable { mutableStateOf(false) }
    val servers = catalog.entries.filter { it.kind == FeatureKind.MCP_SERVER }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item("mcp-developer-actions") {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                ListItem(
                    checked = showDeveloperActions,
                    onCheckedChange = { showDeveloperActions = it },
                    supportingContent = { Text(stringResource(R.string.label_allow_manual_resource_reads_and_tool_calls)) },
                    trailingContent = {
                        Switch(
                            checked = showDeveloperActions,
                            onCheckedChange = null,
                        )
                    },
                ) {
                    Text(stringResource(R.string.label_developer_actions))
                }
            }
        }
        warnings(catalog.warnings)
        if (servers.isEmpty()) item("mcp-empty") { EmptyState(appText(R.string.label_no_mcp_servers_configured)) }
        items(servers, key = FeatureEntry::id) { server ->
            val children = catalog.entries.filter { it.parentId == server.id }
            val expanded = server.id in expandedServers
            McpServerBlock(
                server = server,
                children = children,
                expanded = expanded,
                pendingActions = pendingActions,
                showDeveloperActions = showDeveloperActions,
                onToggle = {
                    expandedServers = if (expanded) expandedServers - server.id else expandedServers + server.id
                },
                onExecute = onExecute,
                onDialog = onDialog,
                onDetails = onDetails,
            )
        }
    }
}

@Composable
private fun McpServerBlock(
    server: FeatureEntry,
    children: List<FeatureEntry>,
    expanded: Boolean,
    pendingActions: Set<String>,
    showDeveloperActions: Boolean,
    onToggle: () -> Unit,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDialog: (HubDialog) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
) {
    val authStatus = server.metadata["authStatus"].orEmpty()
    val loginKey = "mcp:login:${server.id}"
    val toolCount = children.count { it.kind == FeatureKind.MCP_TOOL }
    val resourceCount = children.count { it.kind == FeatureKind.MCP_RESOURCE }
    Surface(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column {
            ListItem(
                onClick = onToggle,
                supportingContent = {
                    Text(stringResource(R.string.format_tools_resources, mcpAuthStatusLabel(authStatus), toolCount, resourceCount))
                },
                leadingContent = { Icon(Icons.Rounded.Hub, contentDescription = null) },
                trailingContent = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (loginKey in pendingActions) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else if (authStatus == "notLoggedIn") {
                            TextButton(
                                onClick = {
                                    onExecute(
                                        FeatureAction.LoginMcpServer(server.id, null),
                                        loginKey,
                                        HubSection.MCP,
                                        ActionResultPresentation.MESSAGE,
                                    )
                                },
                            ) {
                                Text(stringResource(R.string.label_sign_in))
                            }
                        } else {
                            StatusBadge(mcpAuthStatusLabel(authStatus), authStatusTone(authStatus))
                        }
                        Icon(
                            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (expanded) appText(R.string.format_collapse_alt, server.title) else appText(R.string.format_expand, server.title),
                        )
                    }
                },
            ) {
                Text(server.title)
            }
            if (expanded) {
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = { onDetails(FeatureDetails(server)) }) { Text(stringResource(R.string.label_server_details)) }
                }
                if (children.isEmpty()) {
                    Text(
                        appText(R.string.label_no_tools_or_resources_exposed),
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                children.forEach { entry ->
                    HorizontalDivider(Modifier.padding(start = 48.dp))
                    McpChildRow(
                        entry = entry,
                        pendingActions = pendingActions,
                        showDeveloperActions = showDeveloperActions,
                        onExecute = onExecute,
                        onDialog = onDialog,
                        onDetails = onDetails,
                    )
                }
            }
        }
    }
}

@Composable
private fun McpChildRow(
    entry: FeatureEntry,
    pendingActions: Set<String>,
    showDeveloperActions: Boolean,
    onExecute: (FeatureAction, String, HubSection?, ActionResultPresentation) -> Unit,
    onDialog: (HubDialog) -> Unit,
    onDetails: (FeatureDetails) -> Unit,
) {
    val resourceKey = "mcp:resource:${entry.id}"
    ListItem(
        onClick = { onDetails(FeatureDetails(entry)) },
        modifier = Modifier.padding(start = 24.dp),
        supportingContent = {
            if (entry.description.isNotBlank()) {
                Text(entry.description, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        leadingContent = {
            Icon(
                if (entry.kind == FeatureKind.MCP_TOOL) Icons.Rounded.Build else Icons.Rounded.Description,
                contentDescription = null,
            )
        },
        trailingContent = {
            if (showDeveloperActions) when {
                resourceKey in pendingActions -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                entry.kind == FeatureKind.MCP_TOOL -> TextButton(onClick = { onDialog(HubDialog.McpTool(entry)) }) {
                    Text(stringResource(R.string.label_call))
                }

                entry.kind == FeatureKind.MCP_RESOURCE -> TextButton(
                    onClick = {
                        onExecute(
                            FeatureAction.ReadMcpResource(
                                server = entry.metadata.getValue("server"),
                                uri = entry.metadata.getValue("uri"),
                                threadId = null,
                            ),
                            resourceKey,
                            null,
                            ActionResultPresentation.DETAILS,
                        )
                    },
                ) {
                    Text(stringResource(R.string.label_read))
                }
            }
        },
    ) {
        Text(entry.title)
    }
}

private fun authStatusTone(status: String): StatusTone = when (status) {
    "bearerToken", "oAuth", "unsupported" -> StatusTone.POSITIVE
    "notLoggedIn" -> StatusTone.NEGATIVE
    else -> StatusTone.NEUTRAL
}
