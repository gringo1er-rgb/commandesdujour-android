package fr.delaguila.commandesdujour.notifications

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import fr.delaguila.commandesdujour.data.Prefs
import java.util.concurrent.TimeUnit

object OrderNotificationScheduler {
    const val UNIQUE_WORK_NAME = "cdj_new_orders_poll"

    val AVAILABLE_INTERVALS_MINUTES = listOf(15, 30, 60)

    fun sync(context: Context) {
        val appContext = context.applicationContext
        val prefs = Prefs(appContext)
        val workManager = WorkManager.getInstance(appContext)

        if (!prefs.isConfigured() || !prefs.notificationsEnabled) {
            workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }

        val intervalMinutes = prefs.notificationIntervalMinutes.toLong().coerceAtLeast(15L)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<NewOrdersCheckWorker>(
            intervalMinutes,
            TimeUnit.MINUTES,
        )
            .setConstraints(constraints)
            .build()

        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }
}
