package com.octosync.mindtracker.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import androidx.core.net.toUri
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf
import com.google.android.play.core.review.ReviewManagerFactory
import com.octosync.mindtracker.BuildConfig
import com.octosync.mindtracker.R

val LocalSnackbarHostState = staticCompositionLocalOf { SnackbarHostState() }

object Links {
    const val STORE = "https://play.google.com/store/apps/details?id=com.octosync.mindtracker"
    const val MARKET = "market://details?id=com.octosync.mindtracker"
    const val WEBSITE = "https://octosyncsoftware.com/"
    /** Fallback when the server config has no link. Hosted by the Apps module. */
    const val PRIVACY_POLICY = "https://octosyncsoftware.com/apps/mind-tracker/privacy"
    /** International directory of free, confidential crisis lines. */
    const val CRISIS_HELP = "https://findahelpline.com"
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun Context.openUrl(url: String) {
    val uri = url.toUri()
    try {
        CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this, uri)
    } catch (e: Exception) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.error_no_browser, Toast.LENGTH_SHORT).show()
        }
    }
}

fun Context.openStoreListing() {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Links.MARKET.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        openUrl(Links.STORE)
    }
}

/** Opens the user's mail app addressed to support, with the app version pre-filled. */
fun Context.emailSupport(address: String) {
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
        putExtra(Intent.EXTRA_SUBJECT, "${getString(R.string.app_name)} ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, address, Toast.LENGTH_LONG).show()
    }
}

fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
        putExtra(Intent.EXTRA_TEXT, text)
    }
    startActivity(Intent.createChooser(send, getString(R.string.share_chooser_title)))
}

object InAppReview {
    fun launch(activity: Activity) {
        val manager = ReviewManagerFactory.create(activity)
        manager.requestReviewFlow().addOnCompleteListener { request ->
            if (request.isSuccessful) manager.launchReviewFlow(activity, request.result)
        }
    }
}
