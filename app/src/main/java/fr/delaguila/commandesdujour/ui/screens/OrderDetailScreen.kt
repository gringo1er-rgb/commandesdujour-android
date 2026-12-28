package fr.delaguila.commandesdujour.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.delaguila.commandesdujour.data.OrderAddress
import fr.delaguila.commandesdujour.data.OrderDetail
import fr.delaguila.commandesdujour.data.OrderHistoryEntry
import fr.delaguila.commandesdujour.data.OrderProduct
import fr.delaguila.commandesdujour.data.OrderStatus
import fr.delaguila.commandesdujour.ui.components.CdjCard
import fr.delaguila.commandesdujour.ui.components.EmptyOrErrorState
import fr.delaguila.commandesdujour.ui.components.InitialsAvatar
import fr.delaguila.commandesdujour.ui.components.SectionHeader
import fr.delaguila.commandesdujour.ui.components.ShimmerListPlaceholder
import fr.delaguila.commandesdujour.ui.components.StatusBadge
import fr.delaguila.commandesdujour.ui.theme.NoteBorderDark
import fr.delaguila.commandesdujour.ui.theme.NoteBorderLight
import fr.delaguila.commandesdujour.ui.theme.NoteTextDark
import fr.delaguila.commandesdujour.ui.theme.NoteTextLight
import fr.delaguila.commandesdujour.ui.theme.NoteTintDark
import fr.delaguila.commandesdujour.ui.theme.NoteTintLight
import fr.delaguila.commandesdujour.ui.theme.SuccessGreen
import fr.delaguila.commandesdujour.ui.theme.SuccessGreenDark
import fr.delaguila.commandesdujour.ui.util.Formatters
import fr.delaguila.commandesdujour.ui.util.IntentActions
import fr.delaguila.commandesdujour.ui.viewmodel.OrderDetailUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderDetailScreen(
    state: OrderDetailUiState,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onUpdateStatus: (idOrderState: Int, sendEmail: Boolean) -> Unit,
    onDownloadInvoice: (shareOnly: Boolean) -> Unit,
    onConsumeInvoiceAction: () -> Unit,
    onClearFeedback: () -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showStatusSheet by remember { mutableStateOf(false) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearFeedback()
    }

    LaunchedEffect(state.pendingInvoiceAction) {
        val event = state.pendingInvoiceAction ?: return@LaunchedEffect
        onConsumeInvoiceAction()
        if (event.shareOnly) {
            IntentActions.sharePdf(context, event.uri, event.filename)
        } else {
            IntentActions.openPdf(context, event.uri, event.filename)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                    }
                },
                title = {
                    Column {
                        Text(
                            text = state.detail?.displayRef ?: "Commande #${state.orderId}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FontFamily.Monospace,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        state.detail?.let {
                            Text(
                                text = Formatters.formatDateTime(it.dateAdd),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    state.detail?.let { detail ->
                        IconButton(
                            onClick = {
                                IntentActions.copyToClipboard(
                                    context,
                                    "Référence commande",
                                    detail.displayRef,
                                    "Référence copiée : ${detail.displayRef}",
                                )
                            },
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copier la référence")
                        }
                    }
                    IconButton(onClick = onReload) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualiser")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when {
                state.isLoading && state.detail == null -> {
                    ShimmerListPlaceholder(count = 4)
                }
                state.error != null && state.detail == null -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Commande introuvable",
                        subtitle = state.error,
                        isError = true,
                        onRetry = onReload,
                    )
                }
                state.detail != null -> {
                    val detail = state.detail
                    val resolvedColor = state.statuses
                        .firstOrNull { it.idOrderState == detail.currentState }
                        ?.color
                        ?.ifBlank { detail.currentStateColor }
                        ?: detail.currentStateColor

                    OrderDetailBody(
                        detail = detail,
                        stateColor = resolvedColor,
                        isUpdatingStatus = state.isUpdatingStatus,
                        isDownloadingInvoice = state.isDownloadingInvoice,
                        canChangeStatus = state.statuses.isNotEmpty(),
                        onOpenStatusPicker = { showStatusSheet = true },
                        onDownloadInvoice = onDownloadInvoice,
                    )
                }
            }
        }
    }

    val currentDetail = state.detail
    if (showStatusSheet && currentDetail != null && state.statuses.isNotEmpty()) {
        StatusPickerBottomSheet(
            statuses = state.statuses,
            currentStateId = currentDetail.currentState,
            isUpdating = state.isUpdatingStatus,
            onDismiss = { showStatusSheet = false },
            onApply = { chosenStateId, sendEmail ->
                showStatusSheet = false
                onUpdateStatus(chosenStateId, sendEmail)
            },
        )
    }
}

@Composable
private fun OrderDetailBody(
    detail: OrderDetail,
    stateColor: String,
    isUpdatingStatus: Boolean,
    isDownloadingInvoice: Boolean,
    canChangeStatus: Boolean,
    onOpenStatusPicker: () -> Unit,
    onDownloadInvoice: (shareOnly: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // 1. En-tête Statut + Montant + Action rapide changer statut
        CdjCard {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatusBadge(
                        label = detail.stateName.ifBlank { "Statut #${detail.currentState}" },
                        colorHex = stateColor,
                        maxLines = 2,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = Formatters.formatPrice(detail.totalPaid, detail.currency),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                if (detail.payment.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.CreditCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = detail.payment,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Button(
                    onClick = onOpenStatusPicker,
                    enabled = canChangeStatus && !isUpdatingStatus,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                ) {
                    if (isUpdatingStatus) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Mise à jour en cours…")
                    } else {
                        Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Changer le statut")
                    }
                }

                if (detail.hasInvoice) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(
                            onClick = { onDownloadInvoice(false) },
                            enabled = !isDownloadingInvoice,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                        ) {
                            if (isDownloadingInvoice) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Téléchargement…")
                            } else {
                                Icon(
                                    Icons.Rounded.PictureAsPdf,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                val label = if (detail.invoiceNumber.isNotBlank()) {
                                    "Facture ${detail.invoiceNumber}"
                                } else {
                                    "Télécharger la facture"
                                }
                                Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        FilledTonalIconButton(
                            onClick = { onDownloadInvoice(true) },
                            enabled = !isDownloadingInvoice,
                            modifier = Modifier.size(48.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Share,
                                contentDescription = "Partager la facture PDF",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Note commande (mise en avant si présente)
        if (detail.note.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = if (isDark) NoteTintDark else NoteTintLight,
                border = BorderStroke(1.dp, if (isDark) NoteBorderDark else NoteBorderLight),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.StickyNote2,
                        contentDescription = null,
                        tint = if (isDark) NoteTextDark else NoteTextLight,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Note de commande",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isDark) NoteTextDark else NoteTextLight,
                        )
                        Text(
                            text = detail.note,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isDark) NoteTextDark else NoteTextLight,
                        )
                    }
                }
            }
        }

        // 2. Client
        CdjCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(title = "Client", icon = Icons.Rounded.Person)
                val customer = detail.customer
                if (customer != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        InitialsAvatar(initials = customer.initials, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = customer.fullName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (customer.email.isNotBlank()) {
                                Text(
                                    text = customer.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (customer.bestPhone.isNotBlank()) {
                                Text(
                                    text = customer.bestPhone,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (customer.bestPhone.isNotBlank()) {
                            FilledTonalButton(
                                onClick = { IntentActions.dialPhone(context, customer.bestPhone) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Appeler", maxLines = 1)
                            }
                            FilledTonalButton(
                                onClick = { IntentActions.sendSms(context, customer.bestPhone) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("SMS", maxLines = 1)
                            }
                        }
                        if (customer.email.isNotBlank()) {
                            FilledTonalButton(
                                onClick = {
                                    IntentActions.sendEmail(
                                        context,
                                        customer.email,
                                        subject = "Votre commande ${detail.displayRef}",
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            ) {
                                Icon(Icons.Rounded.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("E-mail", maxLines = 1)
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Client invité",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 3. Livraison (& facturation si différente)
        if (detail.deliveryAddress != null || detail.carrier.isNotBlank()) {
            CdjCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Livraison",
                        icon = Icons.Rounded.LocalShipping,
                        trailing = if (detail.carrier.isNotBlank()) {
                            {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                ) {
                                    Text(
                                        text = detail.carrier,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else null,
                    )

                    detail.deliveryAddress?.let { addr ->
                        AddressBlock(address = addr)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { IntentActions.openMaps(context, addr.mapsQuery) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Itinéraire")
                            }
                            OutlinedButton(
                                onClick = {
                                    IntentActions.copyToClipboard(
                                        context,
                                        "Adresse de livraison",
                                        addr.formattedMultiline,
                                        "Adresse copiée",
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Copier")
                            }
                        }
                    }

                    val invoice = detail.invoiceAddress
                    if (invoice != null && !invoice.sameLocationAs(detail.deliveryAddress)) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Adresse de facturation",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AddressBlock(address = invoice)
                    }
                }
            }
        }

        // 4. Articles
        CdjCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val totalQty = detail.products.sumOf { it.quantity }
                SectionHeader(
                    title = "Produits ($totalQty article${if (totalQty > 1) "s" else ""})",
                    icon = Icons.Rounded.Inventory2,
                )

                detail.products.forEachIndexed { idx, product ->
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                    }
                    ProductRow(product = product, currency = detail.currency)
                }
            }
        }

        // 5. Récapitulatif financier
        CdjCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SectionHeader(title = "Récapitulatif", icon = Icons.Rounded.Receipt)
                Spacer(Modifier.height(2.dp))
                SummaryAmountRow(
                    label = "Sous-total produits",
                    value = Formatters.formatPrice(detail.totalProducts, detail.currency),
                )
                if (detail.totalShipping > 0) {
                    SummaryAmountRow(
                        label = "Frais de port",
                        value = Formatters.formatPrice(detail.totalShipping, detail.currency),
                    )
                }
                if (detail.totalDiscount > 0) {
                    SummaryAmountRow(
                        label = "Remises",
                        value = "-${Formatters.formatPrice(detail.totalDiscount, detail.currency)}",
                        valueColor = if (isDark) SuccessGreenDark else SuccessGreen,
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
                SummaryAmountRow(
                    label = "Total TTC",
                    value = Formatters.formatPrice(detail.totalPaid, detail.currency),
                    bold = true,
                )
            }
        }

        // 6. Historique (timeline visuelle)
        if (detail.history.isNotEmpty()) {
            CdjCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(title = "Historique des statuts", icon = Icons.Rounded.History)
                    val reversed = remember(detail.history) { detail.history.asReversed() }
                    Column {
                        reversed.forEachIndexed { idx, entry ->
                            TimelineRow(
                                entry = entry,
                                isFirst = idx == 0,
                                isLast = idx == reversed.lastIndex,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AddressBlock(address: OrderAddress) {
    Text(
        text = address.formattedMultiline,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
    )
}

@Composable
private fun ProductRow(
    product: OrderProduct,
    currency: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Text(
                text = "${product.quantity}×",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = product.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
            )
            val subInfo = buildList {
                if (product.reference.isNotBlank()) add("Réf. ${product.reference}")
                if (product.quantity > 1 && product.unitPriceTaxIncl > 0) {
                    add("${Formatters.formatPrice(product.unitPriceTaxIncl, currency)} / u.")
                }
            }
            if (subInfo.isNotEmpty()) {
                Text(
                    text = subInfo.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            text = Formatters.formatPrice(product.totalPriceTaxIncl, currency),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun SummaryAmountRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = (if (bold) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyMedium).copy(
                fontFeatureSettings = "tnum",
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            ),
            color = valueColor,
        )
    }
}

@Composable
private fun TimelineRow(
    entry: OrderHistoryEntry,
    isFirst: Boolean,
    isLast: Boolean,
) {
    val dotColor = Formatters.parsePrestaColor(entry.stateColor)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(if (isFirst) 12.dp else 9.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .height(34.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = if (isLast) 0.dp else 14.dp),
        ) {
            Text(
                text = entry.stateName.ifBlank { "Changement de statut" },
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isFirst) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = Formatters.formatDateTime(entry.dateAdd),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusPickerBottomSheet(
    statuses: List<OrderStatus>,
    currentStateId: Int,
    isUpdating: Boolean,
    onDismiss: () -> Unit,
    onApply: (idOrderState: Int, sendEmail: Boolean) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedId by remember(currentStateId) { mutableIntStateOf(currentStateId) }
    var sendEmail by remember { mutableStateOf(false) }
    val selectedStatus = statuses.firstOrNull { it.idOrderState == selectedId }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Changer le statut",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(statuses, key = { it.idOrderState }) { status ->
                    val isSelected = status.idOrderState == selectedId
                    val dotColor = Formatters.parsePrestaColor(status.color)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedId = status.idOrderState },
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else null,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Text(
                                text = status.name,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Sélectionné",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Prévenir le client par e-mail",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val hint = if (selectedStatus?.sendEmail == true) {
                        "PrestaShop associe un e-mail à ce statut"
                    } else {
                        "Aucun e-mail automatique prévu par défaut"
                    }
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = sendEmail,
                    onCheckedChange = { sendEmail = it },
                )
            }

            Button(
                onClick = { onApply(selectedId, sendEmail) },
                enabled = !isUpdating && selectedId > 0,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
            ) {
                Text("Appliquer le statut")
            }
        }
    }
}
