package com.tiendatv.player.util

import android.content.Context
import com.tiendatv.player.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight local crash black-box recorder:
 * Captures the last uncaught exception (version, timestamp, top stack frames, zero credentials)
 * so Diagnostics displays it automatically on the next launch.
 */
object CrashReporter {
    private const val FILE_NAME = "last_crash.txt"

    fun install(context: Context) {
        val appCtx = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                val frames = throwable.stackTrace.take(6).joinToString("\n") { "  at $it" }
                val cause = throwable.cause?.let { c ->
                    "\nCaused by: ${c.javaClass.simpleName}: ${c.message?.take(140).orEmpty()}"
                }.orEmpty()
                val summary = buildString {
                    append("v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) | $ts | thread=${thread.name}\n")
                    append("${throwable.javaClass.simpleName}: ${throwable.message?.take(180).orEmpty()}")
                    append(cause)
                    if (frames.isNotBlank()) {
                        append("\n")
                        append(frames)
                    }
                }
                File(appCtx.filesDir, FILE_NAME).writeText(summary)
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    fun readLastCrash(context: Context): String? = runCatching {
        val f = File(context.applicationContext.filesDir, FILE_NAME)
        if (f.exists() && f.length() > 0L) f.readText().trim().takeIf { it.isNotBlank() } else null
    }.getOrNull()

    fun clearLastCrash(context: Context) {
        runCatching {
            File(context.applicationContext.filesDir, FILE_NAME).delete()
        }
    }
}
