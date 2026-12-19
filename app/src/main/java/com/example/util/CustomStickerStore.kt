package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Persists user-uploaded custom sticker card backgrounds locally in internal storage
 * (zero permissions needed via Android Photo Picker, keeps Firestore docs lightweight).
 */
object CustomStickerStore {

    private const val DIR_NAME = "custom_stickers"
    const val DRAFT_KEY = "__draft__"

    private fun dir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun fileFor(context: Context, programId: String): File =
        File(dir(context), "${sanitize(programId)}.jpg")

    fun saveFromUri(context: Context, programId: String, uri: Uri): File? {
        return try {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null
            val scaled = scaleDown(raw, maxSidePx = 1080)
            val outFile = fileFor(context, programId)
            FileOutputStream(outFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            if (scaled != raw) raw.recycle()
            scaled.recycle()
            outFile
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmap(context: Context, programId: String): Bitmap? {
        val file = fileFor(context, programId)
        if (!file.exists()) return null
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun hasCustomImage(context: Context, programId: String): Boolean =
        fileFor(context, programId).exists()

    fun commitDraftToProgram(context: Context, programId: String) {
        val draft = fileFor(context, DRAFT_KEY)
        if (draft.exists()) {
            val target = fileFor(context, programId)
            draft.copyTo(target, overwrite = true)
            draft.delete()
        }
    }

    fun clearDraft(context: Context) {
        val draft = fileFor(context, DRAFT_KEY)
        if (draft.exists()) draft.delete()
    }

    fun deleteFor(context: Context, programId: String) {
        val file = fileFor(context, programId)
        if (file.exists()) file.delete()
    }

    private fun scaleDown(src: Bitmap, maxSidePx: Int): Bitmap {
        val maxSide = maxOf(src.width, src.height)
        if (maxSide <= maxSidePx) return src
        val ratio = maxSidePx.toFloat() / maxSide.toFloat()
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    private fun sanitize(id: String): String =
        id.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64).ifEmpty { "default" }
}
