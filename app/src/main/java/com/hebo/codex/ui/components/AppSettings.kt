package com.hebo.codex.ui.components

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.scale
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.os.LocaleListCompat
import com.hebo.codex.BuildConfig
import com.hebo.codex.R

@Composable
internal fun AppSettingsDialog(onDismiss: () -> Unit) {
    val chinese = LocalConfiguration.current.locales[0].language == "zh"
    val lightMode = !isSystemInDarkTheme()
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.widthIn(max = 400.dp).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = if (lightMode) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = if (lightMode) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.global_settings),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.label_close))
                    }
                }
                Spacer(Modifier.height(14.dp))
                DisplayOptions(chinese, lightMode)
                Spacer(Modifier.height(24.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    stringResource(R.string.app_name) + "  ·  " +
                        stringResource(R.string.app_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp),
                )
            }
        }
    }
}

@Composable
private fun DisplayOptions(chinese: Boolean, lightMode: Boolean) {
    val context = LocalContext.current
    ChoiceRow(stringResource(R.string.language), "中文", "English", chinese) { useChinese ->
        val tag = if (useChinese) "zh-CN" else "en"
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }
    Spacer(Modifier.height(20.dp))
    ChoiceRow(
        stringResource(R.string.appearance),
        stringResource(R.string.light_mode),
        stringResource(R.string.dark_mode),
        lightMode,
    ) { light ->
        val mode = if (light) AppCompatDelegate.MODE_NIGHT_NO else AppCompatDelegate.MODE_NIGHT_YES
        context.getSharedPreferences("appearance", 0).edit().putInt("mode", mode).apply()
        AppCompatDelegate.setDefaultNightMode(mode)
    }
}

@Composable
private fun ChoiceRow(title: String, first: String, second: String, firstSelected: Boolean, onChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth().selectableGroup()
            .background(colors.surfaceContainer, RoundedCornerShape(16.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        listOf(first, second).forEachIndexed { index, label ->
            val selected = firstSelected == (index == 0)
            val fill = if (selected) colors.primary else colors.surfaceContainer
            val ink = if (selected) colors.onPrimary else colors.onSurfaceVariant
            val scale by animateFloatAsState(
                if (selected) 1f else 0.96f, tween(160), label = "Choice scale",
            )
            Row(
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp)).background(fill)
                    .selectable(selected, role = Role.RadioButton) { if (!selected) onChange(index == 0) }
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Row(Modifier.scale(scale), verticalAlignment = Alignment.CenterVertically) {
                    if (selected) {
                        Icon(Icons.Rounded.Check, null, Modifier.size(16.dp), tint = ink)
                        Spacer(Modifier.width(5.dp))
                    }
                    Text(label, style = MaterialTheme.typography.labelLarge, color = ink)
                }
            }
        }
    }
}
