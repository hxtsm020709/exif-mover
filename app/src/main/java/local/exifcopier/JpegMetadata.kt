package local.exifcopier

import java.io.ByteArrayOutputStream

/** Byte-for-byte JPEG metadata segment transfer. Pixel scan data is never parsed or changed. */
object JpegMetadata {
    data class Segment(val marker: Int, val bytes: ByteArray)
    data class Parsed(val segments: List<Segment>, val scanAndEnd: ByteArray)

    fun isJpeg(bytes: ByteArray): Boolean = bytes.size >= 4 &&
        bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()

    fun parse(bytes: ByteArray): Parsed {
        require(isJpeg(bytes)) { "不是有效的 JPEG 文件" }
        val result = ArrayList<Segment>()
        var offset = 2
        while (offset < bytes.size) {
            if (bytes[offset] != 0xFF.toByte()) {
                throw IllegalArgumentException("JPEG 段结构损坏（位置 $offset）")
            }
            val marker = bytes[offset + 1].toInt() and 0xFF
            if (marker == 0xDA) {
                return Parsed(result, bytes.copyOfRange(offset, bytes.size))
            }
            if (marker == 0xD9) {
                return Parsed(result, bytes.copyOfRange(offset, bytes.size))
            }
            if (marker == 0x00 || marker == 0xFF) {
                throw IllegalArgumentException("JPEG 标记结构异常")
            }
            val total = if (marker == 0x01 || marker in 0xD0..0xD7) {
                2
            } else {
                if (offset + 4 > bytes.size) throw IllegalArgumentException("JPEG 段长度缺失")
                val length = ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
                    (bytes[offset + 3].toInt() and 0xFF)
                if (length < 2 || offset + 2 + length > bytes.size) {
                    throw IllegalArgumentException("JPEG 段长度无效")
                }
                2 + length
            }
            result += Segment(marker, bytes.copyOfRange(offset, offset + total))
            offset += total
        }
        throw IllegalArgumentException("JPEG 缺少图像数据段")
    }

    fun isTransferable(segment: Segment): Boolean {
        val b = segment.bytes
        fun signature(ascii: String): Boolean {
            val s = ascii.toByteArray(Charsets.US_ASCII)
            if (b.size < 4 + s.size) return false
            return s.indices.all { b[it + 4] == s[it] }
        }
        return when (segment.marker) {
            0xE1 -> signature("Exif\u0000\u0000") ||
                signature("http://ns.adobe.com/xap/1.0/\u0000") ||
                signature("http://ns.adobe.com/xmp/extension/\u0000")
            0xED -> signature("Photoshop 3.0\u0000")
            else -> false
        }
    }

    fun transferableSegments(source: ByteArray): List<Segment> =
        parse(source).segments.filter(::isTransferable)

    fun replace(sourceMetadata: List<Segment>, target: ByteArray): ByteArray {
        val parsed = parse(target)
        val out = ByteArrayOutputStream(target.size + sourceMetadata.sumOf { it.bytes.size })
        out.write(0xFF)
        out.write(0xD8)
        var index = 0
        // Keep the target's own JFIF header first, as required by common JPEG decoders.
        if (parsed.segments.firstOrNull()?.marker == 0xE0) {
            out.write(parsed.segments[0].bytes)
            index = 1
        }
        sourceMetadata.forEach { out.write(it.bytes) }
        for (i in index until parsed.segments.size) {
            val segment = parsed.segments[i]
            if (!isTransferable(segment)) out.write(segment.bytes)
        }
        out.write(parsed.scanAndEnd)
        return out.toByteArray()
    }
}
