package fr.delaguila.commandesdujour.ui.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

data class SavedInvoice(
    val filename: String,
    val shareUri: Uri,
    val savedToPublicDownloads: Boolean,
)

object InvoiceFileHelper {

    fun sanitizeFilename(raw: String, fallback: String = "facture.pdf"): String {
        val base = raw.substringAfterLast('/').substringAfterLast('\\').trim()
        val cleaned = base.replace(Regex("""[^A-Za-z0-9._-]+"""), "-")
            .trim('-', '.')
        if (cleaned.isBlank()) return fallback
        return if (cleaned.endsWith(".pdf", ignoreCase = true)) cleaned else "$cleaned.pdf"
    }

    /**
     * Enregistre le PDF dans le cache privé (URI FileProvider fiable pour ouvrir/partager
     * sur toutes les versions d'Android) ET dans le dossier Téléchargements public sur Android 10+.
     */
    fun saveInvoicePdf(context: Context, rawFilename: String, bytes: ByteArray): SavedInvoice {
        val appContext = context.applicationContext
        val filename = sanitizeFilename(rawFilename)

        val cacheDir = File(appContext.cacheDir, "invoices").apply { mkdirs() }
        // Nettoie les anciens fichiers temporaires si plus de 25 PDF en cache
        cacheDir.listFiles()
            ?.sortedByDescending { it.lastModified() }
            ?.drop(25)
            ?.forEach { it.delete() }

        val cacheFile = File(cacheDir, filename)
        cacheFile.writeBytes(bytes)

        val shareUri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            cacheFile,
        )

        val savedPublic = saveCopyToDownloads(appContext, filename, bytes)
        return SavedInvoice(
            filename = filename,
            shareUri = shareUri,
            savedToPublicDownloads = savedPublic,
        )
    }

    private fun saveCopyToDownloads(context: Context, filename: String, bytes: ByteArray): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, filename)
                    put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return false
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: return false
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return false
                if (!dir.exists()) dir.mkdirs()
                File(dir, filename).writeBytes(bytes)
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
