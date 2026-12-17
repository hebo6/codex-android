@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.home

import com.hebo.codex.appText

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hebo.codex.R
import com.hebo.codex.domain.ApprovalPolicy
import com.hebo.codex.domain.ApprovalReviewer
import com.hebo.codex.domain.ConnectionStatus
import com.hebo.codex.domain.DraftAttachment
import com.hebo.codex.domain.FeatureEntry
import com.hebo.codex.domain.ModelOption
import com.hebo.codex.domain.Personality
import com.hebo.codex.domain.RecentProject
import com.hebo.codex.domain.QuickPhrase
import com.hebo.codex.domain.SandboxMode
import com.hebo.codex.domain.ThreadOptions
import com.hebo.codex.domain.UserInputPart
import com.hebo.codex.domain.projectName
import com.hebo.codex.ui.displayDescriptionRes
import com.hebo.codex.ui.displayLabelRes
import com.hebo.codex.ui.components.NoticeHostState
import com.hebo.codex.ui.components.NoticeScaffold
import com.hebo.codex.ui.components.OptionChipRow
import com.hebo.codex.ui.components.SettingDescription
import com.hebo.codex.ui.components.navigationAttention
import com.hebo.codex.ui.ratelimits.RateLimitsUiState
import com.hebo.codex.ui.quickphrases.QuickPhraseViewModel
import com.hebo.codex.ui.screens.chat.ComposerCommand
import com.hebo.codex.ui.screens.chat.ChatImageLoader
import com.hebo.codex.ui.screens.chat.ChatImagePreviewDialog
import com.hebo.codex.ui.screens.chat.ChatImageSource
import com.hebo.codex.ui.screens.chat.ConversationComposer
import com.hebo.codex.ui.screens.chat.ConversationFloatingHeader
import com.hebo.codex.ui.screens.chat.ShellCommandTarget
import com.hebo.codex.ui.screens.chat.composerModelLabel

private val NewTaskComposerCommands = listOf(
    ComposerCommand.SHELL,
    ComposerCommand.PHRASE,
    ComposerCommand.SETTINGS,
    ComposerCommand.ATTACH,
)

internal const val PROJECT_OPTION_PAGE_SIZE = 8

internal fun nextProjectOptionLimit(currentLimit: Int, loadedProjectCount: Int): Int =
    if (loadedProjectCount > currentLimit) {
        currentLimit + PROJECT_OPTION_PAGE_SIZE
    } else {
        loadedProjectCount + PROJECT_OPTION_PAGE_SIZE
    }

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    noticeState: NoticeHostState,
    newTaskViewModel: NewTaskViewModel,
    quickPhraseViewModel: QuickPhraseViewModel,
    rateLimitsState: RateLimitsUiState,
    navigationOpen: Boolean,
    onToggleNavigation: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onAddServer: () -> Unit,
    onRefreshRateLimits: () -> Unit,
    onConsumeRateLimitReset: (String?) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val newTaskState by newTaskViewModel.state.collectAsStateWithLifecycle()
    val quickPhraseState by quickPhraseViewModel.state.collectAsStateWithLifecycle()
    val activeServer = state.activeServer
    var showProjectMenu by remember { mutableStateOf(false) }
    var showCustomPathDialog by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    val imageLoader = remember(newTaskViewModel, newTaskState.serverId) {
        ChatImageLoader(newTaskViewModel::readRemoteFilePreview)
    }
    var imagePreviewSource by remember(newTaskViewModel, newTaskState.serverId) {
        mutableStateOf<ChatImageSource?>(null)
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LifecycleResumeEffect(viewModel) {
        viewModel.reloadThreads()
        onPauseOrDispose {}
    }
    LifecycleResumeEffect(state.activeServerId) {
        onRefreshRateLimits()
        onPauseOrDispose {}
    }

    LaunchedEffect(
        state.activeServerId,
        state.projects,
        newTaskState.cwd,
    ) {
        if (newTaskState.cwd.isBlank()) {
            state.projects.firstOrNull()?.path?.let(newTaskViewModel::updateCwd)
        }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val defaults = remember(context) { context.getSharedPreferences("task_defaults", 0) }
    val targetId = newTaskState.serverId
    LaunchedEffect(targetId, state.activeServerId, state.models, newTaskState.cwd, newTaskViewModel) {
        if (targetId != null && targetId == state.activeServerId) {
            newTaskViewModel.applyDefaults(
                targetId, newTaskState.cwd, state.models,
                defaults.getString("model:$targetId", null),
                defaults.getString("effort:$targetId", null),
            )
        }
    }
    LaunchedEffect(newTaskState.errorMessage) {
        newTaskState.errorMessage?.let { error ->
            noticeState.showError(error)
            newTaskViewModel.clearError()
        }
    }
    LaunchedEffect(quickPhraseState.error) {
        quickPhraseState.error?.let { error ->
            noticeState.showError(error)
            quickPhraseViewModel.clearError()
        }
    }

    NoticeScaffold(
        noticeState = noticeState,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (activeServer == null) {
                TopAppBar(
                    title = { Text(stringResource(R.string.label_new_task)) },
                    navigationIcon = {
                        IconButton(onClick = onToggleNavigation) {
                            Icon(
                                Icons.Rounded.Menu,
                                contentDescription = if (navigationOpen) appText(R.string.label_close_navigation) else appText(R.string.label_open_navigation),
                            )
                        }
                    },
                )
            } else {
                ConversationFloatingHeader(
                    conversation = null,
                    newConversationTitle = appText(R.string.label_new_task),
                    newConversationSubtitle = if (newTaskState.cwd.isBlank()) appText(R.string.label_choose_project) else projectName(newTaskState.cwd),
                    rateLimitsState = rateLimitsState,
                    connectionStatus = state.connectionStatuses[activeServer.id] ?: ConnectionStatus.Disconnected,
                    onReconnect = { viewModel.reconnectServer(activeServer.id) },
                    navigationAttention = navigationAttention(state.threadAttention),
                    navigationOpen = navigationOpen,
                    onToggleNavigation = onToggleNavigation,
                    onOpenAttention = onOpenConversation,
                    actions = null,
                    onRefreshRateLimits = onRefreshRateLimits,
                    onConsumeRateLimitReset = onConsumeRateLimitReset,
                )
            }
        },
    ) { padding ->
        when {
            state.servers.isEmpty() -> NoServers(
                modifier = Modifier.fillMaxSize().padding(padding),
                onAddServer = onAddServer,
            )

            activeServer == null -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.label_choose_a_server_in_the_sidebar))
            }

            else -> NewTaskContent(
                imageLoader = imageLoader,
                onPreviewImage = { source ->
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    imagePreviewSource = source
                },
                serverName = activeServer.name,
                message = newTaskState.message,
                attachments = newTaskState.attachments,
                modelLabel = composerModelLabel(
                    newTaskState.options.model,
                    newTaskState.options.reasoningEffort ?: appText(R.string.effort_auto),
                    state.models,
                ),
                cwd = newTaskState.cwd,
                projects = state.recentProjects,
                projectSelectionKey = activeServer.id,
                hasMoreProjects = state.recentNextCursor != null,
                isLoadingMoreProjects = state.isLoadingMoreRecentProjects ||
                    (!state.showArchived && state.searchTerm.isBlank() && (state.isLoading || state.isLoadingMore)),
                resources = newTaskState.inputResources,
                quickPhrases = quickPhraseState.phrases,
                connectionStatus = state.connectionStatuses[state.activeServerId]
                    ?: ConnectionStatus.Disconnected,
                isLoadingResources = newTaskState.isLoadingResources,
                isCreating = newTaskState.serverId == null || newTaskState.isCreatingConversation,
                projectMenuExpanded = showProjectMenu,
                onLoadResources = newTaskViewModel::loadInputResources,
                onMessageChange = newTaskViewModel::updateMessage,
                onAddAttachment = newTaskViewModel::addAttachment,
                onRemoveAttachment = newTaskViewModel::removeAttachment,
                onInputError = newTaskViewModel::reportInputError,
                onProjectMenuExpandedChange = { showProjectMenu = it },
                onDismissProjectMenu = { showProjectMenu = false },
                onSelectProject = {
                    newTaskViewModel.updateCwd(it)
                    showProjectMenu = false
                },
                onSelectCustomPath = {
                    showProjectMenu = false
                    showCustomPathDialog = true
                },
                onLoadMoreProjects = viewModel::loadMoreRecentProjects,
                onOpenOptions = { showOptions = true },
                onAddQuickPhrase = quickPhraseViewModel::add,
                onUpdateQuickPhrase = quickPhraseViewModel::update,
                onDeleteQuickPhrase = quickPhraseViewModel::delete,
                onMoveQuickPhraseUp = quickPhraseViewModel::moveUp,
                onMoveQuickPhraseDown = quickPhraseViewModel::moveDown,
                onSend = newTaskViewModel::startConversation,
                onSendQuickPhrase = newTaskViewModel::sendQuickPhrase,
                modifier = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding),
            )
        }
    }

    imagePreviewSource?.let { source ->
        ChatImagePreviewDialog(
            source = source,
            imageLoader = imageLoader,
            onDismiss = { imagePreviewSource = null },
        )
    }
    if (showCustomPathDialog) {
        CustomProjectPathDialog(
            currentPath = newTaskState.cwd,
            onDismiss = { showCustomPathDialog = false },
            onConfirm = {
                newTaskViewModel.updateCwd(it)
                showCustomPathDialog = false
            },
        )
    }
    if (showOptions) {
        ThreadOptionsSheet(
            value = newTaskState.options,
            models = state.models,
            onDismiss = { showOptions = false },
            onSave = {
                if (targetId != null) {
                    defaults.edit()
                        .putString("model:$targetId", it.model)
                        .putString("effort:$targetId", it.reasoningEffort)
                        .apply()
                }
                newTaskViewModel.updateOptions(it)
                showOptions = false
            },
        )
    }
}

@Composable
private fun NewTaskContent(
    imageLoader: ChatImageLoader,
    onPreviewImage: (ChatImageSource) -> Unit,
    serverName: String,
    message: String,
    attachments: List<DraftAttachment>,
    modelLabel: String,
    cwd: String,
    projects: List<RecentProject>,
    projectSelectionKey: String,
    hasMoreProjects: Boolean,
    isLoadingMoreProjects: Boolean,
    resources: List<FeatureEntry>,
    quickPhrases: List<QuickPhrase>,
    connectionStatus: ConnectionStatus,
    isLoadingResources: Boolean,
    isCreating: Boolean,
    projectMenuExpanded: Boolean,
    onLoadResources: (Boolean) -> Unit,
    onMessageChange: (String) -> Unit,
    onAddAttachment: (UserInputPart, String?) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onInputError: (Throwable) -> Unit,
    onProjectMenuExpandedChange: (Boolean) -> Unit,
    onDismissProjectMenu: () -> Unit,
    onSelectProject: (String) -> Unit,
    onSelectCustomPath: () -> Unit,
    onLoadMoreProjects: () -> Unit,
    onOpenOptions: () -> Unit,
    onAddQuickPhrase: (String) -> Unit,
    onUpdateQuickPhrase: (String, String) -> Unit,
    onDeleteQuickPhrase: (String) -> Unit,
    onMoveQuickPhraseUp: (String) -> Unit,
    onMoveQuickPhraseDown: (String) -> Unit,
    onSend: () -> Unit,
    onSendQuickPhrase: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var composerHeightPx by remember { mutableStateOf(0) }
    val density = LocalDensity.current
    val contentBottomPadding = with(density) { composerHeightPx.toDp() } + 16.dp
    Box(modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = contentBottomPadding),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.label_what_would_you_like_to_do), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    appText(R.string.label_choose_a_project_and_describe_your_task_to_get),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(28.dp))
                ProjectSelector(
                    cwd = cwd,
                    projects = projects,
                    selectionKey = projectSelectionKey,
                    hasMoreProjects = hasMoreProjects,
                    isLoadingMoreProjects = isLoadingMoreProjects,
                    expanded = projectMenuExpanded,
                    enabled = !isCreating,
                    onExpandedChange = onProjectMenuExpandedChange,
                    onDismiss = onDismissProjectMenu,
                    onSelect = onSelectProject,
                    onSelectCustomPath = onSelectCustomPath,
                    onLoadMore = onLoadMoreProjects,
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 760.dp)
                .fillMaxWidth()
                .onSizeChanged { composerHeightPx = it.height }
                .navigationBarsPadding()
                .imePadding(),
        ) {
            ConversationComposer(
                imageLoader = imageLoader,
                onPreviewImage = onPreviewImage,
                serverId = null,
                conversationId = null,
                shellTarget = ShellCommandTarget(serverName, cwd),
                isRunning = false,
                message = message,
                attachments = attachments,
                modelLabel = modelLabel,
                resources = resources,
                quickPhrases = quickPhrases,
                isLoadingResources = isLoadingResources,
                isSending = isCreating,
                sendEnabled = cwd.isNotBlank() && connectionStatus is ConnectionStatus.Connected,
                placeholder = if (connectionStatus is ConnectionStatus.Connected) {
                    appText(R.string.label_describe_your_task)
                } else {
                    appText(R.string.label_server_disconnected)
                },
                commands = NewTaskComposerCommands,
                onLoadResources = onLoadResources,
                onAddQuickPhrase = onAddQuickPhrase,
                onUpdateQuickPhrase = onUpdateQuickPhrase,
                onDeleteQuickPhrase = onDeleteQuickPhrase,
                onMoveQuickPhraseUp = onMoveQuickPhraseUp,
                onMoveQuickPhraseDown = onMoveQuickPhraseDown,
                onMessageChange = onMessageChange,
                onAddAttachment = onAddAttachment,
                onRemoveAttachment = onRemoveAttachment,
                onInputError = onInputError,
                onOpenOptions = onOpenOptions,
                onCommand = {},
                onSend = onSend,
                onSendQuickPhrase = onSendQuickPhrase,
                onStop = null,
            )
        }
    }
}

@Composable
private fun ProjectSelector(
    cwd: String,
    projects: List<RecentProject>,
    selectionKey: String,
    hasMoreProjects: Boolean,
    isLoadingMoreProjects: Boolean,
    expanded: Boolean,
    enabled: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onSelectCustomPath: () -> Unit,
    onLoadMore: () -> Unit,
) {
    var visibleProjectLimit by rememberSaveable(selectionKey) {
        mutableIntStateOf(PROJECT_OPTION_PAGE_SIZE)
    }
    val hasHiddenProjects = projects.size > visibleProjectLimit
    val canLoadMoreProjects = hasHiddenProjects || hasMoreProjects

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Surface(
            modifier = Modifier
                .menuAnchor(
                    type = ExposedDropdownMenuAnchorType.PrimaryNotEditable,
                    enabled = enabled,
                )
                .fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(
                        if (cwd.isBlank()) appText(R.string.label_choose_project) else projectName(cwd),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        if (cwd.isBlank()) appText(R.string.label_choose_a_recent_project_or_enter_a_server_path) else cwd,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = stringResource(R.string.label_choose_project))
            }
        }
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismiss,
            modifier = Modifier.widthIn(min = 280.dp, max = 600.dp),
            matchAnchorWidth = false,
        ) {
            projects.take(visibleProjectLimit).forEach { project ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(project.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                project.path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    trailingIcon = {
                        if (cwd == project.path) Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.label_selected))
                    },
                    onClick = { onSelect(project.path) },
                )
            }
            if (canLoadMoreProjects) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.label_load_more_projects)) },
                    trailingIcon = {
                        if (isLoadingMoreProjects) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    },
                    enabled = !isLoadingMoreProjects,
                    onClick = {
                        visibleProjectLimit = nextProjectOptionLimit(
                            currentLimit = visibleProjectLimit,
                            loadedProjectCount = projects.size,
                        )
                        if (!hasHiddenProjects) onLoadMore()
                    },
                )
            }
            if (projects.isNotEmpty() || canLoadMoreProjects) HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.label_enter_another_server_path)) },
                leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                onClick = onSelectCustomPath,
            )
        }
    }
}

@Composable
private fun CustomProjectPathDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var path by rememberSaveable(currentPath) { mutableStateOf(currentPath) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.label_choose_another_project)) },
        text = {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.label_project_path_on_server)) },
                placeholder = { Text("/home/user/project") },
                singleLine = true,
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(path.trim()) }, enabled = path.isNotBlank()) {
                Text(stringResource(R.string.label_select))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.label_cancel)) } },
    )
}

@Composable
private fun ThreadOptionsSheet(
    value: ThreadOptions,
    models: List<ModelOption>,
    onDismiss: () -> Unit,
    onSave: (ThreadOptions) -> Unit,
) {
    val selectableModels = models.filterNot(ModelOption::hidden)
    // Defaults can arrive while the sheet is open. Keep the model and effort together
    // once either is edited, and let untouched fields receive their own defaults.
    var modelEdit by remember { mutableStateOf<ThreadOptions?>(null) }
    val modelOptions = modelEdit ?: value
    val modelId = modelOptions.model
    val effort = modelOptions.reasoningEffort
    var tierEdit by remember { mutableStateOf<String?>(null) }
    val serviceTier = tierEdit ?: value.serviceTier.orEmpty()
    var modelProvider by remember { mutableStateOf(value.modelProvider.orEmpty()) }
    var sandbox by remember { mutableStateOf(value.sandboxMode) }
    var approval by remember { mutableStateOf(value.approvalPolicy) }
    var approvalReviewer by remember { mutableStateOf(value.approvalsReviewer) }
    var personality by remember { mutableStateOf(value.personality) }
    var ephemeral by remember { mutableStateOf(value.ephemeral) }
    var baseInstructions by remember { mutableStateOf(value.baseInstructions.orEmpty()) }
    var developerInstructions by remember { mutableStateOf(value.developerInstructions.orEmpty()) }
    var configJson by remember { mutableStateOf(value.configJson.orEmpty()) }
    var showAdvanced by rememberSaveable { mutableStateOf(false) }
    val selectedModel = selectableModels.firstOrNull { it.model == modelId }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.label_task_options), style = MaterialTheme.typography.titleLarge)
            Text(
                appText(R.string.task_preferences),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (selectableModels.isNotEmpty()) {
                Text(stringResource(R.string.label_model), style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    values = selectableModels,
                    selected = selectedModel,
                    label = { it.displayName },
                    onSelect = { model ->
                        if (model.model != modelId) {
                            modelEdit = ThreadOptions(model = model.model)
                            tierEdit = model.defaultServiceTier.orEmpty()
                        }
                    },
                )
                selectedModel?.description?.takeIf(String::isNotBlank)?.let { description ->
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            selectedModel?.reasoningEfforts?.takeIf { it.isNotEmpty() }?.let { efforts ->
                Text(stringResource(R.string.label_reasoning_effort), style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    values = listOf<String?>(null) + efforts.map { it.value },
                    selected = effort,
                    label = { it ?: appText(R.string.label_default) },
                    onSelect = { modelEdit = ThreadOptions(model = modelId, reasoningEffort = it) },
                )
            }
            HorizontalDivider(Modifier.padding(top = 4.dp))
            TextButton(
                onClick = { showAdvanced = !showAdvanced },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (showAdvanced) appText(R.string.label_hide_advanced_settings) else appText(R.string.label_advanced_settings))
            }
            if (showAdvanced) {
                OutlinedTextField(
                    value = modelId.orEmpty(),
                    onValueChange = { modelEdit = ThreadOptions(model = it.ifBlank { null }) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_model_id_optional)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = modelProvider,
                    onValueChange = { modelProvider = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_model_provider_optional)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = serviceTier,
                    onValueChange = { tierEdit = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_service_tier_optional)) },
                    singleLine = true,
                )
                Text(stringResource(R.string.label_sandbox), style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    values = listOf(
                        null,
                        SandboxMode.READ_ONLY,
                        SandboxMode.WORKSPACE_WRITE,
                        SandboxMode.DANGER_FULL_ACCESS,
                    ),
                    selected = sandbox,
                    label = { it?.let { value -> stringResource(value.displayLabelRes) }
                        ?: stringResource(R.string.common_server_default) },
                    onSelect = { sandbox = it },
                )
                sandbox?.let {
                    SettingDescription(
                        stringResource(it.displayDescriptionRes),
                        critical = it == SandboxMode.DANGER_FULL_ACCESS,
                    )
                }
                Text(stringResource(R.string.label_approval), style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    values = listOf(null, ApprovalPolicy.UNTRUSTED, ApprovalPolicy.ON_REQUEST, ApprovalPolicy.NEVER),
                    selected = approval,
                    label = { it?.let { value -> stringResource(value.displayLabelRes) }
                        ?: stringResource(R.string.common_server_default) },
                    onSelect = { approval = it },
                )
                approval?.let { SettingDescription(stringResource(it.displayDescriptionRes)) }
                if (selectedModel?.supportsPersonality == true) {
                    Text(stringResource(R.string.label_personality), style = MaterialTheme.typography.labelLarge)
                    OptionChipRow(
                        values = listOf(null, Personality.FRIENDLY, Personality.PRAGMATIC, Personality.NONE),
                        selected = personality,
                        label = { it?.let { value -> stringResource(value.displayLabelRes) }
                            ?: stringResource(R.string.common_server_default) },
                        onSelect = { personality = it },
                    )
                }
                Text(stringResource(R.string.label_reviewer), style = MaterialTheme.typography.labelLarge)
                OptionChipRow(
                    values = listOf<ApprovalReviewer?>(null) + ApprovalReviewer.entries,
                    selected = approvalReviewer,
                    label = { it?.let { value -> stringResource(value.displayLabelRes) }
                        ?: stringResource(R.string.common_server_default) },
                    onSelect = { approvalReviewer = it },
                )
                approvalReviewer?.let { SettingDescription(stringResource(it.displayDescriptionRes)) }
                OutlinedTextField(
                    value = baseInstructions,
                    onValueChange = { baseInstructions = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_base_instructions_optional)) },
                    minLines = 2,
                )
                OutlinedTextField(
                    value = developerInstructions,
                    onValueChange = { developerInstructions = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_developer_instructions_optional)) },
                    minLines = 2,
                )
                OutlinedTextField(
                    value = configJson,
                    onValueChange = { configJson = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_thread_configuration_json_optional)) },
                    minLines = 3,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.label_temporary_conversation_not_saved_to_disk), modifier = Modifier.weight(1f))
                    Switch(checked = ephemeral, onCheckedChange = { ephemeral = it })
                }
            }
            Button(
                onClick = {
                    onSave(
                        ThreadOptions(
                            model = modelId?.trim()?.ifBlank { null },
                            reasoningEffort = modelId?.trim()?.takeIf { it.isNotBlank() }?.let { id ->
                                resolveTaskDefaults(models, id, effort, null, null).reasoningEffort
                            },
                            modelProvider = modelProvider.ifBlank { null },
                            serviceTier = serviceTier.ifBlank { null },
                            sandboxMode = sandbox,
                            approvalPolicy = approval,
                            approvalsReviewer = approvalReviewer,
                            configJson = configJson.ifBlank { null },
                            personality = personality,
                            baseInstructions = baseInstructions.ifBlank { null },
                            developerInstructions = developerInstructions.ifBlank { null },
                            ephemeral = ephemeral,
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.label_save))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun NoServers(modifier: Modifier, onAddServer: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(Icons.Rounded.Dns, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.label_connect_to_a_codex_server), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        Text(
            appText(R.string.label_enter_the_server_address_and_capability_token_to_get),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onAddServer) { Text(stringResource(R.string.label_add_server)) }
    }
}
