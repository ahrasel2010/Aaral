package app.aaral.vault

import app.aaral.vault.crypto.AesGcm
import app.aaral.vault.crypto.Crypto
import app.aaral.vault.crypto.DeviceCipher
import app.aaral.vault.vault.UnlockResult
import app.aaral.vault.vault.VaultCore
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Base64

/** Deterministic device cipher; the v1 fixture below was generated with it. */
class FixedDeviceCipher : DeviceCipher {
    private val key = ByteArray(32) { (it * 7 + 3).toByte() }
    override fun encrypt(plaintext: ByteArray, aad: ByteArray): ByteArray =
        AesGcm.encrypt(key, plaintext, aad)
    override fun decrypt(blob: ByteArray, aad: ByteArray): ByteArray =
        AesGcm.decrypt(key, blob, aad)
}

/**
 * Phase 2 tests: v0.1 -> v0.2 index migration, albums, rename/search,
 * PIN change, biometric slot plumbing.
 */
class VaultCoreTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun newVault(dir: File, cipher: DeviceCipher = SoftwareDeviceCipher()) =
        VaultCore(dir, cipher, kdfIterations = 10_000)

    private fun importBytes(vault: VaultCore, name: String, size: Int = 2_000,
                            albumId: String? = null) =
        vault.importFile(name, "image/jpeg",
            ByteArrayInputStream(Crypto.randomBytes(size)), null, albumId)

    // ---- v0.1 (index v1) migration ------------------------------------------
    // Fixture: a real vault directory written by the v0.1 code (index
    // format v1, no albums), PIN 246810, one photo "purono-chobi.jpg"
    // whose plaintext is ByteArray(5000) { (it % 251).toByte() }.

    @Test
    fun v1VaultMigratesAndKeepsWorking() {
        val dir = tmp.newFolder("vault-v1")
        for ((path, b64) in V1_FIXTURE) {
            val f = File(dir, path)
            f.parentFile.mkdirs()
            f.writeBytes(Base64.getDecoder().decode(b64))
        }
        val vault = VaultCore(dir, FixedDeviceCipher(), kdfIterations = 10_000)
        assertEquals(UnlockResult.Success, vault.unlock("246810".toCharArray()))
        val items = vault.list()
        assertEquals(1, items.size)
        assertEquals("purono-chobi.jpg", items[0].name)
        assertNull(items[0].albumId)
        assertEquals(0, vault.listAlbums().size)
        val expected = ByteArray(5000) { (it % 251).toByte() }
        assertArrayEquals(expected, vault.readFileBytes(items[0].id))

        // Using a phase-2 feature rewrites the index as v2; the vault must
        // still unlock and keep the old photo afterwards.
        val album = vault.createAlbum("পরিবার")
        assertTrue(vault.moveToAlbum(items[0].id, album.id))
        vault.lock()
        val reopened = VaultCore(dir, FixedDeviceCipher(), kdfIterations = 10_000)
        assertEquals(UnlockResult.Success, reopened.unlock("246810".toCharArray()))
        assertEquals(1, reopened.listAlbums().size)
        assertEquals(album.id, reopened.list()[0].albumId)
        assertArrayEquals(expected, reopened.readFileBytes(items[0].id))
    }

    // ---- albums ---------------------------------------------------------------

    @Test
    fun albumCrudMoveAndCounts() {
        val dir = tmp.newFolder("albums")
        val vault = newVault(dir)
        vault.createVault("123456".toCharArray())
        val a = importBytes(vault, "a.jpg")
        val album = vault.createAlbum("  NID  ")
        assertEquals("NID", album.name)
        val b = importBytes(vault, "b.jpg", albumId = album.id)
        assertEquals(album.id, vault.list().first { it.id == b.id }.albumId)
        assertEquals(1, vault.listAlbums()[0].count)

        assertTrue(vault.moveToAlbum(a.id, album.id))
        assertEquals(2, vault.listAlbums()[0].count)
        assertTrue(vault.moveToAlbum(a.id, null))
        assertNull(vault.list().first { it.id == a.id }.albumId)
        assertFalse(vault.moveToAlbum(a.id, "no-such-album"))

        assertTrue(vault.renameAlbum(album.id, "কাগজপত্র"))
        assertEquals("কাগজপত্র", vault.listAlbums()[0].name)

        // Safe delete: files survive with no album.
        assertTrue(vault.deleteAlbum(album.id, deleteFiles = false))
        assertEquals(0, vault.listAlbums().size)
        assertEquals(2, vault.list().size)
        assertNull(vault.list().first { it.id == b.id }.albumId)
    }

    @Test
    fun deleteAlbumWithFilesRemovesThem() {
        val dir = tmp.newFolder("albums2")
        val vault = newVault(dir)
        vault.createVault("123456".toCharArray())
        val album = vault.createAlbum("মুছব")
        val inside = importBytes(vault, "inside.jpg", albumId = album.id)
        val outside = importBytes(vault, "outside.jpg")
        assertTrue(vault.deleteAlbum(album.id, deleteFiles = true))
        assertEquals(listOf(outside.id), vault.list().map { it.id })
        assertFalse(File(dir, "files/${inside.id}.bin").exists())
    }

    // ---- rename / search --------------------------------------------------------

    @Test
    fun renameAndSearch() {
        val dir = tmp.newFolder("rename")
        val vault = newVault(dir)
        vault.createVault("123456".toCharArray())
        val a = importBytes(vault, "IMG_001.jpg")
        importBytes(vault, "passport-scan.pdf")
        assertTrue(vault.rename(a.id, "  NID-front.jpg "))
        assertEquals("NID-front.jpg", vault.list().first { it.id == a.id }.name)
        assertEquals(1, vault.search("nid").size)
        assertEquals(1, vault.search("PASSPORT").size)
        assertEquals(2, vault.search("").size)
        assertEquals(0, vault.search("xyz").size)
        assertFalse(vault.rename("no-such-id", "x.jpg"))
    }

    // ---- PIN change ---------------------------------------------------------------

    @Test
    fun changePinKeepsVaultAndRejectsWrongOldPin() {
        val dir = tmp.newFolder("pinchange")
        val cipher = SoftwareDeviceCipher()
        val vault = newVault(dir, cipher)
        vault.createVault("111111".toCharArray())
        val entry = importBytes(vault, "a.jpg")

        assertFalse(vault.changePin("999999".toCharArray(), "222222".toCharArray()))
        assertTrue(vault.changePin("111111".toCharArray(), "222222".toCharArray()))
        vault.lock()

        val reopened = newVault(dir, cipher)
        assertEquals(UnlockResult.WrongPin, reopened.unlock("111111".toCharArray()))
        assertEquals(UnlockResult.Success, reopened.unlock("222222".toCharArray()))
        assertEquals(entry.id, reopened.list()[0].id)
    }

    // ---- biometric slot -------------------------------------------------------------

    @Test
    fun biometricSlotRoundtripAndBadVmkRejected() {
        val dir = tmp.newFolder("bio")
        val cipher = SoftwareDeviceCipher()
        val vault = newVault(dir, cipher)
        vault.createVault("135790".toCharArray())
        importBytes(vault, "a.jpg")
        assertFalse(vault.hasBiometricSlot())

        // Simulate the Android layer: wrap VMK with some other key, store.
        val bioKey = Crypto.randomBytes(32)
        val inner = AesGcm.encrypt(bioKey, vault.exportVmkForBiometric())
        vault.storeBiometricSlot(inner)
        assertTrue(vault.hasBiometricSlot())
        vault.lock()

        val reopened = newVault(dir, cipher)
        val storedInner = reopened.readBiometricSlot()
        assertArrayEquals(inner, storedInner)
        val vmk = AesGcm.decrypt(bioKey, storedInner!!)
        assertTrue(reopened.unlockWithVmk(vmk))
        assertEquals(1, reopened.list().size)
        reopened.lock()

        // A wrong VMK must not unlock, and PIN must still work afterwards.
        assertFalse(reopened.unlockWithVmk(Crypto.randomBytes(32)))
        assertFalse(reopened.isUnlocked)
        assertEquals(UnlockResult.Success, reopened.unlock("135790".toCharArray()))

        reopened.clearBiometricSlot()
        assertFalse(reopened.hasBiometricSlot())
        assertNull(reopened.readBiometricSlot())
    }

    // ---- streaming export -------------------------------------------------------------

    @Test
    fun writeDecryptedStreamsWholeFile() {
        val dir = tmp.newFolder("export")
        val vault = newVault(dir)
        vault.createVault("123456".toCharArray())
        val data = Crypto.randomBytes(3_000_000)
        val entry = vault.importFile("big.bin", "application/octet-stream",
            ByteArrayInputStream(data), null)
        val out = ByteArrayOutputStream()
        vault.writeDecrypted(entry.id, out)
        assertArrayEquals(data, out.toByteArray())
    }

    // ---- v0.2.1 lock/unlock verification -----------------------------------
    // The lock flow deletes the gallery original only after verifyEntry
    // proves the encrypted copy identical; the unlock flow removes the
    // vault entry only after the gallery copy is written and verified.

    @Test
    fun verifyEntryMatchesOriginalHashOnly() {
        val dir = tmp.newFolder("verify")
        val vault = newVault(dir)
        vault.createVault("123456".toCharArray())
        val data = Crypto.randomBytes(500_000)
        val entry = vault.importFile("clip.mp4", "video/mp4",
            ByteArrayInputStream(data), null, null,
            durationMs = 65_000, pageCount = 0)
        val sha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(data)
        assertTrue(vault.verifyEntry(entry.id, sha))
        val wrongSha = java.security.MessageDigest.getInstance("SHA-256")
            .digest(Crypto.randomBytes(10))
        assertFalse(vault.verifyEntry(entry.id, wrongSha))
        assertFalse(vault.verifyEntry("no-such-id", sha))
    }

    @Test
    fun lockUnlockSequenceKeepsDataUntilVerified() {
        val dir = tmp.newFolder("lock-unlock")
        val vault = newVault(dir)
        vault.createVault("123456".toCharArray())
        val data = Crypto.randomBytes(123_456)
        val entry = vault.importFile("photo.jpg", "image/jpeg",
            ByteArrayInputStream(data), null)
        // Simulate unlock: write decrypted copy out, verify, then delete.
        val galleryCopy = File(tmp.newFolder("gallery"), "photo.jpg")
        galleryCopy.outputStream().use { vault.writeDecrypted(entry.id, it) }
        assertArrayEquals(data, galleryCopy.readBytes())
        assertEquals(1, vault.list().size) // still in vault before delete
        vault.delete(entry.id)
        assertEquals(0, vault.list().size)
        assertArrayEquals(data, galleryCopy.readBytes())
    }

    @Test
    fun durationAndPageCountSurviveRelock() {
        val dir = tmp.newFolder("v3-meta")
        val cipher = SoftwareDeviceCipher()
        val vault = newVault(dir, cipher)
        vault.createVault("123456".toCharArray())
        vault.importFile("clip.mp4", "video/mp4",
            ByteArrayInputStream(Crypto.randomBytes(1000)), null, null,
            durationMs = 3_723_000, pageCount = 0)
        vault.importFile("doc.pdf", "application/pdf",
            ByteArrayInputStream(Crypto.randomBytes(1000)), null, null,
            durationMs = 0, pageCount = 12)
        vault.lock()
        val reopened = newVault(dir, cipher)
        assertTrue(reopened.unlock("123456".toCharArray())
            is UnlockResult.Success)
        val byName = reopened.list().associateBy { it.name }
        assertEquals(3_723_000L, byName.getValue("clip.mp4").durationMs)
        assertEquals(12, byName.getValue("doc.pdf").pageCount)
    }

    companion object {
        private val V1_FIXTURE: Map<String, String> = mapOf(
        "files/10ea4a81dfbc0798eaedeab649863379.bin" to (
            "QUFSQUwxAQAQAAATVHCU5IhZYaVlGAiJaa2XhvWn3Izi0Up1VCtn4cUdKP9nKkGWaXdZAZrkwxl+" +
            "/Wly837imkW9xx+ZUp6qJej5UEpH09YgKZJFarApuZCeaUcNLhNbMhLMRsFE02BuU18OgaOPoND1" +
            "Lk/80cmgxYzujUXdjILH7Wdne4WmgzB5z6FHPPEHhAMwdo02RyI2CcG9TC2kVR+eJMEfEvg4/KkR" +
            "oYbyn9Cu/NbQmPTeCWViZswlAyykiPtJNoEla4oeP6cvC4AikzR8GMrNs30TGf1LTzDKvKXvZ6cK" +
            "Z6P5SYLkBWvGchvs1/KNjrRly0RMLtFxJDNK9i3bvX0XNxZcL9LvX03AVP36Cf95ihFC6rl1fwJP" +
            "fj2G7RqZFSmNPW6rQe5lD0gsO7ilbtlmzfBbOClqP1ExlXDROJNl2b5mUNP5MgdXJ1TxnxzfgUWo" +
            "UkSPJpnVCNzJp3HUYgjQ1S0dB4JsOsomz+S34KMRkNEecr+HlMph9hd3eVFJJE+8mp33D2R5zhA+" +
            "DZc5x7IVD8u98CZyW7IAlXKvCeXqvSsyxcyPQLzvUJsMgtu2UVUkrMzmoKP0KDEYvUFpODBfUxS3" +
            "vgQBwES8VHndQAdimQTDPxdgQY0kPPaKdsKKJhegweu+qN7c2C6BKfRT2pBr89TGR8nMca3bR/nN" +
            "mmRvBNUBUzAxMS5QE7e6MiTd1yPQhSIbQf892h0wPnL2/ziW+1PS1DdsMHY6dEAq0yKRvXripI3L" +
            "0UQSUBGRcxWUIqb81XPMDPWPf2TCMlyKUHyORI2XgRUVgj5+7P9bRjjZY8TiE8DEMUSsaVbjYee1" +
            "HxRqq1ctdcytLvrKw/EmSbcSq3TAJjcusoh4kaTq2WeP0kQJNCo79LimKEF0ztJX53i5kr8JhVKO" +
            "MiL5CBwJ/YP09YCSg412/kaTr904uu56wHZOrWNMSy7eWvd/ZF4iSFTyzy5kK9ilZjzRXgEv1aNF" +
            "X659mcWqBDw6NQW9Bo05PPs81cOzQxiS8ZxTIsfQoZ+873IqqPlVhmlQiEs/gV5tmrtLFnoKYuax" +
            "Nj80kelE124XGa3AK7ckSNtw+GLzdGnzIMuP15hNgHM9nj58pqFjF4iY8YljoX1D2z2x+5x5Z31K" +
            "NqgKxW0y8IS/nBHB+kEGUzyhKfdwINbMECMloEoh+Yctiou3ltwdr19ixrDBbdXpKxH6fR5K9j1F" +
            "mtSzOG1osoSInOj4zWuD/hIDgltrAD8CIqAlCRE3JRugvydrncJXWEQjYNbkxObRNGvp7IrDIwBW" +
            "LrWWFlYdcdYx1bVu/nL/0VwM/bBsUEQPB++ah023KKM0br/+5V2C9OZCOPtldYywVesAcHRrZlYF" +
            "l1qfFIa5CCuhgGjt6CyL0IBX3CJW6n4yyrW/lvwZSKzuNqrxMCREZrIh2xU/b3jVse5s8j3mpjDX" +
            "FNi+InwtI5TNS6bQZf4UdIWbr4gsTrlqERNyzDFGbSPuOhAvU3QtTCRSKXx2vgoUSuhUplegM6oY" +
            "cAGyhk+G7nLzVw9yVRmB05Ajh5C2a+xKRr2CQb2Bzq/VyVo+z8KrUjrMhS4a/rbNDd+3rJpumlMt" +
            "3K8a4bhp9uYDJn3Q5Y2o+2P2Aw9s1OywEYlL2ovvNZ2h3Aiwv8ZKxi/kQ/1c0bwKDQj2UmzKgldx" +
            "z4ZebyRrhXUA6AGvC1NEW2Vojn+zgC/MBmsz4pItT6fDWZNgFp13t8OECEISFVPwXjGl5bZ4D6ns" +
            "qoqxz2dYVLRHYfzIbHi0YalrZPWNJi5RaMRcoeqkpL1naImb/hoWq8DqbfulIP6FGF4BjftTUtr/" +
            "qF2hBX/rjJG6gcm4g9NnLymquecx2dUK8QE8GiEGJIvulyafl7IoA2SIxsZ6xQGs/ZxTHREIJ1MO" +
            "ARcVdEMQMDaJt5X4vh6oqfDx7Uvt5Xs9bNNCUTLB6MXUJCJNyGJiJTm6fiDLRWMKtG8sz6z+PMAF" +
            "MwOaRJJADvYXgh/iPQ3UzUhT16Z/uQbJUqR1e55sdWHdjJ7+Nn9OEEHO9Puhp/ojQ6p36KGRz/9N" +
            "Z3kkOON0qu9uBgdVVvG8eKdKTCaK6U2xb/zxbl/epjKaUGGMvwz4jqmZ/ckX7qYWlpyxA07nTAEa" +
            "d1OXg6MTB2Ol+ooDgj2NeR7f6J7ee7VOMxqQ7DCjSmZm3hpMbDuD6hpVLP4RMlPDj/tcfRDmkxL5" +
            "XQpguEOLX+94ifevYeThRhX6NuDRS9cFN2nQAIbb9CX1Qrf0vkUX0BP0GgUk5mZlYAJ0yqcmOarl" +
            "tZl8nW9QmLsv7mU86dDgUg5tjpoSrGbs0w4D5LQy1X+8biHPlDT+LJJPzytSYLbVOgf5ESHXNbjf" +
            "7aZFwHcElM93YEkoSM7UXfyBrB10J4SI3OXwcQ4k/WPhQfPe0NXvuAyQ5LT144cXYWsuPaYmLNiP" +
            "6C54/I9NVpXJjtoTbG7DHuWleBspaeYb448ZY9dkRHYZ+dUzVWdvjAiadXrwaPSwG7WLs5U3+vOw" +
            "B12JQIVUNguxgdPHRuhS33DXnQm9f8Y82WB00+5kvQ2KyxQmk1/zEWVPzwnX6xwy5QtDWmqnHwv9" +
            "0Sg5diSefwrTk5btvLN2caWOt6N19qzsy2wOA2ItHAVnEGZXK6T4oARwOV7ozczN70XvcycBMz6g" +
            "584jswzagTbfDscS04gkibT/slNr17/CJql66X4lbkrMGvGblly8Il1WBPqlgqF67Zmiu+X4oc+j" +
            "/Ho8ZPn0W9hC9atzdJYj6Qitv77BMtreaO/9rqsyGV6H332qnqov1pshJHmhr30IWbs21+8ND8AF" +
            "D+M8AK+1YmoZytgOj/BnasVAT9cf0G98Ja1ukldyAXLhab/ShNr+3TtqBROWp2uZFzdty+TqE9pI" +
            "v//T8UxfIWlDjDvSuHTSqLe2/pyHJnJR77s3tRGp9TRot9HixmdzhxTL7wiJftRzwG5rrH7Ttk86" +
            "W2vUH8Np9HXsYHmOeX9hdydkGUvTC+rHvKsRMLNRNnkYh65t57VxWdchZnrtrZEjZ7ODNhtxCPpl" +
            "Wv5b8waieGAE2FNouVqjSi0in+YMpwPvfhme0XP5/u+6xvg28AzB6AOH3JlVUmA2H43vHAv5ERA1" +
            "0lDxCk1TZy4SQACRj6h7085HGTqscp32KlY0xoesK04aKUrNGNaxoH4EjKMVUv6BpkuXy1iLIsJ5" +
            "eb5mNmKZxlz0rchuWwzFGY811PM0TLlH3iEyz94cGOwLeBz/Fk843DwjugfcF6WcyklAgeP2U0+L" +
            "23sJpqiAvu/4d6kS9XyeVj6gWSl+vpw1zZDXgWOgqDZLeBl4FrDXT/BxVMV9vOgV909C0CsVYZr3" +
            "xGjCC+g/vS+z31oO61mEKPtv2XnDb/OhRBgvGR/CUkuhQJsIGrSJOqUPZoVMjNRBoklhneaoQG11" +
            "8+bJcoDzSK7vFGyNw0Ta+18Y6XjvvxF6f7J7aJqyyeBwWG0WwDeQS9dGd/fRhbDCl7HIh/L8xGk7" +
            "qlCyrGZqV6C6oZKDvh87cRsrLUIPEgd7fszdx7pAPonXHmf6M3EL75d0vNED2g62NLKty9ETLnwl" +
            "pErX/M3RHqfdjyz0FZV0HSJpiYpQjrrDXRhP/GOfAtJO6m6yW9uLirs+FamwGR+wI6cxy/DrSTAz" +
            "KpbF4CQ0XbQojAzgmvTZ4Wrjli1N9aBSw7h/DH0uxVySWNP4goL7AhNuMKq8aHljd13tTmr/Vy5y" +
            "yhxVSKArKfhfZZRsaocePzZtePd1KXxaGD665c4hYIW6ASQRoZ/PyEi8J6UE84Pb46VWXht1U4VA" +
            "V/wPkrTHSW1I3NFTLyEI7URbgDl5Ovi5mcdAl6GfcskT1qZm28miszlFf9fKPkFk9J0L+boK2A2J" +
            "krSxdztBPyAPuJYlZ4ZX+wl8w29DPPf4svtiWc8jx7QNUemp521hnYdtqg67vQdBrHYCLA2ad/Nk" +
            "uxfB9g16Dl9HVITVyAjlz0ewbgq+OPEYXS11zfQ5KjofFFyBCAtd7ipOlPaRZ+IxmCC0UqMBbOne" +
            "pN4Ci80LJK/L/fabyqUSPsfJ3DT/VkrVgFhQdntRPOBdr3xEwKN4BypdPJmUarFKOERojuNeMWfL" +
            "KFqvN0sochMgqcPqOpR3euSXcAgZHAYP2e503HLM8FxfR8U5hc7zRniDfixQZtNizgTeh0/Q/mp9" +
            "pRO0p+zk3BfsyLDgUe5lIHLbXdYdZP4ljo2IjsbzF+AUfmqzt5z7nuEZS1otXQbl0lNtGzCApH91" +
            "rzok5EfTF/iL6bylI95NUPN5+TT0wUQsd46lal+jlvtoli32LYaiKJmLprBuSeK0o6xPCNRCBuTR" +
            "lhwhErA3Fpd5qr9ZE2HI9e95ueQpM6l1enWEB1in4l/au9RtWhwmQj36NRWVbZEROzAPTbcWtFf3" +
            "9Z+9I6jc/t94/RVMXLLbCsOn8LEIzjZroj4p2DI0+B+fdZi3vhrfBae+d5kNTPygsX4umjYN6Wge" +
            "GkK1QxDAypJJizl9BBaDxoAoLLwU8cC5jY46k9NgX+0/QFyPP010YF5RuBqIBux1wVU9iMgJF6/w" +
            "cPeEZqQa6mHJYJaX6t+cc92tTAQEB1xnyoEOFfpyvQWEto9HwRyihb57K6wMz5U9WC7/N0Jhz+VJ" +
            "B49X50XoH5sthWGX+/Truzh+wtZTe8M5GuqxR+yuUNo12Ms8KXmo2iKfKtLABfxqv9VRX6KoXH25" +
            "JopMip8q/3kIUp7tYVRzUdJBNOFQFlm8GlHjKcObbOZOBwDeDYbpVli4tAPhmrPbbe/fscxZ2y8K" +
            "YzaWl+TV/cU3fw+q50wTyCqlYHtAnRbihDR0jmN0g7KHihaqezuj7YHJp8QAR6ah/HUuUqysAXGx" +
            "oNe3CWC+ScauPNG6XQ9rcV3oWg65A8IZxP3FtS51oXnMaNh2IkHwkEeDNtywN1DmRWjFBRHiBZCT" +
            "9/q62h3eEUJaQXBisJ974qstBIvwoG0/Z7wr8JG+dGBDJ2d7phJeDKbLtmVT20cAAgEnKFcpDYUK" +
            "NvK9fjUT7PeMYjV8JLBIP/iJ6gHfWSMG/CCK6iZPB4m0HqQoBwd+NuiS6IioM/Qp3mE3McgiENUl" +
            "wyOAA424WITqVdiPLfxKH3zhaRiYTETyE7tOfIm6m8QTnUOqDBqZtDJ9XjTqlAr8EYOnEmi9xlV2" +
            "e4OcKlo/S+ilQ11Iw6FCTJIJWwwPirCFmRsKCZOkgc8l3MuGyjL8Sa16h94teNWQd1BRpg2MKMv4" +
            "kGrRfQFCJnK2NjpMeJdVK2tDXx2HQiWq9Yc+kVov8ykartSUBHNGuMEQbiWG4psAEBgtLCIVP3xw" +
            "Pad9+/bQTo7T8fW5cbQsuCBd7aGPoL5RBjO1QCcdCoO7x657QLE8mrclr24gTCZyGEAM1YmOXl/9" +
            "BsSlV7k495UOv3xTNoft4D+cP2clDRu6SncPlWjJvsuKgy4zGn0iFLiRYLyfJ1a1wl4U6ecm5Mqf" +
            "1ISi3Sn7iL6McjMw6kIJnR/zzq/5wnkS/ZVxeEqUbTLhswfGSuJjUQ8A+v4MMGC3IPfZCjVMbKpH" +
            "0M1yJKafhdpGntVoTufw7V95RLRbqxIW6pZuU5RNK3EIKy3yH3p+G08tJLO+/1Iv8ZoUYjtuFvGp" +
            "KVPuZTS+dTD8Y1uP21cveo9ETAvjBAjf6JpFNFuazp8yzBVA1vYv6o9l5ry9BQAuNAO4cEsk7an8" +
            "oDRiNCUPToq/YTZwE2YTeXcNP9Tr48Ic73LeOlXv8Mv4xzJPFmDNMT35tWiMdK1TNEtW/F0pLt0I" +
            "5Q0ZjNwQWIHgvlSRUn4TuKpm7QunToMYseh6uWDq4uISCsEUm/8AoMEDRr/cZU1aR+wlOou4Jrrb" +
            "IUfH0Sg9qyZzr/SAZ2tMpD4qKsLee+Ydrp8DDQRofNfLJqCBZZkd2cthFv5zMv/xLAlxqYe5rStf" +
            "tUTKkoJtOJh47+7+6sk7Q4DlKhzdzx14Z+eQLjuH2TIlQlzMYuiErvUxABofOSvCvsCPauiGzcA5" +
            "zIKbugN2acSb5CBtNrN60FIA6WypqTqMIW3B9mh7HgnbpNpHJAiZLUZgsdOykyM7t7rcGnQ7Zs+e" +
            "w9MoZoQaHdHFA+8GwxB2nMtDM/w2I38LlEG5syey8h9gA86WPVR0IzaP4IxdwVFmBJKreLlgYUQb" +
            "MWTfc2dYmLTpgDt4Pprm8lNcnqo3G9pmM3UWUSdHi+SQ8Tj/lERW5+gigD2DqQT4s0SEJxfBuzDv" +
            "nSjGHHaRPwDEoNZj5tSKsgPr1ULYmN2xt7U0sIYRmi3WHtf2f1SxpjAMY4LTW3I4Oq6KmrTY8glP" +
            "YloduiBDEU7/rmDMlB6jx/C7FnGkDbJ+YWQPi0MWfE97/Dm2Zuaw+Ziz2EeuTi2bKjkUNaolkuJi" +
            "8rEpQp3hazz9/Fibkhvb+AMSM2WWeRWwVwpLAScLSRdf8Twz/aT09YXvZbNK0yyvVFfs70JKQGmS" +
            "84RVChi3pmQ4dcFkHBoOCQrLy+8Bkzrxj2U8c+irfZ9vNtWUd/0MXG9/9NRg7qH4uqawccKpr85N" +
            "9wJXm4kKgJs+EjDNF4WsBocPf2PnMR1FYo8ckYqeLPIrtXnbuLM0Af4XNv4v9n0eZGU8JTSgHqcj" +
            "gfCKD3I96MXGwRg0xHP1WDBBvGPCZyLT+sgbj8qsCS6jNCHEASDI+vci0ftnZIR5My1URqh9GW4Z" +
            "2bujurTnIKzk3U/WO3MGUv3ZuQ=="
        ),
        "index.bin" to (
            "l1uo0NSsAP1ZkgxqAAGmutJuv9P4EtEAPcWr//RB7PQK8rLuQu3U38BWVTE3C/R70J6WqkT0KESf" +
            "RHyf9j4tCY7Kq05ZbYJD3wE1jr04F8DgLO7TU61O18Wuz8rN07di7oROgP2jDyvy7CrUciixQcK7" +
            "TPfsOAj3z5Q4Ob4NmwPaW0371Ju+pTSYvsu+iTgWzGGP8HFwWnifqXVIVEdGbI/bmJxdH18VY1hh" +
            "mEeGElmgw2pohpoqzLCT9j1MXX79"
        ),
        "meta.bin" to (
            "QUFSQUxNRVRBAQAAJxAAAAAQMsZmPdAFRzeR6JtcaNJQnAAAAFhZXO89r9ayCfxUSqG0dSoXqeBm" +
            "xaGkbVtKUM0bd03k3fQLhdFKyJkeAFSYyRfCSiRATepVdTfztCPPOQO29a/3fR4Ayp730BJmaNLQ" +
            "5YkM6llejjjNlhk0AAAAAAAAAAAAAAAA"
        ),
        "thumbs/10ea4a81dfbc0798eaedeab649863379.bin" to (
            "rN+MqYwYJsZJMAHbVM1sN37BgYQmMb095soE38kTbjz/Ndwe6aVPB9fcgcYulAekFiTI60Q226mo" +
            "g9UAslbjrKe8nNdY4btlbPgzNWBPSQ74mKYFHcEi6XM8M2QHC688j97as9nUWaRNwQ991Ne+mzQn" +
            "fo5pNPvYUlswG+U+bEzVf/LKCpC4Wor0tNSNKiwDWLDYrS1KU1lV3YsZUI4KGsg5Few7RuzWYtcn" +
            "+Kzi8ShMtpdVAgK1nsW32mqVLGa2FziJ4G/GppVhg7cnevs92G4jIrbjDVES6tQcHEkoRuerirGF" +
            "bGOuXFbjDbzcvJUqaPMckHK7N8bIbTCQYrkgnI5ikEEaVZi+INUAzZaW1an+Ja0XEDXZKHS8mBDI" +
            "9rccVsvpacRdSEoaP/hYseDsPDAWgM0FOao6iMqxYSZWixEeYzOMod4hAQ=="
        )
        )
    }
}
