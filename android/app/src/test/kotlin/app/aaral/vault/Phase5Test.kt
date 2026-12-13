package app.aaral.vault

import app.aaral.vault.security.Disguise
import app.aaral.vault.security.IntruderPolicy
import app.aaral.vault.security.IntruderStore
import app.aaral.vault.vault.ManagerUnlock
import app.aaral.vault.vault.VaultManager
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Phase 5 tests: app-disguise component selection, intruder-selfie
 * threshold policy, the encrypted intruder store (roundtrip, no
 * plaintext on disk, deletion, pruning, traversal/corruption
 * handling), and wrong-PIN failure counting through VaultManager.
 */
class Phase5Test {

    @get:Rule
    val tmp = TemporaryFolder()

    // ---- disguise selection logic -------------------------------------------

    @Test
    fun exactlyOneLauncherEnabledForEveryChoice() {
        for (option in Disguise.OPTIONS) {
            val states = Disguise.enabledStates(option.id)
            assertEquals(Disguise.OPTIONS.size, states.size)
            assertEquals(listOf(option.id),
                states.filterValues { it }.keys.toList())
        }
        // Unknown / null ids fall back to Aaral, never to "none".
        for (bad in listOf(null, "", "bogus")) {
            val states = Disguise.enabledStates(bad)
            assertEquals(listOf(Disguise.DEFAULT_ID),
                states.filterValues { it }.keys.toList())
        }
        assertTrue(Disguise.isValidId("calculator"))
        assertFalse(Disguise.isValidId("bogus"))
        assertNull(Disguise.fromId("bogus"))
    }

    @Test
    fun switchPlanEnablesTargetBeforeDisablingOthers() {
        for (option in Disguise.OPTIONS) {
            val plan = Disguise.planSwitch(option.id)
            assertEquals(Disguise.OPTIONS.size, plan.size)
            // First step enables the target: at no point is every
            // launcher component disabled.
            assertEquals(option.id to true, plan.first())
            assertTrue(plan.drop(1).all { !it.second })
            assertEquals(Disguise.OPTIONS.map { it.id }.toSet(),
                plan.map { it.first }.toSet())
            // Applying the plan ends with exactly the target enabled.
            val applied = plan.toMap()
            assertEquals(listOf(option.id),
                applied.filterValues { it }.keys.toList())
        }
    }

    @Test
    fun currentDisguiseFromPackageManagerStates() {
        // Fresh install: nothing set explicitly, manifest defaults win.
        assertEquals("aaral", Disguise.currentFromStates(emptyMap()))
        assertEquals("aaral", Disguise.currentFromStates(
            Disguise.OPTIONS.associate { it.id to Disguise.STATE_DEFAULT }))
        // Disguised as Calculator.
        assertEquals("calculator", Disguise.currentFromStates(mapOf(
            "aaral" to Disguise.STATE_DISABLED,
            "calculator" to Disguise.STATE_ENABLED,
            "notes" to Disguise.STATE_DISABLED,
            "weather" to Disguise.STATE_DISABLED)))
        // Back to Aaral explicitly.
        assertEquals("aaral", Disguise.currentFromStates(mapOf(
            "aaral" to Disguise.STATE_ENABLED,
            "calculator" to Disguise.STATE_DISABLED)))
        // Broken state (all disabled): reports the default so the UI
        // can repair it instead of showing nothing.
        assertEquals("aaral", Disguise.currentFromStates(
            Disguise.OPTIONS.associate { it.id to Disguise.STATE_DISABLED }))
        // Disabled-user states count as disabled.
        assertEquals("weather", Disguise.currentFromStates(mapOf(
            "aaral" to 3, "weather" to Disguise.STATE_ENABLED)))
    }

    // ---- intruder threshold policy ------------------------------------------

    @Test
    fun captureStartsAtThirdConsecutiveWrongPin() {
        assertFalse(IntruderPolicy.shouldCapture(true, true, 0))
        assertFalse(IntruderPolicy.shouldCapture(true, true, 1))
        assertFalse(IntruderPolicy.shouldCapture(true, true, 2))
        assertTrue(IntruderPolicy.shouldCapture(true, true, 3))
        assertTrue(IntruderPolicy.shouldCapture(true, true, 4))
        assertTrue(IntruderPolicy.shouldCapture(true, true, 25))
        // Feature off or permission missing: never capture.
        assertFalse(IntruderPolicy.shouldCapture(false, true, 10))
        assertFalse(IntruderPolicy.shouldCapture(true, false, 10))
        assertFalse(IntruderPolicy.shouldCapture(false, false, 10))
    }

    // ---- intruder store -------------------------------------------------------

    private fun fakeJpeg(marker: String): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte()) +
            marker.toByteArray(Charsets.UTF_8) +
            ByteArray(200) { (it * 7 % 251).toByte() }

    @Test
    fun intruderStoreRoundtripAndNoPlaintextOnDisk() {
        val dir = tmp.newFolder("intruder")
        val store = IntruderStore(dir, SoftwareDeviceCipher())
        val jpeg = fakeJpeg("SECRET-INTRUDER-FACE")
        val id = store.add(jpeg, 1_700_000_000_000L)
        assertEquals(1, store.count())

        val listed = store.list()
        assertEquals(1, listed.size)
        assertEquals(id, listed[0].id)
        assertEquals(1_700_000_000_000L, listed[0].timestampMs)
        assertArrayEquals(jpeg, listed[0].jpeg)
        assertArrayEquals(jpeg, store.get(id)?.jpeg)

        // The plaintext (and its marker) must not appear on disk.
        val onDisk = dir.listFiles()!!.single().readBytes()
        assertFalse(String(onDisk, Charsets.ISO_8859_1)
            .contains("SECRET-INTRUDER-FACE"))
        assertFalse(onDisk.contentEquals(jpeg))
    }

    @Test
    fun intruderStoreNewestFirstDeleteAndDeleteAll() {
        val dir = tmp.newFolder("intruder2")
        val store = IntruderStore(dir, SoftwareDeviceCipher())
        val first = store.add(fakeJpeg("one"), 1_000L)
        val second = store.add(fakeJpeg("two"), 2_000L)
        val third = store.add(fakeJpeg("three"), 3_000L)
        assertEquals(listOf(third, second, first),
            store.list().map { it.id })

        assertTrue(store.delete(second))
        assertFalse(store.delete(second)) // already gone
        assertEquals(listOf(third, first), store.list().map { it.id })

        assertEquals(2, store.deleteAll())
        assertEquals(0, store.count())
        assertTrue(store.list().isEmpty())
        assertEquals(0, store.deleteAll())
    }

    @Test
    fun intruderStoreRejectsTraversalAndBadInput() {
        val dir = tmp.newFolder("intruder3")
        val store = IntruderStore(dir, SoftwareDeviceCipher())
        store.add(fakeJpeg("x"), 1_000L)
        for (bad in listOf("../vault", "..", "a/b", "", "zzzz",
            "0123456789abcdef0123456789abcdeg")) {
            assertNull(store.get(bad))
            assertFalse(store.delete(bad))
        }
        assertEquals(1, store.count()) // nothing was deleted
        try {
            store.add(ByteArray(0), 1_000L)
            fail("empty photo accepted")
        } catch (e: IllegalArgumentException) {
            // expected
        }
        try {
            store.add(ByteArray(IntruderStore.MAX_JPEG_BYTES + 1), 1_000L)
            fail("oversized photo accepted")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun intruderStorePrunesToCapAndCountsNew() {
        val dir = tmp.newFolder("intruder4")
        val store = IntruderStore(dir, SoftwareDeviceCipher())
        val ids = (1..IntruderStore.MAX_ENTRIES + 5).map { i ->
            val id = store.add(fakeJpeg("p$i"), i * 1_000L)
            // Make file times strictly increasing for prune order.
            File(dir, "$id.bin").setLastModified(i * 1_000L)
            id
        }
        assertEquals(IntruderStore.MAX_ENTRIES, store.count())
        val kept = store.list().map { it.id }.toSet()
        assertTrue(kept.containsAll(ids.takeLast(IntruderStore.MAX_ENTRIES)))
        assertFalse(kept.contains(ids.first()))

        assertEquals(IntruderStore.MAX_ENTRIES, store.newCountSince(0L))
        assertEquals(0, store.newCountSince(Long.MAX_VALUE))
    }

    @Test
    fun intruderStoreCorruptAndForeignEntriesSkipped() {
        val dir = tmp.newFolder("intruder5")
        val cipher = SoftwareDeviceCipher()
        val store = IntruderStore(dir, cipher)
        val good = store.add(fakeJpeg("good"), 5_000L)
        // Corrupt file with a well-formed name.
        File(dir, "0123456789abcdef0123456789abcdef.bin")
            .writeBytes(ByteArray(64) { 0x41 })
        assertEquals(listOf(good), store.list().map { it.id })
        assertNull(store.get("0123456789abcdef0123456789abcdef"))
        // A different device key cannot read the photos.
        val foreign = IntruderStore(dir, SoftwareDeviceCipher())
        assertTrue(foreign.list().isEmpty())
        assertNull(foreign.get(good))
        // deleteAll still cleans up corrupt entries too.
        assertEquals(2, store.deleteAll())
        assertEquals(0, store.count())
    }

    // ---- wrong-PIN counting through VaultManager ------------------------------

    @Test
    fun wrongPinFailCountsDriveIntruderThreshold() {
        val dir = tmp.newFolder("manager")
        val manager = VaultManager(dir, SoftwareDeviceCipher(),
            kdfIterations = 10_000)
        manager.real.createVault("135790".toCharArray())
        manager.lock()

        val counts = mutableListOf<Int>()
        repeat(3) {
            val r = manager.unlock("999999".toCharArray())
            assertTrue(r is ManagerUnlock.WrongPin)
            counts.add((r as ManagerUnlock.WrongPin).failCount)
        }
        assertEquals(listOf(1, 2, 3), counts)
        // Only the 3rd failure crosses the capture threshold.
        assertEquals(listOf(false, false, true), counts.map {
            IntruderPolicy.shouldCapture(true, true, it)
        })
        assertEquals(3, manager.consecutiveFailures())

        // A correct PIN resets the streak: next wrong PIN is #1 again.
        assertTrue(manager.unlock("135790".toCharArray())
            is ManagerUnlock.Success)
        manager.lock()
        assertEquals(0, manager.consecutiveFailures())
        val again = manager.unlock("999999".toCharArray())
        assertTrue(again is ManagerUnlock.WrongPin)
        assertEquals(1, (again as ManagerUnlock.WrongPin).failCount)
        assertNotNull(again)
    }
}
