package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportedPdfMetadata(
    val fileName: String,
    val localPath: String,
    val fileSizeBytes: Long,
    val pageCount: Int,
)

object PdfProcessor {

    suspend fun copyPdfToInternalStorage(
        context: Context,
        uri: Uri,
        bookId: String,
    ): Result<ImportedPdfMetadata> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = "chess_book.pdf"
            var fileSize = 0L
            resolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) fileSize = cursor.getLong(sizeIdx)
                }
            }

            val booksDir = File(context.filesDir, "books").apply { mkdirs() }
            val destFile = File(booksDir, "$bookId.pdf")
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@withContext Result.failure(IllegalStateException("Unable to read selected PDF file."))

            if (fileSize <= 0L) fileSize = destFile.length()

            val pfd = ParcelFileDescriptor.open(destFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val pageCount = pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    renderer.pageCount.coerceAtLeast(1)
                }
            }

            Result.success(
                ImportedPdfMetadata(
                    fileName = displayName,
                    localPath = destFile.absolutePath,
                    fileSizeBytes = fileSize,
                    pageCount = pageCount,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renderPdfPage(
        localPath: String,
        pageNumberOneIndexed: Int,
        targetWidthPx: Int = 1080,
    ): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(localPath)
        if (!file.exists()) return@withContext null
        try {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    if (renderer.pageCount <= 0) return@withContext null
                    val idx = (pageNumberOneIndexed - 1).coerceIn(0, renderer.pageCount - 1)
                    renderer.openPage(idx).use { page ->
                        val scale = targetWidthPx.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val w = (page.width * scale).toInt().coerceIn(240, 1800)
                        val h = (page.height * scale).toInt().coerceIn(320, 2400)
                        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
