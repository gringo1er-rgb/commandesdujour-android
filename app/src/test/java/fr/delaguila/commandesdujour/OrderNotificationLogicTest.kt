package fr.delaguila.commandesdujour

import fr.delaguila.commandesdujour.data.OrderSummary
import fr.delaguila.commandesdujour.notifications.OrderNotificationLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderNotificationLogicTest {

    private fun fakeOrder(
        id: Int,
        total: Double = 50.0,
        currency: String = "EUR",
        firstname: String = "Camille",
        lastname: String = "Laurent",
        stateName: String = "Paiement accepté",
        reference: String = "REF$id",
    ) = OrderSummary(
        idOrder = id,
        reference = reference,
        dateAdd = "2026-12-24 14:00:00",
        payment = "Carte bancaire",
        totalPaid = total,
        totalProducts = total,
        totalShipping = 0.0,
        totalDiscount = 0.0,
        currency = currency,
        idState = 2,
        stateName = stateName,
        stateColor = "#3498DB",
        idCustomer = id,
        customerFirstname = firstname,
        customerLastname = lastname,
        customerEmail = "client@example.com",
        customerPhone = "",
        customerPhoneMobile = "",
        city = "Lyon",
        postcode = "69000",
        note = "",
    )

    @Test
    fun firstRunInitializesBaselineWithoutSpammingExistingOrders() {
        val orders = listOf(fakeOrder(101), fakeOrder(105), fakeOrder(102))
        val res = OrderNotificationLogic.detectNewOrders(orders, lastSeenOrderId = -1)

        assertTrue(res.wasBaselineInit)
        assertTrue(res.newOrders.isEmpty())
        assertEquals(105, res.nextLastSeenOrderId)
    }

    @Test
    fun firstRunWithZeroOrdersSetsCursorToZeroSoFirstOrderNotifies() {
        val init = OrderNotificationLogic.detectNewOrders(emptyList(), lastSeenOrderId = -1)
        assertTrue(init.wasBaselineInit)
        assertEquals(0, init.nextLastSeenOrderId)

        val next = OrderNotificationLogic.detectNewOrders(listOf(fakeOrder(1)), init.nextLastSeenOrderId)
        assertFalse(next.wasBaselineInit)
        assertEquals(listOf(1), next.newOrders.map { it.idOrder })
        assertEquals(1, next.nextLastSeenOrderId)
    }

    @Test
    fun detectsOnlyOrdersStrictlyGreaterThanCursorSortedAscending() {
        val orders = listOf(fakeOrder(108), fakeOrder(105), fakeOrder(106), fakeOrder(104))
        val res = OrderNotificationLogic.detectNewOrders(orders, lastSeenOrderId = 105)

        assertFalse(res.wasBaselineInit)
        assertEquals(listOf(106, 108), res.newOrders.map { it.idOrder })
        assertEquals(108, res.nextLastSeenOrderId)
    }

    @Test
    fun noNewOrdersKeepsCursorUnchangedEvenWhenListIsEmpty() {
        val res = OrderNotificationLogic.detectNewOrders(emptyList(), lastSeenOrderId = 250)
        assertFalse(res.wasBaselineInit)
        assertTrue(res.newOrders.isEmpty())
        assertEquals(250, res.nextLastSeenOrderId)
    }

    @Test
    fun quietHoursOvernightRange22To8() {
        assertFalse(OrderNotificationLogic.isQuietHour(8))
        assertFalse(OrderNotificationLogic.isQuietHour(14))
        assertFalse(OrderNotificationLogic.isQuietHour(21))
        assertTrue(OrderNotificationLogic.isQuietHour(22))
        assertTrue(OrderNotificationLogic.isQuietHour(23))
        assertTrue(OrderNotificationLogic.isQuietHour(0))
        assertTrue(OrderNotificationLogic.isQuietHour(7))
    }

    @Test
    fun buildsSingleOrderNotificationTargetingOrderDetail() {
        val content = OrderNotificationLogic.buildNotificationContent(
            listOf(fakeOrder(id = 1042, total = 149.90, firstname = "Camille", lastname = "Laurent")),
        )
        assertNotNull(content)
        content!!
        assertEquals(1042, content.targetOrderId)
        assertTrue(content.title.contains("Nouvelle commande"))
        assertTrue(content.title.contains("149,90"))
        assertTrue(content.summaryText.contains("Camille Laurent"))
        assertTrue(content.summaryText.contains("#1042"))
    }

    @Test
    fun buildsMultipleOrdersNotificationWithInboxLines() {
        val orders = listOf(
            fakeOrder(id = 1041, total = 50.0, firstname = "Alice", lastname = "Martin"),
            fakeOrder(id = 1042, total = 75.5, firstname = "Bob", lastname = "Durand"),
            fakeOrder(id = 1043, total = 24.5, firstname = "Chloé", lastname = "Petit"),
        )
        val content = OrderNotificationLogic.buildNotificationContent(orders)
        assertNotNull(content)
        content!!
        assertNull(content.targetOrderId)
        assertTrue(content.title.startsWith("3 nouvelles commandes"))
        assertTrue(content.title.contains("150,00"))
        assertEquals(3, content.inboxLines.size)
        assertTrue(content.inboxLines.first().startsWith("#1043"))
        assertTrue(content.summaryText.contains("Chloé Petit"))
        assertTrue(content.summaryText.contains("et 1 autre"))
    }

    @Test
    fun returnsNullNotificationContentForEmptyList() {
        assertNull(OrderNotificationLogic.buildNotificationContent(emptyList()))
    }
}
