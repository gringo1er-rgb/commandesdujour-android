package fr.delaguila.commandesdujour.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Conserve exactement le fichier SharedPreferences "cdj" et les clés historiques
 * ("base_url", "token", "shop_name") pour une mise à jour transparente depuis la v1.x.
 */
class Prefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs.getString(KEY_URL, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_URL, value.trim().trimEnd('/')).apply()
        }

    var token: String
        get() = prefs.getString(KEY_TOKEN, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_TOKEN, value.trim()).apply()
        }

    var shopName: String
        get() = prefs.getString(KEY_SHOP, "") ?: ""
        set(value) {
            prefs.edit().putString(KEY_SHOP, value.trim()).apply()
        }

    var themeMode: ThemeMode
        get() = ThemeMode.fromKey(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.key))
        set(value) {
            prefs.edit().putString(KEY_THEME, value.key).apply()
        }

    fun isConfigured(): Boolean = baseUrl.isNotBlank() && token.isNotBlank()

    companion object {
        private const val FILE = "cdj"
        private const val KEY_URL = "base_url"
        private const val KEY_TOKEN = "token"
        private const val KEY_SHOP = "shop_name"
        private const val KEY_THEME = "theme_mode"
    }
}
