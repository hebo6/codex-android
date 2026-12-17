@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.hub

import com.hebo.codex.appText

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hebo.codex.R
import com.hebo.codex.domain.AccountOverview
import com.hebo.codex.domain.AccountRateLimit
import com.hebo.codex.domain.AccountRateLimits
import com.hebo.codex.domain.AccountUsage
import com.hebo.codex.domain.LoginChallenge
import com.hebo.codex.domain.RateLimitWindow
import com.hebo.codex.domain.RateLimitResetCredit
import com.hebo.codex.domain.RateLimitResetCredits
import com.hebo.codex.domain.RateLimitResetCreditStatus
import com.hebo.codex.domain.ServerConfiguration
import com.hebo.codex.domain.SpendControlLimit
import com.hebo.codex.ui.components.DAILY_TOKEN_USAGE_DAY_COUNT
import com.hebo.codex.ui.components.DailyTokenUsageChart
import com.hebo.codex.ui.components.RemainingLinearProgressIndicator
import com.hebo.codex.ui.components.relativeTime
import com.hebo.codex.ui.displayLabelRes
import com.hebo.codex.ui.formatCompactCount
import com.hebo.codex.ui.formatCount
import com.hebo.codex.ui.formatDateTime
import com.hebo.codex.ui.formatDurationSeconds
import com.hebo.codex.ui.formatPercent

@Composable
fun AccountContent(
    account: AccountOverview,
    loginChallenge: LoginChallenge?,
    pendingActions: Set<String>,
    onApiKeyLogin: () -> Unit,
    onChatGptLogin: () -> Unit,
    onDeviceLogin: () -> Unit,
    onCancelLogin: () -> Unit,
    onLogout: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onResetLimit: () -> Unit,
    onNudge: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val loginPending = ServerHubViewModel.ACCOUNT_LOGIN_ACTION_KEY in pendingActions ||
        ServerHubViewModel.DEVICE_LOGIN_ACTION_KEY in pendingActions
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("account-summary") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(40.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (account.signedIn) account.email ?: appText(R.string.label_signed_in) else appText(R.string.label_signed_out),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                listOfNotNull(
                                    account.type?.let { stringResource(it.displayLabelRes) },
                                    account.planType?.let { stringResource(it.displayLabelRes) },
                                ).joinToString(" · ").ifBlank {
                                    if (account.signedIn) appText(R.string.label_codex_account) else appText(R.string.label_sign_in_to_see_your_plan_and_limits)
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        StatusBadge(
                            if (account.signedIn) appText(R.string.label_signed_in) else appText(R.string.label_signed_out),
                            if (account.signedIn) StatusTone.POSITIVE else StatusTone.NEUTRAL,
                        )
                    }
                    if (account.signedIn) {
                        OutlinedButton(
                            onClick = onLogout,
                            enabled = ServerHubViewModel.ACCOUNT_LOGOUT_ACTION_KEY !in pendingActions,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.label_sign_out))
                        }
                    } else {
                        Button(onClick = onChatGptLogin, enabled = !loginPending, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.label_sign_in_with_chatgpt))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onDeviceLogin, enabled = !loginPending, modifier = Modifier.weight(1f)) {
                                Text(stringResource(R.string.label_device_code))
                            }
                            OutlinedButton(onClick = onApiKeyLogin, enabled = !loginPending, modifier = Modifier.weight(1f)) {
                                Text("API Key")
                            }
                        }
                    }
                }
            }
        }
        loginChallenge?.let { challenge ->
            item("login-challenge") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(stringResource(R.string.label_finish_sign_in), style = MaterialTheme.typography.titleMedium)
                        challenge.userCode?.let { Text(stringResource(R.string.format_device_code, it), style = MaterialTheme.typography.titleLarge) }
                        challenge.url?.let { url ->
                            Button(onClick = { onOpenUrl(url) }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.label_open_sign_in_page))
                            }
                        }
                        if (challenge.loginId != null) {
                            TextButton(
                                onClick = onCancelLogin,
                                enabled = ServerHubViewModel.CANCEL_LOGIN_ACTION_KEY !in pendingActions,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.label_cancel_sign_in))
                            }
                        }
                    }
                }
            }
        }
        account.workspaceMessages.forEach { message ->
            item("message:${message.id}") {
                Card {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(message.type.displayLabelRes), style = MaterialTheme.typography.labelMedium)
                        Text(message.body)
                        message.createdAt?.let {
                            Text(
                                relativeTime(it),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        account.rateLimits?.let { rateLimits ->
            item("rate-limits") { AccountRateLimitsCard(rateLimits) }
        }
        account.usage?.let { usage ->
            item("usage") { AccountUsageCard(usage) }
        }
        if (account.signedIn) {
            item("credit-actions") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.label_usage_actions), style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onResetLimit,
                            enabled = ServerHubViewModel.RATE_LIMIT_ACTION_KEY !in pendingActions,
                        ) {
                            Text(stringResource(R.string.label_use_limit_reset))
                        }
                        OutlinedButton(
                            onClick = onNudge,
                            enabled = ServerHubViewModel.CREDITS_NUDGE_ACTION_KEY !in pendingActions,
                        ) {
                            Text(stringResource(R.string.label_request_credits))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountRateLimitsCard(rateLimits: AccountRateLimits) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.label_credits), style = MaterialTheme.typography.titleMedium)
            rateLimits.limits.forEachIndexed { index, limit ->
                if (index > 0) HorizontalDivider()
                AccountRateLimitView(limit)
            }
            rateLimits.resetCredits?.let { resetCredits ->
                HorizontalDivider()
                RateLimitResetCreditsView(resetCredits)
            }
        }
    }
}

@Composable
private fun AccountRateLimitView(limit: AccountRateLimit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(limit.readableName(), style = MaterialTheme.typography.labelLarge)
        limit.planType?.let { MetricValue(appText(R.string.label_plan_alt), stringResource(it.displayLabelRes)) }
        limit.reachedType?.let { reachedType ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.label_current_status), style = MaterialTheme.typography.bodySmall)
                Text(
                    stringResource(reachedType.displayLabelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
        limit.primary?.let { RateLimitWindowView(appText(R.string.label_primary_limit), it) }
        limit.secondary?.let { RateLimitWindowView(appText(R.string.label_additional_limit), it) }
        limit.individualLimit?.let { individualLimit -> SpendControlLimitView(individualLimit) }
        limit.credits?.let { credits ->
            val value = when {
                credits.unlimited -> appText(R.string.label_unlimited)
                credits.hasCredits -> credits.balance ?: appText(R.string.label_available)
                else -> appText(R.string.label_no_credits_left)
            }
            MetricValue(appText(R.string.label_extra_credits), value)
        }
    }
}

@Composable
private fun SpendControlLimitView(limit: SpendControlLimit) {
    val remainingPercent = limit.remainingPercent.coerceIn(0.0, 100.0)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.label_monthly_spending_limit), style = MaterialTheme.typography.bodySmall)
        MetricValue(appText(R.string.label_monthly_limit), limit.limit)
        MetricValue(appText(R.string.label_used), limit.used)
        MetricValue(appText(R.string.label_remaining), formatPercent(remainingPercent))
        RemainingLinearProgressIndicator(
            remainingRatio = (remainingPercent / 100.0).toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            appText(R.string.format_resets, formatDateTime(limit.resetsAt)),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun RateLimitResetCreditsView(resetCredits: RateLimitResetCredits) {
    val credits = resetCredits.credits
    val hasDetails = !credits.isNullOrEmpty()
    var detailsExpanded by rememberSaveable { mutableStateOf(false) }
    val headerModifier = if (hasDetails) {
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button) { detailsExpanded = !detailsExpanded }
    } else {
        Modifier.fillMaxWidth()
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = headerModifier,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.label_usage_resets), modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            Text(
                appText(R.string.format_available, formatCount(resetCredits.availableCount)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (hasDetails) {
                Icon(
                    if (detailsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (detailsExpanded) appText(R.string.label_hide_reset_details) else appText(R.string.label_show_reset_details),
                )
            }
        }
        if (credits == null) {
            Text(
                appText(R.string.label_only_the_available_count_is_provided),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            if (credits.isEmpty()) {
                Text(
                    if (resetCredits.availableCount == 0L) appText(R.string.label_no_resets_available) else appText(R.string.label_no_reset_details),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (detailsExpanded) {
                HorizontalDivider()
                credits.forEachIndexed { index, credit ->
                    if (index > 0) HorizontalDivider()
                    RateLimitResetCreditView(credit)
                }
            }
        }
    }
}

@Composable
private fun RateLimitResetCreditView(credit: RateLimitResetCredit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                credit.title ?: stringResource(credit.type.displayLabelRes),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
            )
            StatusBadge(
                stringResource(credit.status.displayLabelRes),
                if (credit.status == RateLimitResetCreditStatus.AVAILABLE) StatusTone.POSITIVE else StatusTone.NEUTRAL,
            )
        }
        credit.description?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        MetricValue(appText(R.string.label_applicable_limit), stringResource(credit.type.displayLabelRes))
        MetricValue(appText(R.string.label_granted), formatDateTime(credit.grantedAt))
        MetricValue(appText(R.string.label_expires), credit.expiresAt?.let(::formatDateTime) ?: appText(R.string.label_no_expiry))
    }
}

@Composable
private fun RateLimitWindowView(label: String, window: RateLimitWindow) {
    val duration = window.windowDurationMinutes?.let { formatDurationSeconds(it * 60) }
    val reset = window.resetsAt?.let(::formatDateTime)
    val remainingPercent = (100.0 - window.usedPercent).coerceIn(0.0, 100.0)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                listOfNotNull(label, duration).joinToString(" · "),
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(stringResource(R.string.format_left_alt, formatPercent(remainingPercent)), style = MaterialTheme.typography.labelMedium)
        }
        RemainingLinearProgressIndicator(
            remainingRatio = (remainingPercent / 100.0).toFloat(),
            modifier = Modifier.fillMaxWidth(),
        )
        reset?.let {
            Text(stringResource(R.string.format_resets, it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AccountUsageCard(usage: AccountUsage) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.label_usage_overview), style = MaterialTheme.typography.titleMedium)
            usage.lifetimeTokens?.let { MetricValue(appText(R.string.label_total_tokens), formatCompactCount(it)) }
            usage.peakDailyTokens?.let { MetricValue(appText(R.string.label_peak_daily_tokens), formatCompactCount(it)) }
            usage.longestRunningTurnSeconds?.let { MetricValue(appText(R.string.label_longest_task), formatDurationSeconds(it)) }
            usage.currentStreakDays?.let { MetricValue(appText(R.string.label_current_streak), appText(R.string.format_d, it)) }
            usage.longestStreakDays?.let { MetricValue(appText(R.string.label_longest_streak), appText(R.string.format_d, it)) }
            HorizontalDivider()
            val buckets = usage.dailyBuckets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.label_daily_token_usage), style = MaterialTheme.typography.labelLarge)
                if (!buckets.isNullOrEmpty()) {
                    Text(
                        appText(R.string.format_last_days, DAILY_TOKEN_USAGE_DAY_COUNT),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (buckets == null) {
                Text(
                    appText(R.string.label_no_daily_details_provided),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (buckets.isEmpty()) {
                    Text(
                        appText(R.string.label_no_daily_usage_recorded),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    DailyTokenUsageChart(buckets)
                }
            }
        }
    }
}

private fun AccountRateLimit.readableName(): String {
    val value = name?.takeIf(String::isNotBlank) ?: id?.takeIf(String::isNotBlank) ?: return "Codex"
    return value.split('_', '-').filter(String::isNotBlank).joinToString(" ") { part ->
        when (part.lowercase()) {
            "codex" -> "Codex"
            "other" -> appText(R.string.label_other)
            else -> part.replaceFirstChar { it.titlecase() }
        }
    }
}

@Composable
private fun MetricValue(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun ConfigurationContent(
    configuration: ServerConfiguration,
    projectScoped: Boolean,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("config-warning") {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Code, contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(if (projectScoped) appText(R.string.label_project_configuration) else appText(R.string.label_developer_options), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (projectScoped) {
                                appText(R.string.label_effective_project_settings_requirements_and_sources)
                            } else {
                                appText(R.string.label_effective_settings_requirements_and_sources_changes_update_the_server)
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        item("effective-config") { ExpandableJsonSection(appText(R.string.label_effective_configuration), configuration.configJson) }
        configuration.requirementsJson?.let { json ->
            item("requirements") { ExpandableJsonSection(appText(R.string.label_requirements), json) }
        }
        configuration.layersJson?.let { json ->
            item("layers") { ExpandableJsonSection(appText(R.string.label_configuration_layers), json) }
        }
    }
}

@Composable
fun ExpandableJsonSection(title: String, json: String) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            ListItem(
                onClick = { expanded = !expanded },
                supportingContent = {
                    Text(
                        stringResource(
                            if (expanded) R.string.common_hide_technical_details
                            else R.string.common_show_technical_details,
                        ),
                    )
                },
                leadingContent = { Icon(Icons.Rounded.Code, contentDescription = null) },
            ) {
                Text(title)
            }
            if (expanded) {
                HorizontalDivider()
                Box(Modifier.padding(12.dp)) { JsonBlock(json) }
            }
        }
    }
}
