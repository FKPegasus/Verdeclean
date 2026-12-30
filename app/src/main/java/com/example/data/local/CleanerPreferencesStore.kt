package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

private val Context.cleanerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "verdeclean_settings"
)

data class CleanerSettings(
    // Configuración inicial y privacidad
    val setupCompleted: Boolean = false,
    val setupBannerDismissed: Boolean = false,
    val privacyAccepted: Boolean = false,
    val allowImportantMessages: Boolean = true,
    val showGuidedTours: Boolean = true,
    val notificationsChoice: String = CHOICE_UNSET,
    val useShizukuAccess: String = CHOICE_UNSET,
    val useRootAccess: String = CHOICE_UNSET,
    val accessibilityChoice: String = CHOICE_UNSET,

    // General
    val confirmBeforeDelete: Boolean = true,
    val historyRetentionDays: Int = 90,

    // Buscador de cadáveres
    val corpseUninstallMonitor: Boolean = false,
    val corpseAutoDelete: Boolean = false,
    val corpseIncludeDesirableRemnants: Boolean = false,
    val corpseIncludeCommonNames: Boolean = false,
    val corpseFilterSdCard: Boolean = true,
    val corpseFilterPublicMedia: Boolean = true,
    val corpseFilterPublicAppData: Boolean = true,
    val corpseFilterObbResources: Boolean = false,
    val corpseFilterPrivateAppData: Boolean = false,
    val corpseFilterDalvikCache: Boolean = false,
    val corpseFilterArtProfiles: Boolean = false,
    val corpseFilterAppLibraries: Boolean = false,
    val corpseFilterAppSources: Boolean = false,
    val corpseFilterPrivateAppSources: Boolean = false,
    val corpseFilterEncryptedAppResources: Boolean = false,

    // Limpiador de Sistema
    val sysLogFiles: Boolean = true,
    val sysAdFiles: Boolean = true,
    val sysEmptyFolders: Boolean = true,
    val sysObsoleteApks: Boolean = true,
    val sysIncludeSameApkVersion: Boolean = true,
    val sysTrashFiles: Boolean = true,
    val sysScreenshots: Boolean = true,
    val sysScreenshotMaxAgeDays: Int = 14,
    val sysLostDir: Boolean = true,
    val sysLinuxFiles: Boolean = true,
    val sysMacFiles: Boolean = true,
    val sysWindowsFiles: Boolean = true,
    val sysTempFiles: Boolean = true,
    val sysThumbnails: Boolean = false,
    val sysAnalyticsFiles: Boolean = true,
    val sysAnrErrors: Boolean = false,
    val sysLocalTemp: Boolean = false,
    val sysDownloadCache: Boolean = false,
    val sysDropboxLogs: Boolean = false,
    val sysRecentTasks: Boolean = false,
    val sysCrashTombstones: Boolean = false,
    val sysUsageStats: Boolean = false,
    val sysInstallerCache: Boolean = false,

    // Limpiador de Aplicaciones y Multimedia
    val appIncludeSystemApps: Boolean = false,
    val appIncludeOtherUsers: Boolean = false,
    val appIncludeRunningApps: Boolean = true,
    val appMinSizeBytes: Long = 49L * 1024L,
    val appMinAgeHours: Int = 0,
    val appIncludeInaccessibleCaches: Boolean = true,
    val appForceStopBeforeClean: Boolean = false,
    val appPublicCaches: Boolean = true,
    val appPrivateCaches: Boolean = true,
    val appHiddenCaches: Boolean = true,
    val appMediaThumbnails: Boolean = true,
    val appCodeCache: Boolean = true,
    val appAdData: Boolean = true,
    val appErrorReports: Boolean = false,
    val appAnalytics: Boolean = true,
    val appGameFiles: Boolean = false,
    val appOfflineCache: Boolean = false,
    val appRecycleBins: Boolean = false,
    val appWebViewFiles: Boolean = true,
    val appShortcutIcons: Boolean = false,
    val appWhatsAppBackups: Boolean = false,
    val appWhatsAppReceived: Boolean = false,
    val appWhatsAppSent: Boolean = false,
    val appTelegramMedia: Boolean = false,
    val appDiscordMedia: Boolean = true,
    val appThreemaMedia: Boolean = false,
    val appWeChatMedia: Boolean = false,
    val appViberMedia: Boolean = false,
    val appQqMedia: Boolean = false,

    // Deduplicador
    val dupRequireMatchingTitle: Boolean = true,
    val dupVerifySha256: Boolean = true,
    val dupKeepNewest: Boolean = false
) {
    val isFullyConfigured: Boolean
        get() = privacyAccepted &&
            notificationsChoice != CHOICE_UNSET &&
            useShizukuAccess != CHOICE_UNSET &&
            useRootAccess != CHOICE_UNSET &&
            accessibilityChoice != CHOICE_UNSET

    fun toJson(): JSONObject = JSONObject().apply {
        put("setupCompleted", setupCompleted)
        put("setupBannerDismissed", setupBannerDismissed)
        put("privacyAccepted", privacyAccepted)
        put("allowImportantMessages", allowImportantMessages)
        put("showGuidedTours", showGuidedTours)
        put("notificationsChoice", notificationsChoice)
        put("useShizukuAccess", useShizukuAccess)
        put("useRootAccess", useRootAccess)
        put("accessibilityChoice", accessibilityChoice)

        put("confirmBeforeDelete", confirmBeforeDelete)
        put("historyRetentionDays", historyRetentionDays)

        put("corpseUninstallMonitor", corpseUninstallMonitor)
        put("corpseAutoDelete", corpseAutoDelete)
        put("corpseIncludeDesirableRemnants", corpseIncludeDesirableRemnants)
        put("corpseIncludeCommonNames", corpseIncludeCommonNames)
        put("corpseFilterSdCard", corpseFilterSdCard)
        put("corpseFilterPublicMedia", corpseFilterPublicMedia)
        put("corpseFilterPublicAppData", corpseFilterPublicAppData)
        put("corpseFilterObbResources", corpseFilterObbResources)
        put("corpseFilterPrivateAppData", corpseFilterPrivateAppData)
        put("corpseFilterDalvikCache", corpseFilterDalvikCache)
        put("corpseFilterArtProfiles", corpseFilterArtProfiles)
        put("corpseFilterAppLibraries", corpseFilterAppLibraries)
        put("corpseFilterAppSources", corpseFilterAppSources)
        put("corpseFilterPrivateAppSources", corpseFilterPrivateAppSources)
        put("corpseFilterEncryptedAppResources", corpseFilterEncryptedAppResources)

        put("sysLogFiles", sysLogFiles)
        put("sysAdFiles", sysAdFiles)
        put("sysEmptyFolders", sysEmptyFolders)
        put("sysObsoleteApks", sysObsoleteApks)
        put("sysIncludeSameApkVersion", sysIncludeSameApkVersion)
        put("sysTrashFiles", sysTrashFiles)
        put("sysScreenshots", sysScreenshots)
        put("sysScreenshotMaxAgeDays", sysScreenshotMaxAgeDays)
        put("sysLostDir", sysLostDir)
        put("sysLinuxFiles", sysLinuxFiles)
        put("sysMacFiles", sysMacFiles)
        put("sysWindowsFiles", sysWindowsFiles)
        put("sysTempFiles", sysTempFiles)
        put("sysThumbnails", sysThumbnails)
        put("sysAnalyticsFiles", sysAnalyticsFiles)
        put("sysAnrErrors", sysAnrErrors)
        put("sysLocalTemp", sysLocalTemp)
        put("sysDownloadCache", sysDownloadCache)
        put("sysDropboxLogs", sysDropboxLogs)
        put("sysRecentTasks", sysRecentTasks)
        put("sysCrashTombstones", sysCrashTombstones)
        put("sysUsageStats", sysUsageStats)
        put("sysInstallerCache", sysInstallerCache)

        put("appIncludeSystemApps", appIncludeSystemApps)
        put("appIncludeOtherUsers", appIncludeOtherUsers)
        put("appIncludeRunningApps", appIncludeRunningApps)
        put("appMinSizeBytes", appMinSizeBytes)
        put("appMinAgeHours", appMinAgeHours)
        put("appIncludeInaccessibleCaches", appIncludeInaccessibleCaches)
        put("appForceStopBeforeClean", appForceStopBeforeClean)
        put("appPublicCaches", appPublicCaches)
        put("appPrivateCaches", appPrivateCaches)
        put("appHiddenCaches", appHiddenCaches)
        put("appMediaThumbnails", appMediaThumbnails)
        put("appCodeCache", appCodeCache)
        put("appAdData", appAdData)
        put("appErrorReports", appErrorReports)
        put("appAnalytics", appAnalytics)
        put("appGameFiles", appGameFiles)
        put("appOfflineCache", appOfflineCache)
        put("appRecycleBins", appRecycleBins)
        put("appWebViewFiles", appWebViewFiles)
        put("appShortcutIcons", appShortcutIcons)
        put("appWhatsAppBackups", appWhatsAppBackups)
        put("appWhatsAppReceived", appWhatsAppReceived)
        put("appWhatsAppSent", appWhatsAppSent)
        put("appTelegramMedia", appTelegramMedia)
        put("appDiscordMedia", appDiscordMedia)
        put("appThreemaMedia", appThreemaMedia)
        put("appWeChatMedia", appWeChatMedia)
        put("appViberMedia", appViberMedia)
        put("appQqMedia", appQqMedia)

        put("dupRequireMatchingTitle", dupRequireMatchingTitle)
        put("dupVerifySha256", dupVerifySha256)
        put("dupKeepNewest", dupKeepNewest)
    }

    companion object {
        const val CHOICE_UNSET = "UNSET"
        const val CHOICE_ENABLED = "ENABLED"
        const val CHOICE_DISABLED = "DISABLED"
        const val CHOICE_DECLINED = "DECLINED"

        private fun sanitizeChoice(value: String?, allowed: Set<String>, fallback: String): String {
            return if (value != null && value in allowed) value else fallback
        }

        fun fromJson(obj: JSONObject): CleanerSettings {
            val d = CleanerSettings()
            val accessSet = setOf(CHOICE_UNSET, CHOICE_ENABLED, CHOICE_DISABLED)
            val consentSet = setOf(CHOICE_UNSET, CHOICE_ENABLED, CHOICE_DECLINED)
            return CleanerSettings(
                setupCompleted = obj.optBoolean("setupCompleted", d.setupCompleted),
                setupBannerDismissed = obj.optBoolean("setupBannerDismissed", d.setupBannerDismissed),
                privacyAccepted = obj.optBoolean("privacyAccepted", d.privacyAccepted),
                allowImportantMessages = obj.optBoolean("allowImportantMessages", d.allowImportantMessages),
                showGuidedTours = obj.optBoolean("showGuidedTours", d.showGuidedTours),
                notificationsChoice = sanitizeChoice(obj.optString("notificationsChoice", d.notificationsChoice), consentSet, d.notificationsChoice),
                useShizukuAccess = sanitizeChoice(obj.optString("useShizukuAccess", d.useShizukuAccess), accessSet, d.useShizukuAccess),
                useRootAccess = sanitizeChoice(obj.optString("useRootAccess", d.useRootAccess), accessSet, d.useRootAccess),
                accessibilityChoice = sanitizeChoice(obj.optString("accessibilityChoice", d.accessibilityChoice), consentSet, d.accessibilityChoice),

                confirmBeforeDelete = obj.optBoolean("confirmBeforeDelete", d.confirmBeforeDelete),
                historyRetentionDays = obj.optInt("historyRetentionDays", d.historyRetentionDays).coerceIn(7, 3650),

                corpseUninstallMonitor = obj.optBoolean("corpseUninstallMonitor", d.corpseUninstallMonitor),
                corpseAutoDelete = obj.optBoolean("corpseAutoDelete", d.corpseAutoDelete),
                corpseIncludeDesirableRemnants = obj.optBoolean("corpseIncludeDesirableRemnants", d.corpseIncludeDesirableRemnants),
                corpseIncludeCommonNames = obj.optBoolean("corpseIncludeCommonNames", d.corpseIncludeCommonNames),
                corpseFilterSdCard = obj.optBoolean("corpseFilterSdCard", d.corpseFilterSdCard),
                corpseFilterPublicMedia = obj.optBoolean("corpseFilterPublicMedia", d.corpseFilterPublicMedia),
                corpseFilterPublicAppData = obj.optBoolean("corpseFilterPublicAppData", d.corpseFilterPublicAppData),
                corpseFilterObbResources = obj.optBoolean("corpseFilterObbResources", d.corpseFilterObbResources),
                corpseFilterPrivateAppData = obj.optBoolean("corpseFilterPrivateAppData", d.corpseFilterPrivateAppData),
                corpseFilterDalvikCache = obj.optBoolean("corpseFilterDalvikCache", d.corpseFilterDalvikCache),
                corpseFilterArtProfiles = obj.optBoolean("corpseFilterArtProfiles", d.corpseFilterArtProfiles),
                corpseFilterAppLibraries = obj.optBoolean("corpseFilterAppLibraries", d.corpseFilterAppLibraries),
                corpseFilterAppSources = obj.optBoolean("corpseFilterAppSources", d.corpseFilterAppSources),
                corpseFilterPrivateAppSources = obj.optBoolean("corpseFilterPrivateAppSources", d.corpseFilterPrivateAppSources),
                corpseFilterEncryptedAppResources = obj.optBoolean("corpseFilterEncryptedAppResources", d.corpseFilterEncryptedAppResources),

                sysLogFiles = obj.optBoolean("sysLogFiles", d.sysLogFiles),
                sysAdFiles = obj.optBoolean("sysAdFiles", d.sysAdFiles),
                sysEmptyFolders = obj.optBoolean("sysEmptyFolders", d.sysEmptyFolders),
                sysObsoleteApks = obj.optBoolean("sysObsoleteApks", d.sysObsoleteApks),
                sysIncludeSameApkVersion = obj.optBoolean("sysIncludeSameApkVersion", d.sysIncludeSameApkVersion),
                sysTrashFiles = obj.optBoolean("sysTrashFiles", d.sysTrashFiles),
                sysScreenshots = obj.optBoolean("sysScreenshots", d.sysScreenshots),
                sysScreenshotMaxAgeDays = obj.optInt("sysScreenshotMaxAgeDays", d.sysScreenshotMaxAgeDays),
                sysLostDir = obj.optBoolean("sysLostDir", d.sysLostDir),
                sysLinuxFiles = obj.optBoolean("sysLinuxFiles", d.sysLinuxFiles),
                sysMacFiles = obj.optBoolean("sysMacFiles", d.sysMacFiles),
                sysWindowsFiles = obj.optBoolean("sysWindowsFiles", d.sysWindowsFiles),
                sysTempFiles = obj.optBoolean("sysTempFiles", d.sysTempFiles),
                sysThumbnails = obj.optBoolean("sysThumbnails", d.sysThumbnails),
                sysAnalyticsFiles = obj.optBoolean("sysAnalyticsFiles", d.sysAnalyticsFiles),
                sysAnrErrors = obj.optBoolean("sysAnrErrors", d.sysAnrErrors),
                sysLocalTemp = obj.optBoolean("sysLocalTemp", d.sysLocalTemp),
                sysDownloadCache = obj.optBoolean("sysDownloadCache", d.sysDownloadCache),
                sysDropboxLogs = obj.optBoolean("sysDropboxLogs", d.sysDropboxLogs),
                sysRecentTasks = obj.optBoolean("sysRecentTasks", d.sysRecentTasks),
                sysCrashTombstones = obj.optBoolean("sysCrashTombstones", d.sysCrashTombstones),
                sysUsageStats = obj.optBoolean("sysUsageStats", d.sysUsageStats),
                sysInstallerCache = obj.optBoolean("sysInstallerCache", d.sysInstallerCache),

                appIncludeSystemApps = obj.optBoolean("appIncludeSystemApps", d.appIncludeSystemApps),
                appIncludeOtherUsers = obj.optBoolean("appIncludeOtherUsers", d.appIncludeOtherUsers),
                appIncludeRunningApps = obj.optBoolean("appIncludeRunningApps", d.appIncludeRunningApps),
                appMinSizeBytes = obj.optLong("appMinSizeBytes", d.appMinSizeBytes).coerceAtLeast(0L),
                appMinAgeHours = obj.optInt("appMinAgeHours", d.appMinAgeHours).coerceAtLeast(0),
                appIncludeInaccessibleCaches = obj.optBoolean("appIncludeInaccessibleCaches", d.appIncludeInaccessibleCaches),
                appForceStopBeforeClean = obj.optBoolean("appForceStopBeforeClean", d.appForceStopBeforeClean),
                appPublicCaches = obj.optBoolean("appPublicCaches", d.appPublicCaches),
                appPrivateCaches = obj.optBoolean("appPrivateCaches", d.appPrivateCaches),
                appHiddenCaches = obj.optBoolean("appHiddenCaches", d.appHiddenCaches),
                appMediaThumbnails = obj.optBoolean("appMediaThumbnails", d.appMediaThumbnails),
                appCodeCache = obj.optBoolean("appCodeCache", d.appCodeCache),
                appAdData = obj.optBoolean("appAdData", d.appAdData),
                appErrorReports = obj.optBoolean("appErrorReports", d.appErrorReports),
                appAnalytics = obj.optBoolean("appAnalytics", d.appAnalytics),
                appGameFiles = obj.optBoolean("appGameFiles", d.appGameFiles),
                appOfflineCache = obj.optBoolean("appOfflineCache", d.appOfflineCache),
                appRecycleBins = obj.optBoolean("appRecycleBins", d.appRecycleBins),
                appWebViewFiles = obj.optBoolean("appWebViewFiles", d.appWebViewFiles),
                appShortcutIcons = obj.optBoolean("appShortcutIcons", d.appShortcutIcons),
                appWhatsAppBackups = obj.optBoolean("appWhatsAppBackups", d.appWhatsAppBackups),
                appWhatsAppReceived = obj.optBoolean("appWhatsAppReceived", d.appWhatsAppReceived),
                appWhatsAppSent = obj.optBoolean("appWhatsAppSent", d.appWhatsAppSent),
                appTelegramMedia = obj.optBoolean("appTelegramMedia", d.appTelegramMedia),
                appDiscordMedia = obj.optBoolean("appDiscordMedia", d.appDiscordMedia),
                appThreemaMedia = obj.optBoolean("appThreemaMedia", d.appThreemaMedia),
                appWeChatMedia = obj.optBoolean("appWeChatMedia", d.appWeChatMedia),
                appViberMedia = obj.optBoolean("appViberMedia", d.appViberMedia),
                appQqMedia = obj.optBoolean("appQqMedia", d.appQqMedia),

                dupRequireMatchingTitle = obj.optBoolean("dupRequireMatchingTitle", d.dupRequireMatchingTitle),
                dupVerifySha256 = obj.optBoolean("dupVerifySha256", d.dupVerifySha256),
                dupKeepNewest = obj.optBoolean("dupKeepNewest", d.dupKeepNewest)
            )
        }
    }
}

class CleanerPreferencesStore(private val context: Context) {
    private val settingsJsonKey = stringPreferencesKey("cleaner_settings_json")

    val settingsFlow: Flow<CleanerSettings> = context.cleanerSettingsDataStore.data
        .catch { e ->
            if (e is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw e
        }
        .map { prefs ->
            val raw = prefs[settingsJsonKey]
            if (raw.isNullOrBlank()) CleanerSettings()
            else runCatching { CleanerSettings.fromJson(JSONObject(raw)) }.getOrDefault(CleanerSettings())
        }

    suspend fun getCurrent(): CleanerSettings = settingsFlow.first()

    suspend fun update(transform: (CleanerSettings) -> CleanerSettings) {
        context.cleanerSettingsDataStore.edit { prefs ->
            val current = prefs[settingsJsonKey]
                ?.let { runCatching { CleanerSettings.fromJson(JSONObject(it)) }.getOrNull() }
                ?: CleanerSettings()
            val updated = transform(current)
            prefs[settingsJsonKey] = updated.toJson().toString()
        }
    }

    suspend fun resetAll() {
        context.cleanerSettingsDataStore.edit { prefs ->
            prefs[settingsJsonKey] = CleanerSettings().toJson().toString()
        }
    }

    fun buildBackupPayload(settings: CleanerSettings, exclusions: List<ExclusionEntity>): String {
        val root = JSONObject()
        root.put("app", "VerdeClean")
        root.put("version", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("settings", settings.toJson())
        val exclArray = JSONArray()
        exclusions.forEach { entry ->
            exclArray.put(
                JSONObject().apply {
                    put("pattern", entry.pattern)
                    put("label", entry.label)
                    put("isEnabled", entry.isEnabled)
                }
            )
        }
        root.put("exclusions", exclArray)
        return root.toString(2)
    }

    fun parseBackupPayload(json: String): Result<Pair<CleanerSettings, List<Pair<String, String>>>> {
        return runCatching {
            val root = JSONObject(json)
            val settingsObj = root.optJSONObject("settings") ?: error("El archivo no contiene ajustes válidos.")
            val parsedSettings = CleanerSettings.fromJson(settingsObj)
            val parsedExclusions = mutableListOf<Pair<String, String>>()
            val exclArray = root.optJSONArray("exclusions")
            if (exclArray != null) {
                for (i in 0 until exclArray.length()) {
                    val item = exclArray.optJSONObject(i) ?: continue
                    val pattern = item.optString("pattern").trim()
                    val label = item.optString("label").trim()
                    if (pattern.isNotEmpty()) {
                        parsedExclusions.add(pattern to label)
                    }
                }
            }
            parsedSettings to parsedExclusions
        }
    }
}
