package com.rtl.spendly.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Turns a photo, screenshot or PDF into a compact JPEG (max 1800 px) for upload, like the web app does. */
object ImagePrep {
    private const val MAX = 1800

    suspend fun receiptJpeg(context: Context, uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val mime = context.contentResolver.getType(uri).orEmpty()
        val bmp = if (mime == "application/pdf" || uri.toString().endsWith(".pdf", true)) pdfFirstPage(context, uri) else decode(context, uri)
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
        bmp.recycle()
        out.toByteArray()
    }

    private fun decode(context: Context, uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= 28) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val s = MAX.toFloat() / max(info.size.width, info.size.height)
                if (s < 1f) decoder.setTargetSize((info.size.width * s).roundToInt(), (info.size.height * s).roundToInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }.let { flatten(it) }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX) sample *= 2
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) }
            ?: throw IllegalArgumentException("This file can't be read. Use a photo, screenshot or PDF.")
        val rotation = context.contentResolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0
        val s = minOf(1f, MAX.toFloat() / max(raw.width, raw.height))
        val m = Matrix().apply { postScale(s, s); postRotate(rotation.toFloat()) }
        return flatten(Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, m, true))
    }

    /** Puts the image on white so transparent screenshots don't turn black in JPEG. */
    private fun flatten(b: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(b.width, b.height, Bitmap.Config.ARGB_8888)
        Canvas(out).apply { drawColor(Color.WHITE); drawBitmap(b, 0f, 0f, null) }
        if (out !== b) b.recycle()
        return out
    }

    private fun pdfFirstPage(context: Context, uri: Uri): Bitmap {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: throw IllegalArgumentException("This PDF can't be opened.")
        pfd.use {
            PdfRenderer(it).use { r ->
                r.openPage(0).use { page ->
                    val scale = minOf(3f, MAX.toFloat() / max(page.width, page.height))
                    val bmp = Bitmap.createBitmap((page.width * scale).roundToInt(), (page.height * scale).roundToInt(), Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bmp
                }
            }
        }
    }
}
