package com.hebo.codex.ui.screens.home

import com.hebo.codex.R
import com.hebo.codex.appText

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.hebo.codex.domain.CodexRepository
import com.hebo.codex.domain.ConversationDraft
import com.hebo.codex.domain.DraftAttachment
import com.hebo.codex.domain.DraftRepository
import com.hebo.codex.domain.FeatureEntry
import com.hebo.codex.domain.ModelOption
import com.hebo.codex.domain.ThreadOptions
import com.hebo.codex.domain.TurnOptions
import com.hebo.codex.domain.UserInputPart
import com.hebo.codex.domain.UserFacingError
import com.hebo.codex.domain.newDraftRevision
import com.hebo.codex.domain.quickPhraseInput
import com.hebo.codex.domain.loadInputResources
import com.hebo.codex.ui.screens.chat.isShellCommandInput
import com.hebo.codex.ui.screens.chat.shellCommandBlockReason
import com.hebo.codex.ui.screens.chat.shellCommandFromInput
import com.hebo.codex.util.runSuspendCatching
import com.hebo.codex.util.toUserFacingError
import java.util.UUID
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NewTaskUiState(
    val serverId: String? = null,
    val message: String = "",
    val cwd: String = "",
    val options: ThreadOptions = ThreadOptions(),
    val attachments: List<DraftAttachment> = emptyList(),
    val inputResources: List<FeatureEntry> = emptyList(),
    val isLoadingResources: Boolean = false,
    val isCreatingConversation: Boolean = false,
    val errorMessage: UserFacingError? = null,
)

sealed interface NewTaskEvent {
    data class OpenConversation(val serverId: String, val threadId: String) : NewTaskEvent
}

class NewTaskViewModel(
    private val repository: CodexRepository,
    private val draftRepository: DraftRepository,
    private val routeServerId: String?,
    initialCwd: String?,
) : ViewModel() {
    private val mutableState = MutableStateFlow(NewTaskUiState(cwd = initialCwd.orEmpty()))
    private val mutableEvents = Channel<NewTaskEvent>(Channel.BUFFERED)
    private var createdThreadId: String? = null

    val state: StateFlow<NewTaskUiState> = mutableState
    val events = mutableEvents.receiveAsFlow()

    init {
        viewModelScope.launch {
            val serverId = routeServerId ?: repository.activeServerId.filterNotNull().first()
            mutableState.update { it.copy(serverId = serverId) }
        }
    }

    fun updateMessage(message: String) {
        updateEditor { it.copy(message = message) }
    }

    fun updateCwd(cwd: String) {
        updateEditor { it.copy(cwd = cwd, inputResources = emptyList()) }
    }

    fun updateOptions(options: ThreadOptions) {
        optionsEdited = true
        updateEditor { it.copy(options = options) }
    }

    fun addAttachment(input: UserInputPart, previewUri: String? = null) {
        updateEditor { state ->
            state.copy(
                attachments = state.attachments + DraftAttachment(
                    id = UUID.randomUUID().toString(),
                    input = input,
                    previewUri = previewUri,
                ),
            )
        }
    }

    fun removeAttachment(id: String) {
        updateEditor { state ->
            state.copy(attachments = state.attachments.filterNot { it.id == id })
        }
    }

    fun reportInputError(error: Throwable) {
        mutableState.update { it.copy(errorMessage = error.toUserFacingError(appText(R.string.label_could_not_add_input))) }
    }

    suspend fun readRemoteFilePreview(path: String): ByteArray {
        val serverId = requireNotNull(mutableState.value.serverId) { appText(R.string.label_select_a_server_first) }
        return repository.readRemoteFilePreview(serverId, path)
    }

    fun loadInputResources(forceRefresh: Boolean = false) {
        val current = mutableState.value
        val serverId = current.serverId ?: return
        if (current.isLoadingResources) return
        viewModelScope.launch {
            mutableState.update { it.copy(isLoadingResources = true) }
            val cwd = current.cwd.takeIf(String::isNotBlank)
            val result = loadInputResources(
                repository = repository,
                serverId = serverId,
                cwd = cwd,
                forceRefresh = forceRefresh,
            )
            mutableState.update {
                it.copy(
                    inputResources = result.entries,
                    isLoadingResources = false,
                    errorMessage = result.failure?.toUserFacingError(appText(R.string.label_could_not_load_input_resources)),
                )
            }
        }
    }

    private var optionsEdited = false

    suspend fun applyDefaults(
        serverId: String,
        cwd: String,
        models: List<ModelOption>,
        savedModel: String?,
        savedEffort: String?,
    ) {
        if (optionsEdited) return
        if (savedModel == null && models.isNotEmpty()) {
            val initial = resolveTaskDefaults(models, null, null, null, null)
            mutableState.update { if (it.options.model == null) it.copy(options = initial) else it }
        }
        val config = if (savedModel == null || savedEffort == null) {
            runSuspendCatching { repository.taskDefaults(serverId, cwd) }.getOrNull()
        } else null
        if (optionsEdited) return
        val defaults = resolveTaskDefaults(models, savedModel, savedEffort, config?.first, config?.second)
        mutableState.update {
            if (it.serverId != serverId || it.cwd != cwd || it.isCreatingConversation) it
            else it.copy(options = defaults)
        }
    }

    fun startConversation() {
        val current = mutableState.value
        if (current.isCreatingConversation) return
        if (isShellCommandInput(current.message)) {
            val command = shellCommandFromInput(current.message)
            val validationError = shellCommandBlockReason(
                message = current.message,
                attachmentCount = current.attachments.size,
                isRunning = false,
            ) ?: if (command == null) appText(R.string.label_enter_a_shell_command) else null
            if (validationError != null) {
                showError(IllegalArgumentException(validationError))
                return
            }
            submitConversation(current, clearsEditor = true) { serverId, threadId ->
                repository.runShellCommand(serverId, threadId, requireNotNull(command))
            }
            return
        }
        val input = buildList {
            current.message.takeIf(String::isNotBlank)?.let { add(UserInputPart.Text(it)) }
            addAll(current.attachments.map(DraftAttachment::input))
        }
        if (input.isEmpty()) {
            showError(IllegalArgumentException(appText(R.string.label_enter_a_task)))
            return
        }
        submitConversation(current, clearsEditor = true) { serverId, threadId ->
            repository.sendMessage(serverId, threadId, input, current.options.toTurnOptions())
        }
    }

    fun sendQuickPhrase(content: String) {
        val current = mutableState.value
        if (current.isCreatingConversation) return
        val input = quickPhraseInput(content)
        submitConversation(current, clearsEditor = false) { serverId, threadId ->
            repository.sendMessage(serverId, threadId, input, current.options.toTurnOptions())
        }
    }

    private fun submitConversation(
        submission: NewTaskUiState,
        clearsEditor: Boolean,
        submit: suspend (serverId: String, threadId: String) -> Unit,
    ) {
        val serverId = submission.serverId ?: return
        if (submission.cwd.isBlank()) {
            showError(IllegalArgumentException(appText(R.string.label_choose_a_project)))
            return
        }

        mutableState.update { it.copy(isCreatingConversation = true, errorMessage = null) }
        viewModelScope.launch {
            try {
                val threadId = createdThreadId ?: runSuspendCatching {
                    repository.startConversation(serverId, submission.cwd, submission.options)
                }.onFailure(::showError).getOrNull() ?: return@launch
                createdThreadId = threadId

                runSuspendCatching {
                    submit(serverId, threadId)
                }
                    .onSuccess {
                        createdThreadId = null
                        if (clearsEditor) {
                            mutableState.update {
                                it.copy(message = "", attachments = emptyList(), isCreatingConversation = false)
                            }
                        }
                        mutableEvents.send(NewTaskEvent.OpenConversation(serverId, threadId))
                    }
                    .onFailure { sendError ->
                        if (clearsEditor) {
                            migrateDraftToConversation(
                                submission = submission,
                                threadId = threadId,
                                sendError = sendError,
                            )
                        } else {
                            showError(sendError)
                        }
                    }
            } finally {
                mutableState.update { it.copy(isCreatingConversation = false) }
            }
        }
    }

    private suspend fun migrateDraftToConversation(
        submission: NewTaskUiState,
        threadId: String,
        sendError: Throwable,
    ) {
        val serverId = requireNotNull(submission.serverId)
        val threadDraft = ConversationDraft.Thread(
            serverId = serverId,
            threadId = threadId,
            threadTitle = submission.conversationTitle(),
            message = submission.message,
            cwd = submission.cwd,
            options = submission.options.toTurnOptions(),
            attachments = submission.attachments,
            updatedAtMillis = System.currentTimeMillis(),
            revision = newDraftRevision(),
        )
        runSuspendCatching {
            draftRepository.save(threadDraft)
        }.onSuccess {
            createdThreadId = null
            mutableState.update {
                it.copy(message = "", attachments = emptyList(), isCreatingConversation = false)
            }
            mutableEvents.send(NewTaskEvent.OpenConversation(serverId, threadId))
        }.onFailure { draftError ->
            showError(
                IllegalStateException(
                    appText(R.string.format_first_send_and_draft_migration_failed, sendError.message.orEmpty()),
                    draftError,
                ),
            )
        }
    }

    fun clearError() {
        mutableState.update { it.copy(errorMessage = null) }
    }

    private fun updateEditor(transform: (NewTaskUiState) -> NewTaskUiState) {
        mutableState.update(transform)
    }

    private fun showError(error: Throwable) {
        mutableState.update { it.copy(errorMessage = error.toUserFacingError()) }
    }

    companion object {
        fun factory(
            repository: CodexRepository,
            draftRepository: DraftRepository,
            serverId: String?,
            initialCwd: String?,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                NewTaskViewModel(repository, draftRepository, serverId, initialCwd)
            }
        }
    }
}

private fun NewTaskUiState.conversationTitle(): String = message.lineSequence()
    .map(String::trim)
    .firstOrNull(String::isNotEmpty)
    ?.take(72)
    ?: appText(R.string.label_attachment_task)

internal fun ThreadOptions.toTurnOptions(): TurnOptions = TurnOptions(
    reasoningEffort = reasoningEffort,
    model = model,
    serviceTier = serviceTier,
    personality = personality,
    approvalPolicy = approvalPolicy,
    approvalsReviewer = approvalsReviewer,
    sandboxMode = sandboxMode,
)

internal fun resolveTaskDefaults(
    models: List<ModelOption>,
    savedModel: String?,
    savedEffort: String?,
    configuredModel: String?,
    configuredEffort: String?,
): ThreadOptions {
    // Custom providers may accept a model that is absent from model/list.
    val id = savedModel?.takeIf(String::isNotBlank)
        ?: configuredModel?.takeIf(String::isNotBlank)
        ?: models.firstOrNull { it.isDefault && !it.hidden }?.model
    val model = models.firstOrNull { it.model == id }
    val supported = model?.reasoningEfforts.orEmpty().map { it.value }
    val effort = listOf(
        savedEffort.takeIf { id == savedModel },
        configuredEffort.takeIf { configuredModel.isNullOrBlank() || id == configuredModel },
        model?.defaultReasoningEffort,
        "medium".takeIf { it in supported || (supported.isEmpty() && model == null && id != null) },
        supported.firstOrNull(),
    ).firstOrNull { !it.isNullOrBlank() && (supported.isEmpty() || it in supported) }
    return ThreadOptions(model = id, reasoningEffort = effort, serviceTier = model?.defaultServiceTier)
}
