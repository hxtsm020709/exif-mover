package local.exifcopier

import org.junit.Assert.assertEquals
import org.junit.Test

class TargetNamingTest {
    @Test
    fun keepsTargetExtensionAndAddsSequentialNumbers() {
        val used = HashSet<String>()
        assertEquals("IMG_0001.png", TargetNaming.next("IMG_0001.JPG", "old.png", used))
        assertEquals("IMG_0001.jpg", TargetNaming.next("IMG_0001.JPG", "other.jpg", used))
        assertEquals("IMG_0001(1).jpg", TargetNaming.next("IMG_0001.JPG", "another.jpg", used))
        assertEquals("IMG_0001(2).jpg", TargetNaming.next("IMG_0001.JPG", "last.jpg", used))
    }

    @Test
    fun caseInsensitiveNamesAlsoAvoidDuplicates() {
        val used = hashSetOf("photo.jpg")
        assertEquals("Photo(1).jpg", TargetNaming.next("Photo.jpg", "target.jpg", used))
    }
}
