package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import com.hebo.codex.appText

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.hebo.codex.domain.ApprovalDecision
import com.hebo.codex.domain.CodexRepository
import com.hebo.codex.domain.ConnectionStatus
import com.hebo.codex.domain.ConversationState
import com.hebo.codex.domain.ConversationDraft
import com.hebo.codex.domain.DraftAttachment
import com.hebo.codex.domain.DraftKey
import com.hebo.codex.domain.DraftRepository
import com.hebo.codex.domain.DraftTarget
import com.hebo.codex.domain.FeatureEntry
import com.hebo.codex.domain.ModelOption
import com.hebo.codex.domain.QueueWithdrawalCoordinator
import com.hebo.codex.domain.QueueWithdrawalState
import com.hebo.codex.domain.ReviewDelivery
import com.hebo.codex.domain.ReviewTarget
import com.hebo.codex.domain.RemoteFileMetadata
import com.hebo.codex.domain.SubAgentsState
import com.hebo.codex.domain.ThreadGoal
import com.hebo.codex.domain.ThreadGoalStatus
import com.hebo.codex.domain.TurnOptions
import com.hebo.codex.domain.TurnDetailsState
import com.hebo.codex.domain.UserInputPart
import com.hebo.codex.domain.UserFacingError
import com.hebo.codex.domain.newDraftRevision
import com.hebo.codex.domain.quickPhraseInput
import com.hebo.codex.domain.loadInputResources
import com.hebo.codex.util.runSuspendCatching
import com.hebo.codex.util.toUserFacingError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import java.io.OutputStream
import java.util.UUID

data class ChatDraft(
    val message: String = "",
    val attachments: List<DraftAttachment> = emptyList(),
    val options: TurnOptions = TurnOptions(),
)

data class ForkRequest(val lastTurnId: String?)

sealed interface ModelListState {
    data object Idle : ModelListState

    data object Loading : ModelListState

    data class Ready(val models: List<ModelOption>) : ModelListState

    data class Failed(val error: UserFacingError) : ModelListState
}

data class ChatUiState(
    val conversation: ConversationState? = null,
    val subAgents: SubAgentsState = SubAgentsState(),
    val modelListState: ModelListState = ModelListState.Idle,
    val inputResources: List<FeatureEntry> = emptyList(),
    val goal: ThreadGoal? = null,
    val draft: ChatDraft = ChatDraft(),
    val connectionStatus: ConnectionStatus = ConnectionStatus.Disconnected,
    val isLoading: Boolean = true,
    val openFailure: String? = null,
    val isLoadingResources: Boolean = false,
    val isSendingDraft: Boolean = false,
    val isPreparingAttachment: Boolean = false,
    val queueOperationId: String? = null,
    val queueFeedback: String? = null,
    val terminatingBackgroundProcessIds: Set<String> = emptySet(),
    val forkRequest: ForkRequest? = null,
    val screenError: UserFacingError? = null,
)

sealed interface ChatEvent {
    data class OpenConversation(
        val threadId: String,
        val announcement: String? = null,
    ) : ChatEvent
}

class ChatViewModel(
    private val repository: CodexRepository,
    private val draftRepository: DraftRepository,
    private val queueWithdrawalCoordinator: QueueWithdrawalCoordinator,
    private val serverId: String,
    private val threadId: String,
) : ViewModel() {
    private val draftKey = DraftKey(serverId, DraftTarget.Thread(threadId))
    private val withdrawalState = queueWithdrawalCoordinator.state(draftKey)
    private val mutableState = MutableStateFlow(withdrawalState.value.let { withdrawal ->
        ChatUiState(
            isSendingDraft = withdrawal.operationId != null,
            queueOperationId = withdrawal.operationId,
        )
    })
    private val mutableEvents = Channel<ChatEvent>(Channel.BUFFERED)
    val state: StateFlow<ChatUiState> = mutableState
    val events = mutableEvents.receiveAsFlow()
    private var draftInitialized = false
    private var conversationJob: Job? = null
    private var conversationReady: CompletableDeferred<Unit>? = null
    private var subAgentsJob: Job? = null
    private var modelListJob: Job? = null
    private var historyPagingJob: Job? = null
    private val turnDetailsJobs = mutableMapOf<String, Job>()
    private var appliedRestoredDraftRevision: String? = null

    private val queueBusy: Boolean
        get() = withdrawalState.value.operationId != null || mutableState.value.queueOperationId != null

    init {
        viewModelScope.launch {
            withdrawalState.collectLatest(::applyWithdrawalState)
        }
        viewModelScope.launch {
            draftRepository.failures.collectLatest { failure ->
                if (failure.key == draftKey) {
                    mutableState.update {
                        it.copy(screenError = failure.error.toUserFacingError(appText(R.string.label_could_not_save_draft)))
                    }
                }
            }
        }
        viewModelScope.launch {
            runSuspendCatching { repository.getGoal(serverId, threadId) }
                .onSuccess { goal -> mutableState.update { it.copy(goal = goal) } }
        }
        viewModelScope.launch {
            repository.connectionStatuses.collectLatest { statuses ->
                mutableState.update {
                    it.copy(connectionStatus = statuses[serverId] ?: ConnectionStatus.Disconnected)
                }
            }
        }
    }

    fun resumeConversation() {
        if (conversationJob != null) return
        mutableState.update { it.copy(isLoading = it.conversation == null, openFailure = null) }
        val ready = CompletableDeferred<Unit>()
        conversationReady = ready
        loadModels()
        subAgentsJob = viewModelScope.launch {
            repository.observeSubAgents(serverId, threadId).collectLatest { value ->
                mutableState.update { it.copy(subAgents = value) }
            }
        }
        conversationJob = viewModelScope.launch {
            val restoredResult = if (draftInitialized) {
                Result.success<ConversationDraft?>(null)
            } else {
                runSuspendCatching { queueWithdrawalCoordinator.loadDraft(draftKey) }
            }
            var conversationOpened = false
            try {
                val conversation = repository.openConversation(serverId, threadId)
                conversationOpened = true
                ready.complete(Unit)
                conversation.collectLatest { value ->
                    val initialDraft = if (draftInitialized) {
                        null
                    } else {
                        draftInitialized = true
                        (restoredResult.getOrNull() as? ConversationDraft.Thread)?.toChatDraft()
                            ?: ChatDraft(options = value.defaultTurnOptions())
                    }
                    mutableState.update {
                        it.copy(
                            conversation = value,
                            goal = if (value.goalLoaded) value.goal else it.goal,
                            draft = initialDraft ?: it.draft,
                            isLoading = false,
                            screenError = restoredResult.exceptionOrNull()
                                ?.toUserFacingError(appText(R.string.label_could_not_restore_draft))
                                ?: it.screenError,
                        )
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                val failure = error.toUserFacingError(appText(R.string.label_cannot_open_conversation))
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        openFailure = failure.summary,
                        screenError = failure,
                    )
                }
            } finally {
                ready.cancel()
                if (conversationOpened) repository.releaseConversation(serverId, threadId)
            }
        }
    }

    fun pauseConversation() {
        conversationReady?.cancel()
        conversationReady = null
        conversationJob?.cancel()
        conversationJob = null
        subAgentsJob?.cancel()
        subAgentsJob = null
        historyPagingJob?.cancel()
        turnDetailsJobs.values.toList().forEach { it.cancel() }
        turnDetailsJobs.clear()
    }

    fun refreshSubAgents() = repository.refreshSubAgents(serverId, threadId)

    fun refreshRuntimeQueue() = repository.refreshRuntimeQueue(serverId, threadId)

    fun loadOlderTurns() = requestOlderTurns(retry = false)

    fun retryOlderTurns() = requestOlderTurns(retry = true)

    fun loadTurnDetails(turnId: String) = requestTurnDetails(turnId, retry = false)

    fun retryTurnDetails(turnId: String) = requestTurnDetails(turnId, retry = true)

    private fun requestTurnDetails(turnId: String, retry: Boolean) {
        val ready = conversationReady ?: return
        if (turnId in turnDetailsJobs) return
        val turn = mutableState.value.conversation?.history?.turns?.firstOrNull { it.id == turnId } ?: return
        if (
            turn.detailsState == TurnDetailsState.Loaded ||
            turn.detailsState is TurnDetailsState.Loading ||
            (!retry && turn.detailsState is TurnDetailsState.Failed)
        ) {
            return
        }
        val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                ready.await()
                repository.loadConversationTurnDetails(serverId, threadId, turnId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                showError(error)
            } finally {
                if (turnDetailsJobs[turnId] === coroutineContext[Job]) turnDetailsJobs.remove(turnId)
            }
        }
        turnDetailsJobs[turnId] = job
        job.start()
    }

    private fun requestOlderTurns(retry: Boolean) {
        if (historyPagingJob != null) return
        val history = mutableState.value.conversation?.history ?: return
        if (
            history.olderTurnsCursor == null ||
            history.isLoadingOlderTurns ||
            (!retry && history.olderTurnsError != null)
        ) {
            return
        }
        historyPagingJob = viewModelScope.launch {
            try {
                repository.loadOlderConversationTurns(serverId, threadId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Throwable) {
                showError(error)
            } finally {
                historyPagingJob = null
            }
        }
    }

    fun updateDraftMessage(message: String) {
        if (queueBusy) return
        updateDraft { it.copy(message = message) }
    }

    fun updateDraftOptions(options: TurnOptions) {
        if (queueBusy) return
        updateDraft { it.copy(options = options) }
    }

    fun addDraftAttachment(input: UserInputPart, previewUri: String? = null) {
        if (queueBusy) return
        mutableState.update {
            it.copy(
                draft = it.draft.copy(
                    attachments = it.draft.attachments + DraftAttachment(
                        id = UUID.randomUUID().toString(),
                        input = input,
                        previewUri = previewUri,
                    ),
                ),
            )
        }
        scheduleDraft()
    }

    fun removeDraftAttachment(id: String) {
        if (queueBusy) return
        mutableState.update {
            it.copy(draft = it.draft.copy(attachments = it.draft.attachments.filterNot { item -> item.id == id }))
        }
        scheduleDraft()
    }

    fun sendDraft() {
        if (queueBusy) return
        val current = mutableState.value
        if (current.conversation?.isViewOnly == true) return
        if (current.isSendingDraft || current.connectionStatus !is ConnectionStatus.Connected) return
        val draft = current.draft
        if (isShellCommandInput(draft.message)) {
            sendShellDraft(current, draft)
            return
        }
        val input = draft.toInput()
        if (input.isEmpty()) return
        submitDraft(draft) {
            repository.sendMessage(serverId, threadId, input, draft.options)
        }
    }

    private fun sendShellDraft(current: ChatUiState, draft: ChatDraft) {
        val blockReason = shellCommandBlockReason(
            message = draft.message,
            attachmentCount = draft.attachments.size,
            isRunning = current.conversation?.isRunning == true,
        )
        val command = shellCommandFromInput(draft.message)
        val validationError = blockReason ?: if (command == null) appText(R.string.label_enter_a_shell_command) else null
        if (validationError != null) {
            reportInputError(IllegalArgumentException(validationError))
            return
        }
        submitDraft(draft) {
            repository.runShellCommand(serverId, threadId, requireNotNull(command))
        }
    }

    fun setPreparingAttachment(preparing: Boolean) {
        mutableState.update { it.copy(isPreparingAttachment = preparing) }
    }

    fun queueDraft() {
        if (queueBusy) return
        val current = mutableState.value
        if (current.conversation?.isViewOnly != false || current.isSendingDraft || current.isPreparingAttachment ||
            current.connectionStatus !is ConnectionStatus.Connected) return
        val draft = current.draft
        if (isShellCommandInput(draft.message)) return
        val input = draft.toInput()
        if (input.isEmpty()) return
        submitDraft(draft, failureFeedback = appText(R.string.label_queue_status_unknown_refresh_before_retrying)) {
            repository.queueInput(serverId, threadId, input)
        }
    }

    fun clearQueueFeedback() {
        queueWithdrawalCoordinator.clearFeedback(draftKey)
        mutableState.update { it.copy(queueFeedback = null) }
    }

    fun withdrawQueuedInput(entryId: String, restoreToComposer: Boolean) {
        if (queueBusy) return
        val current = mutableState.value
        val conversation = current.conversation ?: return
        val queue = conversation.runtimeStatus.queue ?: return
        if (conversation.isViewOnly || current.isSendingDraft || current.isPreparingAttachment ||
            current.connectionStatus !is ConnectionStatus.Connected || queue.loading || queue.stale || queue.error != null) return
        if (restoreToComposer && current.draft.hasContent) {
            mutableState.update { it.copy(queueFeedback = appText(R.string.label_send_or_clear_your_draft_before_restoring_a_queued)) }
            return
        }
        val entry = queue.entries.firstOrNull { it.id == entryId } ?: return
        val restored = if (restoreToComposer) current.draft.restoreQueuedInput(entry.input).toStoredDraft(conversation) else null
        if (queueWithdrawalCoordinator.withdraw(draftKey, entry.id, restored)) {
            applyWithdrawalState(withdrawalState.value)
        }
    }

    private fun applyWithdrawalState(withdrawal: QueueWithdrawalState) {
        if (withdrawalState.value !== withdrawal) return
        val restored = withdrawal.restoredDraft?.takeIf { it.revision != appliedRestoredDraftRevision }
        if (restored != null) {
            appliedRestoredDraftRevision = restored.revision
            draftInitialized = true
        }
        mutableState.update { current ->
            current.copy(
                isSendingDraft = withdrawal.operationId != null ||
                    (current.isSendingDraft && current.queueOperationId == null),
                queueOperationId = withdrawal.operationId,
                draft = restored?.toChatDraft() ?: current.draft,
                queueFeedback = withdrawal.feedback,
                screenError = withdrawal.error ?: current.screenError,
            )
        }
    }

    fun sendQuickPhrase(content: String) {
        if (queueBusy) return
        val current = mutableState.value
        if (current.conversation?.isViewOnly == true) return
        if (current.isSendingDraft || current.connectionStatus !is ConnectionStatus.Connected) return
        val input = quickPhraseInput(content)
        mutableState.update { it.copy(isSendingDraft = true, screenError = null) }
        viewModelScope.launch {
            runSuspendCatching {
                repository.sendMessage(serverId, threadId, input, current.draft.options)
            }.onFailure(::showError)
            mutableState.update { it.copy(isSendingDraft = false) }
        }
    }

    suspend fun replyToAsyncQuestion(text: String): Boolean {
        if (queueBusy) return false
        val current = mutableState.value
        if (text.isBlank() || current.conversation == null || current.conversation.isViewOnly) return false
        if (current.isSendingDraft || current.connectionStatus !is ConnectionStatus.Connected) return false
        mutableState.update { it.copy(isSendingDraft = true, screenError = null) }
        return viewModelScope.async {
            try {
                runSuspendCatching {
                    repository.sendMessage(
                        serverId,
                        threadId,
                        listOf(UserInputPart.Text(text)),
                        current.draft.options,
                    )
                }.onFailure(::showError).isSuccess
            } finally {
                mutableState.update { it.copy(isSendingDraft = false) }
            }
        }.await()
    }

    fun reportInputError(error: Throwable) {
        mutableState.update { it.copy(screenError = error.toUserFacingError(appText(R.string.label_could_not_add_input))) }
    }

    fun interrupt() {
        viewModelScope.launch {
            runSuspendCatching { repository.interrupt(serverId, threadId) }
                .onFailure(::showError)
        }
    }

    fun terminateBackgroundCommand(processId: String) {
        val current = mutableState.value
        if (processId in current.terminatingBackgroundProcessIds) return
        mutableState.update {
            it.copy(
                terminatingBackgroundProcessIds = it.terminatingBackgroundProcessIds + processId,
                screenError = null,
            )
        }
        viewModelScope.launch {
            runSuspendCatching {
                repository.terminateBackgroundTerminal(serverId, threadId, processId)
            }.onFailure(::showError)
            mutableState.update {
                it.copy(
                    terminatingBackgroundProcessIds =
                        it.terminatingBackgroundProcessIds - processId,
                )
            }
        }
    }

    suspend fun runShellCommand(command: String): Boolean {
        if (queueBusy) return false
        val current = mutableState.value
        if (current.conversation?.isViewOnly == true) {
            showError(IllegalStateException(appText(R.string.label_read_only_conversation)))
            return false
        }
        if (current.connectionStatus !is ConnectionStatus.Connected) {
            showError(IllegalStateException(appText(R.string.label_server_disconnected)))
            return false
        }
        if (current.conversation?.isRunning == true) {
            showError(IllegalStateException(appText(R.string.label_wait_for_the_task_to_finish_before_running_a)))
            return false
        }
        return runSuspendCatching {
            repository.runShellCommand(serverId, threadId, command)
        }.onFailure(::showError).isSuccess
    }

    suspend fun getRemoteFileMetadata(path: String): RemoteFileMetadata =
        repository.getRemoteFileMetadata(serverId, path)

    suspend fun readRemoteFilePreview(path: String): ByteArray =
        repository.readRemoteFilePreview(serverId, path)

    suspend fun downloadRemoteFile(path: String, output: OutputStream): Long =
        repository.downloadRemoteFile(serverId, path, output)

    fun compact() {
        if (mutableState.value.conversation?.isViewOnly == true) return
        viewModelScope.launch {
            runSuspendCatching { repository.compactConversation(serverId, threadId) }
                .onFailure(::showError)
        }
    }

    fun rename(name: String) {
        viewModelScope.launch {
            runSuspendCatching {
                repository.renameConversation(serverId, threadId, name)
                draftRepository.renameThread(serverId, threadId, name.trim())
            }
                .onFailure(::showError)
        }
    }

    fun fork(lastTurnId: String? = null) {
        val current = mutableState.value
        if (current.forkRequest != null) return
        val conversation = current.conversation ?: return
        val turn = lastTurnId?.let { requestedTurnId ->
            requireNotNull(
                buildForkTurns(conversation.history.turns, conversation.activeTurnId)
                    .firstOrNull { it.turnId == requestedTurnId },
            ) { appText(R.string.format_cannot_fork_incomplete_or_missing_turn, requestedTurnId) }
        }
        val announcement = forkAnnouncement(conversation.title, turn)
        mutableState.update { it.copy(forkRequest = ForkRequest(lastTurnId)) }
        viewModelScope.launch {
            runSuspendCatching { repository.forkConversation(serverId, threadId, lastTurnId) }
                .onSuccess { forkedThreadId ->
                    mutableState.update { it.copy(forkRequest = null) }
                    mutableEvents.send(ChatEvent.OpenConversation(forkedThreadId, announcement))
                }
                .onFailure { error ->
                    mutableState.update { it.copy(forkRequest = null) }
                    showError(error)
                }
        }
    }

    fun review(target: ReviewTarget, delivery: ReviewDelivery) {
        if (mutableState.value.conversation?.isViewOnly == true) return
        viewModelScope.launch {
            runSuspendCatching { repository.reviewConversation(serverId, threadId, target, delivery) }
                .onSuccess { reviewThreadId ->
                    if (reviewThreadId != threadId) mutableEvents.send(ChatEvent.OpenConversation(reviewThreadId))
                }
                .onFailure(::showError)
        }
    }

    fun setGoal(objective: String, status: ThreadGoalStatus, tokenBudget: Long?) {
        if (mutableState.value.conversation?.isViewOnly == true) return
        viewModelScope.launch {
            runSuspendCatching { repository.setGoal(serverId, threadId, objective, status, tokenBudget) }
                .onSuccess { goal -> mutableState.update { it.copy(goal = goal) } }
                .onFailure(::showError)
        }
    }

    fun clearGoal() {
        if (mutableState.value.conversation?.isViewOnly == true) return
        viewModelScope.launch {
            runSuspendCatching { repository.clearGoal(serverId, threadId) }
                .onSuccess { mutableState.update { it.copy(goal = null) } }
                .onFailure(::showError)
        }
    }

    fun loadInputResources(forceRefresh: Boolean = false) {
        val conversation = mutableState.value.conversation ?: return
        if (mutableState.value.isLoadingResources) return
        viewModelScope.launch {
            mutableState.update { it.copy(isLoadingResources = true) }
            val result = loadInputResources(
                repository = repository,
                serverId = serverId,
                cwd = conversation.cwd,
                threadId = threadId,
                forceRefresh = forceRefresh,
            )
            mutableState.update {
                it.copy(
                    inputResources = result.entries,
                    isLoadingResources = false,
                    screenError = result.failure?.toUserFacingError(appText(R.string.label_could_not_load_input_resources)),
                )
            }
        }
    }

    fun loadModels(forceRefresh: Boolean = false) {
        if (modelListJob?.isActive == true) return
        val current = mutableState.value.modelListState
        if (!forceRefresh && current is ModelListState.Ready) return
        modelListJob = viewModelScope.launch {
            val previous = (current as? ModelListState.Ready)?.models
            if (previous == null) {
                mutableState.update { it.copy(modelListState = ModelListState.Loading) }
            }
            runSuspendCatching { repository.models(serverId) }
                .onSuccess { models ->
                    mutableState.update { it.copy(modelListState = ModelListState.Ready(models)) }
                }
                .onFailure { error ->
                    mutableState.update {
                        it.copy(
                            modelListState = previous
                                ?.let(ModelListState::Ready)
                                ?: ModelListState.Failed(error.toUserFacingError(appText(R.string.label_could_not_load_models))),
                        )
                    }
                }
        }
    }

    fun respondToApproval(requestKey: String, decision: ApprovalDecision) {
        runCatching {
            repository.respondToApproval(serverId, threadId, requestKey, decision)
        }.onFailure(::showError)
    }

    fun respondToApprovalWithExecPolicy(requestKey: String, amendmentJson: String) {
        runCatching {
            repository.respondToApprovalWithExecPolicy(
                serverId,
                threadId,
                requestKey,
                Json.parseToJsonElement(amendmentJson),
            )
        }.onFailure(::showError)
    }

    fun respondToApprovalWithNetworkPolicy(requestKey: String, amendmentJson: String) {
        runCatching {
            repository.respondToApprovalWithNetworkPolicy(
                serverId,
                threadId,
                requestKey,
                Json.parseToJsonElement(amendmentJson),
            )
        }.onFailure(::showError)
    }

    fun respondToQuestions(requestKey: String, answers: Map<String, List<String>>) {
        runCatching {
            repository.respondToQuestions(serverId, threadId, requestKey, answers)
        }.onFailure(::showError)
    }

    fun respondToMcpElicitation(requestKey: String, action: String, contentJson: String?) {
        runCatching {
            val content = contentJson?.takeIf(String::isNotBlank)?.let { Json.parseToJsonElement(it) }
            repository.respondToMcpElicitation(serverId, threadId, requestKey, action, content)
        }.onFailure(::showError)
    }

    fun respondToPermissions(
        requestKey: String,
        requestedPermissions: String,
        grant: Boolean,
        session: Boolean,
        strictAutoReview: Boolean,
    ) {
        runCatching {
            val permissions = if (grant) {
                Json.parseToJsonElement(requestedPermissions) as JsonObject
            } else {
                buildJsonObject {}
            }
            repository.respondToPermissions(
                serverId,
                threadId,
                requestKey,
                permissions,
                session,
                strictAutoReview,
            )
        }.onFailure(::showError)
    }

    fun clearError() {
        queueWithdrawalCoordinator.clearError(draftKey)
        repository.clearConversationError(serverId, threadId)
        mutableState.update { it.copy(screenError = null) }
    }

    fun flushDraft() {
        draftRepository.flush(draftKey)
    }

    override fun onCleared() {
        pauseConversation()
        flushDraft()
    }

    private fun showError(error: Throwable) {
        mutableState.update { it.copy(screenError = error.toUserFacingError()) }
    }

    private fun submitDraft(draft: ChatDraft, failureFeedback: String? = null, send: suspend () -> Unit) {
        mutableState.update { it.copy(isSendingDraft = true, screenError = null) }
        viewModelScope.launch {
            runSuspendCatching(send)
                .onSuccess {
                    runSuspendCatching { draftRepository.delete(draftKey) }
                        .onFailure { error ->
                            mutableState.update {
                                it.copy(screenError = error.toUserFacingError(appText(R.string.label_could_not_clear_draft)))
                            }
                        }
                    queueWithdrawalCoordinator.draftChanged(draftKey)
                    mutableState.update { state ->
                        state.copy(
                            draft = if (state.draft == draft) {
                                ChatDraft(options = state.conversation.defaultTurnOptions())
                            } else {
                                state.draft
                            },
                            isSendingDraft = false,
                        )
                    }
                }
                .onFailure { error ->
                    mutableState.update {
                        it.copy(isSendingDraft = false, queueFeedback = failureFeedback ?: it.queueFeedback)
                    }
                    showError(error)
                }
        }
    }

    private fun updateDraft(transform: (ChatDraft) -> ChatDraft) {
        mutableState.update { it.copy(draft = transform(it.draft)) }
        scheduleDraft()
    }

    private fun scheduleDraft() {
        val state = mutableState.value
        val conversation = state.conversation ?: return
        draftRepository.schedule(state.draft.toStoredDraft(conversation))
        queueWithdrawalCoordinator.draftChanged(draftKey)
    }

    private fun ChatDraft.toStoredDraft(conversation: ConversationState): ConversationDraft.Thread =
            ConversationDraft.Thread(
                serverId = serverId,
                threadId = threadId,
                threadTitle = conversation.title,
                message = message,
                cwd = conversation.cwd,
                options = options,
                attachments = attachments,
                updatedAtMillis = System.currentTimeMillis(),
                revision = newDraftRevision(),
            )

    companion object {
        fun factory(
            repository: CodexRepository,
            draftRepository: DraftRepository,
            queueWithdrawalCoordinator: QueueWithdrawalCoordinator,
            serverId: String,
            threadId: String,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(repository, draftRepository, queueWithdrawalCoordinator, serverId, threadId) }
        }
    }
}

private fun ConversationState?.defaultTurnOptions(): TurnOptions = this?.let {
    TurnOptions(
        model = it.model,
        serviceTier = it.serviceTier,
        reasoningEffort = it.reasoningEffort,
    )
} ?: TurnOptions()

private fun ConversationDraft.Thread.toChatDraft(): ChatDraft = ChatDraft(
    message = message,
    attachments = attachments,
    options = options,
)
