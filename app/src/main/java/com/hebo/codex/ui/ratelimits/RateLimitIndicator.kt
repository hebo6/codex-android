@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.ratelimits

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hebo.codex.domain.AccountRateLimit
import com.hebo.codex.domain.AccountRateLimits
import com.hebo.codex.domain.RateLimitResetCredit
import com.hebo.codex.domain.RateLimitResetCredits
import com.hebo.codex.domain.RateLimitResetCreditStatus
import com.hebo.codex.domain.RateLimitWindow
import com.hebo.codex.ui.components.AnchoredDetailsPopup
import com.hebo.codex.ui.components.CompactDailyTokenUsageChart
import com.hebo.codex.ui.components.DAILY_TOKEN_USAGE_DAY_COUNT
import com.hebo.codex.ui.components.RemainingLinearProgressIndicator
import com.hebo.codex.ui.components.relativeTime
import com.hebo.codex.ui.formatDateTime
import com.hebo.codex.ui.formatCount
import com.hebo.codex.ui.formatPercent
import com.hebo.codex.ui.theme.statusColors
import kotlinx.coroutines.delay
import java.time.Instant
import kotlin.math.abs
import kotlin.math.roundToInt

private val IndicatorTouchSize = 48.dp
private val IndicatorVisualSize = 36.dp
private val RingStrokeWidth = 3.dp
private val DetailsPopupWidth = 300.dp
private const val FiveHourWindowMinutes = 5L * 60L
private const val WeeklyWindowMinutes = 7L * 24L * 60L
private const val MonthlyWindowMinutes = 30L * 24L * 60L
private const val WindowDurationTolerance = 0.05
private const val WarningRemainingPercent = 25.0
private const val CriticalRemainingPercent = 10.0
private const val StaleAfterSeconds = 15L * 60L

internal data class PresentedRateLimitWindow(
    val window: RateLimitWindow,
    val label: String,
    val indicatorLabel: String?,
)

internal data class CodexRateLimitWindows(
    val limit: AccountRateLimit,
    val featured: PresentedRateLimitWindow,
    val all: List<PresentedRateLimitWindow>,
)

internal enum class RateLimitEmphasis {
    NORMAL,
    WARNING,
    CRITICAL,
}

private data class RateLimitResetTarget(
    val creditId: String?,
    val title: String,
)

@Composable
fun RateLimitIndicator(
    state: RateLimitsUiState,
    onRefresh: () -> Unit,
    onConsumeResetCredit: (String?) -> Unit,
) {
    val windows = state.rateLimits?.codexWindows() ?: return
    var showDetails by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<RateLimitResetTarget?>(null) }
    val featured = windows.featured
    val featuredRemaining = featured.window.remainingPercent()
    val featuredColor = rateLimitWindowColor(featured)
    val description = appText(R.string.format_remaining, featured.label, formatPercent(featuredRemaining))

    Box {
        IconButton(
            onClick = { showDetails = true },
            modifier = Modifier
                .size(IndicatorTouchSize)
                .semantics { contentDescription = description },
        ) {
            RateLimitRing(
                remaining = featuredRemaining,
                color = featuredColor,
                indicatorLabel = featured.indicatorLabel,
            )
        }

        if (showDetails) {
            RateLimitDetailsPopup(
                state = state,
                windows = windows,
                onRefresh = onRefresh,
                onRequestReset = { resetTarget = it },
                onDismiss = { showDetails = false },
            )
        }
        resetTarget?.let { target ->
            AlertDialog(
                onDismissRequest = { resetTarget = null },
                title = { Text(stringResource(R.string.label_reset_usage_limit)) },
                text = { Text(stringResource(R.string.format_use_to_reset_your_codex_limit, target.title)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            resetTarget = null
                            onConsumeResetCredit(target.creditId)
                        },
                    ) {
                        Text(stringResource(R.string.label_confirm_alt))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { resetTarget = null }) {
                        Text(stringResource(R.string.label_cancel))
                    }
                },
            )
        }
    }
}

@Composable
private fun RateLimitRing(
    remaining: Double,
    color: Color,
    indicatorLabel: String?,
) {
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    Box(
        modifier = Modifier.size(IndicatorVisualSize),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(IndicatorVisualSize)) {
            val strokeWidth = RingStrokeWidth.toPx()
            val outerInset = strokeWidth / 2f
            drawRing(
                progress = remaining / 100.0,
                color = color,
                trackColor = trackColor,
                inset = outerInset,
                strokeWidth = strokeWidth,
            )
        }
        if (indicatorLabel == null) {
            Text(
                text = remaining.roundToInt().toString(),
                modifier = Modifier.clearAndSetSemantics {},
                color = color,
                fontSize = 10.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        } else {
            Column(
                modifier = Modifier.clearAndSetSemantics {},
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = remaining.roundToInt().toString(),
                    color = color,
                    fontSize = 10.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = indicatorLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 8.sp,
                    lineHeight = 8.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRing(
    progress: Double,
    color: Color,
    trackColor: Color,
    inset: Float,
    strokeWidth: Float,
) {
    val diameter = (size.minDimension - inset * 2f).coerceAtLeast(0f)
    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
    val ringSize = Size(diameter, diameter)
    val style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
    drawArc(trackColor, -90f, 360f, false, topLeft, ringSize, style = style)
    drawArc(
        color = color,
        startAngle = -90f,
        sweepAngle = (progress.coerceIn(0.0, 1.0) * 360.0).toFloat(),
        useCenter = false,
        topLeft = topLeft,
        size = ringSize,
        style = style,
    )
}

@Composable
private fun RateLimitDetailsPopup(
    state: RateLimitsUiState,
    windows: CodexRateLimitWindows,
    onRefresh: () -> Unit,
    onRequestReset: (RateLimitResetTarget) -> Unit,
    onDismiss: () -> Unit,
) {
    var nowEpochSeconds by remember { mutableLongStateOf(Instant.now().epochSecond) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            nowEpochSeconds = Instant.now().epochSecond
        }
    }

    AnchoredDetailsPopup(
        onDismissRequest = onDismiss,
        modifier = Modifier.width(DetailsPopupWidth),
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            windows.all.forEachIndexed { index, presented ->
                if (index > 0) HorizontalDivider()
                RateLimitWindowDetails(
                    label = presented.label,
                    window = presented.window,
                    color = rateLimitWindowColor(presented),
                    nowEpochSeconds = nowEpochSeconds,
                )
            }
            HorizontalDivider()
            TokenUsageDetails(state)
            state.rateLimits?.resetCredits?.let { resetCredits ->
                HorizontalDivider()
                RateLimitResetDetails(
                    resetCredits = resetCredits,
                    state = state,
                    onRequestReset = onRequestReset,
                )
            }
            state.errorMessage?.let { error ->
                Text(
                    text = appText(R.string.format_could_not_refresh_usage, error.summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            state.updatedAt?.let { updatedAt ->
                val isStale = nowEpochSeconds - updatedAt >= StaleAfterSeconds
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isStale) {
                            appText(R.string.format_possibly_outdated_updated, relativeTime(updatedAt, Instant.ofEpochSecond(nowEpochSeconds)))
                        } else {
                            appText(R.string.format_updated, relativeTime(updatedAt, Instant.ofEpochSecond(nowEpochSeconds)))
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isStale) MaterialTheme.statusColors.warning
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(onClick = onRefresh, enabled = !state.isRefreshing) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.label_refresh_limits_and_token_usage))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RateLimitWindowDetails(
    label: String,
    window: RateLimitWindow,
    color: Color,
    nowEpochSeconds: Long,
) {
    val remaining = window.remainingPercent()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(color, CircleShape))
            Text(label, modifier = Modifier.padding(start = 8.dp), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.format_left, formatPercent(remaining)), style = MaterialTheme.typography.labelLarge)
        }
        RemainingLinearProgressIndicator(
            remainingRatio = (remaining / 100.0).toFloat(),
            modifier = Modifier.fillMaxWidth(),
            color = color,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
        )
        Text(
            text = window.resetsAt?.let { resetAt ->
                "${resetCountdownLabel(resetAt, nowEpochSeconds)} · ${formatDateTime(resetAt)}"
            } ?: appText(R.string.label_no_reset_time_provided),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TokenUsageDetails(state: RateLimitsUiState) {
    val buckets = state.usage?.dailyBuckets
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.label_token_usage_history), style = MaterialTheme.typography.labelLarge)
            Text(
                appText(R.string.format_last_days, DAILY_TOKEN_USAGE_DAY_COUNT),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            buckets == null && state.isRefreshing -> Text(
                appText(R.string.label_loading_daily_usage),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            buckets == null -> Text(
                appText(R.string.label_no_daily_details_provided),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            buckets.isEmpty() -> Text(
                appText(R.string.label_no_daily_usage_recorded),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            else -> CompactDailyTokenUsageChart(buckets)
        }
        state.usageErrorMessage?.let { error ->
            Text(
                text = appText(R.string.format_cannot_refresh_tokens, error.summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun RateLimitResetDetails(
    resetCredits: RateLimitResetCredits,
    state: RateLimitsUiState,
    onRequestReset: (RateLimitResetTarget) -> Unit,
) {
    var detailsExpanded by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.label_limit_resets), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(
                appText(R.string.format_available, formatCount(resetCredits.availableCount)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Icon(
                if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (detailsExpanded) appText(R.string.label_hide_reset_details_alt) else appText(R.string.label_show_reset_details_alt),
            )
        }

        if (detailsExpanded) {
            val credits = resetCredits.credits
            when {
                credits == null -> {
                    Text(
                        appText(R.string.label_only_the_count_is_available_the_server_selects_a),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (resetCredits.availableCount > 0L) {
                        ResetCreditButton(
                            enabled = !state.isResetting,
                            isResetting = state.isResetting,
                            onClick = {
                                onRequestReset(RateLimitResetTarget(null, appText(R.string.label_one_available_reset)))
                            },
                        )
                    }
                }

                credits.isEmpty() -> Text(
                    appText(R.string.label_no_resets_available_alt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                else -> credits.forEachIndexed { index, credit ->
                    if (index > 0) HorizontalDivider()
                    RateLimitResetCreditDetails(
                        credit = credit,
                        isResetting = state.isResetting,
                        onRequestReset = onRequestReset,
                    )
                }
            }
        }

        state.resetMessage?.let { message ->
            Text(
                message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        state.resetErrorMessage?.let { error ->
            Text(
                appText(R.string.format_reset_failed, error.summary),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun RateLimitResetCreditDetails(
    credit: RateLimitResetCredit,
    isResetting: Boolean,
    onRequestReset: (RateLimitResetTarget) -> Unit,
) {
    val title = credit.title ?: appText(R.string.label_available_resets)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                credit.status.resetStatusLabel(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        credit.description?.let { description ->
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            credit.expiresAt?.let { appText(R.string.format_expires, formatDateTime(it)) } ?: appText(R.string.label_no_expiry),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (credit.status == RateLimitResetCreditStatus.AVAILABLE) {
            ResetCreditButton(
                enabled = !isResetting,
                isResetting = isResetting,
                onClick = {
                    onRequestReset(RateLimitResetTarget(credit.id, title))
                },
            )
        }
    }
}

@Composable
private fun ResetCreditButton(
    enabled: Boolean,
    isResetting: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
    ) {
        if (isResetting) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(8.dp))
        }
        Text(if (isResetting) appText(R.string.label_resetting) else appText(R.string.label_use_now))
    }
}

private fun RateLimitResetCreditStatus.resetStatusLabel(): String = when (this) {
    RateLimitResetCreditStatus.AVAILABLE -> appText(R.string.label_available)
    RateLimitResetCreditStatus.REDEEMING -> appText(R.string.label_in_use)
    RateLimitResetCreditStatus.REDEEMED -> appText(R.string.label_used)
    RateLimitResetCreditStatus.UNKNOWN -> appText(R.string.label_unknown_status_alt)
}

internal fun rateLimitEmphasis(remainingPercent: Double): RateLimitEmphasis = when {
    remainingPercent <= CriticalRemainingPercent -> RateLimitEmphasis.CRITICAL
    remainingPercent <= WarningRemainingPercent -> RateLimitEmphasis.WARNING
    else -> RateLimitEmphasis.NORMAL
}

@Composable
private fun rateLimitWindowColor(window: PresentedRateLimitWindow): Color =
    when (rateLimitEmphasis(window.window.remainingPercent())) {
        RateLimitEmphasis.NORMAL -> MaterialTheme.colorScheme.onSurfaceVariant
        RateLimitEmphasis.WARNING -> MaterialTheme.statusColors.warning
        RateLimitEmphasis.CRITICAL -> MaterialTheme.colorScheme.error
    }

internal fun AccountRateLimits.codexWindows(): CodexRateLimitWindows? {
    val limit = limits.singleOrNull { it.id == "codex" } ?: return null
    val windows = listOfNotNull(
        limit.primary?.toPresentedRateLimitWindow(fallbackLabel = appText(R.string.label_primary_limit_alt)),
        limit.secondary?.toPresentedRateLimitWindow(fallbackLabel = appText(R.string.label_secondary_limit)),
    ).sortedBy { it.window.windowDurationMinutes ?: Long.MAX_VALUE }
    return CodexRateLimitWindows(
        limit = limit,
        featured = windows.firstOrNull() ?: return null,
        all = windows,
    )
}

internal fun RateLimitWindow.remainingPercent(): Double =
    (100.0 - usedPercent).coerceIn(0.0, 100.0)

private fun RateLimitWindow.hasDuration(expectedMinutes: Long): Boolean {
    val actualMinutes = windowDurationMinutes ?: return false
    return abs(actualMinutes - expectedMinutes).toDouble() <= expectedMinutes * WindowDurationTolerance
}

private fun RateLimitWindow.toPresentedRateLimitWindow(
    fallbackLabel: String,
): PresentedRateLimitWindow {
    val isWeekly = hasDuration(WeeklyWindowMinutes)
    return PresentedRateLimitWindow(
        window = this,
        label = when {
            hasDuration(FiveHourWindowMinutes) -> appText(R.string.label_5_hours)
            isWeekly -> appText(R.string.label_weekly_limit)
            hasDuration(MonthlyWindowMinutes) -> appText(R.string.label_monthly_limit_alt)
            else -> windowDurationMinutes?.toRateLimitLabel() ?: fallbackLabel
        },
        indicatorLabel = if (isWeekly) appText(R.string.label_week) else null,
    )
}

private fun Long.toRateLimitLabel(): String = when {
    this % (24L * 60L) == 0L -> appText(R.string.format_day_limit, this / (24L * 60L))
    this % 60L == 0L -> appText(R.string.format_hour_limit, this / 60L)
    else -> appText(R.string.format_minute_limit, this)
}

internal fun resetCountdownLabel(resetAt: Long, nowEpochSeconds: Long): String {
    val remainingSeconds = resetAt - nowEpochSeconds
    if (remainingSeconds <= 0L) return appText(R.string.label_waiting_for_usage_update)
    if (remainingSeconds < 60L) return appText(R.string.label_resets_in_under_a_minute)

    val totalMinutes = (remainingSeconds + 59L) / 60L
    val days = totalMinutes / (24L * 60L)
    val hours = totalMinutes % (24L * 60L) / 60L
    val minutes = totalMinutes % 60L
    return when {
        days > 0L -> if (hours > 0L) appText(R.string.format_resets_in_d_h, days, hours) else appText(R.string.format_resets_in_d, days)
        hours > 0L -> if (minutes > 0L) appText(R.string.format_resets_in_h_m, hours, minutes) else appText(R.string.format_resets_in_h, hours)
        else -> appText(R.string.format_resets_in_min, minutes)
    }
}
