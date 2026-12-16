package com.dokandar.core.platform

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.dokandar.core.domain.repository.PhotoStore
import com.dokandar.core.domain.rules.Limits
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import javax.inject.Inject
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Tech spec §Photos: decode with inSampleSize, scale so the long edge is at most 1280 px, then
 * save as JPEG stepping quality 80 → 50 until the file is at most 300 KB (R-L1). Very detailed
 * images that are still too big at 50 are scaled down further. Files go to filesDir/photos.
 */
class AndroidPhotoStore @Inject constructor(@ApplicationContext private val context: Context) : PhotoStore {
    override suspend fun import(uri: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decode(uri) ?: return@runCatching null
            val bytes = compress(bitmap)
            val name = "$DIR/${UUID.randomUUID()}.jpg"
            File(context.filesDir, name).apply { parentFile?.mkdirs() }.writeBytes(bytes)
            name
        }.getOrNull()
    }

    override fun file(relativePath: String): String = File(context.filesDir, relativePath).absolutePath

    /** Only files inside filesDir/photos are deleted, whatever the stored path says. */
    override suspend fun delete(relativePath: String) = withContext(Dispatchers.IO) {
        val root = File(context.filesDir, DIR).canonicalFile
        val file = File(context.filesDir, relativePath).canonicalFile
        if (file.parentFile == root) file.delete()
        Unit
    }

    override suspend fun cameraTarget(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, CAMERA_DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            FileProvider.getUriForFile(context, authority(context), file).toString()
        }.getOrNull()
    }

    private fun decode(uri: String): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri.toUri())?.use { BitmapFactory.decodeStream(it, null, bounds) }
        val longEdge = max(bounds.outWidth, bounds.outHeight)
        if (longEdge <= 0) return null
        var sample = 1
        while (longEdge / (sample * 2) >= MAX_EDGE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri.toUri())?.use { BitmapFactory.decodeStream(it, null, options) }
            ?: return null
        return fit(decoded, MAX_EDGE)
    }

    private fun fit(bitmap: Bitmap, maxEdge: Int): Bitmap {
        val edge = max(bitmap.width, bitmap.height)
        if (edge <= maxEdge) return bitmap
        val ratio = maxEdge.toFloat() / edge
        return bitmap.scale((bitmap.width * ratio).roundToInt(), (bitmap.height * ratio).roundToInt())
    }

    private fun compress(start: Bitmap): ByteArray {
        var bitmap = start
        while (true) {
            for (quality in QUALITIES) {
                val out = ByteArrayOutputStream()
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                if (out.size() <= Limits.MAX_PHOTO_BYTES) return out.toByteArray()
            }
            bitmap = fit(bitmap, (max(bitmap.width, bitmap.height) * SHRINK).roundToInt())
        }
    }

    companion object {
        private const val DIR = "photos"

        /** cacheDir/camera, listed in res/xml/dokandar_files.xml. */
        private const val CAMERA_DIR = "camera"

        /** The FileProvider declared in this module's manifest. */
        fun authority(context: Context): String = "${context.packageName}.files"

        private const val MAX_EDGE = 1280
        private const val SHRINK = 0.8f
        private val QUALITIES = listOf(80, 70, 60, 50)
    }
}
