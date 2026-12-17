package com.hebo.codex.ui

import com.hebo.codex.appText

import com.hebo.codex.R
import com.hebo.codex.domain.AccountPlan
import com.hebo.codex.domain.AccountType
import com.hebo.codex.domain.ApprovalPolicy
import com.hebo.codex.domain.ApprovalReviewer
import com.hebo.codex.domain.Personality
import com.hebo.codex.domain.RateLimitReachedType
import com.hebo.codex.domain.RateLimitResetCreditStatus
import com.hebo.codex.domain.RateLimitResetType
import com.hebo.codex.domain.ReasoningSummary
import com.hebo.codex.domain.SandboxMode
import com.hebo.codex.domain.ThreadGoalStatus
import com.hebo.codex.domain.WorkspaceMessageType
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val SandboxMode.displayLabelRes: Int
    get() = when (this) {
        SandboxMode.READ_ONLY -> R.string.sandbox_read_only
        SandboxMode.WORKSPACE_WRITE -> R.string.sandbox_workspace_write
        SandboxMode.DANGER_FULL_ACCESS -> R.string.sandbox_full_access
    }

val SandboxMode.displayDescriptionRes: Int
    get() = when (this) {
        SandboxMode.READ_ONLY -> R.string.sandbox_read_only_description
        SandboxMode.WORKSPACE_WRITE -> R.string.sandbox_workspace_write_description
        SandboxMode.DANGER_FULL_ACCESS -> R.string.sandbox_full_access_description
    }

val ApprovalPolicy.displayLabelRes: Int
    get() = when (this) {
        ApprovalPolicy.UNTRUSTED -> R.string.approval_untrusted
        ApprovalPolicy.ON_REQUEST -> R.string.approval_on_request
        ApprovalPolicy.NEVER -> R.string.approval_never
    }

val ApprovalPolicy.displayDescriptionRes: Int
    get() = when (this) {
        ApprovalPolicy.UNTRUSTED -> R.string.approval_untrusted_description
        ApprovalPolicy.ON_REQUEST -> R.string.approval_on_request_description
        ApprovalPolicy.NEVER -> R.string.approval_never_description
    }

val ApprovalReviewer.displayLabelRes: Int
    get() = when (this) {
        ApprovalReviewer.USER -> R.string.approval_reviewer_user
        ApprovalReviewer.AUTO_REVIEW -> R.string.approval_reviewer_auto
    }

val ApprovalReviewer.displayDescriptionRes: Int
    get() = when (this) {
        ApprovalReviewer.USER -> R.string.approval_reviewer_user_description
        ApprovalReviewer.AUTO_REVIEW -> R.string.approval_reviewer_auto_description
    }

val Personality.displayLabelRes: Int
    get() = when (this) {
        Personality.NONE -> R.string.personality_default
        Personality.FRIENDLY -> R.string.personality_friendly
        Personality.PRAGMATIC -> R.string.personality_pragmatic
    }

val ReasoningSummary.displayLabelRes: Int
    get() = when (this) {
        ReasoningSummary.AUTO -> R.string.reasoning_summary_auto
        ReasoningSummary.CONCISE -> R.string.reasoning_summary_concise
        ReasoningSummary.DETAILED -> R.string.reasoning_summary_detailed
        ReasoningSummary.NONE -> R.string.reasoning_summary_none
    }

val ThreadGoalStatus.displayLabelRes: Int
    get() = when (this) {
        ThreadGoalStatus.ACTIVE -> R.string.goal_status_active
        ThreadGoalStatus.PAUSED -> R.string.goal_status_paused
        ThreadGoalStatus.BLOCKED -> R.string.goal_status_blocked
        ThreadGoalStatus.USAGE_LIMITED -> R.string.goal_status_usage_limited
        ThreadGoalStatus.BUDGET_LIMITED -> R.string.goal_status_budget_limited
        ThreadGoalStatus.COMPLETE -> R.string.goal_status_complete
    }

val AccountType.displayLabelRes: Int
    get() = when (this) {
        AccountType.API_KEY -> R.string.account_type_api_key
        AccountType.CHATGPT -> R.string.account_type_chatgpt
        AccountType.AMAZON_BEDROCK -> R.string.account_type_amazon_bedrock
    }

val AccountPlan.displayLabelRes: Int
    get() = when (this) {
        AccountPlan.FREE -> R.string.account_plan_free
        AccountPlan.GO -> R.string.account_plan_go
        AccountPlan.PLUS -> R.string.account_plan_plus
        AccountPlan.PRO -> R.string.account_plan_pro
        AccountPlan.PRO_LITE -> R.string.account_plan_pro_lite
        AccountPlan.TEAM -> R.string.account_plan_team
        AccountPlan.SELF_SERVE_BUSINESS_PRO_LITE -> R.string.account_plan_self_serve_business_pro_lite
        AccountPlan.BUSINESS_USAGE_BASED -> R.string.account_plan_business_usage_based
        AccountPlan.BUSINESS -> R.string.account_plan_business
        AccountPlan.ENT26 -> R.string.account_plan_ent26
        AccountPlan.ENTERPRISE_CBP_AUTOMATION -> R.string.account_plan_enterprise_cbp_automation
        AccountPlan.ENTERPRISE_USAGE_BASED -> R.string.account_plan_enterprise_usage_based
        AccountPlan.ENTERPRISE -> R.string.account_plan_enterprise
        AccountPlan.EDUCATION -> R.string.account_plan_education
        AccountPlan.EDUCATION_PLUS -> R.string.account_plan_education_plus
        AccountPlan.EDUCATION_PRO -> R.string.account_plan_education_pro
        AccountPlan.UNKNOWN -> R.string.account_plan_unknown
    }

val RateLimitReachedType.displayLabelRes: Int
    get() = when (this) {
        RateLimitReachedType.RATE_LIMIT_REACHED -> R.string.rate_limit_reached
        RateLimitReachedType.WORKSPACE_OWNER_CREDITS_DEPLETED -> R.string.rate_limit_owner_credits_depleted
        RateLimitReachedType.WORKSPACE_MEMBER_CREDITS_DEPLETED -> R.string.rate_limit_member_credits_depleted
        RateLimitReachedType.WORKSPACE_OWNER_USAGE_LIMIT_REACHED -> R.string.rate_limit_owner_usage_reached
        RateLimitReachedType.WORKSPACE_MEMBER_USAGE_LIMIT_REACHED -> R.string.rate_limit_member_usage_reached
    }

val RateLimitResetType.displayLabelRes: Int
    get() = when (this) {
        RateLimitResetType.CODEX_RATE_LIMITS -> R.string.rate_limit_reset_type_codex
        RateLimitResetType.UNKNOWN -> R.string.rate_limit_reset_type_unknown
    }

val RateLimitResetCreditStatus.displayLabelRes: Int
    get() = when (this) {
        RateLimitResetCreditStatus.AVAILABLE -> R.string.rate_limit_reset_status_available
        RateLimitResetCreditStatus.REDEEMING -> R.string.rate_limit_reset_status_redeeming
        RateLimitResetCreditStatus.REDEEMED -> R.string.rate_limit_reset_status_redeemed
        RateLimitResetCreditStatus.UNKNOWN -> R.string.rate_limit_reset_status_unknown
    }

val WorkspaceMessageType.displayLabelRes: Int
    get() = when (this) {
        WorkspaceMessageType.HEADLINE -> R.string.workspace_message_headline
        WorkspaceMessageType.ANNOUNCEMENT -> R.string.workspace_message_announcement
        WorkspaceMessageType.UNKNOWN -> R.string.workspace_message_unknown
    }

fun formatCount(value: Long): String = NumberFormat.getIntegerInstance(Locale.getDefault()).format(value)

private data class CompactCountUnit(
    val divisor: Double,
    val suffix: String,
)

private val compactCountUnits = listOf(
    CompactCountUnit(1_000.0, "K"),
    CompactCountUnit(1_000_000.0, "M"),
    CompactCountUnit(1_000_000_000.0, "B"),
    CompactCountUnit(1_000_000_000_000.0, "T"),
)

fun formatCompactCount(value: Long): String {
    val safeValue = value.coerceAtLeast(0)
    if (safeValue < 1_000) return safeValue.toString()

    var unitIndex = compactCountUnits.indexOfLast { safeValue >= it.divisor }
    var unit = compactCountUnits[unitIndex]
    var formatted = formatCompactDecimal(safeValue / unit.divisor)
    if (formatted == "1000" && unitIndex < compactCountUnits.lastIndex) {
        unit = compactCountUnits[++unitIndex]
        formatted = formatCompactDecimal(safeValue / unit.divisor)
    }

    return "$formatted${unit.suffix}"
}

private fun formatCompactDecimal(value: Double): String {
    val decimalPlaces = when {
        value < 10 -> 2
        value < 100 -> 1
        else -> 0
    }
    var formatted = String.format(Locale.ROOT, "%.${decimalPlaces}f", value)
    if ('.' in formatted) formatted = formatted.trimEnd('0').trimEnd('.')
    return formatted
}

fun formatDurationSeconds(seconds: Long): String {
    val safeSeconds = seconds.coerceAtLeast(0)
    val days = safeSeconds / 86_400
    val hours = safeSeconds % 86_400 / 3_600
    val minutes = safeSeconds % 3_600 / 60
    val remainingSeconds = safeSeconds % 60
    return when {
        days > 0 -> if (hours > 0) appText(R.string.format_d_h, days, hours) else appText(R.string.format_d, days)
        hours > 0 -> if (minutes > 0) appText(R.string.format_h_m, hours, minutes) else appText(R.string.format_h, hours)
        minutes > 0 -> if (remainingSeconds > 0) appText(R.string.format_m_s, minutes, remainingSeconds) else appText(R.string.format_min, minutes)
        else -> appText(R.string.format_s, remainingSeconds)
    }
}

fun formatPercent(value: Double): String = if (value % 1.0 == 0.0) {
    "${value.toInt()}%"
} else {
    String.format(Locale.getDefault(), "%.1f%%", value)
}

fun formatDateTime(epochSeconds: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
    DateTimeFormatter.ofPattern(appText(R.string.label_mmm_d_hh_mm), Locale.getDefault())
        .withZone(zoneId)
        .format(Instant.ofEpochSecond(epochSeconds))

fun formatDate(date: LocalDate): String =
    DateTimeFormatter.ofPattern(appText(R.string.label_mmm_d_yyyy), Locale.getDefault()).format(date)

fun featureScopeLabel(value: String): String = when (value.lowercase()) {
    "system" -> appText(R.string.label_system)
    "user", "personal" -> appText(R.string.label_personal)
    "project", "repo" -> appText(R.string.label_project)
    "admin", "managed" -> appText(R.string.label_administrator)
    else -> appText(R.string.label_other_scope)
}

fun featureTrustLabel(value: String): String = when (value.lowercase()) {
    "trusted" -> appText(R.string.label_trusted)
    "untrusted" -> appText(R.string.label_untrusted)
    else -> appText(R.string.label_trust_unknown)
}

fun hookEventLabel(value: String): String = when (value) {
    "PreToolUse" -> appText(R.string.label_before_tool_call)
    "PermissionRequest" -> appText(R.string.label_on_permission_request)
    "PostToolUse" -> appText(R.string.label_after_tool_call)
    "PreCompact" -> appText(R.string.label_before_compaction)
    "PostCompact" -> appText(R.string.label_after_compaction)
    "SessionStart" -> appText(R.string.label_at_session_start)
    "UserPromptSubmit" -> appText(R.string.label_on_user_submission)
    "SubagentStart" -> appText(R.string.label_at_subagent_start)
    "SubagentStop" -> appText(R.string.label_at_subagent_stop)
    "Stop" -> appText(R.string.label_on_task_stop)
    else -> appText(R.string.label_unknown_event)
}

fun mcpAuthStatusLabel(value: String): String = when (value) {
    "notLoggedIn" -> appText(R.string.label_sign_in_required)
    "bearerToken" -> appText(R.string.label_token_authentication)
    "oAuth" -> appText(R.string.label_oauth_authorized)
    "unsupported" -> appText(R.string.label_no_authentication_required)
    else -> appText(R.string.label_authentication_unknown)
}

fun pluginDiscoverabilityLabel(value: String): String = when (value) {
    "LISTED" -> appText(R.string.label_public)
    "UNLISTED" -> appText(R.string.label_anyone_with_the_link)
    "PRIVATE" -> appText(R.string.label_selected_members_only)
    else -> appText(R.string.label_visibility_unknown)
}
