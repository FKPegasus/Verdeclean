package com.example

import com.example.data.local.CleanerPreferencesStore
import com.example.data.local.CleanerSettings
import com.example.data.local.ExclusionEntity
import com.example.data.model.CleanCandidate
import com.example.data.model.ScanCategory
import com.example.engine.ByteFormatter
import com.example.engine.CleanerRules
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Simulaciones anti-errores de extremo a extremo para validar coherencia,
 * seguridad de borrado, persistencia JSON, filtros y casos límite de VerdeClean.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VerdeCleanAuditSimulationTest {

    @Test
    fun `setup wizard transitions from incomplete to complete`() {
        var settings = CleanerSettings()
        assertFalse("Fresh install must start incomplete", settings.setupCompleted)
        assertFalse("Fresh install must not be fully configured", settings.isFullyConfigured)

        // Step 1: accept privacy only -> still incomplete
        settings = settings.copy(privacyAccepted = true, allowImportantMessages = false)
        assertFalse(settings.isFullyConfigured)

        // Step 2: skip Shizuku/Root/A11y -> still incomplete (Home banner should show)
        settings = settings.copy(notificationsChoice = CleanerSettings.CHOICE_ENABLED)
        assertFalse(settings.isFullyConfigured)

        // Step 3: finish all choices -> fully configured
        settings = settings.copy(
            useShizukuAccess = CleanerSettings.CHOICE_DISABLED,
            useRootAccess = CleanerSettings.CHOICE_DISABLED,
            accessibilityChoice = CleanerSettings.CHOICE_DECLINED
        )
        assertTrue(settings.isFullyConfigured)
    }

    @Test
    fun `settings json round trip preserves all fields`() {
        val original = CleanerSettings(
            setupCompleted = true,
            setupBannerDismissed = true,
            privacyAccepted = true,
            allowImportantMessages = false,
            showGuidedTours = false,
            notificationsChoice = CleanerSettings.CHOICE_ENABLED,
            useShizukuAccess = CleanerSettings.CHOICE_ENABLED,
            useRootAccess = CleanerSettings.CHOICE_DISABLED,
            accessibilityChoice = CleanerSettings.CHOICE_DECLINED,
            confirmBeforeDelete = false,
            historyRetentionDays = 180,
            corpseIncludeDesirableRemnants = true,
            corpseIncludeCommonNames = true,
            corpseFilterObbResources = true,
            sysScreenshotMaxAgeDays = 30,
            sysThumbnails = true,
            appMinSizeBytes = 1024L * 1024L,
            appMinAgeHours = 72,
            appWhatsAppBackups = true,
            appTelegramMedia = true,
            appGameFiles = true,
            dupRequireMatchingTitle = true,
            dupVerifySha256 = true,
            dupKeepNewest = true
        )
        val restored = CleanerSettings.fromJson(original.toJson())
        assertEquals(original, restored)
    }

    @Test
    fun `corrupted and out of range json values are safely sanitized`() {
        val dirty = JSONObject().apply {
            put("notificationsChoice", "HACKED_STATE")
            put("useShizukuAccess", "INVALID")
            put("useRootAccess", "")
            put("accessibilityChoice", "MAYBE")
            put("historyRetentionDays", -999)
            put("appMinSizeBytes", -5000L)
            put("appMinAgeHours", -12)
        }
        val parsed = CleanerSettings.fromJson(dirty)
        assertEquals(CleanerSettings.CHOICE_UNSET, parsed.notificationsChoice)
        assertEquals(CleanerSettings.CHOICE_UNSET, parsed.useShizukuAccess)
        assertEquals(CleanerSettings.CHOICE_UNSET, parsed.useRootAccess)
        assertEquals(CleanerSettings.CHOICE_UNSET, parsed.accessibilityChoice)
        assertEquals(7, parsed.historyRetentionDays)
        assertEquals(0L, parsed.appMinSizeBytes)
        assertEquals(0, parsed.appMinAgeHours)
    }

    @Test
    fun `backup payload round trip and malformed input failure`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = CleanerPreferencesStore(context)
        val settings = CleanerSettings(
            setupCompleted = true,
            privacyAccepted = true,
            notificationsChoice = CleanerSettings.CHOICE_ENABLED,
            useShizukuAccess = CleanerSettings.CHOICE_DISABLED,
            useRootAccess = CleanerSettings.CHOICE_DISABLED,
            accessibilityChoice = CleanerSettings.CHOICE_DECLINED,
            sysScreenshotMaxAgeDays = 60
        )
        val exclusions = listOf(
            ExclusionEntity(id = 1, pattern = "DCIM/Camera", label = "Cámara", isEnabled = true),
            ExclusionEntity(id = 2, pattern = "   ", label = "Inválida", isEnabled = true)
        )
        val json = store.buildBackupPayload(settings, exclusions)
        val result = store.parseBackupPayload(json)
        assertTrue(result.isSuccess)
        val (parsedSettings, parsedExcl) = result.getOrThrow()
        assertEquals(settings, parsedSettings)
        assertEquals(1, parsedExcl.size)
        assertEquals("DCIM/Camera", parsedExcl.first().first)

        // Malformed / missing settings JSON must fail cleanly without throwing uncaught
        assertTrue(store.parseBackupPayload("not-json").isFailure)
        assertTrue(store.parseBackupPayload("{}").isFailure)
    }

    @Test
    fun `duplicate title normalization handles copy markers dotfiles and no extension`() {
        val base = CleanerRules.normalizeDuplicateTitle("Foto.jpg")
        assertEquals(base, CleanerRules.normalizeDuplicateTitle("foto (1).jpg"))
        assertEquals(base, CleanerRules.normalizeDuplicateTitle("FOTO (2).JPG"))
        assertEquals(base, CleanerRules.normalizeDuplicateTitle("foto - copia.jpg"))
        assertEquals(base, CleanerRules.normalizeDuplicateTitle("foto (copia).jpg"))
        assertEquals(base, CleanerRules.normalizeDuplicateTitle("foto_copy_2.jpg"))
        assertEquals(base, CleanerRules.normalizeDuplicateTitle("foto (1) - copia.jpg"))

        assertNotEquals(base, CleanerRules.normalizeDuplicateTitle("foto_viaje.jpg"))
        assertEquals(".nomedia", CleanerRules.normalizeDuplicateTitle(".nomedia"))
        assertEquals("readme", CleanerRules.normalizeDuplicateTitle("README (1)"))
        assertEquals("", CleanerRules.normalizeDuplicateTitle("   "))
    }

    @Test
    fun `duplicate group ids never collide for distinct titles with same size`() {
        val g1 = CleanerRules.buildDuplicateGroupId("size_50000", "manual.pdf", 50_000L, true)
        val g2 = CleanerRules.buildDuplicateGroupId("size_50000", "contrato.pdf", 50_000L, true)
        assertNotEquals("Different titles must NEVER share a groupId when SHA-256 is off", g1, g2)
    }

    @Test
    fun `delete resolution never deletes duplicate originals or deselected fallback`() {
        val original = CleanCandidate(
            id = "dup_1",
            name = "doc.pdf",
            displayPath = "Descargas/doc.pdf",
            sizeBytes = 100_000L,
            category = ScanCategory.DUPLICATE,
            reason = "Original conservado",
            lastModified = 1000L,
            duplicateGroupId = "g1",
            isOriginalInGroup = true,
            isSelected = false
        )
        val copy = original.copy(
            id = "dup_2",
            name = "doc (1).pdf",
            displayPath = "Descargas/doc (1).pdf",
            lastModified = 2000L,
            isOriginalInGroup = false,
            isSelected = true
        )
        val list = listOf(original, copy)

        // Category delete from Home MUST only return the copy
        val catTargets = CleanerRules.resolvePendingDeleteItems(list, ScanCategory.DUPLICATE)
        assertEquals(listOf("dup_2"), catTargets.map { it.id })

        // Even if only original remains, category delete MUST return empty
        val onlyOriginal = CleanerRules.resolvePendingDeleteItems(listOf(original), ScanCategory.DUPLICATE)
        assertTrue(onlyOriginal.isEmpty())

        // If user explicitly deselected EVERYTHING, global delete MUST NOT fall back to wiping all
        val noneSelected = list.map { it.copy(isSelected = false) }
        val globalTargets = CleanerRules.resolvePendingDeleteItems(noneSelected, null)
        assertTrue("Deselecting everything must never fall back to deleting all items", globalTargets.isEmpty())

        // Reclaimable bytes must count ONLY selected non-originals
        assertEquals(100_000L, CleanerRules.computeReclaimableBytes(list))
        assertEquals(0L, CleanerRules.computeReclaimableBytes(noneSelected))
    }

    @Test
    fun `smart duplicate keep preserves exactly one file per group`() {
        val items = listOf(
            CleanCandidate("a1", "f.jpg", "p/a1", 500, ScanCategory.DUPLICATE, "", 100L, duplicateGroupId = "gA", isOriginalInGroup = true, isSelected = false),
            CleanCandidate("a2", "f (1).jpg", "p/a2", 500, ScanCategory.DUPLICATE, "", 300L, duplicateGroupId = "gA", isOriginalInGroup = false, isSelected = true),
            CleanCandidate("a3", "f (2).jpg", "p/a3", 500, ScanCategory.DUPLICATE, "", 200L, duplicateGroupId = "gA", isOriginalInGroup = false, isSelected = true),
            CleanCandidate("b1", "solo.pdf", "p/b1", 800, ScanCategory.DUPLICATE, "", 50L, duplicateGroupId = "gB", isOriginalInGroup = true, isSelected = false)
        )

        val keepOldest = CleanerRules.applySmartDuplicateKeep(items, keepNewest = false)
        assertEquals(listOf("a1", "b1"), keepOldest.filter { it.isOriginalInGroup }.map { it.id }.sorted())
        assertEquals(listOf("a2", "a3"), keepOldest.filter { it.isSelected }.map { it.id }.sorted())

        val keepNewest = CleanerRules.applySmartDuplicateKeep(items, keepNewest = true)
        assertEquals(listOf("a2", "b1"), keepNewest.filter { it.isOriginalInGroup }.map { it.id }.sorted())
        assertEquals(listOf("a1", "a3"), keepNewest.filter { it.isSelected }.map { it.id }.sorted())
    }

    @Test
    fun `whatsapp backup retention always keeps newest backup`() {
        assertTrue(CleanerRules.selectOldWhatsAppBackups(emptyList<Pair<String, Long>>()) { it.second }.isEmpty())
        assertTrue(CleanerRules.selectOldWhatsAppBackups(listOf("only" to 100L)) { it.second }.isEmpty())

        val three = listOf("old" to 100L, "newest" to 300L, "mid" to 200L)
        val toDelete = CleanerRules.selectOldWhatsAppBackups(three) { it.second }.map { it.first }
        assertEquals(listOf("mid", "old"), toDelete)
    }

    @Test
    fun `protected system packages are excluded from corpse finder`() {
        assertTrue(CleanerRules.isProtectedSystemPackageName("com.android.vending"))
        assertTrue(CleanerRules.isProtectedSystemPackageName("com.google.android.gms"))
        assertTrue(CleanerRules.isProtectedSystemPackageName("android.media"))
        assertFalse(CleanerRules.isProtectedSystemPackageName("com.ejemplo.juegodesinstalado"))
    }

    @Test
    fun `byte formatter handles negative zero large and TB boundaries`() {
        assertEquals("0 B", ByteFormatter.format(0L))
        assertEquals("0 B", ByteFormatter.format(-1024L))
        assertEquals("0 B", ByteFormatter.format(Long.MIN_VALUE))
        assertEquals("512 B", ByteFormatter.format(512L))
        assertEquals("1.0 KB", ByteFormatter.format(1024L))
        assertEquals("1.0 MB", ByteFormatter.format(1024L * 1024L))
        assertEquals("1.00 GB", ByteFormatter.format(1024L * 1024L * 1024L))
        assertEquals("1.00 TB", ByteFormatter.format(1024L * 1024L * 1024L * 1024L))
        assertEquals("1.00" to "TB", ByteFormatter.formatCompact(1024L * 1024L * 1024L * 1024L))
    }

    @Test
    fun `regex and substring exclusions match safely and reject broken regex`() {
        assertTrue(CleanerRules.matchesExclusionPattern("/sdcard/DCIM/Camera/IMG_1.jpg", "DCIM/Camera"))
        assertTrue(CleanerRules.matchesExclusionPattern("/sdcard/Download/report.tmp", "regex:\\.tmp$"))
        assertFalse(CleanerRules.matchesExclusionPattern("/sdcard/Download/report.pdf", "regex:\\.tmp$"))
        assertFalse(CleanerRules.matchesExclusionPattern("/sdcard/Download/report.pdf", "regex:[unclosed"))
        assertFalse(CleanerRules.matchesExclusionPattern("/sdcard/Download/report.pdf", "   "))
    }

    @Test
    fun `safe deletable path and package validation block dangerous inputs`() {
        assertFalse(CleanerRules.isSafeDeletablePath("/"))
        assertFalse(CleanerRules.isSafeDeletablePath("/system/app/Settings"))
        assertFalse(CleanerRules.isSafeDeletablePath("/vendor/lib/foo.so"))
        assertFalse(CleanerRules.isSafeDeletablePath("/storage/emulated/0/Android/data"))
        assertFalse(CleanerRules.isSafeDeletablePath("/storage/emulated/0/Android/data/../../system"))
        assertFalse(CleanerRules.isSafeDeletablePath("/data/data"))
        assertTrue(CleanerRules.isSafeDeletablePath("/storage/emulated/0/Android/data/com.example.app/cache/tmp.bin"))
        assertTrue(CleanerRules.isSafeDeletablePath("/data/anr/traces.txt"))

        assertTrue(CleanerRules.isValidPackageName("com.example.app"))
        assertFalse(CleanerRules.isValidPackageName("com.example.app; rm -rf /"))
        assertFalse(CleanerRules.isValidPackageName("invalid"))
    }

    @Test
    fun `dhash hamming distance and owner package extraction work accurately`() {
        assertEquals(0, CleanerRules.hammingDistance64(0x0FF0L, 0x0FF0L))
        assertEquals(2, CleanerRules.hammingDistance64(0b1010L, 0b1100L))

        assertEquals(
            "com.example.game",
            com.example.engine.PrivilegedScanner.extractOwnerPackage("/storage/emulated/0/Android/data/com.example.game/cache/shader.bin")
        )
        assertEquals(
            "org.demo.chat",
            com.example.engine.PrivilegedScanner.extractOwnerPackage("/data/data/org.demo.chat/cache/img.png")
        )
        assertEquals(
            "com.test.app",
            com.example.engine.PrivilegedScanner.extractOwnerPackage("/data/user/10/com.test.app/cache")
        )
    }
}
