package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Copies picked Photo Picker URIs into app-private storage (for cover photos / local fallback)
 * and encodes compact cross-device Data URIs for profile avatars so every mess member's latest
 * profile photo syncs cleanly in Firestore without overwriting other users' photos.
 */
object PhotoStorageHelper {
    private const val DATA_URI_PREFIX = "data:image/jpeg;base64,"

    fun persistPickedImage(context: Context, sourceUri: Uri, fileName: String): String {
        return try {
            val dir = File(context.filesDir, "profile_media").apply { mkdirs() }
            val destFile = File(dir, fileName)
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                destFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            if (destFile.exists() && destFile.length() > 0L) {
                Uri.fromFile(destFile).toString()
            } else {
                sourceUri.toString()
            }
        } catch (_: Exception) {
            sourceUri.toString()
        }
    }

    fun persistProfileAvatarDataUri(context: Context, sourceUri: Uri, uid: String): String {
        val safeUid = uid.trim().ifBlank { "user" }
        val encoded = encodeCompactJpegDataUri(context, sourceUri)
        if (!encoded.isNullOrBlank()) return encoded
        return persistPickedImage(context, sourceUri, "avatar_${safeUid}_${System.currentTimeMillis()}.jpg")
    }

    private fun encodeCompactJpegDataUri(
        context: Context,
        sourceUri: Uri,
        maxDimension: Int = 220,
        maxBase64Chars: Int = 52_000
    ): String? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return null

            var inSample = 1
            while (origW / inSample > maxDimension * 2 || origH / inSample > maxDimension * 2) {
                inSample *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = inSample }
            val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
                BitmapFactory.decodeStream(input, null, decodeOpts)
            } ?: return null

            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > maxDimension) {
                val ratio = maxDimension.toFloat() / longest.toFloat()
                val targetW = max(1, (decoded.width * ratio).roundToInt())
                val targetH = max(1, (decoded.height * ratio).roundToInt())
                Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            try {
                for (quality in intArrayOf(78, 62, 48, 35)) {
                    val out = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    val candidate = DATA_URI_PREFIX + b64
                    if (candidate.length <= maxBase64Chars) {
                        return candidate
                    }
                }
                null
            } finally {
                scaled.recycle()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun resolveImageModel(photoUrl: String?): Any? {
        val raw = photoUrl?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (raw.startsWith("data:image", ignoreCase = true)) {
            val commaIdx = raw.indexOf(',')
            if (commaIdx > 0 && commaIdx < raw.lastIndex) {
                return try {
                    Base64.decode(raw.substring(commaIdx + 1), Base64.DEFAULT)
                } catch (_: Exception) {
                    null
                }
            }
        }
        return raw
    }

    suspend fun downloadMemberPhotoToDownloads(
        context: Context,
        photoUrl: String?,
        memberName: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val raw = photoUrl?.trim()?.takeIf { it.isNotBlank() }
            ?: return@withContext Result.failure(IllegalArgumentException("No photo available"))

        try {
            val bytes: ByteArray = when {
                raw.startsWith("data:image", ignoreCase = true) -> {
                    val commaIdx = raw.indexOf(',')
                    if (commaIdx <= 0 || commaIdx >= raw.lastIndex) {
                        return@withContext Result.failure(IllegalArgumentException("Invalid image data"))
                    }
                    Base64.decode(raw.substring(commaIdx + 1), Base64.DEFAULT)
                }
                raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true) -> {
                    val conn = (URL(raw).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10_000
                        readTimeout = 15_000
                        instanceFollowRedirects = true
                    }
                    conn.inputStream.use { it.readBytes() }
                }
                raw.startsWith("file://", ignoreCase = true) -> {
                    val path = Uri.parse(raw).path
                        ?: return@withContext Result.failure(IllegalArgumentException("Invalid file URI"))
                    File(path).readBytes()
                }
                else -> {
                    context.contentResolver.openInputStream(Uri.parse(raw))?.use { it.readBytes() }
                        ?: return@withContext Result.failure(IllegalArgumentException("Unable to read image"))
                }
            }

            if (bytes.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("Empty image file"))
            }

            val safeName = memberName
                .trim()
                .replace(Regex("[^a-zA-Z0-9]+"), "_")
                .trim('_')
                .ifBlank { "member" }
                .take(32)
            val fileName = "MessMate_${safeName}_${System.currentTimeMillis()}.jpg"

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, "image/jpeg")
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SB-MessMate")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    val wrote = resolver.openOutputStream(uri)?.use { out ->
                        out.write(bytes)
                        out.flush()
                        true
                    } ?: false
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    if (wrote) {
                        return@withContext Result.success(fileName)
                    }
                }
            }

            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            if (!dir.exists()) dir.mkdirs()
            val outFile = File(dir, fileName)
            outFile.outputStream().use { out ->
                out.write(bytes)
                out.flush()
            }
            Result.success(fileName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

