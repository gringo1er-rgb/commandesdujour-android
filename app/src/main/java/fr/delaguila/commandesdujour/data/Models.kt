package fr.delaguila.commandesdujour.data

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "Système"),
    LIGHT("light", "Clair"),
    DARK("dark", "Sombre");

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

data class ShopInfo(
    val shopName: String,
    val psVersion: String,
    val moduleVersion: String,
    val today: String,
    val now: String,
    val timezone: String,
    val currency: String,
)

data class OrdersResponse(
    val date: String,
    val month: String,
    val count: Int,
    val paidByCurrency: Map<String, Double>,
    val monthPaidByCurrency: Map<String, Double>,
    val orders: List<OrderSummary>,
)

data class OrderSummary(
    val idOrder: Int,
    val reference: String,
    val dateAdd: String,
    val payment: String,
    val totalPaid: Double,
    val totalProducts: Double,
    val totalShipping: Double,
    val totalDiscount: Double,
    val currency: String,
    val idState: Int,
    val stateName: String,
    val stateColor: String,
    val idCustomer: Int,
    val customerFirstname: String,
    val customerLastname: String,
    val customerEmail: String,
    val customerPhone: String,
    val customerPhoneMobile: String,
    val city: String,
    val postcode: String,
    val note: String,
) {
    val displayRef: String get() = reference.ifBlank { "Commande #$idOrder" }
    val customerFullName: String get() = "$customerFirstname $customerLastname".trim().ifBlank { "Client invité" }
    val bestPhone: String get() = customerPhoneMobile.ifBlank { customerPhone }
}

data class CustomersResponse(
    val date: String,
    val count: Int,
    val customers: List<CustomerSummary>,
)

data class CustomerSummary(
    val idCustomer: Int,
    val gender: String,
    val firstname: String,
    val lastname: String,
    val email: String,
    val phone: String,
    val phoneMobile: String,
    val city: String,
    val postcode: String,
    val dateAdd: String,
    val newsletter: Boolean,
    val nbOrders: Int,
    val totalSpent: Double,
) {
    val fullName: String get() = "$firstname $lastname".trim().ifBlank { "Client #$idCustomer" }
    val bestPhone: String get() = phoneMobile.ifBlank { phone }
    val initials: String
        get() {
            val parts = fullName.split(" ").filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                parts.size == 1 -> parts.first().take(2).uppercase()
                else -> "CL"
            }
        }
}

data class OrderDetail(
    val idOrder: Int,
    val reference: String,
    val dateAdd: String,
    val payment: String,
    val currentState: Int,
    val stateName: String,
    val totalPaid: Double,
    val totalProducts: Double,
    val totalShipping: Double,
    val totalDiscount: Double,
    val currency: String,
    val note: String,
    val carrier: String,
    val hasInvoice: Boolean = false,
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val customer: OrderCustomer?,
    val deliveryAddress: OrderAddress?,
    val invoiceAddress: OrderAddress?,
    val products: List<OrderProduct>,
    val history: List<OrderHistoryEntry>,
) {
    val displayRef: String get() = reference.ifBlank { "Commande #$idOrder" }
    val currentStateColor: String
        get() = history.lastOrNull()?.stateColor.orEmpty()
}

data class OrderCustomer(
    val idCustomer: Int,
    val firstname: String,
    val lastname: String,
    val email: String,
    val phone: String,
    val phoneMobile: String,
) {
    val fullName: String get() = "$firstname $lastname".trim().ifBlank { "Client #$idCustomer" }
    val bestPhone: String get() = phoneMobile.ifBlank { phone }
    val initials: String
        get() {
            val parts = fullName.split(" ").filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                parts.size == 1 -> parts.first().take(2).uppercase()
                else -> "CL"
            }
        }
}

data class OrderAddress(
    val alias: String,
    val firstname: String,
    val lastname: String,
    val company: String,
    val address1: String,
    val address2: String,
    val postcode: String,
    val city: String,
    val country: String,
    val phone: String,
    val phoneMobile: String,
) {
    val fullName: String get() = "$firstname $lastname".trim()
    val formattedMultiline: String
        get() = buildList {
            if (company.isNotBlank()) add(company)
            if (fullName.isNotBlank()) add(fullName)
            if (address1.isNotBlank()) add(address1)
            if (address2.isNotBlank()) add(address2)
            val zipCity = "$postcode $city".trim()
            if (zipCity.isNotBlank()) add(zipCity)
            if (country.isNotBlank()) add(country)
        }.joinToString("\n")

    val mapsQuery: String
        get() = listOf(address1, address2, "$postcode $city".trim(), country)
            .filter { it.isNotBlank() }
            .joinToString(", ")

    fun sameLocationAs(other: OrderAddress?): Boolean {
        if (other == null) return false
        return address1.equals(other.address1, ignoreCase = true) &&
            postcode.equals(other.postcode, ignoreCase = true) &&
            city.equals(other.city, ignoreCase = true) &&
            fullName.equals(other.fullName, ignoreCase = true)
    }
}

data class OrderProduct(
    val idOrderDetail: Int,
    val productId: Int,
    val name: String,
    val reference: String,
    val quantity: Int,
    val unitPriceTaxIncl: Double,
    val totalPriceTaxIncl: Double,
)

data class OrderHistoryEntry(
    val dateAdd: String,
    val stateName: String,
    val stateColor: String,
)

data class OrderStatus(
    val idOrderState: Int,
    val name: String,
    val color: String,
    val sendEmail: Boolean,
)

data class SearchOrderHit(
    val idOrder: Int,
    val reference: String,
    val dateAdd: String,
    val totalPaid: Double,
    val currency: String,
    val idState: Int,
    val stateName: String,
    val stateColor: String,
    val customerFirstname: String,
    val customerLastname: String,
    val customerPhone: String,
    val customerPhoneMobile: String,
    val customerEmail: String,
) {
    val displayRef: String get() = reference.ifBlank { "Commande #$idOrder" }
    val customerFullName: String get() = "$customerFirstname $customerLastname".trim().ifBlank { "Client invité" }
}

data class SearchCustomerHit(
    val idCustomer: Int,
    val firstname: String,
    val lastname: String,
    val email: String,
    val phone: String,
    val phoneMobile: String,
    val dateAdd: String,
) {
    val fullName: String get() = "$firstname $lastname".trim().ifBlank { "Client #$idCustomer" }
    val bestPhone: String get() = phoneMobile.ifBlank { phone }
    val initials: String
        get() {
            val parts = fullName.split(" ").filter { it.isNotBlank() }
            return when {
                parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}".uppercase()
                parts.size == 1 -> parts.first().take(2).uppercase()
                else -> "CL"
            }
        }
}

data class SearchResults(
    val query: String,
    val orders: List<SearchOrderHit>,
    val customers: List<SearchCustomerHit>,
) {
    val isEmpty: Boolean get() = orders.isEmpty() && customers.isEmpty()
}

data class DownloadedInvoice(
    val filename: String,
    val bytes: ByteArray,
)
