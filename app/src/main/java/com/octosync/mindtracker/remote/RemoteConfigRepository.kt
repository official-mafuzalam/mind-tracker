package com.octosync.mindtracker.remote

import android.content.Context
import androidx.core.net.toUri
import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.content.edit
import com.octosync.mindtracker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

/**
 * Fetches and caches [RemoteConfig].
 *
 * The last good response is kept on disk and loaded synchronously at start-up, so the app never
 * waits on the network. A refresh only hits the server when the cache is older than the server's
 * `cache_ttl_seconds`, or the app language changed (texts come back already localised).
 * Any failure keeps the current config.
 */
class RemoteConfigRepository(context: Context) {
    private val appContext = context.applicationContext
    private val cacheFile = File(appContext.filesDir, CACHE_FILE)
    private val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val mutex = Mutex()

    @Volatile private var fetchedAt = 0L
    @Volatile private var fetchedLocale: String? = null

    private val _config = MutableStateFlow(loadCache())
    val config: StateFlow<RemoteConfig> = _config.asStateFlow()

    /** Snapshot for non-UI callers. */
    val current: RemoteConfig get() = _config.value

    /** Random, resettable ID used only for staged rollouts. Not tied to the user or the ad ID. */
    val installId: String by lazy {
        prefs.getString(KEY_INSTALL_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit { putString(KEY_INSTALL_ID, it) }
        }
    }

    suspend fun refresh(force: Boolean = false): Unit = withContext(Dispatchers.IO) {
        mutex.withLock {
            val locale = currentLanguage()
            // Debug builds refetch on every foreground so server changes show up immediately while testing
            val fresh = !BuildConfig.DEBUG && System.currentTimeMillis() - fetchedAt < current.cacheTtlSeconds * 1000
            if (!force && fresh && locale == fetchedLocale) return@withLock

            val body = runCatching { download(locale) }.getOrNull() ?: return@withLock
            val parsed = RemoteConfig.parse(body) ?: return@withLock
            fetchedAt = System.currentTimeMillis()
            fetchedLocale = locale
            _config.value = parsed
            saveCache(body, fetchedAt, locale)
        }
    }

    private fun download(locale: String): String? {
        val url = BuildConfig.APPS_API_BASE.toUri().buildUpon()
            .appendEncodedPath("apps/${BuildConfig.APP_KEY}/config")
            .appendQueryParameter("platform", "android")
            .appendQueryParameter("channel", BuildConfig.UPDATE_CHANNEL)
            .appendQueryParameter("version_code", BuildConfig.VERSION_CODE.toString())
            .appendQueryParameter("sdk_int", Build.VERSION.SDK_INT.toString())
            .appendQueryParameter("locale", locale)
            .appendQueryParameter("install_id", installId)
            .build()
            .toString()

        val connection = URL(url).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "MindTracker-Android/${BuildConfig.VERSION_NAME}")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            connection.inputStream.use { stream ->
                // The server caps responses at 64 KB; refuse anything far larger
                val bytes = stream.readBytes()
                if (bytes.size > MAX_BYTES) null else bytes.toString(Charsets.UTF_8)
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun loadCache(): RemoteConfig = runCatching {
        if (!cacheFile.exists()) return RemoteConfig()
        val wrapper = JSONObject(cacheFile.readText())
        val parsed = RemoteConfig.parse(wrapper.getString("body")) ?: return RemoteConfig()
        fetchedAt = wrapper.optLong("fetched_at", 0)
        fetchedLocale = wrapper.optString("locale").takeIf { it.isNotEmpty() }
        // A cached update offer for a version we've since installed is stale
        if (parsed.update.isNewer) parsed else parsed.copy(update = UpdateInfo())
    }.getOrDefault(RemoteConfig())

    private fun saveCache(body: String, at: Long, locale: String) {
        runCatching {
            val tmp = File(cacheFile.parentFile, "$CACHE_FILE.tmp")
            tmp.writeText(JSONObject().put("body", body).put("fetched_at", at).put("locale", locale).toString())
            tmp.renameTo(cacheFile)
        }
    }

    private fun currentLanguage(): String {
        val locale = AppCompatDelegate.getApplicationLocales()[0] ?: Locale.getDefault()
        return locale.language.ifEmpty { "en" }
    }

    private companion object {
        const val CACHE_FILE = "remote_config.json"
        const val PREFS = "remote_config"
        const val KEY_INSTALL_ID = "install_id"
        const val TIMEOUT_MS = 10_000
        const val MAX_BYTES = 256 * 1024
    }
}
