package com.wei.goanywhere.core.util

import android.content.Context
import com.elvishew.xlog.LogConfiguration
import com.elvishew.xlog.LogLevel
import com.elvishew.xlog.XLog
import com.elvishew.xlog.printer.ConsolePrinter
import com.elvishew.xlog.printer.file.FilePrinter
import com.elvishew.xlog.printer.file.backup.NeverBackupStrategy
import com.elvishew.xlog.printer.file.clean.FileLastModifiedCleanStrategy
import com.elvishew.xlog.printer.file.naming.ChangelessFileNameGenerator
import java.io.File

object AppLogger {
    const val TAG = "GoGoGo"
    const val LOG_FILE_NAME = "$TAG.log"
    private const val MAX_LOG_RETENTION_MS = 1000L * 60 * 60 * 24 * 3 // 3 days

    @Volatile
    var isDisabled: Boolean = false

    fun init(context: Context) {
        val logDir = context.getExternalFilesDir("Logs") ?: return
        val config = LogConfiguration.Builder()
            .logLevel(LogLevel.ALL)
            .tag(TAG)
            .enableThreadInfo()
            .enableStackTrace(2)
            .enableBorder()
            .build()

        val consolePrinter = ConsolePrinter()
        val filePrinter = FilePrinter.Builder(logDir.path)
            .fileNameGenerator(ChangelessFileNameGenerator(LOG_FILE_NAME))
            .backupStrategy(NeverBackupStrategy())
            .cleanStrategy(FileLastModifiedCleanStrategy(MAX_LOG_RETENTION_MS))
            .build()

        XLog.init(config, consolePrinter, filePrinter)
    }

    fun getLogFile(context: Context): File =
        File(context.getExternalFilesDir("Logs"), LOG_FILE_NAME)

    fun d(message: String) {
        if (!isDisabled) XLog.d(message)
    }

    fun i(message: String) {
        if (!isDisabled) XLog.i(message)
    }

    fun e(message: String, throwable: Throwable? = null) {
        if (!isDisabled) {
            if (throwable != null) XLog.e(message, throwable) else XLog.e(message)
        }
    }
}
