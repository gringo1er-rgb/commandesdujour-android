package fr.delaguila.commandesdujour.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import fr.delaguila.commandesdujour.data.Prefs
import fr.delaguila.commandesdujour.data.PrestaShopApi
import fr.delaguila.commandesdujour.data.WidgetSnapshot
import fr.delaguila.commandesdujour.ui.util.Formatters
import fr.delaguila.commandesdujour.widget.TodaySummaryWidgetProvider
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.LocalTime

class NewOrdersCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = Prefs(applicationContext)
        if (!prefs.isConfigured() || !prefs.notificationsEnabled) {
            return Result.success()
        }

        // En heures silencieuses (22h -> 08h), on diffère le contrôle sans avancer le curseur
        // pour délivrer les commandes nocturnes dès 08h.
        if (prefs.quietHoursEnabled && OrderNotificationLogic.isQuietHour(LocalTime.now().hour)) {
            return Result.success()
        }

        val api = PrestaShopApi(
            baseUrlProvider = { prefs.baseUrl },
            tokenProvider = { prefs.token },
        )

        val today = LocalDate.now()
        val dateStr = Formatters.apiDate(today)

        val (ordersRes, customersRes) = coroutineScope {
            val ordersDef = async { runCatching { api.getOrders(dateStr) } }
            val customersDef = async { runCatching { api.getCustomers(dateStr) } }
            ordersDef.await() to customersDef.await()
        }

        val orders = ordersRes.getOrNull() ?: return if (runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.success()
        }

        // Met aussi à jour le widget d'écran d'accueil avec les dernières données du jour
        val existingWidget = prefs.loadWidgetSnapshot()
        val customersCount = customersRes.getOrNull()?.count
            ?: if (existingWidget?.date == dateStr) existingWidget.customersCount else 0
        prefs.saveWidgetSnapshot(
            WidgetSnapshot(
                date = dateStr,
                dayTotalText = Formatters.formatCurrencyMap(orders.paidByCurrency),
                monthLabel = Formatters.formatMonthLabel(today),
                monthTotalText = Formatters.formatCurrencyMap(orders.monthPaidByCurrency),
                ordersCount = orders.count,
                customersCount = customersCount,
                updatedAt = TodaySummaryWidgetProvider.currentTimeLabel(),
            ),
        )
        TodaySummaryWidgetProvider.pushCachedUpdate(applicationContext)

        val detection = OrderNotificationLogic.detectNewOrders(
            orders = orders.orders,
            lastSeenOrderId = prefs.lastNotifiedOrderId,
        )
        prefs.lastNotifiedOrderId = detection.nextLastSeenOrderId

        if (detection.newOrders.isNotEmpty()) {
            OrderNotificationManager.showNewOrdersNotification(
                context = applicationContext,
                newOrders = detection.newOrders,
                shopName = prefs.shopName,
            )
        }

        return Result.success()
    }
}
