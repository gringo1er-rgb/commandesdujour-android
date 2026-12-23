package fr.delaguila.commandesdujour

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONObject

class SearchActivity : AppCompatActivity() {

    private val results = mutableListOf<Pair<String, JSONObject>>() // "order"/"customer" + json
    private lateinit var adapter: SearchResultAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        setContentView(R.layout.activity_search)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = "Recherche"

        val field = findViewById<EditText>(R.id.search_input)
        val list = findViewById<RecyclerView>(R.id.search_results)
        val empty = findViewById<TextView>(R.id.search_empty)
        list.layoutManager = LinearLayoutManager(this)
        list.addItemDecoration(DividerItemDecoration(this, DividerItemDecoration.VERTICAL))
        adapter = SearchResultAdapter(results) { type, obj ->
            if (type == "order") {
                startActivity(
                    Intent(this, OrderDetailActivity::class.java)
                        .putExtra("id_order", obj.getInt("id_order"))
                )
            } else {
                val phone = obj.optString("phone_mobile").ifEmpty { obj.optString("phone") }
                if (phone.isNotEmpty()) {
                    startActivity(Intent(Intent.ACTION_DIAL, android.net.Uri.parse("tel:$phone")))
                }
            }
        }
        list.adapter = adapter

        fun doSearch() {
            val q = field.text.toString().trim()
            if (q.length < 2) {
                empty.text = "Tapez au moins 2 caractères."
                return
            }
            empty.text = "Recherche…"
            Api.get("search", mapOf("q" to q)) { result ->
                if (isFinishing) return@get
                result.fold(
                    onSuccess = { json ->
                        results.clear()
                        val orders = json.getJSONArray("orders")
                        for (i in 0 until orders.length()) results.add("order" to orders.getJSONObject(i))
                        val customers = json.getJSONArray("customers")
                        for (i in 0 until customers.length()) results.add("customer" to customers.getJSONObject(i))
                        adapter.notifyDataSetChanged()
                        empty.visibility = if (results.isEmpty()) TextView.VISIBLE else TextView.GONE
                        if (results.isEmpty()) empty.text = "Aucun résultat pour « $q »."
                    },
                    onFailure = { e ->
                        empty.text = "Erreur : ${e.message}"
                    }
                )
            }
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(field.windowToken, 0)
        }

        findViewById<Button>(R.id.search_go).setOnClickListener { doSearch() }
        field.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSearch()
                true
            } else false
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}

class SearchResultAdapter(
    private val items: List<Pair<String, JSONObject>>,
    private val onClick: (String, JSONObject) -> Unit
) : RecyclerView.Adapter<SearchResultAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.result_title)
        val subtitle: TextView = view.findViewById(R.id.result_subtitle)
        val kind: TextView = view.findViewById(R.id.result_kind)
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): VH {
        val v = android.view.LayoutInflater.from(parent.context).inflate(R.layout.item_search_result, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val (type, obj) = items[position]
        if (type == "order") {
            holder.kind.text = "Commande"
            holder.title.text = obj.optString("reference").ifEmpty { "#${obj.getInt("id_order")}" } +
                " — ${obj.optString("customer_firstname")} ${obj.optString("customer_lastname")}".trim()
            holder.subtitle.text = "${obj.optString("date_add")} · ${obj.optDouble("total_paid")} ${obj.optString("currency")} · ${obj.optString("state_name")}"
        } else {
            holder.kind.text = "Client"
            holder.title.text = "${obj.optString("firstname")} ${obj.optString("lastname")}".trim()
            holder.subtitle.text = listOf(
                obj.optString("email"), obj.optString("phone_mobile").ifEmpty { obj.optString("phone") }
            ).filter { it.isNotEmpty() }.joinToString(" · ")
        }
        holder.itemView.setOnClickListener { onClick(type, obj) }
    }
}
