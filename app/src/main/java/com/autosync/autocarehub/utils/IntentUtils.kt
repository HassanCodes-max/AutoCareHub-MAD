package com.autosync.autocarehub.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/**
 * Implicit intents (Lab 08). Each function returns false when no installed app can
 * handle the action, so the caller can show a friendly message instead of crashing.
 * ACTION_DIAL only opens the dialer, so no CALL_PHONE permission is needed.
 */
object IntentUtils {

    fun dial(context: Context, phone: String): Boolean {
        if (phone.isBlank()) return false
        return safeStart(context, Intent(Intent.ACTION_DIAL, "tel:${Uri.encode(phone)}".toUri()))
    }

    /** Opens a maps app at the address; falls back to Google Maps in a browser. */
    fun openMap(context: Context, address: String): Boolean {
        if (address.isBlank()) return false
        val geo = Intent(Intent.ACTION_VIEW, "geo:0,0?q=${Uri.encode(address)}".toUri())
        if (safeStart(context, geo)) return true
        val web = "https://www.google.com/maps/search/?api=1&query=${Uri.encode(address)}".toUri()
        return safeStart(context, Intent(Intent.ACTION_VIEW, web))
    }

    fun openWebsite(context: Context, url: String): Boolean {
        if (url.isBlank()) return false
        val fullUrl = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        return safeStart(context, Intent(Intent.ACTION_VIEW, fullUrl.toUri()))
    }

    /** ACTION_SEND with a chooser so the user picks WhatsApp, SMS, e-mail, etc. */
    fun shareText(context: Context, subject: String, text: String, chooserTitle: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        return safeStart(context, Intent.createChooser(send, chooserTitle))
    }

    /** ACTION_SENDTO with a mailto: URI opens only e-mail apps. */
    fun email(context: Context, to: String, subject: String): Boolean {
        val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            putExtra(Intent.EXTRA_SUBJECT, subject)
        }
        return safeStart(context, intent)
    }

    private fun safeStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
