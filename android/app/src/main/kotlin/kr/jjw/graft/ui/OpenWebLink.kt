package kr.jjw.graft.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens a download or documentation page, reporting whether anything on the phone could handle it.
 *
 * A browser is not guaranteed (work profiles, stripped builds), and a dead button is worse than a
 * short message, so the caller decides what to say instead of the app crashing.
 */
fun openWebLink(context: Context, url: String): Boolean =
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
