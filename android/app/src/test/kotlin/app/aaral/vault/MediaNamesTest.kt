package app.aaral.vault

import app.aaral.vault.media.MediaNames
import org.junit.Assert.assertEquals
import org.junit.Test

/** Lock/unlock naming + destination logic (v0.2.1). */
class MediaNamesTest {

    @Test
    fun mediaGoesToGalleryFilesGoToDownloads() {
        assertEquals(MediaNames.Target.GALLERY,
            MediaNames.targetFor("image/jpeg"))
        assertEquals(MediaNames.Target.GALLERY,
            MediaNames.targetFor("video/mp4"))
        assertEquals(MediaNames.Target.DOWNLOADS,
            MediaNames.targetFor("application/pdf"))
        assertEquals(MediaNames.Target.DOWNLOADS,
            MediaNames.targetFor("application/zip"))
        assertEquals("Pictures/Aaral",
            MediaNames.relativePathFor(MediaNames.Target.GALLERY))
        assertEquals("Download/Aaral",
            MediaNames.relativePathFor(MediaNames.Target.DOWNLOADS))
    }

    @Test
    fun sanitizeStripsPathsAndUnsafeCharacters() {
        assertEquals("photo.jpg",
            MediaNames.sanitizeDisplayName("../../photo.jpg"))
        assertEquals("a_b_c.png",
            MediaNames.sanitizeDisplayName("a:b*c.png"))
        assertEquals("file", MediaNames.sanitizeDisplayName("///"))
        assertEquals("file", MediaNames.sanitizeDisplayName(""))
        assertEquals("my photo (1).jpg",
            MediaNames.sanitizeDisplayName("my photo (1).jpg"))
    }

    @Test
    fun uniqueNameAvoidsCollisionsCaseInsensitively() {
        val existing = setOf("IMG_1.jpg", "IMG_1 (1).jpg")
        assertEquals("IMG_2.jpg",
            MediaNames.uniqueDisplayName(existing, "IMG_2.jpg"))
        assertEquals("IMG_1 (2).jpg",
            MediaNames.uniqueDisplayName(existing, "IMG_1.jpg"))
        assertEquals("img_1 (2).jpg",
            MediaNames.uniqueDisplayName(existing, "img_1.jpg"))
        assertEquals("notes (1)",
            MediaNames.uniqueDisplayName(setOf("notes"), "notes"))
        assertEquals(".hidden (1)",
            MediaNames.uniqueDisplayName(setOf(".hidden"), ".hidden"))
    }
}
