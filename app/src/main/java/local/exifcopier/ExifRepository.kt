package local.exifcopier

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import com.drew.imaging.ImageMetadataReader
import java.io.ByteArrayOutputStream
import java.io.File

data class MetadataEntry(val group: String, val name: String, val value: String)

data class ExifSnapshot(
    val sourceName: String,
    val jpegSegments: List<JpegMetadata.Segment>?,
    val attributes: Map<String, String>
)

object ExifRepository {
    fun displayName(resolver: ContentResolver, uri: Uri): String {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) {
                val index = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return it.getString(index) ?: "照片"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "照片"
    }

    fun readBytes(resolver: ContentResolver, uri: Uri): ByteArray {
        val input = resolver.openInputStream(uri) ?: throw IllegalArgumentException("无法打开照片")
        return input.use { source ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val count = source.read(buffer)
                if (count < 0) break
                total += count
                if (total > 250L * 1024 * 1024) throw IllegalArgumentException("单张照片不能超过 250 MB")
                out.write(buffer, 0, count)
            }
            out.toByteArray()
        }
    }

    fun readAttributes(resolver: ContentResolver, uri: Uri): Map<String, String> {
        val input = resolver.openInputStream(uri) ?: throw IllegalArgumentException("无法读取 EXIF")
        val exif = input.use { ExifInterface(it) }
        return ExifTags.copyable.mapNotNull { tag ->
            exif.getAttribute(tag)?.let { tag to it }
        }.toMap()
    }

    fun readMetadata(resolver: ContentResolver, uri: Uri): List<MetadataEntry> {
        val entries = ArrayList<MetadataEntry>()
        var extractorError: Exception? = null
        try {
            val input = resolver.openInputStream(uri) ?: throw IllegalArgumentException("无法打开照片")
            val metadata = input.use { ImageMetadataReader.readMetadata(it) }
            for (directory in metadata.directories) {
                for (tag in directory.tags) {
                    val description = try {
                        directory.getDescription(tag.tagType) ?: directory.getString(tag.tagType) ?: ""
                    } catch (_: Exception) {
                        directory.getString(tag.tagType) ?: ""
                    }
                    entries += MetadataEntry(directory.name, tag.tagName, description)
                }
            }
        } catch (e: Exception) {
            extractorError = e
        }

        // ExifInterface is also a fallback for HEIC and formats not understood by the viewer.
        val attributes = try { readAttributes(resolver, uri) } catch (_: Exception) { emptyMap() }
        val existing = entries.map { it.name }.toHashSet()
        for ((tag, value) in attributes) {
            if (tag !in existing) entries += MetadataEntry("EXIF（补充）", tag, value)
        }
        if (entries.isEmpty() && extractorError != null) throw extractorError
        return entries.sortedWith(compareBy({ it.group }, { it.name }))
    }

    fun createSnapshot(context: Context, uri: Uri): ExifSnapshot {
        val resolver = context.contentResolver
        val bytes = readBytes(resolver, uri)
        val raw = if (JpegMetadata.isJpeg(bytes)) {
            JpegMetadata.transferableSegments(bytes)
        } else null
        val attributes = try { readAttributes(resolver, uri) } catch (_: Exception) { emptyMap() }
        if (raw.isNullOrEmpty() && attributes.isEmpty()) {
            throw IllegalArgumentException("源照片没有可复制的 EXIF / XMP / IPTC 信息")
        }
        return ExifSnapshot(displayName(resolver, uri), raw, attributes)
    }

    fun applySnapshot(context: Context, snapshot: ExifSnapshot, target: Uri) {
        val resolver = context.contentResolver
        val targetBytes = readBytes(resolver, target)
        if (JpegMetadata.isJpeg(targetBytes) && !snapshot.jpegSegments.isNullOrEmpty()) {
            val output = JpegMetadata.replace(snapshot.jpegSegments, targetBytes)
            writeBytes(resolver, target, output)
            return
        }
        if (snapshot.attributes.isEmpty()) {
            throw IllegalArgumentException("这种格式之间没有可转移的 EXIF 字段")
        }
        val temp = makeTemp(context, resolver, target, targetBytes)
        try {
            val exif = ExifInterface(temp)
            for ((tag, value) in snapshot.attributes) exif.setAttribute(tag, value)
            exif.saveAttributes()
            writeBytes(resolver, target, temp.readBytes())
        } finally {
            temp.delete()
        }
    }

    fun saveEdits(
        context: Context,
        uri: Uri,
        values: Map<String, String>,
        latitude: String,
        longitude: String,
        altitude: String
    ) {
        val resolver = context.contentResolver
        val bytes = readBytes(resolver, uri)
        val temp = makeTemp(context, resolver, uri, bytes)
        try {
            val exif = ExifInterface(temp)
            for ((tag, value) in values) {
                exif.setAttribute(tag, if (value.isBlank()) null else value)
            }
            if (latitude.isNotBlank() || longitude.isNotBlank()) {
                val lat = latitude.toDoubleOrNull()
                val lon = longitude.toDoubleOrNull()
                require(lat != null && lat in -90.0..90.0) { "纬度应为 -90 到 90 的数字" }
                require(lon != null && lon in -180.0..180.0) { "经度应为 -180 到 180 的数字" }
                exif.setLatLong(lat, lon)
            }
            if (altitude.isNotBlank()) {
                exif.setAltitude(altitude.toDoubleOrNull() ?: throw IllegalArgumentException("海拔必须是数字"))
            }
            exif.saveAttributes()
            writeBytes(resolver, uri, temp.readBytes())
        } finally {
            temp.delete()
        }
    }

    private fun makeTemp(context: Context, resolver: ContentResolver, uri: Uri, bytes: ByteArray): File {
        val name = displayName(resolver, uri)
        val extension = name.substringAfterLast('.', "").lowercase().take(8)
        val suffix = if (extension.isBlank()) ".jpg" else ".$extension"
        val file = File.createTempFile("exif-edit-", suffix, context.cacheDir)
        file.writeBytes(bytes)
        return file
    }

    private fun writeBytes(resolver: ContentResolver, uri: Uri, bytes: ByteArray) {
        val output = resolver.openOutputStream(uri, "wt")
            ?: throw IllegalArgumentException("没有该照片的写入权限")
        output.use { it.write(bytes); it.flush() }
    }
}
