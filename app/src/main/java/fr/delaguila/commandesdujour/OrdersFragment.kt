package fr.delaguila.commandesdujour

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONObject
import java.text.NumberFormat
import java.util.Locale

class OrdersFragment : Fragment() {

    private lateinit var list: RecyclerView
    private lateinit var refresh: SwipeRefreshLayout
    private lateinit var emptyView: TextView
    private val items = mutableListOf<JSONObject>()
    private lateinit var adapter: OrderAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_list, container, false)
        list = view.findViewById(R.id.list)
        refresh = view.findViewById(R.id.refresh)
        emptyView = view.findViewById(R.id.empty)
        list.layoutManager = LinearLayoutManager(requireContext())
        list.addItemDecoration(DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL))
        adapter = OrderAdapter(items) { order ->
            startActivity(
                Intent(requireContext(), OrderDetailActivity::class.java)
                    .putExtra("id_order", order.getInt("id_order"))
            )
        }
        list.adapter = adapter
        refresh.setOnRefreshListener { reload() }
        reload()
        return view
    }

    fun reload() {
        refresh.isRefreshing = true
        val date = (activity as? MainActivity)?.currentDate() ?: ""
        Api.get("orders", mapOf("date" to date)) { result ->
            if (!isAdded) return@get
            refresh.isRefreshing = false
            result.fold(
                onSuccess = { json ->
                    (activity as? MainActivity)?.showPaidTotal(json)
                    items.clear()
                    val arr = json.getJSONArray("orders")
                    for (i in 0 until arr.length()) items.add(arr.getJSONObject(i))
                    adapter.notifyDataSetChanged()
                    emptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    emptyView.text = if (date.isEmpty()) "Aucune commande." else "Aucune commande le ${date}."
                },
                onFailure = { e ->
                    emptyView.visibility = View.VISIBLE
                    emptyView.text = "Erreur : ${e.message}"
                }
            )
        }
    }
}

class OrderAdapter(
    private val items: List<JSONObject>,
    private val onClick: (JSONObject) -> Unit
) : RecyclerView.Adapter<OrderAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val time: TextView = view.findViewById(R.id.order_time)
        val ref: TextView = view.findViewById(R.id.order_ref)
        val customer: TextView = view.findViewById(R.id.order_customer)
        val detail: TextView = view.findViewById(R.id.order_detail)
        val amount: TextView = view.findViewById(R.id.order_amount)
        val state: TextView = view.findViewById(R.id.order_state)
        val phone: View = view.findViewById(R.id.order_phone)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_order, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val o = items[position]
        holder.time.text = o.optString("date_add").substringAfter(' ').substringBeforeLast(':')
        holder.ref.text = o.optString("reference").ifEmpty { "Commande #${o.getInt("id_order")}" }
        val name = "${o.optString("customer_firstname")} ${o.optString("customer_lastname")}".trim()
        holder.customer.text = name.ifEmpty { "Client inconnu" }
        val city = o.optString("city")
        val payment = o.optString("payment")
        holder.detail.text = listOf(city, payment).filter { it.isNotEmpty() }.joinToString(" · ")
        val price = NumberFormat.getNumberInstance(Locale.FRANCE).format(o.getDouble("total_paid"))
        holder.amount.text = "$price ${o.optString("currency")}"
        holder.state.text = o.optString("state_name")
        val colorHex = o.optString("state_color").ifEmpty { "9E9E9E" }
        try {
            holder.state.backgroundTintList = android.content.res.ColorStateList.valueOf(
                Color.parseColor("#$colorHex")
            )
        } catch (e: Exception) { /* couleur invalide : garde le fond par défaut */ }
        val phone = o.optString("customer_phone_mobile").ifEmpty { o.optString("customer_phone") }
        holder.phone.visibility = if (phone.isNotEmpty()) View.VISIBLE else View.GONE
        holder.phone.setOnClickListener {
            holder.itemView.context.startActivity(
                Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
            )
        }
        holder.itemView.setOnClickListener { onClick(o) }
    }
}
