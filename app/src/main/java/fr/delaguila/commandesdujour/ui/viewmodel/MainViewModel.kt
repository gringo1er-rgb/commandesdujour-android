package fr.delaguila.commandesdujour.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import fr.delaguila.commandesdujour.data.CustomerSummary
import fr.delaguila.commandesdujour.data.OrderDetail
import fr.delaguila.commandesdujour.data.OrderStatus
import fr.delaguila.commandesdujour.data.OrderSummary
import fr.delaguila.commandesdujour.data.Prefs
import fr.delaguila.commandesdujour.data.PrestaShopApi
import fr.delaguila.commandesdujour.data.SearchResults
import fr.delaguila.commandesdujour.data.ShopInfo
import fr.delaguila.commandesdujour.data.ThemeMode
import fr.delaguila.commandesdujour.data.WidgetSnapshot
import fr.delaguila.commandesdujour.notifications.OrderNotificationManager
import fr.delaguila.commandesdujour.notifications.OrderNotificationScheduler
import fr.delaguila.commandesdujour.ui.util.Formatters
import fr.delaguila.commandesdujour.ui.util.InvoiceFileHelper
import fr.delaguila.commandesdujour.widget.TodaySummaryWidgetProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

sealed interface ScreenRoute {
    data class Config(val canGoBack: Boolean) : ScreenRoute
    data object QrScanner : ScreenRoute
    data object Dashboard : ScreenRoute
    data class OrderDetail(val orderId: Int) : ScreenRoute
    data object Search : ScreenRoute
}

data class DashboardUiState(
    val shopName: String = "",
    val selectedDate: LocalDate = LocalDate.now(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val orders: List<OrderSummary> = emptyList(),
    val ordersError: String? = null,
    val customers: List<CustomerSummary> = emptyList(),
    val customersError: String? = null,
    val paidByCurrency: Map<String, Double> = emptyMap(),
    val monthPaidByCurrency: Map<String, Double> = emptyMap(),
    val selectedStatusFilter: Int? = null,
) {
    val filteredOrders: List<OrderSummary>
        get() = if (selectedStatusFilter == null) {
            orders
        } else {
            orders.filter { it.idState == selectedStatusFilter }
        }
}

data class InvoiceReadyEvent(
    val uri: Uri,
    val filename: String,
    val shareOnly: Boolean,
)

data class OrderDetailUiState(
    val orderId: Int = 0,
    val isLoading: Boolean = true,
    val detail: OrderDetail? = null,
    val error: String? = null,
    val statuses: List<OrderStatus> = emptyList(),
    val isUpdatingStatus: Boolean = false,
    val isDownloadingInvoice: Boolean = false,
    val pendingInvoiceAction: InvoiceReadyEvent? = null,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
)

data class SearchUiState(
    val query: String = "",
    val isSearching: Boolean = false,
    val results: SearchResults? = null,
    val error: String? = null,
)

sealed interface ConnectionTestState {
    data object Idle : ConnectionTestState
    data object Testing : ConnectionTestState
    data class Success(val shopInfo: ShopInfo, val statusCount: Int) : ConnectionTestState
    data class Failure(val message: String, val shopReachable: Boolean = false) : ConnectionTestState
}

data class ConfigUiState(
    val url: String = "",
    val token: String = "",
    val testState: ConnectionTestState = ConnectionTestState.Idle,
)

data class NotificationSettingsUiState(
    val enabled: Boolean = false,
    val intervalMinutes: Int = Prefs.DEFAULT_NOTIF_INTERVAL_MINUTES,
    val quietHoursEnabled: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = Prefs(application)
    private val api = PrestaShopApi(
        baseUrlProvider = { prefs.baseUrl },
        tokenProvider = { prefs.token },
    )

    private val _themeMode = MutableStateFlow(prefs.themeMode)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _backStack = MutableStateFlow<List<ScreenRoute>>(
        if (prefs.isConfigured()) listOf(ScreenRoute.Dashboard) else listOf(ScreenRoute.Config(canGoBack = false))
    )
    val backStack: StateFlow<List<ScreenRoute>> = _backStack.asStateFlow()

    private val _dashboard = MutableStateFlow(
        DashboardUiState(shopName = prefs.shopName)
    )
    val dashboard: StateFlow<DashboardUiState> = _dashboard.asStateFlow()

    private val _orderDetail = MutableStateFlow(OrderDetailUiState())
    val orderDetail: StateFlow<OrderDetailUiState> = _orderDetail.asStateFlow()

    private val _search = MutableStateFlow(SearchUiState())
    val search: StateFlow<SearchUiState> = _search.asStateFlow()

    private val _config = MutableStateFlow(
        ConfigUiState(url = prefs.baseUrl, token = prefs.token)
    )
    val config: StateFlow<ConfigUiState> = _config.asStateFlow()

    private val _notificationSettings = MutableStateFlow(
        NotificationSettingsUiState(
            enabled = prefs.notificationsEnabled,
            intervalMinutes = prefs.notificationIntervalMinutes,
            quietHoursEnabled = prefs.quietHoursEnabled,
        )
    )
    val notificationSettings: StateFlow<NotificationSettingsUiState> = _notificationSettings.asStateFlow()

    private var dashboardJob: Job? = null
    private var detailJob: Job? = null
    private var searchJob: Job? = null
    private var cachedStatuses: List<OrderStatus> = emptyList()

    init {
        OrderNotificationScheduler.sync(application)
        if (prefs.isConfigured()) {
            loadDashboard(isRefresh = false)
            refreshShopNameQuietly()
        }
    }

    // -------------------------------------------------------------------------
    // Navigation
    // -------------------------------------------------------------------------

    fun openOrderDetail(orderId: Int) {
        _backStack.update { it + ScreenRoute.OrderDetail(orderId) }
        loadOrderDetail(orderId)
    }

    fun openSearch() {
        _search.value = SearchUiState()
        _backStack.update { it + ScreenRoute.Search }
    }

    fun openSettings() {
        _config.value = ConfigUiState(
            url = prefs.baseUrl,
            token = prefs.token,
            testState = ConnectionTestState.Idle,
        )
        _backStack.update { it + ScreenRoute.Config(canGoBack = true) }
    }

    fun openQrScanner() {
        _backStack.update { it + ScreenRoute.QrScanner }
    }

    fun applyScannedQr(url: String, token: String) {
        _config.update {
            it.copy(
                url = url,
                token = token,
                testState = ConnectionTestState.Idle,
            )
        }
        navigateBack()
        testConnection()
    }

    fun navigateBack(): Boolean {
        val current = _backStack.value
        if (current.size <= 1) return false
        _backStack.value = current.dropLast(1)
        return true
    }

    fun openOrderFromNotification(orderId: Int) {
        if (!prefs.isConfigured() || orderId <= 0) return
        _backStack.value = listOf(ScreenRoute.Dashboard, ScreenRoute.OrderDetail(orderId))
        _dashboard.update {
            it.copy(
                selectedDate = LocalDate.now(),
                selectedStatusFilter = null,
            )
        }
        loadDashboard(isRefresh = true)
        loadOrderDetail(orderId)
    }

    fun openTodayFromNotification() {
        if (!prefs.isConfigured()) return
        _backStack.value = listOf(ScreenRoute.Dashboard)
        _dashboard.update {
            it.copy(
                selectedDate = LocalDate.now(),
                selectedStatusFilter = null,
            )
        }
        loadDashboard(isRefresh = true)
    }

    // -------------------------------------------------------------------------
    // Notifications
    // -------------------------------------------------------------------------

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.notificationsEnabled = enabled
        if (enabled) {
            val dash = _dashboard.value
            if (dash.selectedDate == LocalDate.now() && !dash.isLoading && dash.ordersError == null) {
                val maxId = dash.orders.maxOfOrNull { it.idOrder } ?: 0
                if (prefs.lastNotifiedOrderId < maxId) {
                    prefs.lastNotifiedOrderId = maxId
                }
            }
        }
        _notificationSettings.update { it.copy(enabled = enabled) }
        OrderNotificationScheduler.sync(getApplication())
    }

    fun setNotificationInterval(minutes: Int) {
        prefs.notificationIntervalMinutes = minutes
        _notificationSettings.update { it.copy(intervalMinutes = prefs.notificationIntervalMinutes) }
        OrderNotificationScheduler.sync(getApplication())
    }

    fun setQuietHoursEnabled(enabled: Boolean) {
        prefs.quietHoursEnabled = enabled
        _notificationSettings.update { it.copy(quietHoursEnabled = enabled) }
    }

    fun sendTestNotification(): Boolean {
        return OrderNotificationManager.showTestNotification(getApplication(), prefs.shopName)
    }

    // -------------------------------------------------------------------------
    // Theme
    // -------------------------------------------------------------------------

    fun setThemeMode(mode: ThemeMode) {
        prefs.themeMode = mode
        _themeMode.value = mode
    }

    // -------------------------------------------------------------------------
    // Dashboard
    // -------------------------------------------------------------------------

    fun selectDate(date: LocalDate) {
        if (date == _dashboard.value.selectedDate) return
        _dashboard.update {
            it.copy(
                selectedDate = date,
                selectedStatusFilter = null,
            )
        }
        loadDashboard(isRefresh = false)
    }

    fun shiftDate(days: Long) {
        selectDate(_dashboard.value.selectedDate.plusDays(days))
    }

    fun selectStatusFilter(statusId: Int?) {
        _dashboard.update {
            it.copy(selectedStatusFilter = if (it.selectedStatusFilter == statusId) null else statusId)
        }
    }

    fun refreshDashboard() {
        loadDashboard(isRefresh = true)
    }

    private fun loadDashboard(isRefresh: Boolean) {
        dashboardJob?.cancel()
        val dateStr = Formatters.apiDate(_dashboard.value.selectedDate)
        _dashboard.update {
            it.copy(
                isLoading = !isRefresh && it.orders.isEmpty() && it.customers.isEmpty(),
                isRefreshing = isRefresh,
                ordersError = null,
                customersError = null,
            )
        }
        dashboardJob = viewModelScope.launch {
            val ordersDeferred = async { runCatching { api.getOrders(dateStr) } }
            val customersDeferred = async { runCatching { api.getCustomers(dateStr) } }

            val ordersRes = ordersDeferred.await()
            val customersRes = customersDeferred.await()

            _dashboard.update { current ->
                var next = current.copy(
                    isLoading = false,
                    isRefreshing = false,
                    shopName = prefs.shopName,
                )
                ordersRes.fold(
                    onSuccess = { data ->
                        val filterStillExists = current.selectedStatusFilter != null &&
                            data.orders.any { it.idState == current.selectedStatusFilter }
                        next = next.copy(
                            orders = data.orders,
                            paidByCurrency = data.paidByCurrency,
                            monthPaidByCurrency = data.monthPaidByCurrency,
                            ordersError = null,
                            selectedStatusFilter = if (filterStillExists) current.selectedStatusFilter else null,
                        )
                    },
                    onFailure = { err ->
                        next = next.copy(ordersError = err.message ?: "Impossible de charger les commandes.")
                    },
                )
                customersRes.fold(
                    onSuccess = { data ->
                        next = next.copy(
                            customers = data.customers,
                            customersError = null,
                        )
                    },
                    onFailure = { err ->
                        next = next.copy(customersError = err.message ?: "Impossible de charger les clients.")
                    },
                )
                next
            }

            // Synchronise immédiatement le widget d'écran d'accueil lorsqu'on consulte aujourd'hui
            if (_dashboard.value.selectedDate == LocalDate.now()) {
                val orders = ordersRes.getOrNull()
                if (orders != null) {
                    val customersCount = customersRes.getOrNull()?.count
                        ?: _dashboard.value.customers.size
                    val today = LocalDate.now()
                    prefs.saveWidgetSnapshot(
                        WidgetSnapshot(
                            date = Formatters.apiDate(today),
                            dayTotalText = Formatters.formatCurrencyMap(orders.paidByCurrency),
                            monthLabel = Formatters.formatMonthLabel(today),
                            monthTotalText = Formatters.formatCurrencyMap(orders.monthPaidByCurrency),
                            ordersCount = orders.count,
                            customersCount = customersCount,
                            updatedAt = TodaySummaryWidgetProvider.currentTimeLabel(),
                        )
                    )
                    TodaySummaryWidgetProvider.pushCachedUpdate(getApplication())

                    // Avance le curseur de notification pour les commandes déjà consultées dans l'app
                    if (prefs.notificationsEnabled) {
                        val maxOrderId = orders.orders.maxOfOrNull { it.idOrder } ?: 0
                        if (prefs.lastNotifiedOrderId < maxOrderId) {
                            prefs.lastNotifiedOrderId = maxOrderId
                        }
                    }
                }
            }
        }
    }

    private fun refreshShopNameQuietly() {
        viewModelScope.launch {
            runCatching { api.ping() }.onSuccess { info ->
                if (info.shopName.isNotBlank()) {
                    prefs.shopName = info.shopName
                    _dashboard.update { it.copy(shopName = info.shopName) }
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Order Detail
    // -------------------------------------------------------------------------

    fun reloadOrderDetail() {
        val id = _orderDetail.value.orderId
        if (id > 0) loadOrderDetail(id)
    }

    private fun loadOrderDetail(orderId: Int) {
        detailJob?.cancel()
        _orderDetail.value = OrderDetailUiState(
            orderId = orderId,
            isLoading = true,
            statuses = cachedStatuses,
        )
        detailJob = viewModelScope.launch {
            val detailDeferred = async { runCatching { api.getOrderDetail(orderId) } }
            val statusesDeferred = async {
                if (cachedStatuses.isNotEmpty()) Result.success(cachedStatuses)
                else runCatching { api.getStatuses() }
            }

            val detailRes = detailDeferred.await()
            val statusesRes = statusesDeferred.await()

            statusesRes.onSuccess { list -> cachedStatuses = list }

            _orderDetail.update { current ->
                detailRes.fold(
                    onSuccess = { detail ->
                        current.copy(
                            isLoading = false,
                            detail = detail,
                            error = null,
                            statuses = cachedStatuses,
                        )
                    },
                    onFailure = { err ->
                        current.copy(
                            isLoading = false,
                            error = err.message ?: "Impossible de charger la commande.",
                            statuses = cachedStatuses,
                        )
                    },
                )
            }
        }
    }

    fun updateOrderStatus(idOrderState: Int, sendEmail: Boolean) {
        val idOrder = _orderDetail.value.orderId
        if (idOrder <= 0 || _orderDetail.value.isUpdatingStatus) return

        _orderDetail.update {
            it.copy(isUpdatingStatus = true, feedbackMessage = null)
        }
        viewModelScope.launch {
            runCatching { api.setOrderStatus(idOrder, idOrderState, sendEmail) }.fold(
                onSuccess = { newStateName ->
                    val freshDetail = runCatching { api.getOrderDetail(idOrder) }.getOrNull()
                    _orderDetail.update {
                        it.copy(
                            isUpdatingStatus = false,
                            detail = freshDetail ?: it.detail,
                            feedbackMessage = "Statut mis à jour : $newStateName",
                            feedbackIsError = false,
                        )
                    }
                    // Rafraîchit aussi le dashboard en arrière-plan (totaux TTC et badges)
                    loadDashboard(isRefresh = true)
                },
                onFailure = { err ->
                    _orderDetail.update {
                        it.copy(
                            isUpdatingStatus = false,
                            feedbackMessage = err.message ?: "Échec du changement de statut.",
                            feedbackIsError = true,
                        )
                    }
                },
            )
        }
    }

    fun clearDetailFeedback() {
        _orderDetail.update { it.copy(feedbackMessage = null) }
    }

    fun downloadInvoice(shareOnly: Boolean = false) {
        val idOrder = _orderDetail.value.orderId
        if (idOrder <= 0 || _orderDetail.value.isDownloadingInvoice) return

        _orderDetail.update {
            it.copy(isDownloadingInvoice = true, feedbackMessage = null)
        }
        viewModelScope.launch {
            runCatching {
                val downloaded = api.downloadInvoice(idOrder)
                withContext(Dispatchers.IO) {
                    InvoiceFileHelper.saveInvoicePdf(
                        context = getApplication(),
                        rawFilename = downloaded.filename,
                        bytes = downloaded.bytes,
                    )
                }
            }.fold(
                onSuccess = { saved ->
                    val feedback = if (!shareOnly && saved.savedToPublicDownloads) {
                        "Facture enregistrée dans Téléchargements (${saved.filename})"
                    } else if (!shareOnly) {
                        "Facture prête (${saved.filename})"
                    } else {
                        null
                    }
                    _orderDetail.update {
                        it.copy(
                            isDownloadingInvoice = false,
                            pendingInvoiceAction = InvoiceReadyEvent(
                                uri = saved.shareUri,
                                filename = saved.filename,
                                shareOnly = shareOnly,
                            ),
                            feedbackMessage = feedback,
                            feedbackIsError = false,
                        )
                    }
                },
                onFailure = { err ->
                    _orderDetail.update {
                        it.copy(
                            isDownloadingInvoice = false,
                            feedbackMessage = err.message ?: "Impossible de télécharger la facture.",
                            feedbackIsError = true,
                        )
                    }
                },
            )
        }
    }

    fun consumePendingInvoiceAction() {
        _orderDetail.update { it.copy(pendingInvoiceAction = null) }
    }

    // -------------------------------------------------------------------------
    // Search
    // -------------------------------------------------------------------------

    fun onSearchQueryChange(newQuery: String) {
        _search.update { it.copy(query = newQuery, error = null) }
        searchJob?.cancel()
        val trimmed = newQuery.trim()
        if (trimmed.length < 2) {
            _search.update { it.copy(isSearching = false, results = null, error = null) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(380)
            executeSearch(trimmed)
        }
    }

    fun submitSearch() {
        val trimmed = _search.value.query.trim()
        searchJob?.cancel()
        if (trimmed.length < 2) {
            _search.update { it.copy(error = "Saisissez au moins 2 caractères.") }
            return
        }
        searchJob = viewModelScope.launch {
            executeSearch(trimmed)
        }
    }

    private suspend fun executeSearch(trimmed: String) {
        _search.update { it.copy(isSearching = true, error = null) }
        runCatching { api.search(trimmed) }.fold(
            onSuccess = { res ->
                _search.update { it.copy(isSearching = false, results = res, error = null) }
            },
            onFailure = { err ->
                _search.update {
                    it.copy(
                        isSearching = false,
                        error = err.message ?: "Erreur pendant la recherche.",
                    )
                }
            },
        )
    }

    // -------------------------------------------------------------------------
    // Config
    // -------------------------------------------------------------------------

    fun onConfigUrlChange(url: String) {
        _config.update { it.copy(url = url, testState = ConnectionTestState.Idle) }
    }

    fun onConfigTokenChange(token: String) {
        _config.update { it.copy(token = token, testState = ConnectionTestState.Idle) }
    }

    fun testConnection() {
        val url = normalizeUrl(_config.value.url)
        val token = _config.value.token.trim()
        if (url.isBlank()) {
            _config.update {
                it.copy(testState = ConnectionTestState.Failure("Veuillez saisir l'adresse de la boutique."))
            }
            return
        }
        _config.update { it.copy(url = url, testState = ConnectionTestState.Testing) }

        viewModelScope.launch {
            val pingResult = runCatching { api.ping(overrideUrl = url, overrideToken = token) }
            pingResult.fold(
                onSuccess = { shopInfo ->
                    if (shopInfo.shopName.isNotBlank()) {
                        prefs.shopName = shopInfo.shopName
                    }
                    if (token.isBlank()) {
                        _config.update {
                            it.copy(
                                testState = ConnectionTestState.Failure(
                                    message = "Boutique « ${shopInfo.shopName} » joignable, mais le token API est vide.",
                                    shopReachable = true,
                                )
                            )
                        }
                        return@fold
                    }
                    // Vérifie aussi que le token est accepté par la boutique
                    val authResult = runCatching { api.getStatuses(overrideUrl = url, overrideToken = token) }
                    authResult.fold(
                        onSuccess = { statuses ->
                            cachedStatuses = statuses
                            _config.update {
                                it.copy(testState = ConnectionTestState.Success(shopInfo, statuses.size))
                            }
                        },
                        onFailure = { authErr ->
                            _config.update {
                                it.copy(
                                    testState = ConnectionTestState.Failure(
                                        message = "Boutique « ${shopInfo.shopName} » trouvée, mais le token a été refusé : ${authErr.message}",
                                        shopReachable = true,
                                    )
                                )
                            }
                        },
                    )
                },
                onFailure = { err ->
                    _config.update {
                        it.copy(
                            testState = ConnectionTestState.Failure(
                                message = err.message ?: "Impossible de joindre la boutique.",
                                shopReachable = false,
                            )
                        )
                    }
                },
            )
        }
    }

    fun saveConfiguration(): String? {
        val url = normalizeUrl(_config.value.url)
        val token = _config.value.token.trim()
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return "L'adresse doit commencer par https://"
        }
        if (token.isBlank()) {
            return "Le token API est requis."
        }
        val shopChanged = !prefs.baseUrl.equals(url, ignoreCase = true)
        prefs.baseUrl = url
        prefs.token = token
        if (shopChanged) {
            prefs.resetNotificationCursor()
        }
        cachedStatuses = emptyList()
        _backStack.value = listOf(ScreenRoute.Dashboard)
        _dashboard.update {
            it.copy(
                shopName = prefs.shopName,
                orders = emptyList(),
                customers = emptyList(),
                selectedStatusFilter = null,
            )
        }
        loadDashboard(isRefresh = false)
        refreshShopNameQuietly()
        TodaySummaryWidgetProvider.pushCachedUpdate(getApplication())
        OrderNotificationScheduler.sync(getApplication())
        return null
    }

    private fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            "https://$trimmed"
        }
    }
}
