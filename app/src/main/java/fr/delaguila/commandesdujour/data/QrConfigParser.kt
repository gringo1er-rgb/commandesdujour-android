package fr.delaguila.commandesdujour.data

import java.net.URLDecoder

data class QrPairingData(
    val url: String,
    val token: String,
)

object QrConfigParser {
    /**
     * Analyse le contenu d'un QR code généré par le module PrestaShop « Commandes du jour ».
     * Formats acceptés :
     * - cdj://connect?url=https%3A%2F%2Fma-boutique.com&token=cdj-...
     * - JSON : {"url":"https://ma-boutique.com","token":"cdj-..."} (ou "base_url")
     */
    fun parse(raw: String?): QrPairingData? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null

        // 1. Format URI : cdj://connect?url=...&token=...
        if (text.startsWith("cdj://", ignoreCase = true)) {
            val query = text.substringAfter('?', "")
            if (query.isEmpty()) return null
            val params = mutableMapOf<String, String>()
            for (part in query.split('&')) {
                val eq = part.indexOf('=')
                if (eq <= 0) continue
                val key = decode(part.substring(0, eq)).lowercase()
                val value = decode(part.substring(eq + 1)).trim()
                params[key] = value
            }
            val url = normalizeUrl(params["url"] ?: params["base_url"].orEmpty())
            val token = params["token"] ?: params["apitoken"].orEmpty()
            return if (url != null && token.isNotBlank()) QrPairingData(url, token) else null
        }

        // 2. Format JSON optionnel (sans dépendance org.json)
        if (text.startsWith("{") && text.endsWith("}")) {
            val rawUrl = extractJsonString(text, "url") ?: extractJsonString(text, "base_url") ?: ""
            val rawToken = extractJsonString(text, "token") ?: extractJsonString(text, "apitoken") ?: ""
            val url = normalizeUrl(rawUrl)
            val token = rawToken.trim()
            return if (url != null && token.isNotBlank()) QrPairingData(url, token) else null
        }

        return null
    }

    private fun extractJsonString(json: String, key: String): String? {
        val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
        val match = regex.find(json) ?: return null
        return match.groupValues[1]
            .replace("\\/", "/")
            .replace("\\\"", "\"")
            .replace("\\\\", "\\")
    }

    private fun decode(value: String): String = try {
        URLDecoder.decode(value, "UTF-8")
    } catch (_: Exception) {
        value
    }

    private fun normalizeUrl(raw: String): String? {
        val cleaned = raw.trim().trimEnd('/')
        if (cleaned.isEmpty()) return null
        val withScheme = if (cleaned.startsWith("http://", ignoreCase = true) ||
            cleaned.startsWith("https://", ignoreCase = true)
        ) {
            cleaned
        } else {
            "https://$cleaned"
        }
        return if (withScheme.substringAfter("://").contains('.')) withScheme else null
    }
}
