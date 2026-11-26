package com.octosync.mindtracker.ads

import android.content.Context
import android.view.ViewGroup
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.octosync.mindtracker.remote.installAgeDays
import com.octosync.mindtracker.remote.rememberRemoteConfig
import kotlinx.coroutines.delay

/**
 * Inline adaptive banner for one [placement] (see [com.octosync.mindtracker.remote.AdPlacement]).
 * Renders nothing until consent is resolved and the SDK is ready, or when the server config has
 * ads, this placement, or the first-launch grace period switched off.
 *
 * An AdView wraps a WebView, so building one is expensive. Banners are cached per placement and
 * reused when the user returns to a tab, and the first one is created only after the
 * navigation transition has finished so tab switches stay smooth.
 */
@Composable
fun AdBanner(placement: String, modifier: Modifier = Modifier) {
    val ready by AdsManager.ready.collectAsStateWithLifecycle()
    val config = rememberRemoteConfig()
    val context = LocalContext.current
    val installAge = remember { context.installAgeDays() }
    val unitId = config.ads.unitIdFor(placement, installAge)
    if (unitId == null) {
        LaunchedEffect(placement) { AdViewCache.release(placement) }
        return
    }
    if (!ready) return
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val widthDp = maxWidth.value.toInt()
        val key = AdViewCache.Key(placement, unitId, widthDp)
        var adView by remember(key) { mutableStateOf(AdViewCache.peek(key)) }
        if (adView == null) {
            LaunchedEffect(key) {
                delay(TRANSITION_SETTLE_MS)
                adView = AdViewCache.obtain(context.applicationContext, key)
            }
            return@BoxWithConstraints
        }
        val view = adView ?: return@BoxWithConstraints
        DisposableEffect(view) {
            view.resume()
            onDispose { view.pause() }
        }
        AndroidView(
            factory = {
                // A cached view may still be attached to the previous screen's holder
                (view.parent as? ViewGroup)?.removeView(view)
                view
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private const val TRANSITION_SETTLE_MS = 350L

private object AdViewCache {
    data class Key(val placement: String, val unitId: String, val widthDp: Int)

    private val entries = mutableMapOf<String, Pair<Key, AdView>>()

    fun peek(key: Key): AdView? = entries[key.placement]?.takeIf { it.first == key }?.second

    fun obtain(context: Context, key: Key): AdView {
        peek(key)?.let { return it }
        release(key.placement) // unit or width changed (e.g. rotation, server update)
        val view = AdView(context).apply {
            setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, key.widthDp))
            adUnitId = key.unitId
            loadAd(AdRequest.Builder().build())
        }
        entries[key.placement] = key to view
        return view
    }

    /** Placement switched off remotely: free its WebView. */
    fun release(placement: String) {
        entries.remove(placement)?.second?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
            view.destroy()
        }
    }
}
