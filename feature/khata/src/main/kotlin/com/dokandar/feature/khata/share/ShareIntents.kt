package com.dokandar.feature.khata.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri

/**
 * Tech spec §Sharing (F08, F09). Every function returns false when no app could take the
 * intent, so the caller can fall back or say so. None of them needs a permission.
 */
object ShareIntents {
    /** WhatsApp, then WhatsApp Business. */
    private val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")

    private fun Context.tryStart(intent: Intent): Boolean = try {
        startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

    /**
     * Opens a WhatsApp chat with [waNumber] (8801XXXXXXXXX) and [text] filled in. With no number,
     * WhatsApp asks who to send it to. Returns false if WhatsApp is not installed: tech spec says to
     * catch the failure, and naming the package keeps a browser from taking wa.me links instead.
     */
    fun whatsApp(context: Context, waNumber: String?, text: String?): Boolean = WHATSAPP_PACKAGES.any { pkg ->
        val intent = if (waNumber != null) {
            val query = text?.let { "?text=" + Uri.encode(it) }.orEmpty()
            Intent(Intent.ACTION_VIEW, "https://wa.me/$waNumber$query".toUri())
        } else {
            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text.orEmpty())
        }
        context.tryStart(intent.setPackage(pkg))
    }

    /** The SMS app with [number] (01XXXXXXXXX, or none) and [text] filled in. */
    fun sms(context: Context, number: String?, text: String): Boolean =
        context.tryStart(Intent(Intent.ACTION_SENDTO, "smsto:${number.orEmpty()}".toUri()).putExtra("sms_body", text))

    /** The system share sheet with plain text (WhatsApp missing). */
    fun shareText(context: Context, text: String, title: String): Boolean = context.tryStart(
        Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), title),
    )

    /** The system share sheet with the receipt PNG at a FileProvider [uri], readable by whoever takes it. */
    fun shareImage(context: Context, uri: String, text: String, title: String): Boolean {
        val content = uri.toUri()
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, content)
            .putExtra(Intent.EXTRA_TEXT, text)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        // ClipData carries the read grant through the chooser to the app picked.
        send.clipData = ClipData.newRawUri(null, content)
        return context.tryStart(
            Intent.createChooser(send, title).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }
}
