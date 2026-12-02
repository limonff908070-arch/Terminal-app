package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.example.model.LoadedFileInfo
import com.example.model.LoadedProjectBundle
import com.example.model.ProjectFileEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

private const val MAX_PREVIEW_BYTES = 32 * 1024
private const val MAX_PROJECT_FILES = 25
private const val MAX_PROJECT_FILE_BYTES = 10 * 1024
private const val MAX_PROJECT_TOTAL_BYTES = 48 * 1024
private const val TERMUX_PACKAGE = "com.termux"

private val IGNORED_DIR_SEGMENTS = setOf(
    "node_modules", ".git", "__pycache__", "venv", ".venv", ".gradle", "build", "dist", ".idea", ".vscode"
)
private val BINARY_EXTENSIONS = setOf(
    "png", "jpg", "jpeg", "gif", "webp", "ico", "bmp", "svgz",
    "zip", "tar", "gz", "7z", "rar", "jar", "aar", "apk", "dex",
    "so", "dll", "exe", "bin", "pyc", "pyo", "class", "o", "a",
    "mp3", "mp4", "wav", "ogg", "ttf", "otf", "woff", "woff2", "pdf", "db", "sqlite"
)

suspend fun readFileFromUri(context: Context, uri: Uri): Result<LoadedFileInfo> =
    withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "script_file"
            var sizeBytes = 0L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex >= 0) {
                        displayName = cursor.getString(nameIndex) ?: displayName
                    }
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                        sizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }

            val bytes = resolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var total = 0
                while (total < MAX_PREVIEW_BYTES) {
                    val read = input.read(buffer, 0, minOf(buffer.size, MAX_PREVIEW_BYTES - total))
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    total += read
                }
                out.toByteArray()
            } ?: throw IllegalStateException("Unable to read selected file.")

            if (sizeBytes <= 0L) {
                sizeBytes = bytes.size.toLong()
            }

            val isTruncated = sizeBytes > MAX_PREVIEW_BYTES
            val sampleLen = minOf(bytes.size, 1024)
            var hasNullByte = false
            for (i in 0 until sampleLen) {
                if (bytes[i] == 0.toByte()) {
                    hasNullByte = true
                    break
                }
            }

            val extension = displayName.substringAfterLast('.', "").lowercase()
            val languageLabel = detectLanguageLabel(displayName, extension, hasNullByte)
            val textContent = if (hasNullByte) "" else bytes.toString(Charsets.UTF_8)
            val lineCount = if (textContent.isEmpty()) 0 else textContent.lines().size

            LoadedFileInfo(
                fileName = displayName,
                extension = extension,
                languageLabel = languageLabel,
                sizeBytes = sizeBytes,
                content = textContent,
                isTruncated = isTruncated,
                isBinary = hasNullByte,
                lineCount = lineCount
            )
        }
    }

private fun detectLanguageLabel(
    fileName: String,
    extension: String,
    isBinary: Boolean
): String {
    if (isBinary) return "Binary / ELF"
    val lowerName = fileName.lowercase()
    return when {
        lowerName == "requirements.txt" -> "Python Reqs"
        lowerName == "package.json" -> "Node Config"
        lowerName == "makefile" -> "Makefile"
        extension == "py" -> "Python"
        extension == "sh" || extension == "bash" || extension == "zsh" -> "Shell Script"
        extension == "js" || extension == "mjs" || extension == "cjs" -> "Node.js"
        extension == "ts" -> "TypeScript"
        extension == "c" -> "C Source"
        extension == "cpp" || extension == "cc" || extension == "cxx" -> "C++ Source"
        extension == "go" -> "Go"
        extension == "rs" -> "Rust"
        extension == "rb" -> "Ruby"
        extension == "php" -> "PHP"
        extension == "pl" -> "Perl"
        extension == "java" -> "Java"
        extension == "kt" -> "Kotlin"
        extension == "json" -> "JSON"
        extension == "yml" || extension == "yaml" -> "YAML"
        extension == "txt" || extension == "log" -> "Log / Text"
        else -> if (extension.isNotEmpty()) extension.uppercase() else "Script"
    }
}

fun formatFileSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    else -> String.format("%.1f MB", bytes / (1024f * 1024f))
}

fun isTermuxInstalled(context: Context): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                TERMUX_PACKAGE,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        }
        true
    } catch (_: Exception) {
        false
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}

fun copyAndLaunchTermux(context: Context, command: String): Boolean {
    copyToClipboard(context, "Termux Command", command)
    val launchIntent = context.packageManager.getLaunchIntentForPackage(TERMUX_PACKAGE)
    return if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        true
    } else {
        false
    }
}

fun shareTextContent(context: Context, subject: String, text: String) {
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(sendIntent, subject).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(chooser)
}

suspend fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> =
    withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: throw IllegalStateException("Unable to open destination file for writing.")
        }
    }

fun buildFixedFileName(originalName: String?): String {
    val clean = originalName?.trim().orEmpty()
    if (clean.isEmpty()) return "fixed_code.txt"
    return if (clean.startsWith("fixed_")) clean else "fixed_$clean"
}

fun buildPromptFileName(originalName: String?): String {
    val clean = originalName?.trim().orEmpty()
    if (clean.isEmpty()) return "bug_fix_prompt.txt"
    val base = clean.substringBeforeLast('.').ifBlank { clean }
    return "bug_fix_prompt_${base}.txt"
}

private fun isIgnoredProjectPath(path: String): Boolean {
    val normalized = path.replace('\\', '/').trimStart('/')
    if (normalized.isEmpty()) return true
    val segments = normalized.split('/')
    if (segments.any { it.lowercase() in IGNORED_DIR_SEGMENTS }) return true
    val fileName = segments.last().lowercase()
    if (fileName == ".ds_store" || fileName == "thumbs.db" || fileName == "package-lock.json" || fileName == "yarn.lock") {
        return true
    }
    val ext = fileName.substringAfterLast('.', "")
    return ext in BINARY_EXTENSIONS
}

private fun hasNullBytes(bytes: ByteArray): Boolean {
    val sampleLen = minOf(bytes.size, 1024)
    for (i in 0 until sampleLen) {
        if (bytes[i] == 0.toByte()) return true
    }
    return false
}

suspend fun readZipProjectFromUri(context: Context, uri: Uri): Result<LoadedProjectBundle> =
    withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var zipName = "project.zip"
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        zipName = cursor.getString(idx) ?: zipName
                    }
                }
            }

            val entries = mutableListOf<ProjectFileEntry>()
            var totalDiscovered = 0
            var skippedCount = 0
            var accumulatedBytes = 0

            resolver.openInputStream(uri)?.use { rawStream ->
                ZipInputStream(rawStream).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            totalDiscovered++
                            val entryName = entry.name.trimStart('/')
                            if (isIgnoredProjectPath(entryName) ||
                                entries.size >= MAX_PROJECT_FILES ||
                                accumulatedBytes >= MAX_PROJECT_TOTAL_BYTES
                            ) {
                                skippedCount++
                            } else {
                                val buffer = ByteArray(4096)
                                val out = ByteArrayOutputStream()
                                var readTotal = 0
                                val allowed = minOf(MAX_PROJECT_FILE_BYTES, MAX_PROJECT_TOTAL_BYTES - accumulatedBytes)
                                var hitLimit = false
                                while (true) {
                                    val r = zip.read(buffer)
                                    if (r <= 0) break
                                    val remaining = allowed - readTotal
                                    if (remaining > 0) {
                                        val take = minOf(r, remaining)
                                        out.write(buffer, 0, take)
                                        readTotal += take
                                        if (take < r) hitLimit = true
                                    } else {
                                        hitLimit = true
                                    }
                                    if (hitLimit && readTotal >= allowed) {
                                        // Drain rest quickly up to small guard or mark truncated
                                        break
                                    }
                                }
                                val bytes = out.toByteArray()
                                if (hasNullBytes(bytes)) {
                                    skippedCount++
                                } else {
                                    val text = bytes.toString(Charsets.UTF_8)
                                    val ext = entryName.substringAfterLast('.', "").lowercase()
                                    val label = detectLanguageLabel(entryName.substringAfterLast('/'), ext, false)
                                    val sizeVal = if (entry.size > 0) entry.size else bytes.size.toLong()
                                    val truncated = hitLimit || sizeVal > bytes.size
                                    accumulatedBytes += bytes.size
                                    entries.add(
                                        ProjectFileEntry(
                                            path = entryName,
                                            languageLabel = label,
                                            sizeBytes = sizeVal,
                                            lineCount = if (text.isEmpty()) 0 else text.lines().size,
                                            content = text,
                                            isTruncated = truncated
                                        )
                                    )
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } ?: throw IllegalStateException("Unable to open ZIP archive.")

            if (entries.isEmpty()) {
                throw IllegalStateException("No readable source/config files were found inside $zipName.")
            }

            LoadedProjectBundle(
                sourceLabel = zipName,
                isZipArchive = true,
                totalDiscoveredEntries = totalDiscovered,
                skippedEntriesCount = skippedCount,
                files = entries
            )
        }
    }

suspend fun readMultipleFilesAsBundle(
    context: Context,
    uris: List<Uri>,
    existing: LoadedProjectBundle? = null
): Result<LoadedProjectBundle> = withContext(Dispatchers.IO) {
    runCatching {
        if (uris.isEmpty()) {
            throw IllegalArgumentException("No files selected.")
        }
        val merged = linkedMapOf<String, ProjectFileEntry>()
        if (existing != null && !existing.isZipArchive) {
            existing.files.forEach { merged[it.path] = it }
        }

        var skipped = if (existing != null && !existing.isZipArchive) existing.skippedEntriesCount else 0
        var accumulatedBytes = merged.values.sumOf { it.content.toByteArray(Charsets.UTF_8).size }

        for (uri in uris) {
            if (merged.size >= MAX_PROJECT_FILES || accumulatedBytes >= MAX_PROJECT_TOTAL_BYTES) {
                skipped++
                continue
            }
            val single = readFileFromUri(context, uri).getOrNull()
            if (single == null || single.isBinary) {
                skipped++
                continue
            }
            val clipped = if (single.content.length > MAX_PROJECT_FILE_BYTES) {
                single.content.take(MAX_PROJECT_FILE_BYTES)
            } else {
                single.content
            }
            val truncated = single.isTruncated || single.content.length > MAX_PROJECT_FILE_BYTES
            accumulatedBytes += clipped.toByteArray(Charsets.UTF_8).size
            merged[single.fileName] = ProjectFileEntry(
                path = single.fileName,
                languageLabel = single.languageLabel,
                sizeBytes = single.sizeBytes,
                lineCount = single.lineCount,
                content = clipped,
                isTruncated = truncated
            )
        }

        val finalFiles = merged.values.toList()
        if (finalFiles.isEmpty()) {
            throw IllegalStateException("Selected files could not be read as source/text files.")
        }

        LoadedProjectBundle(
            sourceLabel = "${finalFiles.size} Project Files",
            isZipArchive = false,
            totalDiscoveredEntries = finalFiles.size + skipped,
            skippedEntriesCount = skipped,
            files = finalFiles
        )
    }
}



