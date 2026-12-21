package com.smartfileorganizer.core.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.ThumbnailUtils
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.smartfileorganizer.data.scanner.FileScannerRepository
import com.smartfileorganizer.data.scanner.ScannedFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/**
 * High-resolution media preview metadata used by the Full-Screen Uncropped Popup Preview.
 */
data class MediaPreviewMetadata(
    val bitmap: ImageBitmap? = null,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
    val durationMs: Long = 0L
) {
    val hasDimensions: Boolean
        get() = widthPx > 0 && heightPx > 0

    val formattedResolution: String
        get() = if (hasDimensions) "${widthPx} × ${heightPx}" else ""
}

/**
 * Native asynchronous thumbnail & full-preview loader using Android's [BitmapFactory],
 * [ExifInterface], [ThumbnailUtils], and [MediaMetadataRetriever] on [Dispatchers.IO]
 * backed by an in-memory [LruCache].
 */
object MediaThumbnailLoader {

    // Dynamically allocate 1/8th of the available JVM heap (in KB), clamped safely between 8 MB and 64 MB
    private val maxCacheSizeKb: Int = (Runtime.getRuntime().maxMemory() / 1024L / 8L)
        .toInt()
        .coerceIn(8 * 1024, 64 * 1024)

    private val thumbnailCache = object : LruCache<String, ImageBitmap>(maxCacheSizeKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // 4 bytes per pixel for ARGB_8888, reported in kilobytes
            return ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .toInt()
                .coerceAtLeast(1)
        }
    }

    /**
     * Evicts all cached thumbnails (useful under system memory pressure).
     */
    fun clearCache() {
        synchronized(thumbnailCache) {
            thumbnailCache.evictAll()
        }
    }

    /**
     * Returns true if [categoryId] supports visual image or video frame previews.
     */
    fun isVisualMediaCategory(categoryId: String): Boolean {
        return categoryId == FileScannerRepository.CATEGORY_IMAGES ||
            categoryId == FileScannerRepository.CATEGORY_VIDEOS
    }

    /**
     * Computes power-of-two `inSampleSize` so large camera photos are downsampled safely without OOM.
     */
    fun calculateInSampleSize(
        rawWidth: Int,
        rawHeight: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (rawHeight > reqHeight || rawWidth > reqWidth) {
            val halfHeight = rawHeight / 2
            val halfWidth = rawWidth / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }

    /**
     * Formats duration in milliseconds as `MM:SS` or `HH:MM:SS`.
     */
    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return ""
        val totalSeconds = (durationMs / 1000L).coerceAtLeast(1L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    private fun buildCacheKey(file: ScannedFile, targetSizePx: Int): String {
        return "${file.path}_${file.lastModified}_$targetSizePx"
    }

    /**
     * Returns a cached thumbnail synchronously if available.
     */
    fun getCachedThumbnail(file: ScannedFile, targetSizePx: Int = 320): ImageBitmap? {
        if (!isVisualMediaCategory(file.categoryId)) return null
        val key = buildCacheKey(file, targetSizePx)
        synchronized(thumbnailCache) {
            return thumbnailCache.get(key)
        }
    }

    /**
     * Loads and caches a downsampled thumbnail on [Dispatchers.IO] for image or video files.
     */
    suspend fun loadThumbnail(
        file: ScannedFile,
        targetSizePx: Int = 320
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        if (!isVisualMediaCategory(file.categoryId)) return@withContext null
        currentCoroutineContext().ensureActive()

        val cacheKey = buildCacheKey(file, targetSizePx)
        synchronized(thumbnailCache) {
            thumbnailCache.get(cacheKey)?.let { return@withContext it }
        }

        val targetFile = File(file.path)
        if (!targetFile.exists() || !targetFile.isFile) return@withContext null

        currentCoroutineContext().ensureActive()
        val bitmap: Bitmap? = when (file.categoryId) {
            FileScannerRepository.CATEGORY_IMAGES -> decodeOrientedBitmap(targetFile, targetSizePx)
            FileScannerRepository.CATEGORY_VIDEOS -> decodeVideoThumbnail(targetFile, targetSizePx)
            else -> null
        }

        currentCoroutineContext().ensureActive()
        val imageBitmap = bitmap?.asImageBitmap()
        if (imageBitmap != null) {
            synchronized(thumbnailCache) {
                thumbnailCache.put(cacheKey, imageBitmap)
            }
        }
        imageBitmap
    }

    /**
     * Loads a high-resolution uncropped preview and exact dimensions/duration on [Dispatchers.IO]
     * for the Full-Screen Uncropped Popup Preview dialog.
     */
    suspend fun loadFullPreview(
        file: ScannedFile,
        maxDimensionPx: Int = 1920
    ): MediaPreviewMetadata = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val targetFile = File(file.path)
        if (!targetFile.exists() || !targetFile.isFile) {
            return@withContext MediaPreviewMetadata()
        }

        when (file.categoryId) {
            FileScannerRepository.CATEGORY_IMAGES -> {
                val boundsOptions = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeFile(targetFile.absolutePath, boundsOptions)
                val exifOrientation = readExifOrientation(targetFile.absolutePath)
                val isRotated90Or270 = exifOrientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                    exifOrientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                    exifOrientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                    exifOrientation == ExifInterface.ORIENTATION_TRANSVERSE

                val displayWidth = if (isRotated90Or270) boundsOptions.outHeight else boundsOptions.outWidth
                val displayHeight = if (isRotated90Or270) boundsOptions.outWidth else boundsOptions.outHeight

                val highResBitmap = decodeOrientedBitmap(targetFile, maxDimensionPx)?.asImageBitmap()
                    ?: getCachedThumbnail(file, 320)

                MediaPreviewMetadata(
                    bitmap = highResBitmap,
                    widthPx = displayWidth.coerceAtLeast(0),
                    heightPx = displayHeight.coerceAtLeast(0),
                    durationMs = 0L
                )
            }

            FileScannerRepository.CATEGORY_VIDEOS -> {
                var width = 0
                var height = 0
                var durationMs = 0L
                var frameBitmap: Bitmap? = null

                val retriever = MediaMetadataRetriever()
                try {
                    retriever.setDataSource(targetFile.absolutePath)
                    val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L

                    if (rotation == 90 || rotation == 270) {
                        width = rawH
                        height = rawW
                    } else {
                        width = rawW
                        height = rawH
                    }

                    frameBitmap = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } catch (_: Exception) {
                    // Fallback to ThumbnailUtils below
                } finally {
                    runCatching { retriever.release() }
                }

                val resolvedBitmap = (frameBitmap ?: decodeVideoThumbnail(targetFile, maxDimensionPx))?.asImageBitmap()
                    ?: getCachedThumbnail(file, 320)

                MediaPreviewMetadata(
                    bitmap = resolvedBitmap,
                    widthPx = width,
                    heightPx = height,
                    durationMs = durationMs
                )
            }

            else -> MediaPreviewMetadata()
        }
    }

    private fun decodeOrientedBitmap(file: File, targetSizePx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(
                    rawWidth = bounds.outWidth,
                    rawHeight = bounds.outHeight,
                    reqWidth = targetSizePx,
                    reqHeight = targetSizePx
                )
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }

            val rawBitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
            applyExifOrientation(rawBitmap, readExifOrientation(file.absolutePath))
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun readExifOrientation(filePath: String): Int {
        return try {
            ExifInterface(filePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.preScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.preScale(-1f, 1f)
            }
            else -> return bitmap
        }

        return try {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated != bitmap) {
                bitmap.recycle()
            }
            rotated
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun decodeVideoThumbnail(file: File, targetSizePx: Int): Bitmap? {
        val clampedSize = targetSizePx.coerceIn(128, 1024)
        val systemThumb = runCatching {
            ThumbnailUtils.createVideoThumbnail(file, Size(clampedSize, clampedSize), null)
        }.getOrNull()

        if (systemThumb != null) return systemThumb

        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val rawFrame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            scaleDownBitmapIfNeeded(rawFrame, clampedSize)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleDownBitmapIfNeeded(bitmap: Bitmap, maxDimensionPx: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDimensionPx) return bitmap
        val ratio = maxDimensionPx.toFloat() / maxSide.toFloat()
        val dstWidth = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val dstHeight = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return try {
            val scaled = Bitmap.createScaledBitmap(bitmap, dstWidth, dstHeight, true)
            if (scaled != bitmap) {
                bitmap.recycle()
            }
            scaled
        } catch (_: Exception) {
            bitmap
        }
    }
}

/**
 * Reusable thumbnail composable that asynchronously renders real photo/video thumbnails
 * for media files and falls back cleanly to a styled category icon for non-media files.
 */
@Composable
fun FileThumbnailView(
    file: ScannedFile,
    fallbackIcon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    iconSize: Dp = 24.dp,
    targetSizePx: Int = 320,
    showVideoBadge: Boolean = true
) {
    val isVisualMedia = remember(file.categoryId) {
        MediaThumbnailLoader.isVisualMediaCategory(file.categoryId)
    }

    var thumbnailBitmap by remember(file.id, file.lastModified, targetSizePx) {
        mutableStateOf(MediaThumbnailLoader.getCachedThumbnail(file, targetSizePx))
    }

    LaunchedEffect(file.id, file.lastModified, targetSizePx, isVisualMedia) {
        if (isVisualMedia && thumbnailBitmap == null) {
            thumbnailBitmap = MediaThumbnailLoader.loadThumbnail(file, targetSizePx)
        }
    }

    Box(
        modifier = modifier.background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center
    ) {
        val loadedBitmap = thumbnailBitmap
        if (loadedBitmap != null) {
            Image(
                bitmap = loadedBitmap,
                contentDescription = file.name,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )

            if (showVideoBadge && file.categoryId == FileScannerRepository.CATEGORY_VIDEOS) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = "Video file",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
