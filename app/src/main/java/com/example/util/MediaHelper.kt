package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

data class PickedMediaMeta(
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val base64Data: String? = null
)

object MediaHelper {
    private const val MAX_IMAGE_DIM = 720
    private const val MAX_AVATAR_DIM = 240
    private const val MAX_IMAGE_BASE64_CHARS = 240_000
    private const val MAX_AVATAR_BASE64_CHARS = 65_000

    suspend fun compressImageToBase64(
        context: Context,
        uri: Uri,
        isAvatar: Boolean = false
    ): PickedMediaMeta? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            val meta = queryUriMetadata(context, uri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

            val targetMax = if (isAvatar) MAX_AVATAR_DIM else MAX_IMAGE_DIM
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > targetMax * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val original = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null

            val scale = targetMax.toFloat() / max(original.width, original.height).toFloat()
            val scaled = if (scale < 1f) {
                val w = (original.width * scale).toInt().coerceAtLeast(1)
                val h = (original.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(original, w, h, true).also {
                    if (it !== original) original.recycle()
                }
            } else {
                original
            }

            val maxChars = if (isAvatar) MAX_AVATAR_BASE64_CHARS else MAX_IMAGE_BASE64_CHARS
            var quality = if (isAvatar) 80 else 78
            var encoded = ""
            var byteSize = 0L
            while (quality >= 25) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val bytes = out.toByteArray()
                byteSize = bytes.size.toLong()
                val candidate = Base64.encodeToString(bytes, Base64.NO_WRAP)
                encoded = candidate
                if (candidate.length <= maxChars) break
                quality -= 12
            }
            scaled.recycle()

            if (encoded.length > maxChars) return@withContext null

            val dataValue = if (isAvatar) "data:image/jpeg;base64,$encoded" else encoded
            PickedMediaMeta(
                displayName = meta.displayName.ifBlank { if (isAvatar) "avatar.jpg" else "photo.jpg" },
                mimeType = "image/jpeg",
                sizeBytes = byteSize,
                base64Data = dataValue
            )
        } catch (_: Exception) {
            null
        }
    }

    fun decodeBase64Bitmap(raw: String?): Bitmap? {
        if (raw.isNullOrBlank()) return null
        return try {
            val payload = raw.substringAfter("base64,", raw)
            val bytes = Base64.decode(payload, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun queryUriMetadata(context: Context, uri: Uri): PickedMediaMeta {
        var name = "attachment"
        var size = 0L
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.let { if (it.isNotBlank()) name = it }
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        size = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
        } catch (_: Exception) {
            // Fallback to defaults
        }
        return PickedMediaMeta(
            displayName = name.take(200),
            mimeType = mime.take(120),
            sizeBytes = size
        )
    }

    fun formatFileSize(bytes: Long?): String {
        val safe = bytes ?: return "File"
        if (safe <= 0L) return "Attachment"
        return when {
            safe < 1024L -> "$safe B"
            safe < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", safe / 1024.0)
            else -> String.format(Locale.US, "%.1f MB", safe / (1024.0 * 1024.0))
        }
    }

    fun formatDurationMs(ms: Long?): String {
        val totalSec = ((ms ?: 0L) / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return String.format(Locale.US, "%d:%02d", mins, secs)
    }

    fun formatSeconds(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val mins = safe / 60L
        val secs = safe % 60L
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatChatTime(timestamp: Timestamp?): String {
        val date: Date = timestamp?.toDate() ?: return "Now"
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply { time = date }
        return when {
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == target.get(Calendar.DAY_OF_YEAR) ->
                SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
            now.get(Calendar.YEAR) == target.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - target.get(Calendar.DAY_OF_YEAR) == 1 ->
                "Yesterday"
            else ->
                SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
        }
    }

    fun formatMessageTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
    }
}
