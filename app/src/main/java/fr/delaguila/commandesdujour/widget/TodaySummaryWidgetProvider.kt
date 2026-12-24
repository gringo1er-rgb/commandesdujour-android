package fr.delaguila.commandesdujour.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import fr.delaguila.commandesdujour.MainActivity
import fr.delaguila.commandesdujour.R
import fr.delaguila.commandesdujour.data.Prefs
import fr.delaguila.commandesdujour.data.PrestaShopApi
import fr.delaguila.commandesdujour.data.WidgetSnapshot
import fr.delaguila.commandesdujour.ui.util.Formatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class TodaySummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        if (appWidgetIds.isEmpty()) return
        val prefs = Prefs(context)
        renderAll(context, appWidgetManager, appWidgetIds, prefs, statusOverride = null)
        if (prefs.isConfigured()) {
            triggerAsyncRefresh(context, appWidgetIds, showLoadingStatus = false)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TodaySummaryWidgetProvider::class.java))
            if (ids.isEmpty()) return
            val prefs = Prefs(context)
            if (!prefs.isConfigured()) {
                renderAll(context, manager, ids, prefs, statusOverride = "Touchez pour configurer")
                return
            }
            renderAll(context, manager, ids, prefs, statusOverride = "Actualisation…")
            triggerAsyncRefresh(context, ids, showLoadingStatus = true)
        }
    }

    private fun triggerAsyncRefresh(
        context: Context,
        appWidgetIds: IntArray,
        showLoadingStatus: Boolean,
    ) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        scope.launch {
            try {
                val prefs = Prefs(appContext)
                val manager = AppWidgetManager.getInstance(appContext)
                if (!prefs.isConfigured()) {
                    renderAll(appContext, manager, appWidgetIds, prefs, statusOverride = null)
                    return@launch
                }

                val api = PrestaShopApi(
                    baseUrlProvider = { prefs.baseUrl },
                    tokenProvider = { prefs.token },
                )
                val today = LocalDate.now()
                val dateStr = Formatters.apiDate(today)

                val ordersDef = async { runCatching { api.getOrders(dateStr) } }
                val customersDef = async { runCatching { api.getCustomers(dateStr) } }
                val pingDef = async {
                    if (prefs.shopName.isBlank()) runCatching { api.ping() } else null
                }

                val ordersRes = ordersDef.await()
                val customersRes = customersDef.await()
                pingDef.await()?.onSuccess { info ->
                    if (info.shopName.isNotBlank()) prefs.shopName = info.shopName
                }

                val orders = ordersRes.getOrNull()
                val customers = customersRes.getOrNull()
                if (orders != null) {
                    val existing = prefs.loadWidgetSnapshot()
                    val customersCount = customers?.count
                        ?: if (existing?.date == dateStr) existing.customersCount else 0
                    val snapshot = WidgetSnapshot(
                        date = dateStr,
                        dayTotalText = Formatters.formatCurrencyMap(orders.paidByCurrency),
                        monthLabel = Formatters.formatMonthLabel(today),
                        monthTotalText = Formatters.formatCurrencyMap(orders.monthPaidByCurrency),
                        ordersCount = orders.count,
                        customersCount = customersCount,
                        updatedAt = currentTimeLabel(),
                    )
                    prefs.saveWidgetSnapshot(snapshot)
                    renderAll(appContext, manager, appWidgetIds, prefs, statusOverride = null)
                } else {
                    val errText = if (showLoadingStatus) "Actualisation impossible" else null
                    renderAll(appContext, manager, appWidgetIds, prefs, statusOverride = errText)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "fr.delaguila.commandesdujour.ACTION_WIDGET_REFRESH"
        private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE)

        fun currentTimeLabel(): String = LocalTime.now().format(TIME_FMT)

        /**
         * Met à jour immédiatement tous les widgets posés sur l'écran d'accueil
         * avec le dernier snapshot enregistré dans Prefs (sans appel réseau supplémentaire).
         */
        fun pushCachedUpdate(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(ComponentName(appContext, TodaySummaryWidgetProvider::class.java))
            if (ids.isEmpty()) return
            renderAll(appContext, manager, ids, Prefs(appContext), statusOverride = null)
        }

        internal fun renderAll(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray,
            prefs: Prefs,
            statusOverride: String?,
        ) {
            val views = buildRemoteViews(context, prefs, statusOverride)
            for (id in appWidgetIds) {
                manager.updateAppWidget(id, views)
            }
        }

        private fun buildRemoteViews(
            context: Context,
            prefs: Prefs,
            statusOverride: String?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_today_summary)

            // Clic sur le corps du widget → ouvre l'application
            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val launchPending = PendingIntent.getActivity(
                context,
                0,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, launchPending)

            // Clic sur le bouton rafraîchir → recharge les données du jour sans ouvrir l'app
            val refreshIntent = Intent(context, TodaySummaryWidgetProvider::class.java).apply {
                action = ACTION_REFRESH
            }
            val refreshPending = PendingIntent.getBroadcast(
                context,
                1,
                refreshIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPending)

            val shopTitle = prefs.shopName.ifBlank { context.getString(R.string.app_name) }
            views.setTextViewText(R.id.widget_shop_name, shopTitle)

            if (!prefs.isConfigured()) {
                views.setTextViewText(R.id.widget_status, statusOverride ?: "Touchez pour configurer")
                views.setTextViewText(R.id.widget_day_total, "—")
                views.setTextViewText(R.id.widget_month_label, "Mois")
                views.setTextViewText(R.id.widget_month_total, "—")
                views.setTextViewText(R.id.widget_orders_count, "—")
                views.setTextViewText(R.id.widget_customers_count, "—")
                return views
            }

            val snapshot = prefs.loadWidgetSnapshot()
            val today = LocalDate.now()
            val todayStr = Formatters.apiDate(today)

            if (snapshot == null) {
                views.setTextViewText(R.id.widget_status, statusOverride ?: "CA payé du jour")
                views.setTextViewText(R.id.widget_day_total, Formatters.formatPrice(0.0))
                views.setTextViewText(R.id.widget_month_label, Formatters.formatMonthLabel(today))
                views.setTextViewText(R.id.widget_month_total, Formatters.formatPrice(0.0))
                views.setTextViewText(R.id.widget_orders_count, "0")
                views.setTextViewText(R.id.widget_customers_count, "0")
            } else {
                val isSameDay = snapshot.date == todayStr
                val statusText = statusOverride ?: when {
                    isSameDay && snapshot.updatedAt.isNotBlank() -> "Aujourd'hui · màj ${snapshot.updatedAt}"
                    snapshot.updatedAt.isNotBlank() -> "${snapshot.date} · màj ${snapshot.updatedAt}"
                    else -> "CA payé du jour"
                }
                views.setTextViewText(R.id.widget_status, statusText)
                views.setTextViewText(R.id.widget_day_total, snapshot.dayTotalText)
                views.setTextViewText(R.id.widget_month_label, snapshot.monthLabel)
                views.setTextViewText(R.id.widget_month_total, snapshot.monthTotalText)
                views.setTextViewText(R.id.widget_orders_count, snapshot.ordersCount.toString())
                views.setTextViewText(R.id.widget_customers_count, snapshot.customersCount.toString())
            }
            return views
        }
    }
}
