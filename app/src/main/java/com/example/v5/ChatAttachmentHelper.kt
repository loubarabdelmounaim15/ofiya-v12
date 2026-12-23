package com.example.v5

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import coil.request.CachePolicy
import coil.request.ImageRequest
import java.io.ByteArrayOutputStream
import java.util.Locale

data class PreparedPhotoAttachment(
    val bytes: ByteArray,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long
)

data class AttachmentValidationResult(
    val isValid: Boolean,
    val errorReason: String? = null // null, "empty", "too_large", "unsupported_mime"
)

/**
 * Play-compliant zero-permission Photo Picker attachment validator, downscaler & Coil cache builder.
 */
object ChatAttachmentHelper {

    const val MAX_UPLOAD_BYTES: Long = 2L * 1024L * 1024L // 2 MB compressed limit
    const val MAX_RAW_PICKER_BYTES: Long = 12L * 1024L * 1024L // 12 MB pre-compression safety cap
    val ALLOWED_IMAGE_MIME_TYPES: Set<String> = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    fun validateChatAttachment(
        sizeBytes: Long,
        mimeType: String?,
        maxBytes: Long = MAX_UPLOAD_BYTES
    ): AttachmentValidationResult {
        if (sizeBytes <= 0L) {
            return AttachmentValidationResult(isValid = false, errorReason = "empty")
        }
        if (sizeBytes > maxBytes) {
            return AttachmentValidationResult(isValid = false, errorReason = "too_large")
        }
        val cleanMime = mimeType?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (cleanMime.isBlank() || cleanMime !in ALLOWED_IMAGE_MIME_TYPES) {
            return AttachmentValidationResult(isValid = false, errorReason = "unsupported_mime")
        }
        return AttachmentValidationResult(isValid = true, errorReason = null)
    }

    fun formatFileSizeLabel(sizeBytes: Long): String {
        if (sizeBytes < 1024L) return "$sizeBytes B"
        val kb = sizeBytes / 1024.0
        if (kb < 1024.0) return "${kb.toInt()} KB"
        val mb = kb / 1024.0
        return String.format(Locale.ROOT, "%.1f MB", mb)
    }

    fun cachedImageRequest(context: Context, model: Any?): ImageRequest {
        return ImageRequest.Builder(context)
            .data(model)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .build()
    }

    fun preparePickedPhoto(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1280,
        jpegQuality: Int = 80
    ): Result<PreparedPhotoAttachment> {
        return runCatching {
            val resolver = context.contentResolver
            val rawMime = resolver.getType(uri)?.lowercase(Locale.ROOT) ?: "image/jpeg"
            val displayName = queryDisplayName(context, uri) ?: "ofiya_photo_${System.currentTimeMillis()}.jpg"
            val declaredSize = queryFileSize(context, uri)
            if (declaredSize > MAX_RAW_PICKER_BYTES) {
                throw IllegalArgumentException("too_large")
            }

            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("empty")
            if (rawBytes.isEmpty()) throw IllegalStateException("empty")
            if (rawBytes.size.toLong() > MAX_RAW_PICKER_BYTES) {
                throw IllegalArgumentException("too_large")
            }

            // Validate MIME type early before decoding
            val initialCheck = validateChatAttachment(
                sizeBytes = rawBytes.size.toLong(),
                mimeType = rawMime,
                maxBytes = MAX_RAW_PICKER_BYTES
            )
            if (!initialCheck.isValid) {
                throw IllegalArgumentException(initialCheck.errorReason ?: "unsupported_mime")
            }

            val decoded = decodeSampledBitmap(rawBytes, maxDimensionPx)
                ?: throw IllegalArgumentException("unsupported_mime")

            val outBytes = ByteArrayOutputStream().use { baos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, jpegQuality.coerceIn(50, 95), baos)
                baos.toByteArray()
            }
            decoded.recycle()

            val finalCheck = validateChatAttachment(
                sizeBytes = outBytes.size.toLong(),
                mimeType = "image/jpeg",
                maxBytes = MAX_UPLOAD_BYTES
            )
            if (!finalCheck.isValid) {
                throw IllegalArgumentException(finalCheck.errorReason ?: "too_large")
            }

            val safeName = displayName.substringBeforeLast('.').ifBlank { "photo" } + ".jpg"
            PreparedPhotoAttachment(
                bytes = outBytes,
                mimeType = "image/jpeg",
                fileName = safeName,
                sizeBytes = outBytes.size.toLong()
            )
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    private fun queryFileSize(context: Context, uri: Uri): Long {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getLong(0) else 0L
            } ?: 0L
        }.getOrDefault(0L)
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDimensionPx: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) return null

        var inSampleSize = 1
        while ((width / inSampleSize) > maxDimensionPx * 2 || (height / inSampleSize) > maxDimensionPx * 2) {
            inSampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimensionPx) return bitmap

        val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
        val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }
}
