package com.wei.goanywhere.core.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

object ShareHelper {

    fun getUriFromFile(context: Context, file: File): Uri {
        val authority = "${context.packageName}.fileProvider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    fun shareFile(context: Context, file: File, title: String) {
        if (!file.exists()) return
        val share = Intent(Intent.ACTION_SEND).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_STREAM, getUriFromFile(context, file))
            type = "application/octet-stream"
        }
        context.startActivity(Intent.createChooser(share, title))
    }

    fun shareText(context: Context, title: String, text: String) {
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_SUBJECT, title)
        }
        context.startActivity(Intent.createChooser(share, title))
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}
