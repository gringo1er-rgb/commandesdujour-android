package fr.delaguila.commandesdujour.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import fr.delaguila.commandesdujour.MainActivity
import fr.delaguila.commandesdujour.R
import fr.delaguila.commandesdujour.data.OrderSummary

object OrderNotificationManager {
    const val CHANNEL_ID = "new_orders"
    const val EXTRA_OPEN_ORDER_ID = "fr.delaguila.commandesdujour.EXTRA_OPEN_ORDER_ID"
    const val EXTRA_FROM_NOTIFICATION = "fr.delaguila.commandesdujour.EXTRA_FROM_NOTIFICATION"

    private const val NOTIFICATION_ID_ORDERS = 2301
    private const val NOTIFICATION_ID_TEST = 2302

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            "Nouvelles commandes",
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = "Alertes lorsqu'une nouvelle commande est reçue sur votre boutique PrestaShop."
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun showNewOrdersNotification(
        context: Context,
        newOrders: List<OrderSummary>,
        shopName: String,
    ): Boolean {
        val content = OrderNotificationLogic.buildNotificationContent(newOrders) ?: return false
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_FROM_NOTIFICATION, true)
            if (content.targetOrderId != null) {
                putExtra(EXTRA_OPEN_ORDER_ID, content.targetOrderId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_ORDERS,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_orders)
            .setContentTitle(content.title)
            .setContentText(content.summaryText)
            .setSubText(shopName.ifBlank { null })
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        if (content.inboxLines.size > 1) {
            val inbox = NotificationCompat.InboxStyle()
                .setBigContentTitle(content.title)
            content.inboxLines.forEach { inbox.addLine(it) }
            if (newOrders.size > content.inboxLines.size) {
                inbox.setSummaryText("+${newOrders.size - content.inboxLines.size} autre(s)")
            }
            builder.setStyle(inbox)
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(content.summaryText))
        }

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_ORDERS, builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun showTestNotification(context: Context, shopName: String): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_FROM_NOTIFICATION, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID_TEST,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_orders)
            .setContentTitle("Notifications actives")
            .setContentText("Vous serez averti dès l'arrivée d'une nouvelle commande.")
            .setSubText(shopName.ifBlank { null })
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_TEST, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
