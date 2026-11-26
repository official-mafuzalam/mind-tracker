package com.octosync.mindtracker.remote

import com.octosync.mindtracker.BuildConfig
import com.octosync.mindtracker.ui.Links
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConfigTest {

    private fun config(body: String, version: Int = 3) = """
        {"schema_version":1,"config_version":$version,"cache_ttl_seconds":21600,$body}
    """.trimIndent()

    @Test
    fun `rejects garbage and unknown schema`() {
        assertNull(RemoteConfig.parse("not json"))
        assertNull(RemoteConfig.parse("""{"config_version":3}"""))
        assertNull(RemoteConfig.parse("""{"schema_version":2,"config_version":3}"""))
    }

    @Test
    fun `unpublished config keeps built-in defaults but takes the update decision`() {
        val json = """
            {"schema_version":1,"config_version":0,"cache_ttl_seconds":21600,
             "ads":{"enabled":false,"max_content_rating":"G","placements":{}},
             "features":{"insights_share":false},
             "update":{"available":true,"update_type":"recommended","force":false,
                       "latest":{"version_code":99,"version_name":"9.9.9","release_notes":null,"size_bytes":null}}}
        """
        val parsed = RemoteConfig.parse(json)!!
        assertFalse(parsed.ads.enabled) // ads stay off until the server turns them on
        assertEquals("PG", parsed.ads.maxContentRating)
        assertTrue(parsed.isFeatureEnabled(Feature.INSIGHTS_SHARE))
        assertEquals(99, parsed.update.latestVersionCode)
        assertEquals(UpdateType.RECOMMENDED, parsed.update.type)
        assertNull(parsed.update.releaseNotes)
        assertNull(parsed.update.sizeBytes)
    }

    @Test
    fun `ads kill switch and per-placement switch`() {
        val off = RemoteConfig.parse(config(""""ads":{"enabled":false}"""))!!
        assertNull(off.ads.unitIdFor(AdPlacement.INSIGHTS_BANNER, installAgeDays = 100))

        val oneOff = RemoteConfig.parse(config(""""ads":{"enabled":true,"placements":{"journal_banner":{"enabled":false,"unit_id":null}}}"""))!!
        assertNull(oneOff.ads.unitIdFor(AdPlacement.JOURNAL_BANNER, 100))
        assertNotNull(oneOff.ads.unitIdFor(AdPlacement.INSIGHTS_BANNER, 100))
    }

    @Test
    fun `ads are off by default and when the server omits the switch`() {
        assertNull(RemoteConfig().ads.unitIdFor(AdPlacement.INSIGHTS_BANNER, installAgeDays = 100))
        assertFalse(RemoteConfig.parse(config(""""ads":{"max_content_rating":"PG"}"""))!!.ads.enabled)
    }

    @Test
    fun `grace period hides ads for new installs`() {
        val parsed = RemoteConfig.parse(config(""""ads":{"enabled":true,"first_launch_grace_days":3}"""))!!
        assertNull(parsed.ads.unitIdFor(AdPlacement.INSIGHTS_BANNER, installAgeDays = 2))
        assertNotNull(parsed.ads.unitIdFor(AdPlacement.INSIGHTS_BANNER, installAgeDays = 3))
    }

    @Test
    fun `placeholder unit ids fall back to the built-in banner`() {
        val parsed = RemoteConfig.parse(config(""""ads":{"enabled":true,"placements":{"insights_banner":{"enabled":true,"unit_id":"ca-app-pub-XXXXXXXX/YYYYYYYY"}}}"""))!!
        assertEquals(BuildConfig.ADMOB_BANNER_ID, parsed.ads.unitIdFor(AdPlacement.INSIGHTS_BANNER, 100))
    }

    @Test
    fun `invalid rating falls back to PG`() {
        assertEquals("PG", RemoteConfig.parse(config(""""ads":{"max_content_rating":"XXX"}"""))!!.ads.maxContentRating)
        assertEquals("T", RemoteConfig.parse(config(""""ads":{"max_content_rating":"t"}"""))!!.ads.maxContentRating)
    }

    @Test
    fun `links reject placeholders, http and json null`() {
        val parsed = RemoteConfig.parse(config(
            """"links":{"privacy_policy":"https://<your-domain>/privacy","terms":"http://example.com/terms",
               "support_email":null,"website":"https://octosyncsoftware.com"}""",
        ))!!
        assertEquals(Links.PRIVACY_POLICY, parsed.links.privacyPolicy)
        assertNull(parsed.links.terms)
        assertNull(parsed.links.supportEmail)
        assertEquals("https://octosyncsoftware.com", parsed.links.website)
    }

    @Test
    fun `feature flags default on and ignore non-booleans`() {
        val parsed = RemoteConfig.parse(config(""""features":{"insights_share":false,"app_lock":"no"}"""))!!
        assertFalse(parsed.isFeatureEnabled(Feature.INSIGHTS_SHARE))
        assertTrue(parsed.isFeatureEnabled(Feature.APP_LOCK))
        assertTrue(parsed.isFeatureEnabled("something_new"))
    }

    @Test
    fun `maintenance and review prompt`() {
        val parsed = RemoteConfig.parse(config(
            """"maintenance":{"enabled":true,"message":"Back soon"},
               "custom":{"review_prompt":{"enabled":true,"min_checkins":5,"min_days_since_install":3}}""",
        ))!!
        assertTrue(parsed.maintenance.enabled)
        assertEquals("Back soon", parsed.maintenance.message)
        assertEquals(ReviewPromptConfig(enabled = true, minCheckins = 5, minDaysSinceInstall = 3), parsed.reviewPrompt)
    }

    @Test
    fun `force flag wins and only newer versions count`() {
        val forced = RemoteConfig.parse(config(
            """"update":{"available":true,"update_type":"recommended","force":true,"latest":{"version_code":${BuildConfig.VERSION_CODE}}}""",
        ))!!
        assertEquals(UpdateType.FORCE, forced.update.type)
        assertFalse(forced.update.isNewer) // same version as this build: nothing to offer
    }

    @Test
    fun `live server response parses`() {
        val live = """{"schema_version":1,"config_version":0,"cache_ttl_seconds":21600,"server_time":"2026-11-26T14:51:02Z","app":{"key":"mind-tracker","name":"Mind Tracker"},"ads":{"enabled":false,"max_content_rating":"G","first_launch_grace_days":0,"placements":{}},"update":{"available":true,"update_type":"force","force":true,"latest":{"version_code":7,"version_name":"2.0.0","released_at":"2026-11-26T14:50:23Z","release_notes":null,"size_bytes":null},"notification":{"enabled":false,"title":null,"body":null},"remind_after_hours":48},"maintenance":{"enabled":false,"message":null},"features":{},"links":{"privacy_policy":"https:\/\/octosyncsoftware.com\/apps\/mind-tracker\/privacy","terms":"https:\/\/octosyncsoftware.com\/apps\/mind-tracker\/terms","data_deletion":"https:\/\/octosyncsoftware.com\/apps\/mind-tracker\/data-deletion","support_email":null,"website":null},"announcements":[],"pages":{},"custom":{}}"""
        val parsed = RemoteConfig.parse(live)!!
        assertEquals(0, parsed.configVersion)
        assertFalse(parsed.ads.enabled) // unpublished → built-in defaults: no ads
        assertEquals(7, parsed.update.latestVersionCode)
        assertFalse(parsed.update.isNewer) // this build is v7
        assertNull(parsed.update.notificationTitle)
    }
}
