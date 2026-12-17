package com.hebo.codex.data.remote

import com.hebo.codex.R
import com.hebo.codex.appText

import com.hebo.codex.domain.ConversationItem

internal fun ConversationItem.Reasoning.appendSummaryDelta(
    summaryIndex: Int,
    delta: String,
): ConversationItem.Reasoning = copy(
    summaryParts = summaryParts.appendIndexedDelta(summaryIndex, delta, "summaryIndex"),
)

internal fun ConversationItem.Reasoning.addSummaryPart(
    summaryIndex: Int,
): ConversationItem.Reasoning = copy(
    summaryParts = summaryParts.ensureIndexedPart(summaryIndex, "summaryIndex"),
)

internal fun ConversationItem.Reasoning.appendRawContentDelta(
    contentIndex: Int,
    delta: String,
): ConversationItem.Reasoning = copy(
    rawContentParts = rawContentParts.appendIndexedDelta(contentIndex, delta, "contentIndex"),
)

private fun List<String>.appendIndexedDelta(
    index: Int,
    delta: String,
    fieldName: String,
): List<String> = when {
    index < 0 -> throw ProtocolException(appText(R.string.format_expected_a_nonnegative_value_for, fieldName))
    index < size -> toMutableList().apply { this[index] += delta }
    index == size -> this + delta
    else -> throw ProtocolException(appText(R.string.format_missing_segment_for, fieldName))
}

private fun List<String>.ensureIndexedPart(index: Int, fieldName: String): List<String> = when {
    index < 0 -> throw ProtocolException(appText(R.string.format_expected_a_nonnegative_value_for, fieldName))
    index < size -> this
    index == size -> this + ""
    else -> throw ProtocolException(appText(R.string.format_missing_segment_for, fieldName))
}
