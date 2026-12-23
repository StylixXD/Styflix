package com.aperture.app.data.logging

import android.content.Context
import android.os.Build
import com.aperture.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

enum class DiagnosticsLogFilter(val label: String) {
    ALL("All"),
    CRASHES("Crashes"),
    ERRORS("Errors"),
    JS("JS"),
    ADDONS("Addons"),
}

data class DiagnosticsLogSummary(
    val crashes: Int = 0,
    val errors: Int = 0,
    val warnings: Int = 0,
    val jsEvents: Int = 0,
    val addonEvents: Int = 0,
)

@Singleton
class AppLogger @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val lock = Any()
    private val logDir = File(context.filesDir, "logs").apply { mkdirs() }
    private val primaryLog = File(logDir, "aperture.log")
    private val backupLog = File(logDir, "aperture.log.1")

    // Keep total log storage capped around ~3.5 - 4 MB
    private val maxSingleFileBytes = 2L * 1024L * 1024L
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            log(
                level = "CRASH",
                tag = "UncaughtException",
                message = "Thread=${thread.name} App=${BuildConfig.VERSION_NAME}(${BuildConfig.VERSION_CODE}) Device=${Build.MANUFACTURER} ${Build.MODEL} SDK=${Build.VERSION.SDK_INT}\n$sw",
            )
            previous?.uncaughtException(thread, throwable)
        }
        i("AppLogger", "Styflix ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) started | ${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | ABI=${Build.SUPPORTED_ABIS.joinToString(",")}")
    }

    fun i(tag: String, message: String) = log("INFO", tag, message)
    fun w(tag: String, message: String) = log("WARN", tag, message)
    fun e(tag: String, message: String, throwable: Throwable? = null) {
        val extra = if (throwable != null) {
            val sw = StringWriter()
            throwable.printStackTrace(PrintWriter(sw))
            "\n$sw"
        } else ""
        log("ERROR", tag, "$message$extra")
    }

    private fun log(level: String, tag: String, message: String) {
        synchronized(lock) {
            val line = "${dateFormat.format(Date())} [$level/$tag] $message\n"
            runCatching {
                if (primaryLog.exists() && primaryLog.length() + line.length > maxSingleFileBytes) {
                    if (backupLog.exists()) backupLog.delete()
                    primaryLog.renameTo(backupLog)
                }
                primaryLog.appendText(line)
            }
        }
    }

    fun getTotalLogBytes(): Long = synchronized(lock) {
        (if (primaryLog.exists()) primaryLog.length() else 0L) +
            (if (backupLog.exists()) backupLog.length() else 0L)
    }

    fun readRecentLogs(maxChars: Int = 60_000): String =
        readFilteredLogs(DiagnosticsLogFilter.ALL, maxChars)

    fun readFilteredLogs(
        filter: DiagnosticsLogFilter,
        maxChars: Int = 120_000,
    ): String = synchronized(lock) {
        val sb = StringBuilder()
        if (backupLog.exists()) {
            sb.append(runCatching { backupLog.readText() }.getOrDefault(""))
        }
        if (primaryLog.exists()) {
            sb.append(runCatching { primaryLog.readText() }.getOrDefault(""))
        }
        val raw = sb.toString()
        if (raw.isEmpty()) return@synchronized ""
        if (filter == DiagnosticsLogFilter.ALL) {
            return@synchronized if (raw.length <= maxChars) raw else raw.takeLast(maxChars)
        }
        // Group multiline entries (stack traces) with their timestamped header line.
        val headerRegex = Regex("""^\d{4}-\d{2}-\d{2} \d{2}:\d{2}:\d{2}\.\d{3} \[""")
        val matched = StringBuilder()
        val currentEntry = StringBuilder()
        var currentHeader = ""
        fun flushEntry() {
            if (currentEntry.isEmpty()) return
            val matches = when (filter) {
                DiagnosticsLogFilter.ALL -> true
                DiagnosticsLogFilter.CRASHES -> currentHeader.contains("[CRASH/")
                DiagnosticsLogFilter.ERRORS -> currentHeader.contains("[ERROR/") || currentHeader.contains("[CRASH/")
                DiagnosticsLogFilter.JS -> currentHeader.contains("NuvioJsRunner") || currentEntry.contains("[JS]")
                DiagnosticsLogFilter.ADDONS -> currentHeader.contains("Addon") || currentHeader.contains("Stremio") || currentHeader.contains("NuvioJsRunner") || currentHeader.contains("RestEmbed") || currentHeader.contains("Debrid") || currentHeader.contains("Legado")
            }
            if (matches) matched.append(currentEntry)
            currentEntry.setLength(0)
        }
        for (line in raw.lineSequence()) {
            if (headerRegex.containsMatchIn(line)) {
                flushEntry()
                currentHeader = line
            }
            currentEntry.append(line).append('\n')
        }
        flushEntry()
        val out = matched.toString()
        if (out.length <= maxChars) out else out.takeLast(maxChars)
    }

    fun getLogSummary(): DiagnosticsLogSummary = synchronized(lock) {
        val sb = StringBuilder()
        if (backupLog.exists()) sb.append(runCatching { backupLog.readText() }.getOrDefault(""))
        if (primaryLog.exists()) sb.append(runCatching { primaryLog.readText() }.getOrDefault(""))
        var crashes = 0
        var errors = 0
        var warnings = 0
        var jsEvents = 0
        var addonEvents = 0
        for (line in sb.toString().lineSequence()) {
            if (!line.contains(" [")) continue
            when {
                line.contains("[CRASH/") -> crashes++
                line.contains("[ERROR/") -> errors++
                line.contains("[WARN/") -> warnings++
            }
            if (line.contains("NuvioJsRunner") || line.contains("[JS]")) jsEvents++
            if (line.contains("Addon") || line.contains("Stremio") || line.contains("NuvioJsRunner") || line.contains("RestEmbed")) addonEvents++
        }
        DiagnosticsLogSummary(
            crashes = crashes,
            errors = errors,
            warnings = warnings,
            jsEvents = jsEvents,
            addonEvents = addonEvents,
        )
    }

    /**
     * Streams the full diagnostic log history (backup + primary log files in chronological order)
     * into a shareable file under cacheDir/shared_logs/ without loading up to 4 MB into memory.
     */
    fun exportFullLogFile(): File = synchronized(lock) {
        val shareDir = File(context.cacheDir, "shared_logs").apply { mkdirs() }
        shareDir.listFiles()?.forEach { runCatching { it.delete() } }

        val timestampForName = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val outFile = File(shareDir, "aperture_logs_$timestampForName.txt")
        val exportedAt = dateFormat.format(Date())
        val totalBytes = (if (backupLog.exists()) backupLog.length() else 0L) +
            (if (primaryLog.exists()) primaryLog.length() else 0L)

        outFile.outputStream().buffered().use { out ->
            val header = buildString {
                appendLine("=== Aperture Diagnostic Logs ===")
                appendLine("Exported: $exportedAt")
                appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                appendLine("Android SDK: ${Build.VERSION.SDK_INT} (${Build.VERSION.RELEASE})")
                appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                appendLine("Log Size: $totalBytes bytes")
                appendLine("================================")
                appendLine()
            }
            out.write(header.toByteArray(Charsets.UTF_8))

            var wroteAny = false
            if (backupLog.exists() && backupLog.length() > 0L) {
                backupLog.inputStream().buffered().use { it.copyTo(out) }
                wroteAny = true
            }
            if (primaryLog.exists() && primaryLog.length() > 0L) {
                primaryLog.inputStream().buffered().use { it.copyTo(out) }
                wroteAny = true
            }
            if (!wroteAny) {
                out.write("No logs recorded yet.\n".toByteArray(Charsets.UTF_8))
            }
            out.flush()
        }
        outFile
    }

    fun clearLogs() {
        synchronized(lock) {
            runCatching {
                if (primaryLog.exists()) primaryLog.delete()
                if (backupLog.exists()) backupLog.delete()
            }
        }
        i("AppLogger", "Logs cleared by user")
    }
}
