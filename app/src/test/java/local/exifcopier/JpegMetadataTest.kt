package local.exifcopier

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class JpegMetadataTest {
    private fun segment(marker: Int, payload: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0xFF); out.write(marker)
        val length = payload.size + 2
        out.write(length shr 8); out.write(length and 0xFF)
        out.write(payload)
        return out.toByteArray()
    }

    private fun jpeg(metadata: List<ByteArray>, scan: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0xFF); out.write(0xD8)
        metadata.forEach { out.write(it) }
        out.write(scan)
        return out.toByteArray()
    }

    @Test
    fun transfersExifXmpIptcAndPreservesScan() {
        val exif = segment(0xE1, "Exif\u0000\u0000SOURCE".toByteArray())
        val xmp = segment(0xE1, "http://ns.adobe.com/xap/1.0/\u0000XMP".toByteArray())
        val iptc = segment(0xED, "Photoshop 3.0\u0000IPTC".toByteArray())
        val source = jpeg(listOf(exif, xmp, iptc), byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, 2))
        val oldExif = segment(0xE1, "Exif\u0000\u0000OLD".toByteArray())
        val app0 = segment(0xE0, "JFIF\u0000".toByteArray())
        val scan = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, 2, 11, 22, 0xFF.toByte(), 0xD9.toByte())
        val target = jpeg(listOf(app0, oldExif), scan)

        val output = JpegMetadata.replace(JpegMetadata.transferableSegments(source), target)
        val parsed = JpegMetadata.parse(output)
        assertEquals(4, parsed.segments.size)
        assertArrayEquals(app0, parsed.segments[0].bytes)
        assertArrayEquals(exif, parsed.segments[1].bytes)
        assertArrayEquals(xmp, parsed.segments[2].bytes)
        assertArrayEquals(iptc, parsed.segments[3].bytes)
        assertArrayEquals(scan, parsed.scanAndEnd)
    }

    @Test
    fun keepsIccAndOtherTargetApplicationData() {
        val exif = segment(0xE1, "Exif\u0000\u0000SOURCE".toByteArray())
        val icc = segment(0xE2, "ICC_PROFILE\u0000TARGET".toByteArray())
        val scan = byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0, 2, 99)
        val output = JpegMetadata.replace(JpegMetadata.transferableSegments(jpeg(listOf(exif), scan)),
            jpeg(listOf(icc), scan))
        assertTrue(JpegMetadata.parse(output).segments.any { it.bytes.contentEquals(icc) })
        assertArrayEquals(scan, JpegMetadata.parse(output).scanAndEnd)
    }
}
