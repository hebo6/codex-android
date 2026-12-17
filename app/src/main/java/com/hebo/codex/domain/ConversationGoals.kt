package com.hebo.codex.domain

import com.hebo.codex.R
import com.hebo.codex.appText

import java.util.UUID

internal const val MAX_NOTICES = 20

internal fun ConversationState.withGoal(goal: ThreadGoal?, announce: Boolean): ConversationState = copy(
    goal = goal,
    goalLoaded = true,
    notices = when {
        !announce -> notices
        goal == null && this.goal == null -> notices
        goal == null -> notices.appendGoalNotice(appText(R.string.label_persistent_goal_cleared))
        this.goal != null && this.goal.objective == goal.objective &&
            this.goal.status == goal.status && this.goal.tokenBudget == goal.tokenBudget -> notices
        goal.status == ThreadGoalStatus.COMPLETE -> notices.appendGoalNotice(appText(R.string.label_goal_completed))
        this.goal == null -> notices.appendGoalNotice(appText(R.string.format_goal_set, goal.objective))
        else -> notices.appendGoalNotice(appText(R.string.format_goal_updated, goal.objective))
    },
)

private fun List<ConversationNotice>.appendGoalNotice(message: String): List<ConversationNotice> =
    (this + ConversationNotice(UUID.randomUUID().toString(), message)).takeLast(MAX_NOTICES)
