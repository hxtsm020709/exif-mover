package local.exifcopier

import org.junit.Assert.assertEquals
import org.junit.Test

class TargetNamingTest {
    @Test
    fun keepsTargetExtensionAndAddsSequentialNumbers() {
        val taken = HashSet<String>()
        assertEquals("IMG_0001.png", TargetNaming.next("IMG_0001.JPG", "old.png", taken))
        assertEquals("IMG_0001.jpg", TargetNaming.next("IMG_0001.JPG", "other.jpg", taken))
        assertEquals("IMG_0001(1).jpg", TargetNaming.next("IMG_0001.JPG", "another.jpg", taken))
        assertEquals("IMG_0001(2).jpg", TargetNaming.next("IMG_0001.JPG", "last.jpg", taken))
    }

    @Test
    fun caseInsensitiveNamesAlsoAvoidDuplicates() {
        val taken = hashSetOf("photo.jpg")
        assertEquals("Photo(1).jpg", TargetNaming.next("Photo.jpg", "target.jpg", taken))
    }

    @Test
    fun skipsNamesAlreadyPresentInTheTargetFolder() {
        // Existing siblings are pre-loaded (the target's own name is removed by the caller).
        val taken = hashSetOf("img_0001.jpg", "img_0001(1).jpg")
        assertEquals("IMG_0001(2).jpg", TargetNaming.next("IMG_0001.JPG", "target.jpg", taken))
    }

    @Test
    fun returnsOwnNameWhenItAlreadyMatchesAndNothingElseTookIt() {
        val taken = HashSet<String>()
        assertEquals("IMG_0001.jpg", TargetNaming.next("IMG_0001.jpg", "IMG_0001.jpg", taken))
        // The name is now reserved for the rest of the batch.
        assertEquals("IMG_0001(1).jpg", TargetNaming.next("IMG_0001.jpg", "second.jpg", taken))
    }
}
