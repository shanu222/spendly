package com.rtl.spendly.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.rtl.spendly.AppState
import com.rtl.spendly.data.ApiException
import java.io.File

/** Downloads all expenses as CSV and opens the share sheet (save to Files/Drive, email, WhatsApp…). */
suspend fun exportCsv(context: Context, app: AppState) {
    try {
        val bytes = app.api.exportCsv()
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, "spendly-expenses-${todayIso()}.csv").apply { writeBytes(bytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Spendly expenses")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, "Save or share your expenses"))
    } catch (e: ApiException) {
        app.toast(e.message ?: "The export couldn't be created.")
    }
}
