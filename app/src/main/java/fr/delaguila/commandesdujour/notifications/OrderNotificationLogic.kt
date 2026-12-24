package fr.delaguila.commandesdujour.notifications

import fr.delaguila.commandesdujour.data.OrderSummary
import fr.delaguila.commandesdujour.ui.util.Formatters

data class NewOrdersDetection(
    val newOrders: List<OrderSummary>,
    val nextLastSeenOrderId: Int,
    val wasBaselineInit: Boolean,
)

data class NotificationContent(
    val title: String,
    val summaryText: String,
    val inboxLines: List<String>,
    val targetOrderId: Int?,
)

/**
 * Logique métier pure (sans dépendance Android) pour la détection des nouvelles commandes,
 * les heures silencieuses et le formatage des notifications.
 */
object OrderNotificationLogic {
    const val QUIET_START_HOUR = 22
    const val QUIET_END_HOUR = 8

    /**
     * Compare la liste des commandes du jour avec le dernier id_order déjà connu.
     *
     * - Si [lastSeenOrderId] < 0 (premier passage après activation), aucune notification
     *   n'est émise afin d'éviter d'alerter sur les commandes déjà présentes : on mémorise
     *   simplement l'id maximal actuel (ou 0 si aucune commande aujourd'hui).
     * - Sinon, toutes les commandes avec `idOrder > lastSeenOrderId` sont remontées
     *   par ordre chronologique croissant.
     */
    fun detectNewOrders(
        orders: List<OrderSummary>,
        lastSeenOrderId: Int,
    ): NewOrdersDetection {
        val currentMaxId = orders.maxOfOrNull { it.idOrder } ?: 0
        if (lastSeenOrderId < 0) {
            return NewOrdersDetection(
                newOrders = emptyList(),
                nextLastSeenOrderId = currentMaxId,
                wasBaselineInit = true,
            )
        }

        val fresh = orders
            .filter { it.idOrder > lastSeenOrderId }
            .sortedBy { it.idOrder }
        val nextCursor = maxOf(lastSeenOrderId, currentMaxId)
        return NewOrdersDetection(
            newOrders = fresh,
            nextLastSeenOrderId = nextCursor,
            wasBaselineInit = false,
        )
    }

    /**
     * Retourne true si l'heure courante (0..23) est dans la plage silencieuse [startHour, endHour).
     * Gère les plages à cheval sur minuit (ex. 22h -> 08h).
     */
    fun isQuietHour(
        hour: Int,
        startHour: Int = QUIET_START_HOUR,
        endHour: Int = QUIET_END_HOUR,
    ): Boolean {
        val h = hour.coerceIn(0, 23)
        return if (startHour > endHour) {
            h >= startHour || h < endHour
        } else {
            h in startHour until endHour
        }
    }

    /**
     * Construit le titre, le corps et les lignes dépliées pour une ou plusieurs nouvelles commandes.
     */
    fun buildNotificationContent(newOrders: List<OrderSummary>): NotificationContent? {
        if (newOrders.isEmpty()) return null

        if (newOrders.size == 1) {
            val order = newOrders.first()
            val amount = Formatters.formatPrice(order.totalPaid, order.currency)
            val title = "Nouvelle commande · $amount"
            val parts = buildList {
                add(order.customerFullName)
                add("#${order.idOrder}")
                if (order.stateName.isNotBlank()) add(order.stateName)
            }
            val summary = parts.joinToString(" · ")
            val detailLines = buildList {
                add("${order.customerFullName} — ${order.displayRef}")
                val statusAndPayment = listOf(order.stateName, order.payment)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (statusAndPayment.isNotBlank()) add(statusAndPayment)
            }
            return NotificationContent(
                title = title,
                summaryText = summary,
                inboxLines = detailLines,
                targetOrderId = order.idOrder,
            )
        }

        val totalsByCurrency = linkedMapOf<String, Double>()
        for (order in newOrders) {
            val iso = order.currency.ifBlank { "EUR" }
            totalsByCurrency[iso] = (totalsByCurrency[iso] ?: 0.0) + order.totalPaid
        }
        val totalText = Formatters.formatCurrencyMap(totalsByCurrency)
        val title = "${newOrders.size} nouvelles commandes · $totalText"

        val newestFirst = newOrders.sortedByDescending { it.idOrder }
        val names = newestFirst.map { it.customerFullName }
        val summary = when (names.size) {
            2 -> "${names[0]} et ${names[1]}"
            else -> "${names[0]}, ${names[1]} et ${names.size - 2} autre${if (names.size - 2 > 1) "s" else ""}"
        }

        val lines = newestFirst.take(5).map { order ->
            val amount = Formatters.formatPrice(order.totalPaid, order.currency)
            "#${order.idOrder} · ${order.customerFullName} · $amount"
        }

        return NotificationContent(
            title = title,
            summaryText = summary,
            inboxLines = lines,
            targetOrderId = null,
        )
    }
}
