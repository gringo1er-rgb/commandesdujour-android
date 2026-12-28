package fr.delaguila.commandesdujour.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownHostException

class ApiException(message: String, val httpCode: Int = 0) : Exception(message)

class PrestaShopApi(
    private val baseUrlProvider: () -> String,
    private val tokenProvider: () -> String,
) {
    suspend fun ping(overrideUrl: String? = null, overrideToken: String? = null): ShopInfo {
        val json = request(
            action = "ping",
            method = "GET",
            overrideUrl = overrideUrl,
            overrideToken = overrideToken,
        )
        val data = json.getJSONObject("data")
        return ShopInfo(
            shopName = data.optString("shop_name"),
            psVersion = data.optString("ps_version"),
            moduleVersion = data.optString("module_version"),
            today = data.optString("today"),
            now = data.optString("now"),
            timezone = data.optString("timezone"),
            currency = data.optString("currency", "EUR"),
        )
    }

    suspend fun getOrders(date: String): OrdersResponse {
        val json = request("orders", mapOf("date" to date), "GET")
        val arr = json.optJSONArray("orders") ?: JSONArray()
        val orders = List(arr.length()) { i -> parseOrderSummary(arr.getJSONObject(i)) }
        return OrdersResponse(
            date = json.optString("date", date),
            month = json.optString("month"),
            count = json.optInt("count", orders.size),
            paidByCurrency = parseCurrencyMap(json.optJSONObject("paid_by_currency")),
            monthPaidByCurrency = parseCurrencyMap(json.optJSONObject("month_paid_by_currency")),
            orders = orders,
        )
    }

    suspend fun getCustomers(date: String): CustomersResponse {
        val json = request("customers", mapOf("date" to date), "GET")
        val arr = json.optJSONArray("customers") ?: JSONArray()
        val customers = List(arr.length()) { i -> parseCustomerSummary(arr.getJSONObject(i)) }
        return CustomersResponse(
            date = json.optString("date", date),
            count = json.optInt("count", customers.size),
            customers = customers,
        )
    }

    suspend fun getOrderDetail(idOrder: Int): OrderDetail {
        val json = request("order", mapOf("id_order" to idOrder.toString()), "GET")
        return parseOrderDetail(json.getJSONObject("order"))
    }

    suspend fun downloadInvoice(idOrder: Int): DownloadedInvoice = withContext(Dispatchers.IO) {
        val baseUrl = baseUrlProvider().trim().trimEnd('/')
        if (baseUrl.isBlank()) {
            throw ApiException("Aucune URL de boutique configurée.")
        }
        val token = tokenProvider().trim()
        val urlStr = "$baseUrl/index.php?fc=module&module=commandesdujour&controller=api&action=invoice&id_order=$idOrder"

        val conn = try {
            URL(urlStr).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ApiException("URL invalide : ${e.message}")
        }

        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.instanceFollowRedirects = true
            if (token.isNotEmpty()) {
                conn.setRequestProperty("X-Api-Token", token)
            }
            conn.setRequestProperty("Accept", "application/pdf, application/json")

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)

            if (code in 200..299 && isPdfBytes(bytes)) {
                val disposition = conn.getHeaderField("Content-Disposition")
                val filename = parseContentDispositionFilename(disposition, "facture-commande-$idOrder.pdf")
                return@withContext DownloadedInvoice(filename = filename, bytes = bytes)
            }

            val text = bytes.toString(Charsets.UTF_8)
            val parsedError = try {
                val json = JSONObject(text)
                val errCode = json.optString("error")
                val msg = json.optString("message")
                if (code == 400 && errCode == "bad_request" && msg.contains("Action inconnue", ignoreCase = true)) {
                    "Mettez à jour le module PrestaShop (v1.5.0+) pour télécharger les factures PDF."
                } else {
                    msg.ifBlank { null }
                }
            } catch (_: Exception) {
                null
            }

            throw ApiException(
                parsedError ?: when (code) {
                    401 -> "Token refusé par la boutique (401)."
                    403 -> "Accès refusé par la boutique (403)."
                    404 -> "Aucune facture disponible pour cette commande."
                    else -> "Impossible de récupérer la facture PDF (HTTP $code)."
                },
                code,
            )
        } catch (e: ApiException) {
            throw e
        } catch (_: UnknownHostException) {
            throw ApiException("Boutique injoignable. Vérifiez votre connexion ou l'URL.")
        } catch (_: SocketTimeoutException) {
            throw ApiException("Délai d'attente dépassé lors du téléchargement de la facture.")
        } catch (e: IOException) {
            throw ApiException("Erreur réseau : ${e.localizedMessage ?: "connexion interrompue"}")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun getStatuses(overrideUrl: String? = null, overrideToken: String? = null): List<OrderStatus> {
        val json = request(
            action = "statuses",
            method = "GET",
            overrideUrl = overrideUrl,
            overrideToken = overrideToken,
        )
        val arr = json.optJSONArray("statuses") ?: JSONArray()
        return List(arr.length()) { i ->
            val obj = arr.getJSONObject(i)
            OrderStatus(
                idOrderState = obj.optInt("id_order_state"),
                name = obj.optString("name"),
                color = obj.optString("color"),
                sendEmail = obj.optBoolean("send_email", false),
            )
        }
    }

    suspend fun setOrderStatus(idOrder: Int, idOrderState: Int, sendEmail: Boolean): String {
        val json = request(
            action = "setstatus",
            params = mapOf(
                "id_order" to idOrder.toString(),
                "id_order_state" to idOrderState.toString(),
                "send_email" to if (sendEmail) "1" else "0",
            ),
            method = "POST",
        )
        return json.optString("state_name")
    }

    suspend fun search(query: String): SearchResults {
        val json = request("search", mapOf("q" to query), "GET")
        val orderArr = json.optJSONArray("orders") ?: JSONArray()
        val customerArr = json.optJSONArray("customers") ?: JSONArray()
        val orders = List(orderArr.length()) { i ->
            val o = orderArr.getJSONObject(i)
            SearchOrderHit(
                idOrder = o.optInt("id_order"),
                reference = o.optString("reference"),
                dateAdd = o.optString("date_add"),
                totalPaid = o.optDouble("total_paid", 0.0),
                currency = o.optString("currency", "EUR"),
                idState = o.optInt("id_state"),
                stateName = o.optString("state_name"),
                stateColor = o.optString("state_color"),
                customerFirstname = o.optString("customer_firstname"),
                customerLastname = o.optString("customer_lastname"),
                customerPhone = o.optString("customer_phone"),
                customerPhoneMobile = o.optString("customer_phone_mobile"),
                customerEmail = o.optString("customer_email"),
            )
        }
        val customers = List(customerArr.length()) { i ->
            val c = customerArr.getJSONObject(i)
            SearchCustomerHit(
                idCustomer = c.optInt("id_customer"),
                firstname = c.optString("firstname"),
                lastname = c.optString("lastname"),
                email = c.optString("email"),
                phone = c.optString("phone"),
                phoneMobile = c.optString("phone_mobile"),
                dateAdd = c.optString("date_add"),
            )
        }
        return SearchResults(
            query = json.optString("q", query),
            orders = orders,
            customers = customers,
        )
    }

    private suspend fun request(
        action: String,
        params: Map<String, String> = emptyMap(),
        method: String = "GET",
        overrideUrl: String? = null,
        overrideToken: String? = null,
    ): JSONObject = withContext(Dispatchers.IO) {
        val baseUrl = (overrideUrl ?: baseUrlProvider()).trim().trimEnd('/')
        if (baseUrl.isBlank()) {
            throw ApiException("Aucune URL de boutique configurée.")
        }
        val token = (overrideToken ?: tokenProvider()).trim()

        var urlStr = "$baseUrl/index.php?fc=module&module=commandesdujour&controller=api&action=$action"
        var body: String? = null
        if (method == "GET" && params.isNotEmpty()) {
            urlStr += "&" + encodeParams(params)
        } else if (method == "POST") {
            body = encodeParams(params)
        }

        val conn = try {
            URL(urlStr).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw ApiException("URL invalide : ${e.message}")
        }

        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 25_000
            conn.instanceFollowRedirects = true
            if (token.isNotEmpty()) {
                conn.setRequestProperty("X-Api-Token", token)
            }
            conn.setRequestProperty("Accept", "application/json")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                val snippet = text.trim().replace(Regex("\\s+"), " ").take(140)
                throw ApiException(
                    when (code) {
                        401 -> "Token refusé par la boutique (401)."
                        403 -> "Accès refusé par la boutique (403)."
                        404 -> "Endpoint module introuvable (404). Vérifiez l'URL."
                        else -> "Réponse non-JSON (HTTP $code) : $snippet"
                    },
                    code,
                )
            }

            if (!json.optBoolean("ok", false)) {
                val msg = json.optString("message").ifBlank {
                    "Erreur API (${json.optString("error", "inconnue")})"
                }
                throw ApiException(msg, code)
            }
            json
        } catch (e: ApiException) {
            throw e
        } catch (_: UnknownHostException) {
            throw ApiException("Boutique injoignable. Vérifiez votre connexion ou l'URL.")
        } catch (_: SocketTimeoutException) {
            throw ApiException("Délai d'attente dépassé. Le serveur met trop de temps à répondre.")
        } catch (e: IOException) {
            throw ApiException("Erreur réseau : ${e.localizedMessage ?: "connexion interrompue"}")
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        internal fun encodeParams(params: Map<String, String>): String =
            params.entries.joinToString("&") { (k, v) ->
                "$k=${URLEncoder.encode(v, "UTF-8")}"
            }

        internal fun isPdfBytes(bytes: ByteArray): Boolean =
            bytes.size >= 4 &&
                bytes[0] == '%'.code.toByte() &&
                bytes[1] == 'P'.code.toByte() &&
                bytes[2] == 'D'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()

        internal fun parseContentDispositionFilename(header: String?, fallback: String): String {
            if (header.isNullOrBlank()) return fallback
            val quoted = Regex("""filename\s*=\s*"([^"]+)"""", RegexOption.IGNORE_CASE)
                .find(header)?.groupValues?.getOrNull(1)
            val bare = Regex("""filename\s*=\s*([^;\s]+)""", RegexOption.IGNORE_CASE)
                .find(header)?.groupValues?.getOrNull(1)
            val candidate = (quoted ?: bare)?.trim().orEmpty()
            return if (candidate.isNotBlank()) candidate else fallback
        }

        internal fun parseCurrencyMap(obj: JSONObject?): Map<String, Double> {
            if (obj == null) return emptyMap()
            val map = linkedMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                map[key] = obj.optDouble(key, 0.0)
            }
            return map
        }

        internal fun parseOrderSummary(o: JSONObject) = OrderSummary(
            idOrder = o.optInt("id_order"),
            reference = o.optString("reference"),
            dateAdd = o.optString("date_add"),
            payment = o.optString("payment"),
            totalPaid = o.optDouble("total_paid", 0.0),
            totalProducts = o.optDouble("total_products", 0.0),
            totalShipping = o.optDouble("total_shipping", 0.0),
            totalDiscount = o.optDouble("total_discount", 0.0),
            currency = o.optString("currency", "EUR"),
            idState = o.optInt("id_state"),
            stateName = o.optString("state_name"),
            stateColor = o.optString("state_color"),
            idCustomer = o.optInt("id_customer"),
            customerFirstname = o.optString("customer_firstname"),
            customerLastname = o.optString("customer_lastname"),
            customerEmail = o.optString("customer_email"),
            customerPhone = o.optString("customer_phone"),
            customerPhoneMobile = o.optString("customer_phone_mobile"),
            city = o.optString("city"),
            postcode = o.optString("postcode"),
            note = o.optString("note"),
        )

        internal fun parseCustomerSummary(c: JSONObject) = CustomerSummary(
            idCustomer = c.optInt("id_customer"),
            gender = c.optString("gender"),
            firstname = c.optString("firstname"),
            lastname = c.optString("lastname"),
            email = c.optString("email"),
            phone = c.optString("phone"),
            phoneMobile = c.optString("phone_mobile"),
            city = c.optString("city"),
            postcode = c.optString("postcode"),
            dateAdd = c.optString("date_add"),
            newsletter = c.optBoolean("newsletter", false),
            nbOrders = c.optInt("nb_orders", 0),
            totalSpent = c.optDouble("total_spent", 0.0),
        )

        internal fun parseOrderDetail(o: JSONObject): OrderDetail {
            val custObj = o.optJSONObject("customer")
            val customer = custObj?.let {
                OrderCustomer(
                    idCustomer = it.optInt("id_customer"),
                    firstname = it.optString("firstname"),
                    lastname = it.optString("lastname"),
                    email = it.optString("email"),
                    phone = it.optString("phone"),
                    phoneMobile = it.optString("phone_mobile"),
                )
            }
            val productsArr = o.optJSONArray("products") ?: JSONArray()
            val products = List(productsArr.length()) { i ->
                val p = productsArr.getJSONObject(i)
                OrderProduct(
                    idOrderDetail = p.optInt("id_order_detail"),
                    productId = p.optInt("product_id"),
                    name = p.optString("name"),
                    reference = p.optString("reference"),
                    quantity = p.optInt("quantity", 1),
                    unitPriceTaxIncl = p.optDouble("unit_price_tax_incl", 0.0),
                    totalPriceTaxIncl = p.optDouble("total_price_tax_incl", 0.0),
                )
            }
            val historyArr = o.optJSONArray("history") ?: JSONArray()
            val history = List(historyArr.length()) { i ->
                val h = historyArr.getJSONObject(i)
                OrderHistoryEntry(
                    dateAdd = h.optString("date_add"),
                    stateName = h.optString("state_name"),
                    stateColor = h.optString("state_color"),
                )
            }
            return OrderDetail(
                idOrder = o.optInt("id_order"),
                reference = o.optString("reference"),
                dateAdd = o.optString("date_add"),
                payment = o.optString("payment"),
                currentState = o.optInt("current_state"),
                stateName = o.optString("state_name"),
                totalPaid = o.optDouble("total_paid", 0.0),
                totalProducts = o.optDouble("total_products", 0.0),
                totalShipping = o.optDouble("total_shipping", 0.0),
                totalDiscount = o.optDouble("total_discount", 0.0),
                currency = o.optString("currency", "EUR"),
                note = o.optString("note"),
                carrier = o.optString("carrier"),
                hasInvoice = o.optBoolean("has_invoice", false),
                invoiceNumber = o.optString("invoice_number"),
                invoiceDate = o.optString("invoice_date"),
                customer = customer,
                deliveryAddress = parseAddress(o.optJSONObject("delivery_address")),
                invoiceAddress = parseAddress(o.optJSONObject("invoice_address")),
                products = products,
                history = history,
            )
        }

        private fun parseAddress(a: JSONObject?): OrderAddress? {
            if (a == null) return null
            return OrderAddress(
                alias = a.optString("alias"),
                firstname = a.optString("firstname"),
                lastname = a.optString("lastname"),
                company = a.optString("company"),
                address1 = a.optString("address1"),
                address2 = a.optString("address2"),
                postcode = a.optString("postcode"),
                city = a.optString("city"),
                country = a.optString("country"),
                phone = a.optString("phone"),
                phoneMobile = a.optString("phone_mobile"),
            )
        }
    }
}
