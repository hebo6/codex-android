package com.hebo.codex.domain

import com.hebo.codex.R
import com.hebo.codex.appText

import java.net.URI

fun validateWebSocketEndpoint(value: String): String {
    val endpoint = value.trim()
    val uri = try {
        URI(endpoint)
    } catch (error: Exception) {
        throw IllegalArgumentException(appText(R.string.label_invalid_websocket_url), error)
    }
    require(uri.scheme == "ws" || uri.scheme == "wss") { appText(R.string.label_use_ws_or_wss) }
    require(!uri.host.isNullOrBlank()) { appText(R.string.label_websocket_host_required) }
    require(uri.port == -1 || uri.port in 1..65_535) { appText(R.string.label_invalid_websocket_port) }
    require(uri.userInfo == null) { appText(R.string.label_remove_user_info_from_websocket_url) }
    require(uri.fragment == null) { appText(R.string.label_remove_fragment_from_websocket_url) }
    return endpoint
}

fun validateCapabilityToken(value: String): String = value.trim().also {
    require(it.isNotEmpty()) { appText(R.string.label_enter_token) }
    require(it.all { character -> character.code in 0x21..0x7e }) { appText(R.string.label_invalid_characters_in_token) }
    require(it.toByteArray().size <= 16 * 1024) { appText(R.string.label_token_too_long) }
}

fun validateProxyName(value: String): String = value.trim().also {
    require(it.isNotEmpty()) { appText(R.string.label_enter_proxy_name) }
    require(it.toByteArray().size <= 128) { appText(R.string.label_proxy_name_too_long) }
}

fun validateProxyConfiguration(value: ProxyConfiguration): ProxyConfiguration = when (value) {
    is ProxyConfiguration.HttpConnect -> {
        val url = validateHttpProxyUrl(value.url)
        val username = when (value.authentication) {
            HttpProxyAuthentication.BASIC -> validateUsername(value.username, appText(R.string.label_enter_proxy_username)).also {
                require(!it.contains(':')) { appText(R.string.label_no_colon_allowed_in_http_basic_username) }
            }
            HttpProxyAuthentication.NONE, HttpProxyAuthentication.BEARER -> null
        }
        validateProxyHeaders(value.headers)
        value.copy(
            url = url,
            username = username,
            headers = value.headers.mapKeys { it.key.trim() }.mapValues { it.value.trim() },
            connectTimeoutMillis = validateProxyTimeout(value.connectTimeoutMillis),
        )
    }

    is ProxyConfiguration.Socks5 -> value.copy(
        host = validateHost(value.host),
        port = validatePort(value.port),
        username = when (value.authentication) {
            Socks5Authentication.NONE -> null
            Socks5Authentication.USERNAME_PASSWORD -> validateUsername(value.username, appText(R.string.label_enter_proxy_username))
        },
        connectTimeoutMillis = validateProxyTimeout(value.connectTimeoutMillis),
    )

    is ProxyConfiguration.Ssh -> {
        val privateKeyUri = when (value.authentication) {
            SshAuthentication.PRIVATE_KEY -> value.privateKeyUri?.trim()?.also {
                require(URI(it).scheme == "content") { appText(R.string.label_select_the_key_from_the_android_document_picker) }
            } ?: throw IllegalArgumentException(appText(R.string.label_select_an_ssh_key))
            SshAuthentication.PASSWORD -> null
        }
        value.copy(
            host = validateHost(value.host),
            port = validatePort(value.port),
            username = validateUsername(value.username, appText(R.string.label_enter_ssh_username)),
            privateKeyUri = privateKeyUri,
            connectTimeoutMillis = validateProxyTimeout(value.connectTimeoutMillis),
            keepAliveIntervalMillis = value.keepAliveIntervalMillis.also {
                require(it in 1_000..300_000) { appText(R.string.label_keepalive_interval_must_be_1_300_seconds) }
            },
            keepAliveMaxFailures = value.keepAliveMaxFailures.also {
                require(it in 1..10) { appText(R.string.label_missed_keepalives_must_be_1_10) }
            },
        )
    }
}

fun parseProxyHeaders(value: String): Map<String, String> {
    if (value.isBlank()) return emptyMap()
    val entries = value.lineSequence().filter(String::isNotBlank).map { line ->
        val separator = line.indexOf(':')
        require(separator > 0) { appText(R.string.label_use_name_value_for_custom_headers) }
        line.substring(0, separator).trim() to line.substring(separator + 1).trim()
    }.toList()
    require(entries.map { it.first.lowercase() }.distinct().size == entries.size) { appText(R.string.label_duplicate_header_name) }
    return entries.toMap().also(::validateProxyHeaders)
}

fun ProxyConfiguration.requiresCredential(): Boolean = when (this) {
    is ProxyConfiguration.HttpConnect -> authentication != HttpProxyAuthentication.NONE
    is ProxyConfiguration.Socks5 -> authentication != Socks5Authentication.NONE
    is ProxyConfiguration.Ssh -> authentication == SshAuthentication.PASSWORD
}

fun ProxyConfiguration.typeLabel(): String = when (this) {
    is ProxyConfiguration.HttpConnect -> "HTTP CONNECT"
    is ProxyConfiguration.Socks5 -> "SOCKS5"
    is ProxyConfiguration.Ssh -> "SSH"
}

fun ProxyConfiguration.addressSummary(): String = when (this) {
    is ProxyConfiguration.HttpConnect -> url
    is ProxyConfiguration.Socks5 -> formatAuthority(host, port)
    is ProxyConfiguration.Ssh -> "${username}@${formatAuthority(host, port)}"
}

private fun validateHttpProxyUrl(value: String): String {
    val normalized = value.trim()
    val uri = try {
        URI(normalized)
    } catch (error: Exception) {
        throw IllegalArgumentException(appText(R.string.label_invalid_http_proxy_url), error)
    }
    require(uri.scheme == "http" || uri.scheme == "https") { appText(R.string.label_use_http_or_https) }
    require(!uri.host.isNullOrBlank()) { appText(R.string.label_http_proxy_host_missing) }
    require(uri.port == -1 || uri.port in 1..65_535) { appText(R.string.label_invalid_http_proxy_port) }
    require(uri.userInfo == null) { appText(R.string.label_remove_credentials_from_proxy_url) }
    require(uri.rawQuery == null && uri.fragment == null) { appText(R.string.label_remove_query_and_fragment_from_proxy_url) }
    require(uri.path.isNullOrEmpty() || uri.path == "/") { appText(R.string.label_remove_path_from_proxy_url) }
    return normalized
}

private fun validateHost(value: String): String = value.trim().also {
    require(it.isNotEmpty()) { appText(R.string.label_enter_proxy_host) }
    require(it.toByteArray().size <= 253) { appText(R.string.label_proxy_host_too_long) }
    require(!it.contains('/') && !it.contains('@') && !it.any(Char::isWhitespace)) { appText(R.string.label_invalid_proxy_host) }
}

private fun validatePort(value: Int): Int = value.also {
    require(it in 1..65_535) { appText(R.string.label_proxy_port_must_be_1_65535) }
}

private fun validateUsername(value: String?, message: String): String = value?.trim().orEmpty().also {
    require(it.isNotEmpty()) { message }
    require(it.toByteArray().size <= 255 && !it.any(Char::isISOControl)) { appText(R.string.label_invalid_proxy_username) }
}

private fun validateProxyTimeout(value: Long): Long = value.also {
    require(it in 1_000..120_000) { appText(R.string.label_timeout_must_be_1_120_seconds) }
}

private fun validateProxyHeaders(headers: Map<String, String>) {
    require(headers.size <= 32) { appText(R.string.label_at_most_32_custom_headers) }
    require(headers.keys.map { it.trim().lowercase() }.distinct().size == headers.size) {
        appText(R.string.label_duplicate_header_name)
    }
    val reserved = setOf(
        "host",
        "connection",
        "content-length",
        "proxy-authorization",
        "proxy-connection",
    )
    headers.forEach { (name, value) ->
        val normalized = name.trim()
        require(normalized.matches(Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+"))) { appText(R.string.label_invalid_header_name) }
        require(normalized.lowercase() !in reserved) { appText(R.string.format_reserved_proxy_header, normalized) }
        require(!value.contains('\r') && !value.contains('\n')) { appText(R.string.label_header_values_cannot_contain_line_breaks) }
        require(value.all { character -> character == '\t' || character.code in 0x20..0xff }) {
            appText(R.string.label_invalid_header_value)
        }
        require(value.toByteArray().size <= 8 * 1024) { appText(R.string.label_header_value_too_long) }
    }
}

private fun formatAuthority(host: String, port: Int): String =
    if (host.contains(':')) "[$host]:$port" else "$host:$port"
