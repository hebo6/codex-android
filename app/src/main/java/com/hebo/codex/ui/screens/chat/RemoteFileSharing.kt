package com.hebo.codex.ui.screens.chat

import com.hebo.codex.R
import com.hebo.codex.appText

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream
import java.util.UUID

internal suspend fun cacheRemoteFileForOpening(
    context: Context,
    fileName: String,
    writeContent: suspend (OutputStream) -> Unit,
): Uri = withContext(Dispatchers.IO) {
    val cacheRoot = File(context.cacheDir, REMOTE_FILE_CACHE_DIRECTORY).apply {
        check(mkdirs() || isDirectory) { appText(R.string.label_cannot_create_temp_directory) }
    }
    val expiration = System.currentTimeMillis() - REMOTE_FILE_CACHE_LIFETIME_MILLIS
    cacheRoot.listFiles()?.filter { it.lastModified() < expiration }?.forEach(File::deleteRecursively)

    val fileDirectory = File(cacheRoot, UUID.randomUUID().toString()).apply {
        check(mkdirs()) { appText(R.string.label_cannot_create_temp_directory) }
    }
    val cachedFile = File(fileDirectory, fileName)
    try {
        cachedFile.outputStream().use { output -> writeContent(output) }
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cachedFile)
    } catch (error: Throwable) {
        fileDirectory.deleteRecursively()
        throw error
    }
}

internal fun openCachedRemoteFile(
    context: Context,
    uri: Uri,
    fileName: String,
    mimeType: String,
) {
    val viewIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        clipData = ClipData.newUri(context.contentResolver, fileName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(viewIntent, appText(R.string.format_open_with_another_app, fileName)).apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(chooser)
}

internal fun remoteFileMimeType(fileName: String): String {
    val extension = fileName.substringAfterLast('.', "").lowercase()
    return TECHNICAL_MIME_TYPES[extension]
        ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
        ?: "application/octet-stream"
}

private val TECHNICAL_MIME_TYPES = mapOf(
    "csv" to "text/csv",
    "json" to "application/json",
    "jsonl" to "application/x-ndjson",
    "log" to "text/plain",
    "md" to "text/markdown",
    "markdown" to "text/markdown",
    "svg" to "image/svg+xml",
    "toml" to "application/toml",
    "yaml" to "application/yaml",
    "yml" to "application/yaml",
)

private const val REMOTE_FILE_CACHE_DIRECTORY = "remote-files"
private const val REMOTE_FILE_CACHE_LIFETIME_MILLIS = 24 * 60 * 60 * 1_000L
