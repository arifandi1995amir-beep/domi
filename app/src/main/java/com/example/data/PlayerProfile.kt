package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class PlayerProfile(
    val nickname: String = "",
    val playerCode: String = "",
    val avatarPresetId: Int = 0,
    val localPhotoPath: String = "",
) {
    val displayName: String
        get() = nickname.trim().ifBlank { "Pemain" }.take(20)
}

object PlayerCodeGenerator {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generate(): String = buildString(9) {
        append("DG-")
        repeat(6) { append(ALPHABET.random()) }
    }
}

object LocalProfilePhotoStore {
    private const val FILE_NAME = "profile_avatar.jpg"
    private const val MAX_DIM = 256

    suspend fun saveFromUri(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@runCatching null

            val maxSide = maxOf(decoded.width, decoded.height).coerceAtLeast(1)
            val scale = if (maxSide > MAX_DIM) MAX_DIM.toFloat() / maxSide else 1f
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            val resized = if (scale < 1f) {
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
            } else {
                decoded
            }

            val outFile = File(context.filesDir, FILE_NAME)
            FileOutputStream(outFile).use { fos ->
                resized.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            if (resized !== decoded) decoded.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    fun loadBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    fun clear(context: Context) {
        runCatching {
            val outFile = File(context.filesDir, FILE_NAME)
            if (outFile.exists()) outFile.delete()
        }
    }
}
