package com.hebo.codex.data.remote

import com.hebo.codex.R
import com.hebo.codex.appText

import android.content.ContentResolver
import android.util.Log
import androidx.core.net.toUri
import com.hebo.codex.domain.ProxyConfiguration
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import kotlin.coroutines.CoroutineContext

class AppServerClientFactory(
    private val json: Json,
    private val contentResolver: ContentResolver,
) {
    private val tunnelFactory = ProxyTunnelFactory(::readPrivateKey)

    internal fun create(
        endpoint: String,
        token: String,
        proxy: ResolvedProxyConnection?,
        parentContext: CoroutineContext,
    ): AppServerConnection {
        val target = WebSocketTarget.parse(endpoint)
        return AppServerConnection(
            webSocketFactory = JavaWebSocketAppServerWebSocketFactory(
                endpoint = endpoint,
                token = token,
                socketFactory = proxy?.let {
                    ProxyTunnelSocketFactory(target, it, tunnelFactory)
                },
            ),
            json = json,
            connectTimeoutMillis = proxy?.profile?.configuration?.proxyConnectTimeoutMillis()
                ?.let { proxyTimeout -> proxyTimeout * 2 + INITIALIZATION_TIMEOUT_MILLIS }
                ?: INITIALIZATION_TIMEOUT_MILLIS,
            parentContext = parentContext,
            logWarning = { message -> Log.w("CodexConnection", message) },
        )
    }

    private fun readPrivateKey(uri: String): ByteArray {
        val input = contentResolver.openInputStream(uri.toUri()) ?: error(appText(R.string.label_cannot_open_ssh_key))
        return input.use { stream ->
            val output = ByteArrayOutputStream()
            val buffer = ByteArray(8 * 1024)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= MAX_PRIVATE_KEY_BYTES) { appText(R.string.label_ssh_key_exceeds_1_mib) }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }

    private companion object {
        const val MAX_PRIVATE_KEY_BYTES = 1024 * 1024
        const val INITIALIZATION_TIMEOUT_MILLIS = 12_000L
    }
}

private fun ProxyConfiguration.proxyConnectTimeoutMillis(): Long = when (this) {
    is ProxyConfiguration.HttpConnect -> connectTimeoutMillis
    is ProxyConfiguration.Socks5 -> connectTimeoutMillis
    is ProxyConfiguration.Ssh -> connectTimeoutMillis
}
