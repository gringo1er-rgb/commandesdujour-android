package fr.delaguila.commandesdujour

import android.content.Context

object Prefs {
    private const val FILE = "cdj"
    private const val KEY_URL = "base_url"
    private const val KEY_TOKEN = "token"
    private const val KEY_SHOP = "shop_name"

    private lateinit var ctx: Context

    fun init(context: Context) {
        ctx = context.applicationContext
    }

    private fun prefs() = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    var baseUrl: String
        get() = prefs().getString(KEY_URL, "") ?: ""
        set(v) { prefs().edit().putString(KEY_URL, v.trim()).apply() }

    var token: String
        get() = prefs().getString(KEY_TOKEN, "") ?: ""
        set(v) { prefs().edit().putString(KEY_TOKEN, v.trim()).apply() }

    var shopName: String
        get() = prefs().getString(KEY_SHOP, "") ?: ""
        set(v) { prefs().edit().putString(KEY_SHOP, v).apply() }

    fun isConfigured(): Boolean = baseUrl.isNotEmpty() && token.isNotEmpty()
}
