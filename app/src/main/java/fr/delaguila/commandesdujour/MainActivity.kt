package fr.delaguila.commandesdujour

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.delaguila.commandesdujour.data.ThemeMode
import fr.delaguila.commandesdujour.notifications.OrderNotificationManager
import fr.delaguila.commandesdujour.ui.screens.ConfigScreen
import fr.delaguila.commandesdujour.ui.screens.DashboardScreen
import fr.delaguila.commandesdujour.ui.screens.OrderDetailScreen
import fr.delaguila.commandesdujour.ui.screens.QrScannerScreen
import fr.delaguila.commandesdujour.ui.screens.SearchScreen
import fr.delaguila.commandesdujour.ui.theme.CommandesDuJourTheme
import fr.delaguila.commandesdujour.ui.viewmodel.MainViewModel
import fr.delaguila.commandesdujour.ui.viewmodel.ScreenRoute

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        OrderNotificationManager.ensureChannel(this)
        handleNotificationIntent(intent)

        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            SideEffect {
                val barStyle = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            CommandesDuJourTheme(themeMode = themeMode) {
                CommandesDuJourApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        if (intent == null) return
        val orderId = intent.getIntExtra(OrderNotificationManager.EXTRA_OPEN_ORDER_ID, -1)
        val fromNotification = intent.getBooleanExtra(OrderNotificationManager.EXTRA_FROM_NOTIFICATION, false)
        if (orderId > 0) {
            intent.removeExtra(OrderNotificationManager.EXTRA_OPEN_ORDER_ID)
            intent.removeExtra(OrderNotificationManager.EXTRA_FROM_NOTIFICATION)
            viewModel.openOrderFromNotification(orderId)
        } else if (fromNotification) {
            intent.removeExtra(OrderNotificationManager.EXTRA_FROM_NOTIFICATION)
            viewModel.openTodayFromNotification()
        }
    }
}

@Composable
private fun CommandesDuJourApp(viewModel: MainViewModel) {
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboard.collectAsStateWithLifecycle()
    val detailState by viewModel.orderDetail.collectAsStateWithLifecycle()
    val searchState by viewModel.search.collectAsStateWithLifecycle()
    val configState by viewModel.config.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()

    val currentRoute = backStack.last()

    BackHandler(enabled = backStack.size > 1) {
        viewModel.navigateBack()
    }

    AnimatedContent(
        targetState = currentRoute,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "screenTransition",
    ) { route ->
        when (route) {
            is ScreenRoute.Dashboard -> DashboardScreen(
                state = dashboardState,
                onSelectDate = viewModel::selectDate,
                onShiftDate = viewModel::shiftDate,
                onRefresh = viewModel::refreshDashboard,
                onSelectStatusFilter = viewModel::selectStatusFilter,
                onOpenOrder = viewModel::openOrderDetail,
                onOpenSearch = viewModel::openSearch,
                onOpenSettings = viewModel::openSettings,
            )

            is ScreenRoute.OrderDetail -> OrderDetailScreen(
                state = detailState,
                onBack = { viewModel.navigateBack() },
                onReload = viewModel::reloadOrderDetail,
                onUpdateStatus = viewModel::updateOrderStatus,
                onDownloadInvoice = viewModel::downloadInvoice,
                onConsumeInvoiceAction = viewModel::consumePendingInvoiceAction,
                onClearFeedback = viewModel::clearDetailFeedback,
            )

            is ScreenRoute.Search -> SearchScreen(
                state = searchState,
                onQueryChange = viewModel::onSearchQueryChange,
                onSubmit = viewModel::submitSearch,
                onBack = { viewModel.navigateBack() },
                onOpenOrder = viewModel::openOrderDetail,
            )

            is ScreenRoute.Config -> ConfigScreen(
                state = configState,
                themeMode = themeMode,
                notificationSettings = notificationSettings,
                canGoBack = route.canGoBack,
                onUrlChange = viewModel::onConfigUrlChange,
                onTokenChange = viewModel::onConfigTokenChange,
                onOpenQrScanner = viewModel::openQrScanner,
                onTestConnection = viewModel::testConnection,
                onSave = viewModel::saveConfiguration,
                onThemeModeChange = viewModel::setThemeMode,
                onNotificationsEnabledChange = viewModel::setNotificationsEnabled,
                onNotificationIntervalChange = viewModel::setNotificationInterval,
                onQuietHoursEnabledChange = viewModel::setQuietHoursEnabled,
                onSendTestNotification = viewModel::sendTestNotification,
                onBack = { viewModel.navigateBack() },
            )

            is ScreenRoute.QrScanner -> QrScannerScreen(
                onScanned = { qr -> viewModel.applyScannedQr(qr.url, qr.token) },
                onBack = { viewModel.navigateBack() },
            )
        }
    }
}
