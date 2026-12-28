package fr.delaguila.commandesdujour.ui.previews

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import fr.delaguila.commandesdujour.data.CustomerSummary
import fr.delaguila.commandesdujour.data.OrderAddress
import fr.delaguila.commandesdujour.data.OrderCustomer
import fr.delaguila.commandesdujour.data.OrderDetail
import fr.delaguila.commandesdujour.data.OrderHistoryEntry
import fr.delaguila.commandesdujour.data.OrderProduct
import fr.delaguila.commandesdujour.data.OrderStatus
import fr.delaguila.commandesdujour.data.OrderSummary
import fr.delaguila.commandesdujour.data.ThemeMode
import fr.delaguila.commandesdujour.ui.screens.ConfigScreen
import fr.delaguila.commandesdujour.ui.screens.DashboardScreen
import fr.delaguila.commandesdujour.ui.screens.OrderDetailScreen
import fr.delaguila.commandesdujour.ui.theme.CommandesDuJourTheme
import fr.delaguila.commandesdujour.ui.viewmodel.ConfigUiState
import fr.delaguila.commandesdujour.ui.viewmodel.DashboardUiState
import fr.delaguila.commandesdujour.ui.viewmodel.NotificationSettingsUiState
import fr.delaguila.commandesdujour.ui.viewmodel.OrderDetailUiState
import java.time.LocalDate

private val sampleOrders = listOf(
    OrderSummary(
        idOrder = 1042,
        reference = "KQXJMTWNP",
        dateAdd = "2026-12-23 14:22:00",
        payment = "Carte bancaire",
        totalPaid = 149.90,
        totalProducts = 142.00,
        totalShipping = 7.90,
        totalDiscount = 0.0,
        currency = "EUR",
        idState = 2,
        stateName = "Paiement accepté",
        stateColor = "#3498DB",
        idCustomer = 55,
        customerFirstname = "Camille",
        customerLastname = "Laurent",
        customerEmail = "camille.laurent@exemple.fr",
        customerPhone = "",
        customerPhoneMobile = "06 12 34 56 78",
        city = "Lyon",
        postcode = "69002",
        note = "Livraison souhaitée avant vendredi",
    ),
    OrderSummary(
        idOrder = 1041,
        reference = "BTRPLWZXQ",
        dateAdd = "2026-12-23 11:08:00",
        payment = "PayPal",
        totalPaid = 68.50,
        totalProducts = 68.50,
        totalShipping = 0.0,
        totalDiscount = 5.0,
        currency = "EUR",
        idState = 3,
        stateName = "En cours de préparation",
        stateColor = "#FF8C00",
        idCustomer = 54,
        customerFirstname = "Julien",
        customerLastname = "Moreau",
        customerEmail = "j.moreau@exemple.fr",
        customerPhone = "04 72 00 11 22",
        customerPhoneMobile = "",
        city = "Bordeaux",
        postcode = "33000",
        note = "",
    ),
)

private val sampleCustomers = listOf(
    CustomerSummary(
        idCustomer = 55,
        gender = "Mme",
        firstname = "Camille",
        lastname = "Laurent",
        email = "camille.laurent@exemple.fr",
        phone = "",
        phoneMobile = "06 12 34 56 78",
        city = "Lyon",
        postcode = "69002",
        dateAdd = "2026-12-23 14:15:00",
        newsletter = true,
        nbOrders = 2,
        totalSpent = 249.80,
    ),
)

@Preview(name = "Dashboard Light", showSystemUi = true)
@Preview(name = "Dashboard Dark", showSystemUi = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun DashboardPreview() {
    CommandesDuJourTheme {
        DashboardScreen(
            state = DashboardUiState(
                shopName = "Ma Boutique",
                selectedDate = LocalDate.of(2026, 12, 23),
                isLoading = false,
                orders = sampleOrders,
                customers = sampleCustomers,
                paidByCurrency = mapOf("EUR" to 218.40),
                monthPaidByCurrency = mapOf("EUR" to 12480.90),
            ),
            onSelectDate = {},
            onShiftDate = {},
            onRefresh = {},
            onSelectStatusFilter = {},
            onOpenOrder = {},
            onOpenSearch = {},
            onOpenSettings = {},
        )
    }
}

@Preview(name = "Order Detail Light", showSystemUi = true)
@Preview(name = "Order Detail Dark", showSystemUi = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun OrderDetailPreview() {
    CommandesDuJourTheme {
        OrderDetailScreen(
            state = OrderDetailUiState(
                orderId = 1042,
                isLoading = false,
                statuses = listOf(
                    OrderStatus(2, "Paiement accepté", "#3498DB", true),
                    OrderStatus(3, "En cours de préparation", "#FF8C00", true),
                    OrderStatus(4, "Expédié", "#10B981", true),
                ),
                detail = OrderDetail(
                    idOrder = 1042,
                    reference = "KQXJMTWNP",
                    dateAdd = "2026-12-23 14:22:00",
                    payment = "Carte bancaire",
                    currentState = 2,
                    stateName = "Paiement accepté",
                    totalPaid = 149.90,
                    totalProducts = 142.00,
                    totalShipping = 7.90,
                    totalDiscount = 0.0,
                    currency = "EUR",
                    note = "Livraison souhaitée avant vendredi",
                    carrier = "Colissimo Domicile",
                    hasInvoice = true,
                    invoiceNumber = "#FA000142",
                    invoiceDate = "2026-12-23 14:23:10",
                    customer = OrderCustomer(
                        idCustomer = 55,
                        firstname = "Camille",
                        lastname = "Laurent",
                        email = "camille.laurent@exemple.fr",
                        phone = "",
                        phoneMobile = "06 12 34 56 78",
                    ),
                    deliveryAddress = OrderAddress(
                        alias = "Maison",
                        firstname = "Camille",
                        lastname = "Laurent",
                        company = "",
                        address1 = "18 Rue de la République",
                        address2 = "Bâtiment B",
                        postcode = "69002",
                        city = "Lyon",
                        country = "France",
                        phone = "",
                        phoneMobile = "06 12 34 56 78",
                    ),
                    invoiceAddress = null,
                    products = listOf(
                        OrderProduct(1, 10, "Coffret Dégustation Artisanal", "COF-ART-01", 2, 55.0, 110.0),
                        OrderProduct(2, 11, "Huile d'Olive Extra Vierge 50cl", "HUI-50", 1, 32.0, 32.0),
                    ),
                    history = listOf(
                        OrderHistoryEntry("2026-12-23 14:22:00", "En attente de paiement", "#94A3B8"),
                        OrderHistoryEntry("2026-12-23 14:23:10", "Paiement accepté", "#3498DB"),
                    ),
                ),
            ),
            onBack = {},
            onReload = {},
            onUpdateStatus = { _, _ -> },
            onDownloadInvoice = {},
            onConsumeInvoiceAction = {},
            onClearFeedback = {},
        )
    }
}

@Preview(name = "Config Dark", showSystemUi = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ConfigPreview() {
    CommandesDuJourTheme(themeMode = ThemeMode.DARK) {
        ConfigScreen(
            state = ConfigUiState(url = "https://ma-boutique.fr", token = "cdj-1234567890"),
            themeMode = ThemeMode.DARK,
            notificationSettings = NotificationSettingsUiState(
                enabled = true,
                intervalMinutes = 15,
                quietHoursEnabled = true,
            ),
            canGoBack = true,
            onUrlChange = {},
            onTokenChange = {},
            onOpenQrScanner = {},
            onTestConnection = {},
            onSave = { null },
            onThemeModeChange = {},
            onNotificationsEnabledChange = {},
            onNotificationIntervalChange = {},
            onQuietHoursEnabledChange = {},
            onSendTestNotification = { true },
            onBack = {},
        )
    }
}
