package fr.delaguila.commandesdujour

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

class OrderDetailActivity : AppCompatActivity() {

    private var orderId = 0
    private lateinit var statusSpinner: Spinner
    private lateinit var sendEmail: CheckBox
    private var statuses: JSONArray? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        setContentView(R.layout.activity_order_detail)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Détail commande"

        orderId = intent.getIntExtra("id_order", 0)
        statusSpinner = findViewById(R.id.status_spinner)
        sendEmail = findViewById(R.id.status_send_email)
        findViewById<Button>(R.id.status_apply).setOnClickListener { applyStatus() }

        load()
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    private fun fmt(v: Double): String = NumberFormat.getNumberInstance(Locale.FRANCE).format(v)

    private fun load() {
        Api.get("order", mapOf("id_order" to orderId.toString())) { result ->
            if (isFinishing) return@get
            result.fold(
                onSuccess = { json -> bind(json.getJSONObject("order")) },
                onFailure = { e ->
                    Toast.makeText(this, "Erreur : ${e.message}", Toast.LENGTH_LONG).show()
                    finish()
                }
            )
        }
        Api.get("statuses") { result ->
            if (isFinishing) return@get
            result.onSuccess { json ->
                statuses = json.getJSONArray("statuses")
            }
        }
    }

    private fun bind(o: JSONObject) {
        findViewById<TextView>(R.id.detail_ref).text =
            o.optString("reference").ifEmpty { "Commande #${o.getInt("id_order")}" }
        findViewById<TextView>(R.id.detail_meta).text = listOf(
            o.optString("date_add"), o.optString("payment")
        ).filter { it.isNotEmpty() }.joinToString(" · ")

        val stateChip = findViewById<TextView>(R.id.detail_state)
        stateChip.text = o.optString("state_name")
        try {
            stateChip.backgroundTintList = android.content.res.ColorStateList.valueOf(
                Color.parseColor("#" + o.optString("state_color", "9E9E9E"))
            )
        } catch (e: Exception) { }

        // Client
        val customerCard = findViewById<LinearLayout>(R.id.detail_customer)
        customerCard.removeAllViews()
        val cust = o.optJSONObject("customer")
        if (cust != null) {
            addLine(customerCard, "${cust.optString("firstname")} ${cust.optString("lastname")}".trim(), true)
            val phone = cust.optString("phone_mobile").ifEmpty { cust.optString("phone") }
            if (phone.isNotEmpty()) {
                val tv = addLine(customerCard, "☎ $phone")
                tv.setOnClickListener {
                    startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                }
            }
            val email = cust.optString("email")
            if (email.isNotEmpty()) {
                val tv = addLine(customerCard, "✉ $email")
                tv.setOnClickListener {
                    startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                }
            }
        } else {
            addLine(customerCard, "Client invité", true)
        }

        // Livraison
        val deliveryCard = findViewById<LinearLayout>(R.id.detail_delivery)
        deliveryCard.removeAllViews()
        val addr = o.optJSONObject("delivery_address")
        if (addr != null) {
            addLine(deliveryCard, "${addr.optString("firstname")} ${addr.optString("lastname")}".trim(), true)
            addr.optString("address1").takeIf { it.isNotEmpty() }?.let { addLine(deliveryCard, it) }
            addr.optString("address2").takeIf { it.isNotEmpty() }?.let { addLine(deliveryCard, it) }
            addLine(deliveryCard, "${addr.optString("postcode")} ${addr.optString("city")}".trim())
            addr.optString("country").takeIf { it.isNotEmpty() }?.let { addLine(deliveryCard, it) }
        }
        o.optString("carrier").takeIf { it.isNotEmpty() }?.let { addLine(deliveryCard, "Transporteur : $it") }

        // Produits
        val products = findViewById<LinearLayout>(R.id.detail_products)
        products.removeAllViews()
        val items = o.getJSONArray("products")
        for (i in 0 until items.length()) {
            val p = items.getJSONObject(i)
            val label = "${p.getInt("quantity")} × ${p.optString("name")}"
            val price = "${fmt(p.getDouble("total_price_tax_incl"))} ${o.optString("currency")}"
            addProductRow(products, label, price)
        }

        // Totaux
        val totals = findViewById<LinearLayout>(R.id.detail_totals)
        totals.removeAllViews()
        addProductRow(totals, "Sous-total", "${fmt(o.getDouble("total_products"))} ${o.optString("currency")}")
        if (o.getDouble("total_shipping") > 0)
            addProductRow(totals, "Livraison", "${fmt(o.getDouble("total_shipping"))} ${o.optString("currency")}")
        if (o.getDouble("total_discount") > 0)
            addProductRow(totals, "Remises", "-${fmt(o.getDouble("total_discount"))} ${o.optString("currency")}")
        addProductRow(totals, "TOTAL", "${fmt(o.getDouble("total_paid"))} ${o.optString("currency")}", bold = true)

        val note = o.optString("note")
        val noteView = findViewById<TextView>(R.id.detail_note)
        if (note.isNotEmpty()) {
            noteView.visibility = View.VISIBLE
            noteView.text = "Note : $note"
        }

        // Historique
        val history = findViewById<LinearLayout>(R.id.detail_history)
        history.removeAllViews()
        val hist = o.getJSONArray("history")
        for (i in (hist.length() - 1) downTo 0) {
            val h = hist.getJSONObject(i)
            addProductRow(history, h.optString("state_name"), h.optString("date_add"))
        }

        // Spinner des statuts
        val list = statuses ?: JSONArray()
        val names = mutableListOf<String>()
        for (i in 0 until list.length()) {
            names.add(list.getJSONObject(i).optString("name"))
        }
        statusSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, names)
        val currentState = o.getInt("current_state")
        for (i in 0 until list.length()) {
            if (list.getJSONObject(i).getInt("id_order_state") == currentState) {
                statusSpinner.setSelection(i)
                break
            }
        }
    }

    private fun applyStatus() {
        val list = statuses
        if (list == null || list.length() == 0) {
            Toast.makeText(this, "Statuts pas encore chargés, réessayez.", Toast.LENGTH_SHORT).show()
            return
        }
        val pos = statusSpinner.selectedItemPosition
        if (pos < 0) return
        val st = list.getJSONObject(pos)
        Api.post(
            "setstatus",
            mapOf(
                "id_order" to orderId.toString(),
                "id_order_state" to st.getInt("id_order_state").toString(),
                "send_email" to if (sendEmail.isChecked) "1" else "0"
            )
        ) { result ->
            if (isFinishing) return@post
            result.fold(
                onSuccess = {
                    Toast.makeText(this, "Statut mis à jour : ${it.optString("state_name")}", Toast.LENGTH_SHORT).show()
                    load()
                },
                onFailure = { e -> Toast.makeText(this, "Échec : ${e.message}", Toast.LENGTH_LONG).show() }
            )
        }
    }

    private fun addLine(parent: LinearLayout, text: String, bold: Boolean = false): TextView {
        val tv = TextView(this)
        tv.text = text
        tv.textSize = 15f
        tv.setPadding(0, 6, 0, 6)
        if (bold) tv.setTypeface(null, android.graphics.Typeface.BOLD)
        parent.addView(tv)
        return tv
    }

    private fun addProductRow(parent: LinearLayout, label: String, value: String, bold: Boolean = false) {
        val row = LinearLayout(this)
        row.orientation = LinearLayout.HORIZONTAL
        row.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        )
        row.setPadding(0, 6, 0, 6)
        val l = TextView(this)
        l.text = label
        l.textSize = 15f
        l.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f)
        val r = TextView(this)
        r.text = value
        r.textSize = 15f
        r.gravity = android.view.Gravity.END
        r.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        if (bold) {
            l.setTypeface(null, android.graphics.Typeface.BOLD)
            r.setTypeface(null, android.graphics.Typeface.BOLD)
        }
        row.addView(l)
        row.addView(r)
        parent.addView(row)
    }
}
