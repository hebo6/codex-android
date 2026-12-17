package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import com.hebo.codex.appText

internal fun resolveChatMarkdownImageSource(link: String, cwd: String): ChatImageSource =
    when (val destination = resolveChatLink(link, cwd)) {
        is ChatLinkDestination.RemoteFile -> ChatImageSource.ServerFile(destination.target.path)
        is ChatLinkDestination.Invalid -> throw IllegalArgumentException(destination.message)
        is ChatLinkDestination.External -> {
            val value = destination.uri
            require(
                value.startsWith("http:", ignoreCase = true) ||
                    value.startsWith("https:", ignoreCase = true) ||
                    value.startsWith("data:image/", ignoreCase = true),
            ) { appText(R.string.label_use_http_https_an_image_data_url_or_a) }
            ChatImageSource.Url(value)
        }
    }
