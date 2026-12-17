@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hebo.codex.ui.screens.proxies

import com.hebo.codex.R
import androidx.compose.ui.res.stringResource
import com.hebo.codex.appText

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hebo.codex.domain.HttpProxyAuthentication
import com.hebo.codex.domain.ProxyProfile
import com.hebo.codex.domain.ProxyTlsPolicy
import com.hebo.codex.domain.Socks5Authentication
import com.hebo.codex.domain.Socks5DnsResolution
import com.hebo.codex.domain.SshAuthentication
import com.hebo.codex.domain.addressSummary
import com.hebo.codex.domain.typeLabel
import com.hebo.codex.ui.components.NoticeHostState
import com.hebo.codex.ui.components.NoticeScaffold

@Composable
fun ProxyListScreen(
    viewModel: ProxyListViewModel,
    noticeState: NoticeHostState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<ProxyProfile?>(null) }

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
                title = { Text(stringResource(R.string.label_proxy)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.label_back))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.label_add_proxy))
            }
        },
    ) { padding ->
        if (state.proxies.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.label_no_proxies_yet), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.proxies, key = ProxyProfile::id) { proxy ->
                    Card(onClick = { onEdit(proxy.id) }, modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(proxy.name, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${proxy.configuration.typeLabel()} · ${proxy.configuration.addressSummary()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    when {
                                        proxy.referencedServerCount > 0 -> appText(R.string.format_servers_using_this_proxy, proxy.referencedServerCount)
                                        proxy.lastTest?.succeeded == true -> appText(R.string.label_last_test_passed)
                                        proxy.lastTest != null -> appText(R.string.label_last_test_failed)
                                        else -> appText(R.string.label_not_tested)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onEdit(proxy.id) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.label_edit))
                            }
                            IconButton(
                                onClick = { deleting = proxy },
                                enabled = proxy.referencedServerCount == 0 && state.removingProxyId == null,
                            ) {
                                if (state.removingProxyId == proxy.id) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Delete, contentDescription = stringResource(R.string.label_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleting?.let { proxy ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(stringResource(R.string.label_delete_proxy)) },
            text = { Text(stringResource(R.string.format_remove_and_its_saved_credentials, proxy.name)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.remove(proxy.id)
                    deleting = null
                }) { Text(stringResource(R.string.label_delete)) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.label_cancel)) } },
        )
    }
}

@Composable
fun ProxyEditorScreen(
    viewModel: ProxyEditorViewModel,
    noticeState: NoticeHostState,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showCredential by rememberSaveable { mutableStateOf(false) }
    val privateKeyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                viewModel.updatePrivateKeyUri(uri.toString())
            } catch (error: Exception) {
                viewModel.reportPrivateKeySelectionError(error)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.savedEvents.collect { onBack() }
    }
    LaunchedEffect(viewModel) {
        viewModel.testSucceededEvents.collect { noticeState.showMessage(appText(R.string.label_proxy_connected)) }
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
                title = { Text(if (state.isEditing) appText(R.string.label_edit_proxy) else appText(R.string.label_add_proxy)) },
                navigationIcon = {
                    IconButton(onClick = onBack, enabled = !state.isBusy) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.label_back))
                    }
                },
            )
        },
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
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
                TextField(state.name, viewModel::updateName, appText(R.string.label_name), state.isBusy)
                EnumDropdown(
                    label = appText(R.string.label_type),
                    selected = state.type,
                    options = listOf(
                        ProxyType.HTTP_CONNECT to "HTTP CONNECT",
                        ProxyType.SOCKS5 to "SOCKS5",
                        ProxyType.SSH to "SSH",
                    ),
                    enabled = !state.isBusy,
                    onSelect = viewModel::updateType,
                )

                when (state.type) {
                    ProxyType.HTTP_CONNECT -> HttpFields(state, viewModel, showCredential) {
                        showCredential = !showCredential
                    }
                    ProxyType.SOCKS5 -> SocksFields(state, viewModel, showCredential) {
                        showCredential = !showCredential
                    }
                    ProxyType.SSH -> SshFields(
                        state = state,
                        viewModel = viewModel,
                        showCredential = showCredential,
                        onToggleCredential = { showCredential = !showCredential },
                        onSelectPrivateKey = { privateKeyLauncher.launch(arrayOf("*/*")) },
                    )
                }

                NumberField(state.timeoutSeconds, viewModel::updateTimeoutSeconds, appText(R.string.label_connection_timeout_seconds), state.isBusy)

                if (state.isEditing) {
                    if (state.servers.isEmpty()) {
                        Text(
                            appText(R.string.label_add_a_server_to_test_the_proxy_end_to),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        EnumDropdown(
                            label = appText(R.string.label_test_server),
                            selected = requireNotNull(state.testServerId),
                            options = state.servers.map { it.id to it.name },
                            enabled = !state.isBusy,
                            onSelect = viewModel::updateTestServer,
                        )
                    }
                    OutlinedButton(
                        onClick = viewModel::test,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.canTest,
                    ) {
                        BusyButtonContent(state.isTesting, appText(R.string.label_testing), appText(R.string.label_test_proxy))
                    }
                } else {
                    Text(
                        appText(R.string.label_save_to_choose_a_server_for_an_end_to),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Button(
                    onClick = viewModel::save,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canSave,
                ) {
                    BusyButtonContent(state.isSaving, appText(R.string.label_saving), if (state.isEditing) appText(R.string.label_update) else appText(R.string.label_save))
                }
            }
        }
    }

    state.pendingHostKey?.let { pending ->
        AlertDialog(
            onDismissRequest = viewModel::dismissHostKey,
            title = { Text(if (pending.previous == null) appText(R.string.label_verify_ssh_host_key) else appText(R.string.label_ssh_host_key_changed)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pending.previous?.let { Text(stringResource(R.string.format_previous_fingerprint_n, it.sha256Fingerprint)) }
                    Text(stringResource(R.string.format_new_fingerprint_n, pending.observed.sha256Fingerprint))
                    Text(stringResource(R.string.label_verify_through_a_trusted_channel_before_confirming))
                }
            },
            confirmButton = { TextButton(onClick = viewModel::confirmHostKey) { Text(stringResource(R.string.label_confirm_and_retry)) } },
            dismissButton = { TextButton(onClick = viewModel::dismissHostKey) { Text(stringResource(R.string.label_cancel)) } },
        )
    }
}

@Composable
private fun HttpFields(
    state: ProxyEditorUiState,
    viewModel: ProxyEditorViewModel,
    showCredential: Boolean,
    onToggleCredential: () -> Unit,
) {
    TextField(state.httpUrl, viewModel::updateHttpUrl, appText(R.string.label_proxy_url), state.isBusy, KeyboardType.Uri, "http://proxy.example:8080")
    EnumDropdown(
        appText(R.string.label_proxy_authentication),
        state.httpAuthentication,
        listOf(
            HttpProxyAuthentication.NONE to appText(R.string.label_none),
            HttpProxyAuthentication.BASIC to "Basic",
            HttpProxyAuthentication.BEARER to "Bearer",
        ),
        !state.isBusy,
        viewModel::updateHttpAuthentication,
    )
    if (state.httpAuthentication == HttpProxyAuthentication.BASIC) {
        TextField(state.httpUsername, viewModel::updateHttpUsername, appText(R.string.label_username), state.isBusy)
    }
    if (state.httpAuthentication != HttpProxyAuthentication.NONE) {
        CredentialField(
            value = state.credential,
            onValueChange = viewModel::updateCredential,
            label = if (state.httpAuthentication == HttpProxyAuthentication.BEARER) appText(R.string.label_proxy_token) else appText(R.string.label_proxy_password),
            configured = state.credentialConfigured,
            show = showCredential,
            enabled = !state.isBusy,
            onToggle = onToggleCredential,
        )
    }
    OutlinedTextField(
        value = state.httpHeaders,
        onValueChange = viewModel::updateHttpHeaders,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(stringResource(R.string.label_custom_connect_headers)) },
        placeholder = { Text("X-Proxy-Header: value") },
        minLines = 2,
        enabled = !state.isBusy,
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.label_allow_invalid_proxy_tls_certificates))
            Text(
                appText(R.string.label_applies_only_to_https_proxies_server_certificate_checks_remain),
                style = MaterialTheme.typography.bodySmall,
                color = if (state.httpTlsPolicy == ProxyTlsPolicy.ALLOW_INVALID_CERTIFICATE) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        Switch(
            checked = state.httpTlsPolicy == ProxyTlsPolicy.ALLOW_INVALID_CERTIFICATE,
            onCheckedChange = {
                viewModel.updateHttpTlsPolicy(
                    if (it) ProxyTlsPolicy.ALLOW_INVALID_CERTIFICATE else ProxyTlsPolicy.STRICT,
                )
            },
            enabled = !state.isBusy,
        )
    }
}

@Composable
private fun SocksFields(
    state: ProxyEditorUiState,
    viewModel: ProxyEditorViewModel,
    showCredential: Boolean,
    onToggleCredential: () -> Unit,
) {
    HostAndPortFields(state, viewModel, "SOCKS5")
    EnumDropdown(
        appText(R.string.label_proxy_authentication),
        state.socksAuthentication,
        listOf(
            Socks5Authentication.NONE to appText(R.string.label_none),
            Socks5Authentication.USERNAME_PASSWORD to appText(R.string.label_username_and_password),
        ),
        !state.isBusy,
        viewModel::updateSocksAuthentication,
    )
    if (state.socksAuthentication == Socks5Authentication.USERNAME_PASSWORD) {
        TextField(state.socksUsername, viewModel::updateSocksUsername, appText(R.string.label_username), state.isBusy)
        CredentialField(
            state.credential,
            viewModel::updateCredential,
            appText(R.string.label_password),
            state.credentialConfigured,
            showCredential,
            !state.isBusy,
            onToggleCredential,
        )
    }
    EnumDropdown(
        appText(R.string.label_dns_resolution),
        state.socksDnsResolution,
        listOf(
            Socks5DnsResolution.PROXY to appText(R.string.label_proxy_dns),
            Socks5DnsResolution.LOCAL to appText(R.string.label_local_dns),
        ),
        !state.isBusy,
        viewModel::updateSocksDnsResolution,
    )
}

@Composable
private fun SshFields(
    state: ProxyEditorUiState,
    viewModel: ProxyEditorViewModel,
    showCredential: Boolean,
    onToggleCredential: () -> Unit,
    onSelectPrivateKey: () -> Unit,
) {
    HostAndPortFields(state, viewModel, "SSH")
    TextField(state.sshUsername, viewModel::updateSshUsername, appText(R.string.label_ssh_username), state.isBusy)
    EnumDropdown(
        appText(R.string.label_ssh_authentication),
        state.sshAuthentication,
        listOf(
            SshAuthentication.PRIVATE_KEY to appText(R.string.label_private_key),
            SshAuthentication.PASSWORD to appText(R.string.label_password),
        ),
        !state.isBusy,
        viewModel::updateSshAuthentication,
    )
    if (state.sshAuthentication == SshAuthentication.PRIVATE_KEY) {
        OutlinedButton(onClick = onSelectPrivateKey, modifier = Modifier.fillMaxWidth(), enabled = !state.isBusy) {
            Text(if (state.privateKeyUri == null) appText(R.string.label_select_private_key) else appText(R.string.label_choose_another_key))
        }
        state.privateKeyUri?.let {
            Text(
                it.substringAfterLast('/'),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        CredentialField(
            state.credential,
            viewModel::updateCredential,
            appText(R.string.label_passphrase_optional),
            state.credentialConfigured,
            showCredential,
            !state.isBusy,
            onToggleCredential,
        )
        if (state.credentialConfigured) {
            TextButton(onClick = viewModel::clearOptionalCredential, enabled = !state.isBusy) {
                Text(stringResource(R.string.label_remove_saved_passphrase))
            }
        }
    } else {
        CredentialField(
            state.credential,
            viewModel::updateCredential,
            appText(R.string.label_ssh_password),
            state.credentialConfigured,
            showCredential,
            !state.isBusy,
            onToggleCredential,
        )
    }
    NumberField(state.keepAliveSeconds, viewModel::updateKeepAliveSeconds, appText(R.string.label_keepalive_interval_seconds), state.isBusy)
    NumberField(state.keepAliveMaxFailures, viewModel::updateKeepAliveMaxFailures, appText(R.string.label_max_missed_keepalives), state.isBusy)
    state.sshHostKey?.let { hostKey ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.label_trusted_ssh_host_key), style = MaterialTheme.typography.titleSmall)
                Text(hostKey.algorithm, style = MaterialTheme.typography.labelMedium)
                Text(hostKey.sha256Fingerprint, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = viewModel::removeHostKey, enabled = !state.isBusy) {
                    Text(stringResource(R.string.label_forget_key))
                }
            }
        }
    }
}

@Composable
private fun HostAndPortFields(state: ProxyEditorUiState, viewModel: ProxyEditorViewModel, prefix: String) {
    TextField(state.host, viewModel::updateHost, appText(R.string.format_host_alt, prefix), state.isBusy)
    NumberField(state.port, viewModel::updatePort, appText(R.string.format_port, prefix), state.isBusy)
}

@Composable
private fun TextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    busy: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    placeholder: String? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        singleLine = true,
        enabled = !busy,
    )
}

@Composable
private fun NumberField(value: String, onValueChange: (String) -> Unit, label: String, busy: Boolean) {
    TextField(value, onValueChange, label, busy, KeyboardType.Number)
}

@Composable
private fun CredentialField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    configured: Boolean,
    show: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = if (configured) ({ Text(stringResource(R.string.label_leave_blank_to_keep_credentials)) }) else null,
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        singleLine = true,
        enabled = enabled,
        trailingIcon = {
            IconButton(onClick = onToggle) {
                Icon(
                    if (show) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (show) appText(R.string.label_hide_credentials) else appText(R.string.label_show_credentials),
                )
            }
        },
    )
}

@Composable
private fun <T> EnumDropdown(
    label: String,
    selected: T,
    options: List<Pair<T, String>>,
    enabled: Boolean,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = it },
        modifier = Modifier.fillMaxWidth(),
    ) {
        OutlinedTextField(
            value = options.singleOrNull { it.first == selected }?.second.orEmpty(),
            onValueChange = {},
            modifier = Modifier
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
            label = { Text(label) },
            readOnly = true,
            enabled = enabled,
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            options.forEach { (value, text) ->
                DropdownMenuItem(
                    text = { Text(text) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun BusyButtonContent(busy: Boolean, busyText: String, idleText: String) {
    if (busy) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
            Text(busyText)
        }
    } else {
        Text(idleText)
    }
}
