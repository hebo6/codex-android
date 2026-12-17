package com.hebo.codex.util

import com.hebo.codex.R
import com.hebo.codex.appText

import com.hebo.codex.data.remote.ConnectionException
import com.hebo.codex.data.remote.ProtocolException
import com.hebo.codex.data.remote.RpcException
import com.hebo.codex.data.remote.UnsupportedThreadHistoryModeException
import com.hebo.codex.domain.UserFacingError
import kotlinx.serialization.json.JsonNull
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

fun Throwable.toUserFacingError(defaultSummary: String = appText(R.string.label_action_failed)): UserFacingError = when (this) {
    is IllegalArgumentException -> UserFacingError(message ?: defaultSummary)
    is RpcException -> UserFacingError(
        summary = if (code == -32600 && message.contains("already has an active writer", ignoreCase = true)) {
            appText(R.string.label_another_client_is_using_this_conversation_release_it_there)
        } else when (code) {
            -32601 -> appText(R.string.label_this_server_does_not_support_this_action)
            -32602 -> appText(R.string.label_invalid_request_parameters)
            -32001 -> appText(R.string.label_server_busy_try_again_later)
            else -> appText(R.string.label_server_could_not_complete_the_operation)
        },
        technicalDetails = "RPC $code：$message" +
            (data?.takeUnless { it is JsonNull }?.let { "\n$it" } ?: ""),
    )

    is ConnectionException -> UserFacingError(
        summary = if (rejected) appText(R.string.label_connection_refused) else appText(R.string.label_connection_interrupted),
        technicalDetails = message,
    )

    is ProtocolException -> UserFacingError(
        summary = appText(R.string.label_unexpected_server_response),
        technicalDetails = message,
    )

    is UnsupportedThreadHistoryModeException -> UserFacingError(
        summary = appText(R.string.label_full_history_unavailable_for_legacy_conversations),
    )

    is SocketTimeoutException -> UserFacingError(appText(R.string.label_connection_timed_out), message)
    is UnknownHostException -> UserFacingError(appText(R.string.label_server_not_found), message)
    is ConnectException -> UserFacingError(appText(R.string.label_cannot_connect_to_server), message)
    is SSLException -> UserFacingError(appText(R.string.label_secure_connection_failed), message)
    is IOException -> UserFacingError(appText(R.string.label_network_connection_failed), message)
    else -> UserFacingError(defaultSummary, technicalDescription())
}

fun serverError(summary: String, technicalDetails: String?): UserFacingError =
    UserFacingError(summary, technicalDetails?.takeIf(String::isNotBlank))

private fun Throwable.technicalDescription(): String =
    listOfNotNull(javaClass.name, message?.takeIf(String::isNotBlank)).joinToString("：")
