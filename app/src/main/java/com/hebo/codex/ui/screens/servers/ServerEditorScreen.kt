@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.servers

import com.hebo.codex.appText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hebo.codex.R
import com.hebo.codex.domain.typeLabel
import com.hebo.codex.ui.components.NoticeHostState
import com.hebo.codex.ui.components.NoticeScaffold

@Composable
fun ServerEditorScreen(
    viewModel: ServerEditorViewModel,
    noticeState: NoticeHostState,
    onBack: () -> Unit,
    onManageProxies: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showToken by rememberSaveable { mutableStateOf(false) }
    var proxyMenuExpanded by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.savedEvents.collect { onBack() }
    }
    LaunchedEffect(viewModel) {
        viewModel.testSucceededEvents.collect {
            noticeState.showMessage(appText(R.string.label_connected_to_server))
        }
    }
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { error ->
            noticeState.showError(error)
            viewModel.clearError()
        }
    }

    NoticeScaffold(
        noticeState = noticeState,
        topBar = {
            TopAppBar(
                title = { Text(if (state.isEditing) appText(R.string.label_edit_server) else appText(R.string.label_add_server)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isBusy) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.label_back))
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::updateName,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.server_name)) },
                    singleLine = true,
                    enabled = state.isReady && !state.isBusy,
                )
                OutlinedTextField(
                    value = state.endpoint,
                    onValueChange = viewModel::updateEndpoint,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("WebSocket URL") },
                    placeholder = { Text("ws://10.150.99.201:8390") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    singleLine = true,
                    enabled = state.isReady && !state.isBusy,
                )
                OutlinedTextField(
                    value = stringResource(R.string.server_auth_capability_token),
                    onValueChange = {},
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.label_authentication)) },
                    readOnly = true,
                    enabled = state.isReady && !state.isBusy,
                )
                OutlinedTextField(
                    value = state.token,
                    onValueChange = viewModel::updateToken,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.server_auth_capability_token)) },
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    enabled = state.isReady && !state.isBusy,
                    trailingIcon = {
                        IconButton(onClick = { showToken = !showToken }) {
                            Icon(
                                if (showToken) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(
                                    if (showToken) R.string.server_auth_hide_capability_token
                                    else R.string.server_auth_show_capability_token,
                                ),
                            )
                        }
                    },
                )
                Text(
                    stringResource(R.string.server_auth_capability_token_storage),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ExposedDropdownMenuBox(
                    expanded = proxyMenuExpanded,
                    onExpandedChange = { if (!state.isBusy) proxyMenuExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    val selectedProxy = state.proxies.singleOrNull { it.id == state.proxyId }
                    OutlinedTextField(
                        value = selectedProxy?.name ?: appText(R.string.label_direct),
                        onValueChange = {},
                        modifier = Modifier
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth(),
                        label = { Text(stringResource(R.string.label_proxy)) },
                        readOnly = true,
                        enabled = state.isReady && !state.isBusy,
                    )
                    ExposedDropdownMenu(
                        expanded = proxyMenuExpanded,
                        onDismissRequest = { proxyMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.label_direct)) },
                            onClick = {
                                viewModel.updateProxy(null)
                                proxyMenuExpanded = false
                            },
                        )
                        state.proxies.forEach { proxy ->
                            DropdownMenuItem(
                                text = { Text("${proxy.name} · ${proxy.configuration.typeLabel()}") },
                                onClick = {
                                    viewModel.updateProxy(proxy.id)
                                    proxyMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onManageProxies,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.isBusy,
                ) {
                    Text(stringResource(R.string.label_manage_proxies))
                }
                if (state.endpoint.startsWith("ws://")) {
                    Text(
                        appText(R.string.label_ws_is_unencrypted_use_only_on_trusted_networks_http),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                OutlinedButton(
                    onClick = viewModel::testConnection,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canTest,
                ) {
                    if (state.isTesting) {
                        Row {
                            CircularProgressIndicator(
                                Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.label_testing_connection))
                        }
                    } else {
                        Text(stringResource(R.string.label_test_connection))
                    }
                }
                Button(
                    onClick = viewModel::save,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canSave,
                ) {
                    if (state.isSaving) {
                        Row {
                            CircularProgressIndicator(
                                Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.label_saving))
                        }
                    } else {
                        Text(if (state.isEditing) appText(R.string.label_update) else appText(R.string.label_save))
                    }
                }
            }
        }
    }
}
