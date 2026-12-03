package com.example.passwordmanager

import android.app.Application
import android.content.Intent
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

class VaultApp : Application() {
    override fun onCreate() {
        super.onCreate()

        val crashFile = File(filesDir, CRASH_LOG_NAME)
        if (crashFile.exists()) {
            pendingCrashLog = crashFile.readText()
        }

        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val log = "Thread: ${thread.name}\nTime: ${java.util.Date()}\n\n${sw}"
                File(filesDir, CRASH_LOG_NAME).writeText(log)
            } catch (_: Exception) { /* best-effort */ }
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    companion object {
        const val CRASH_LOG_NAME = "last_crash.txt"
        @Volatile
        var pendingCrashLog: String? = null
    }
}
