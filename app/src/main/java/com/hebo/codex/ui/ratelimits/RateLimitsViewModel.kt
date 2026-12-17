package com.hebo.codex.ui.ratelimits

import com.hebo.codex.R
import com.hebo.codex.appText

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.hebo.codex.domain.AccountRateLimits
import com.hebo.codex.domain.AccountUsage
import com.hebo.codex.domain.CodexRepository
import com.hebo.codex.domain.UserFacingError
import com.hebo.codex.util.runSuspendCatching
import com.hebo.codex.util.toUserFacingError
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant

data class RateLimitsUiState(
    val rateLimits: AccountRateLimits? = null,
    val usage: AccountUsage? = null,
    val updatedAt: Long? = null,
    val isRefreshing: Boolean = false,
    val isResetting: Boolean = false,
    val errorMessage: UserFacingError? = null,
    val usageErrorMessage: UserFacingError? = null,
    val resetMessage: String? = null,
    val resetErrorMessage: UserFacingError? = null,
)

class RateLimitsViewModel(
    private val repository: CodexRepository,
) : ViewModel() {
    private val mutableState = MutableStateFlow<Map<String, RateLimitsUiState>>(emptyMap())
    private val refreshJobs = mutableMapOf<String, Job>()
    private val resetJobs = mutableMapOf<String, Job>()
    private val refreshGenerations = mutableMapOf<String, Long>()
    private val observedRevisions = mutableMapOf<String, Long>()

    val state: StateFlow<Map<String, RateLimitsUiState>> = mutableState

    init {
        viewModelScope.launch {
            repository.rateLimitRevisions.collect { revisions ->
                revisions.forEach { (serverId, revision) ->
                    val previous = observedRevisions.put(serverId, revision) ?: 0L
                    if (revision > previous && mutableState.value.containsKey(serverId)) {
                        refresh(serverId)
                    }
                }
            }
        }
    }

    fun refresh(serverId: String) {
        refreshJobs.remove(serverId)?.cancel()
        val generation = (refreshGenerations[serverId] ?: 0L) + 1L
        refreshGenerations[serverId] = generation
        mutableState.update { current ->
            current + (serverId to current.getOrDefault(serverId, RateLimitsUiState()).copy(
                isRefreshing = true,
                errorMessage = null,
                usageErrorMessage = null,
                resetMessage = null,
                resetErrorMessage = null,
            ))
        }
        refreshJobs[serverId] = viewModelScope.launch {
            val rateLimitsResult = async { runSuspendCatching { repository.rateLimits(serverId) } }
            val usageResult = async { runSuspendCatching { repository.accountUsage(serverId) } }
            val rateLimits = rateLimitsResult.await()
            val usage = usageResult.await()
            if (refreshGenerations[serverId] == generation) {
                mutableState.update { current ->
                    val previous = current.getOrDefault(serverId, RateLimitsUiState())
                    current + (serverId to previous.copy(
                        rateLimits = rateLimits.getOrElse { previous.rateLimits },
                        usage = usage.getOrElse { previous.usage },
                        updatedAt = if (rateLimits.isSuccess) Instant.now().epochSecond else previous.updatedAt,
                        isRefreshing = false,
                        errorMessage = rateLimits.exceptionOrNull()?.toUserFacingError(appText(R.string.label_cannot_refresh_limits)),
                        usageErrorMessage = usage.exceptionOrNull()?.toUserFacingError(appText(R.string.label_cannot_refresh_token_usage)),
                    ))
                }
            }
            if (refreshGenerations[serverId] == generation) refreshJobs.remove(serverId)
        }
    }

    fun consumeRateLimitReset(serverId: String, creditId: String?) {
        if (resetJobs[serverId]?.isActive == true) return
        mutableState.update { current ->
            current + (serverId to current.getOrDefault(serverId, RateLimitsUiState()).copy(
                isResetting = true,
                resetMessage = null,
                resetErrorMessage = null,
            ))
        }
        resetJobs[serverId] = viewModelScope.launch {
            runSuspendCatching { repository.consumeRateLimitReset(serverId, creditId) }
                .onSuccess { result ->
                    refresh(serverId)
                    mutableState.update { current ->
                        current + (serverId to current.getOrDefault(serverId, RateLimitsUiState()).copy(
                            resetMessage = result.message,
                        ))
                    }
                }
                .onFailure { error ->
                    mutableState.update { current ->
                        current + (serverId to current.getOrDefault(serverId, RateLimitsUiState()).copy(
                            resetErrorMessage = error.toUserFacingError(appText(R.string.label_could_not_reset_limit)),
                        ))
                    }
                }
            mutableState.update { current ->
                current + (serverId to current.getOrDefault(serverId, RateLimitsUiState()).copy(
                    isResetting = false,
                ))
            }
            resetJobs.remove(serverId)
        }
    }

    override fun onCleared() {
        refreshJobs.values.forEach(Job::cancel)
        resetJobs.values.forEach(Job::cancel)
    }

    companion object {
        fun factory(repository: CodexRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { RateLimitsViewModel(repository) }
        }
    }
}
