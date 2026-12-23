package fr.delaguila.commandesdujour.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.delaguila.commandesdujour.data.SearchCustomerHit
import fr.delaguila.commandesdujour.data.SearchOrderHit
import fr.delaguila.commandesdujour.ui.components.CdjCard
import fr.delaguila.commandesdujour.ui.components.CustomerActionSheet
import fr.delaguila.commandesdujour.ui.components.CustomerContactData
import fr.delaguila.commandesdujour.ui.components.EmptyOrErrorState
import fr.delaguila.commandesdujour.ui.components.InitialsAvatar
import fr.delaguila.commandesdujour.ui.components.SectionHeader
import fr.delaguila.commandesdujour.ui.components.StatusBadge
import fr.delaguila.commandesdujour.ui.util.Formatters
import fr.delaguila.commandesdujour.ui.viewmodel.SearchUiState

private enum class SearchFilter { ALL, ORDERS, CUSTOMERS }

@Composable
fun SearchScreen(
    state: SearchUiState,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
    onOpenOrder: (Int) -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var filter by remember { mutableStateOf(SearchFilter.ALL) }
    var selectedCustomer by remember { mutableStateOf<SearchCustomerHit?>(null) }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Retour")
                }

                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                        .focusRequester(focusRequester),
                    placeholder = {
                        Text(
                            "Référence, nom, e-mail, téléphone…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Effacer")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            onSubmit()
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                )
            }

            if (state.isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }

            val results = state.results
            when {
                state.error != null -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.ErrorOutline,
                        title = "Erreur de recherche",
                        subtitle = state.error,
                        isError = true,
                        onRetry = onSubmit,
                    )
                }
                results == null -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.Search,
                        title = "Recherche globale",
                        subtitle = "Recherchez une commande ou un client par référence, nom, e-mail ou numéro de téléphone (2 caractères min.).",
                    )
                }
                results.isEmpty -> {
                    EmptyOrErrorState(
                        icon = Icons.Rounded.SearchOff,
                        title = "Aucun résultat",
                        subtitle = "Aucune commande ni aucun client trouvé pour « ${results.query} ».",
                    )
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = filter == SearchFilter.ALL,
                            onClick = { filter = SearchFilter.ALL },
                            label = { Text("Tout (${results.orders.size + results.customers.size})") },
                            shape = RoundedCornerShape(50),
                        )
                        if (results.orders.isNotEmpty()) {
                            FilterChip(
                                selected = filter == SearchFilter.ORDERS,
                                onClick = { filter = SearchFilter.ORDERS },
                                label = { Text("Commandes (${results.orders.size})") },
                                shape = RoundedCornerShape(50),
                            )
                        }
                        if (results.customers.isNotEmpty()) {
                            FilterChip(
                                selected = filter == SearchFilter.CUSTOMERS,
                                onClick = { filter = SearchFilter.CUSTOMERS },
                                label = { Text("Clients (${results.customers.size})") },
                                shape = RoundedCornerShape(50),
                            )
                        }
                    }

                    val showOrders = (filter == SearchFilter.ALL || filter == SearchFilter.ORDERS) && results.orders.isNotEmpty()
                    val showCustomers = (filter == SearchFilter.ALL || filter == SearchFilter.CUSTOMERS) && results.customers.isNotEmpty()

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .navigationBarsPadding(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (showOrders) {
                            item(key = "header_orders") {
                                SectionHeader(title = "Commandes (${results.orders.size})")
                            }
                            items(results.orders, key = { "order_${it.idOrder}" }) { order ->
                                SearchOrderCard(
                                    order = order,
                                    onClick = { onOpenOrder(order.idOrder) },
                                )
                            }
                        }

                        if (showCustomers) {
                            item(key = "header_customers") {
                                Spacer(Modifier.height(4.dp))
                                SectionHeader(title = "Clients (${results.customers.size})")
                            }
                            items(results.customers, key = { "cust_${it.idCustomer}" }) { customer ->
                                SearchCustomerCard(
                                    customer = customer,
                                    onClick = { selectedCustomer = customer },
                                )
                            }
                        }

                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    selectedCustomer?.let { c ->
        CustomerActionSheet(
            customer = CustomerContactData(
                fullName = c.fullName,
                initials = c.initials,
                email = c.email,
                phone = c.bestPhone,
            ),
            onDismiss = { selectedCustomer = null },
        )
    }
}

@Composable
private fun SearchOrderCard(
    order: SearchOrderHit,
    onClick: () -> Unit,
) {
    CdjCard(onClick = onClick) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = order.displayRef,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = Formatters.formatPrice(order.totalPaid, order.currency),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = order.customerFullName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StatusBadge(
                    label = order.stateName,
                    colorHex = order.stateColor,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = Formatters.formatDateTime(order.dateAdd),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SearchCustomerCard(
    customer: SearchCustomerHit,
    onClick: () -> Unit,
) {
    CdjCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InitialsAvatar(initials = customer.initials, size = 42.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = customer.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val contact = listOf(customer.bestPhone, customer.email)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                if (contact.isNotBlank()) {
                    Text(
                        text = contact,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
