package com.hebo.codex.ui.components

import com.hebo.codex.R
import com.hebo.codex.appText

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

fun relativeTime(
    epochSeconds: Long,
    now: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val instant = Instant.ofEpochSecond(epochSeconds)
    val seconds = (now.epochSecond - instant.epochSecond).coerceAtLeast(0)
    val date = instant.atZone(zoneId).toLocalDate()
    val today = now.atZone(zoneId).toLocalDate()
    return when {
        seconds < 60 -> appText(R.string.label_just_now)
        seconds < 3_600 -> appText(R.string.format_min_ago, seconds / 60)
        date == today -> appText(R.string.format_h_ago, seconds / 3_600)
        date == today.minusDays(1) -> appText(R.string.label_yesterday)
        else -> DateTimeFormatter.ofPattern(appText(R.string.label_mmm_d)).withZone(zoneId).format(instant)
    }
}
