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

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_ENABLED, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NOTIF_ENABLED, value).apply()
        }

    var notificationIntervalMinutes: Int
        get() = prefs.getInt(KEY_NOTIF_INTERVAL, DEFAULT_NOTIF_INTERVAL_MINUTES)
            .coerceIn(15, 180)
        set(value) {
            prefs.edit().putInt(KEY_NOTIF_INTERVAL, value.coerceIn(15, 180)).apply()
        }

    var quietHoursEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIF_QUIET_HOURS, false)
        set(value) {
            prefs.edit().putBoolean(KEY_NOTIF_QUIET_HOURS, value).apply()
        }

    var lastNotifiedOrderId: Int
        get() = prefs.getInt(KEY_NOTIF_LAST_ORDER_ID, UNINITIALIZED_ORDER_ID)
        set(value) {
            prefs.edit().putInt(KEY_NOTIF_LAST_ORDER_ID, value).apply()
        }

    fun resetNotificationCursor() {
        prefs.edit().putInt(KEY_NOTIF_LAST_ORDER_ID, UNINITIALIZED_ORDER_ID).apply()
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

        private const val KEY_NOTIF_ENABLED = "notif_enabled"
        private const val KEY_NOTIF_INTERVAL = "notif_interval_minutes"
        private const val KEY_NOTIF_QUIET_HOURS = "notif_quiet_hours"
        private const val KEY_NOTIF_LAST_ORDER_ID = "notif_last_order_id"

        const val DEFAULT_NOTIF_INTERVAL_MINUTES = 15
        const val UNINITIALIZED_ORDER_ID = -1
    }
}
