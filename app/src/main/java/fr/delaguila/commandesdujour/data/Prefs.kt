package fr.delaguila.commandesdujour.data

import android.content.Context
import android.content.SharedPreferences

data class WidgetSnapshot(
    val date: String,
    val dayTotalText: String,
    val monthLabel: String,
    val monthTotalText: String,
    val ordersCount: Int,
    val customersCount: Int,
    val updatedAt: String,
)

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

    fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        prefs.edit()
            .putString(KEY_W_DATE, snapshot.date)
            .putString(KEY_W_DAY_TOTAL, snapshot.dayTotalText)
            .putString(KEY_W_MONTH_LABEL, snapshot.monthLabel)
            .putString(KEY_W_MONTH_TOTAL, snapshot.monthTotalText)
            .putInt(KEY_W_ORDERS_COUNT, snapshot.ordersCount)
            .putInt(KEY_W_CUSTOMERS_COUNT, snapshot.customersCount)
            .putString(KEY_W_UPDATED_AT, snapshot.updatedAt)
            .apply()
    }

    fun loadWidgetSnapshot(): WidgetSnapshot? {
        val date = prefs.getString(KEY_W_DATE, null) ?: return null
        return WidgetSnapshot(
            date = date,
            dayTotalText = prefs.getString(KEY_W_DAY_TOTAL, "0,00 €") ?: "0,00 €",
            monthLabel = prefs.getString(KEY_W_MONTH_LABEL, "Mois") ?: "Mois",
            monthTotalText = prefs.getString(KEY_W_MONTH_TOTAL, "0,00 €") ?: "0,00 €",
            ordersCount = prefs.getInt(KEY_W_ORDERS_COUNT, 0),
            customersCount = prefs.getInt(KEY_W_CUSTOMERS_COUNT, 0),
            updatedAt = prefs.getString(KEY_W_UPDATED_AT, "") ?: "",
        )
    }

    companion object {
        private const val FILE = "cdj"
        private const val KEY_URL = "base_url"
        private const val KEY_TOKEN = "token"
        private const val KEY_SHOP = "shop_name"
        private const val KEY_THEME = "theme_mode"

        private const val KEY_W_DATE = "widget_date"
        private const val KEY_W_DAY_TOTAL = "widget_day_total"
        private const val KEY_W_MONTH_LABEL = "widget_month_label"
        private const val KEY_W_MONTH_TOTAL = "widget_month_total"
        private const val KEY_W_ORDERS_COUNT = "widget_orders_count"
        private const val KEY_W_CUSTOMERS_COUNT = "widget_customers_count"
        private const val KEY_W_UPDATED_AT = "widget_updated_at"
    }
}
