package app.aaral.vault

import app.aaral.vault.media.FolderAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** SAF folder-access mapping (phase 4): granted tree <-> gallery path. */
class FolderAccessTest {

    @Test
    fun grantedFolderCoversItselfAndSubfolders() {
        assertTrue(FolderAccess.covers("primary:DCIM", "DCIM"))
        assertTrue(FolderAccess.covers("primary:DCIM", "DCIM/Camera"))
        assertTrue(FolderAccess.covers("primary:Pictures", "Pictures/WhatsApp"))
        assertTrue(FolderAccess.covers(
            "primary:Pictures/WhatsApp", "Pictures/WhatsApp"))
        // Case-insensitive: MediaStore and SAF casing can differ.
        assertTrue(FolderAccess.covers("primary:DCIM", "dcim/camera"))
    }

    @Test
    fun otherFoldersAreNotCovered() {
        assertFalse(FolderAccess.covers("primary:DCIM", "Pictures"))
        assertFalse(FolderAccess.covers("primary:Pictures", "Download"))
        // Prefix tricks must not match: DCIM2 is not inside DCIM.
        assertFalse(FolderAccess.covers("primary:DCIM", "DCIM2/Camera"))
        assertFalse(FolderAccess.covers("primary:DCIM", null))
        assertFalse(FolderAccess.covers("primary:DCIM", ""))
    }

    @Test
    fun storageRootAndOtherVolumesAreRejected() {
        // Android 11+ never grants the root; treat it as unusable
        // rather than "access to everything".
        assertNull(FolderAccess.treeRelativePath("primary:"))
        assertFalse(FolderAccess.covers("primary:", "DCIM/Camera"))
        assertNull(FolderAccess.treeRelativePath("1234-5678:DCIM"))
        assertFalse(FolderAccess.covers("1234-5678:DCIM", "DCIM/Camera"))
    }

    @Test
    fun documentIdBuildsInsideTreeOnly() {
        assertEquals(
            "primary:DCIM/Camera/IMG_0001.jpg",
            FolderAccess.documentIdFor(
                "primary:DCIM", "DCIM/Camera", "IMG_0001.jpg"))
        assertEquals(
            "primary:Pictures/WhatsApp/IMG-20261213-WA0001.jpg",
            FolderAccess.documentIdFor(
                "primary:Pictures", "Pictures/WhatsApp",
                "IMG-20261213-WA0001.jpg"))
        // Outside the granted tree: no document id, consent path used.
        assertNull(FolderAccess.documentIdFor(
            "primary:DCIM", "Download", "photo.jpg"))
        // Unsafe names never build a path.
        assertNull(FolderAccess.documentIdFor(
            "primary:DCIM", "DCIM/Camera", "../secret.jpg"))
        assertNull(FolderAccess.documentIdFor(
            "primary:DCIM", "DCIM/Camera", ""))
        assertNull(FolderAccess.documentIdFor(
            "primary:DCIM", "DCIM/Camera", null))
    }

    @Test
    fun labelsAndCoveringTree() {
        assertEquals("DCIM", FolderAccess.treeLabel("primary:DCIM"))
        assertEquals("Pictures/WhatsApp",
            FolderAccess.treeLabel("primary:Pictures/WhatsApp"))
        val trees = listOf("primary:DCIM", "primary:Movies")
        assertEquals("primary:Movies",
            FolderAccess.coveringTree(trees, "Movies/Telegram"))
        assertNull(FolderAccess.coveringTree(trees, "Download"))
        assertNull(FolderAccess.coveringTree(emptyList(), "DCIM/Camera"))
    }
}
