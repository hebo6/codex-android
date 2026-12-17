package com.hebo.codex.domain

import com.hebo.codex.R
import com.hebo.codex.appText

import com.hebo.codex.util.runSuspendCatching
import com.hebo.codex.util.toUserFacingError
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QueueWithdrawalState(
    val operationId: String? = null,
    val restoredDraft: ConversationDraft.Thread? = null,
    val feedback: String? = null,
    val error: UserFacingError? = null,
)

/** 撤回和草稿恢复属于会话，页面关闭不取消事务，也不释放输入占用 */
class QueueWithdrawalCoordinator(
    private val applicationScope: CoroutineScope,
    private val draftRepository: DraftRepository,
    private val deleteQueuedInput: suspend (String, String, String) -> Boolean,
) {
    private val states = ConcurrentHashMap<DraftKey, MutableStateFlow<QueueWithdrawalState>>()

    fun state(key: DraftKey): StateFlow<QueueWithdrawalState> = mutableState(key)

    suspend fun loadDraft(key: DraftKey): ConversationDraft? {
        val state = mutableState(key)
        while (true) {
            val before = state.first { it.operationId == null }
            val draft = before.restoredDraft ?: draftRepository.load(key)
            if (state.value === before) return draft
        }
    }

    fun withdraw(key: DraftKey, entryId: String, draftToRestore: ConversationDraft.Thread?): Boolean {
        val target = key.target as? DraftTarget.Thread ?: error(appText(R.string.label_only_conversations_support_withdrawal))
        require(draftToRestore == null || draftToRestore.key == key)
        val state = mutableState(key)
        while (true) {
            val current = state.value
            if (current.operationId != null) return false
            if (state.compareAndSet(current, current.copy(operationId = entryId, feedback = null, error = null))) break
        }
        applicationScope.launch {
            if (draftToRestore != null) {
                val existing = runSuspendCatching {
                    state.value.restoredDraft ?: draftRepository.load(key)
                }
                if (existing.isFailure) {
                    state.update {
                        it.copy(operationId = null, error = operationError(appText(R.string.label_cannot_read_draft_message_remains_queued), existing.exceptionOrNull()!!))
                    }
                    return@launch
                }
                if (existing.getOrNull()?.hasContent() == true) {
                    state.update {
                        it.copy(operationId = null, feedback = appText(R.string.label_send_or_clear_your_draft_before_restoring_a_queued))
                    }
                    return@launch
                }
            }

            val deletion = runSuspendCatching { deleteQueuedInput(key.serverId, target.id, entryId) }
            if (deletion.isFailure) {
                state.update {
                    it.copy(
                        operationId = null,
                        error = operationError(appText(R.string.label_withdrawal_unconfirmed_refresh_the_queue_first), deletion.exceptionOrNull()!!),
                    )
                }
                return@launch
            }
            if (!deletion.getOrThrow()) {
                state.update {
                    it.copy(operationId = null, feedback = appText(R.string.label_already_running_or_withdrawn_by_another_client))
                }
                return@launch
            }
            if (draftToRestore == null) {
                state.update { it.copy(operationId = null, feedback = appText(R.string.label_message_withdrawn)) }
                return@launch
            }

            val saved = runSuspendCatching { draftRepository.save(draftToRestore) }
            state.update {
                it.copy(
                    operationId = null,
                    restoredDraft = draftToRestore,
                    error = saved.exceptionOrNull()?.let { error ->
                        operationError(appText(R.string.label_message_withdrawn_draft_save_failed_keep_the_recovered_text), error)
                    },
                )
            }
        }
        return true
    }

    // 新编辑已交给草稿仓库后，恢复快照不再覆盖用户的后续改动
    fun draftChanged(key: DraftKey) {
        mutableState(key).update { it.copy(restoredDraft = null) }
    }

    fun clearFeedback(key: DraftKey) {
        mutableState(key).update { it.copy(feedback = null) }
    }

    fun clearError(key: DraftKey) {
        mutableState(key).update { it.copy(error = null) }
    }

    private fun mutableState(key: DraftKey): MutableStateFlow<QueueWithdrawalState> =
        states.computeIfAbsent(key) { MutableStateFlow(QueueWithdrawalState()) }

    private fun operationError(summary: String, error: Throwable): UserFacingError {
        val cause = error.toUserFacingError()
        return UserFacingError(summary, listOfNotNull(cause.summary, cause.technicalDetails).joinToString("\n"))
    }
}
