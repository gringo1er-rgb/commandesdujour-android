package fr.delaguila.commandesdujour.ui.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast

object IntentActions {
    fun dialPhone(context: Context, phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return
        runSafely(context) {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleaned")))
        }
    }

    fun sendSms(context: Context, phone: String) {
        val cleaned = phone.trim()
        if (cleaned.isEmpty()) return
        runSafely(context) {
            context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleaned")))
        }
    }

    fun sendEmail(context: Context, email: String, subject: String? = null) {
        val cleaned = email.trim()
        if (cleaned.isEmpty()) return
        runSafely(context) {
            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$cleaned")).apply {
                if (!subject.isNullOrBlank()) {
                    putExtra(Intent.EXTRA_SUBJECT, subject)
                }
            }
            context.startActivity(intent)
        }
    }

    fun openMaps(context: Context, query: String) {
        val cleaned = query.trim()
        if (cleaned.isEmpty()) return
        runSafely(context) {
            val uri = Uri.parse("geo:0,0?q=${Uri.encode(cleaned)}")
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String, confirmation: String = "Copié dans le presse-papiers") {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, confirmation, Toast.LENGTH_SHORT).show()
    }

    private fun runSafely(context: Context, block: () -> Unit) {
        try {
            block()
        } catch (_: Exception) {
            Toast.makeText(context, "Aucune application disponible pour cette action.", Toast.LENGTH_SHORT).show()
        }
    }
}
