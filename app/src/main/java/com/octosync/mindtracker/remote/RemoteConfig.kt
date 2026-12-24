package com.octosync.mindtracker.remote

import com.octosync.mindtracker.BuildConfig
import com.octosync.mindtracker.ui.Links
import org.json.JSONObject

/**
 * Settings delivered by the Apps server (`/api/v1/apps/{app_key}/config`).
 *
 * Every field has a safe built-in default, so the app behaves exactly like an offline build when
 * the server is unreachable, returns garbage, or has no published config yet (`config_version` 0).
 */
data class RemoteConfig(
    val configVersion: Int = 0,
    val cacheTtlSeconds: Long = DEFAULT_TTL_SECONDS,
    val ads: AdsConfig = AdsConfig(),
    val maintenance: Maintenance = Maintenance(),
    val features: Map<String, Boolean> = emptyMap(),
    val links: LinksConfig = LinksConfig(),
    val reviewPrompt: ReviewPromptConfig? = null,
    val announcements: List<Announcement> = emptyList(),
    /** Per-user update decision. Independent of [configVersion]: releases are published separately. */
    val update: UpdateInfo = UpdateInfo(),
) {
    /** Unknown flags default to on, so a missing key never hides a feature. */
    fun isFeatureEnabled(key: String): Boolean = features[key] ?: true

    companion object {
        const val SCHEMA_VERSION = 1
        const val DEFAULT_TTL_SECONDS = 6 * 60 * 60L
        private const val MIN_TTL_SECONDS = 5 * 60L
        private const val MAX_TTL_SECONDS = 7 * 24 * 60 * 60L

        /** Parses a server response. Returns null if it isn't a config this build understands. */
        fun parse(json: String): RemoteConfig? = runCatching {
            val root = JSONObject(json)
            val schema = root.optInt("schema_version", -1)
            if (schema < 1 || schema > SCHEMA_VERSION) return null

            val update = UpdateInfo.parse(root.optJSONObject("update"))
            val ttl = root.optLong("cache_ttl_seconds", DEFAULT_TTL_SECONDS).coerceIn(MIN_TTL_SECONDS, MAX_TTL_SECONDS)
            val version = root.optInt("config_version", 0)

            // Nothing published yet: keep every built-in default, only take the update decision
            if (version <= 0) return RemoteConfig(cacheTtlSeconds = ttl, update = update)

            val custom = root.optJSONObject("custom")
            RemoteConfig(
                configVersion = version,
                cacheTtlSeconds = ttl,
                ads = AdsConfig.parse(root.optJSONObject("ads")),
                maintenance = Maintenance.parse(root.optJSONObject("maintenance")),
                features = root.optJSONObject("features")?.let { obj ->
                    obj.keys().asSequence()
                        .filter { obj.opt(it) is Boolean }
                        .associateWith { obj.getBoolean(it) }
                }.orEmpty(),
                links = LinksConfig.parse(root.optJSONObject("links")),
                reviewPrompt = ReviewPromptConfig.parse(custom?.optJSONObject("review_prompt")),
                announcements = Announcement.parseAll(root.optJSONArray("announcements")),
                update = update,
            )
        }.getOrNull()
    }
}

/** Ad placements used by this app. Keys must match the server's `ads.placements`. */
object AdPlacement {
    const val INSIGHTS_BANNER = "insights_banner"
    const val JOURNAL_BANNER = "journal_banner"
}

data class AdsConfig(
    /** Off unless the server explicitly turns ads on (no ads before the app has a real user base). */
    val enabled: Boolean = false,
    val maxContentRating: String = "PG",
    val firstLaunchGraceDays: Int = 0,
    val placements: Map<String, AdPlacementConfig> = emptyMap(),
) {
    /**
     * The unit ID to load for [placement], or null when it must not show.
     * A placement the server doesn't list falls back to the built-in banner; debug builds always
     * use Google's test unit so nobody clicks real ads during development.
     */
    fun unitIdFor(placement: String, installAgeDays: Long): String? {
        if (!enabled || installAgeDays < firstLaunchGraceDays) return null
        val config = placements[placement]
        if (config != null && !config.enabled) return null
        if (BuildConfig.DEBUG) return BuildConfig.ADMOB_BANNER_ID
        return config?.unitId?.takeIf { UNIT_ID.matches(it) } ?: BuildConfig.ADMOB_BANNER_ID
    }

    companion object {
        private val UNIT_ID = Regex("""^ca-app-pub-\d{16}/\d{10}$""")
        private val RATINGS = setOf("G", "PG", "T", "MA")

        fun parse(obj: JSONObject?): AdsConfig {
            if (obj == null) return AdsConfig()
            val placements = obj.optJSONObject("placements")?.let { p ->
                p.keys().asSequence().mapNotNull { key ->
                    val item = p.optJSONObject(key) ?: return@mapNotNull null
                    key to AdPlacementConfig(
                        enabled = item.optBoolean("enabled", true),
                        unitId = item.stringOrNull("unit_id"),
                    )
                }.toMap()
            }.orEmpty()
            return AdsConfig(
                enabled = obj.optBoolean("enabled", false),
                maxContentRating = obj.stringOrNull("max_content_rating")?.uppercase()?.takeIf { it in RATINGS } ?: "PG",
                firstLaunchGraceDays = obj.optInt("first_launch_grace_days", 0).coerceIn(0, 365),
                placements = placements,
            )
        }
    }
}

data class AdPlacementConfig(val enabled: Boolean, val unitId: String?)

data class Maintenance(val enabled: Boolean = false, val message: String? = null) {
    companion object {
        fun parse(obj: JSONObject?) = Maintenance(
            enabled = obj?.optBoolean("enabled", false) ?: false,
            message = obj?.stringOrNull("message"),
        )
    }
}

data class LinksConfig(
    val privacyPolicy: String = Links.PRIVACY_POLICY,
    val terms: String? = null,
    val dataDeletion: String? = null,
    val supportEmail: String? = null,
    val website: String = Links.WEBSITE,
) {
    companion object {
        private val EMAIL = Regex("""^[^@\s]+@[^@\s]+\.[^@\s]+$""")

        fun parse(obj: JSONObject?): LinksConfig {
            if (obj == null) return LinksConfig()
            return LinksConfig(
                privacyPolicy = obj.httpsOrNull("privacy_policy") ?: Links.PRIVACY_POLICY,
                terms = obj.httpsOrNull("terms"),
                dataDeletion = obj.httpsOrNull("data_deletion"),
                supportEmail = obj.stringOrNull("support_email")?.takeIf { EMAIL.matches(it) },
                website = obj.httpsOrNull("website") ?: Links.WEBSITE,
            )
        }
    }
}

data class ReviewPromptConfig(val enabled: Boolean, val minCheckins: Int, val minDaysSinceInstall: Int) {
    companion object {
        fun parse(obj: JSONObject?): ReviewPromptConfig? = obj?.let {
            ReviewPromptConfig(
                enabled = it.optBoolean("enabled", true),
                minCheckins = it.optInt("min_checkins", 10).coerceAtLeast(1),
                minDaysSinceInstall = it.optInt("min_days_since_install", 0).coerceAtLeast(0),
            )
        }
    }
}

/** A server-published notice shown on Today. Parsing is tolerant: items without text are dropped. */
data class Announcement(val id: String, val title: String?, val body: String, val url: String?) {
    companion object {
        fun parseAll(array: org.json.JSONArray?): List<Announcement> {
            if (array == null) return emptyList()
            return (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val body = item.stringOrNull("body") ?: item.stringOrNull("message") ?: return@mapNotNull null
                Announcement(
                    id = item.opt("id")?.toString()?.takeIf { it != "null" } ?: body.hashCode().toString(),
                    title = item.stringOrNull("title"),
                    body = body,
                    url = item.httpsOrNull("url"),
                )
            }.take(3)
        }
    }
}

enum class UpdateType { OPTIONAL, RECOMMENDED, FORCE }

data class UpdateInfo(
    val available: Boolean = false,
    val type: UpdateType = UpdateType.OPTIONAL,
    val latestVersionCode: Int = 0,
    val latestVersionName: String? = null,
    val releaseNotes: String? = null,
    val sizeBytes: Long? = null,
    val notificationTitle: String? = null,
    val notificationBody: String? = null,
    val remindAfterHours: Int = 48,
    val apkUrl: String? = null,
    val apkSha256: String? = null,
    val signingCertSha256: String? = null,
) {
    /** Only offer an update that is genuinely newer than this build. */
    val isNewer: Boolean get() = available && latestVersionCode > BuildConfig.VERSION_CODE

    companion object {
        fun parse(obj: JSONObject?): UpdateInfo {
            if (obj == null || !obj.optBoolean("available", false)) return UpdateInfo()
            val latest = obj.optJSONObject("latest")
            val notification = obj.optJSONObject("notification")?.takeIf { it.optBoolean("enabled", false) }
            val download = obj.optJSONObject("download")
            val type = when {
                obj.optBoolean("force", false) -> UpdateType.FORCE
                else -> when (obj.stringOrNull("update_type")) {
                    "force" -> UpdateType.FORCE
                    "recommended" -> UpdateType.RECOMMENDED
                    else -> UpdateType.OPTIONAL
                }
            }
            return UpdateInfo(
                available = true,
                type = type,
                latestVersionCode = latest?.optInt("version_code", 0) ?: 0,
                latestVersionName = latest?.stringOrNull("version_name"),
                releaseNotes = latest?.stringOrNull("release_notes"),
                sizeBytes = latest?.takeUnless { it.isNull("size_bytes") }?.optLong("size_bytes"),
                notificationTitle = notification?.stringOrNull("title"),
                notificationBody = notification?.stringOrNull("body"),
                remindAfterHours = obj.optInt("remind_after_hours", 48).coerceIn(1, 24 * 30),
                apkUrl = download?.httpsOrNull("apk_url"),
                apkSha256 = download?.stringOrNull("sha256"),
                signingCertSha256 = download?.stringOrNull("signing_cert_sha256"),
            )
        }
    }
}

/** org.json returns the text "null" for JSON null; treat that, blanks and non-strings as absent. */
private fun JSONObject.stringOrNull(key: String): String? =
    if (isNull(key)) null else (opt(key) as? String)?.trim()?.takeIf { it.isNotEmpty() }

private fun JSONObject.httpsOrNull(key: String): String? =
    stringOrNull(key)?.takeIf { it.startsWith("https://") && '<' !in it && '>' !in it }
