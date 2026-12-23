package fr.delaguila.commandesdujour

import android.app.AlertDialog
import android.content.Intent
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

class CustomersFragment : Fragment() {

    private lateinit var list: RecyclerView
    private lateinit var refresh: SwipeRefreshLayout
    private lateinit var emptyView: TextView
    private val items = mutableListOf<JSONObject>()
    private lateinit var adapter: CustomerAdapter

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val view = inflater.inflate(R.layout.fragment_list, container, false)
        list = view.findViewById(R.id.list)
        refresh = view.findViewById(R.id.refresh)
        emptyView = view.findViewById(R.id.empty)
        list.layoutManager = LinearLayoutManager(requireContext())
        list.addItemDecoration(DividerItemDecoration(requireContext(), DividerItemDecoration.VERTICAL))
        adapter = CustomerAdapter(items) { c -> showActions(c) }
        list.adapter = adapter
        refresh.setOnRefreshListener { reload() }
        reload()
        return view
    }

    fun reload() {
        refresh.isRefreshing = true
        val date = (activity as? MainActivity)?.currentDate() ?: ""
        Api.get("customers", mapOf("date" to date)) { result ->
            if (!isAdded) return@get
            refresh.isRefreshing = false
            result.fold(
                onSuccess = { json ->
                    items.clear()
                    val arr = json.getJSONArray("customers")
                    for (i in 0 until arr.length()) items.add(arr.getJSONObject(i))
                    adapter.notifyDataSetChanged()
                    emptyView.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    emptyView.text = if (date.isEmpty()) "Aucun nouveau client." else "Aucun nouveau client le ${date}."
                },
                onFailure = { e ->
                    emptyView.visibility = View.VISIBLE
                    emptyView.text = "Erreur : ${e.message}"
                }
            )
        }
    }

    private fun showActions(c: JSONObject) {
        val name = "${c.optString("firstname")} ${c.optString("lastname")}".trim()
        val phone = c.optString("phone_mobile").ifEmpty { c.optString("phone") }
        val email = c.optString("email")
        val options = mutableListOf<String>()
        if (phone.isNotEmpty()) options.add("Appeler ${phone}")
        if (email.isNotEmpty()) options.add("Écrire à ${email}")
        if (options.isEmpty()) {
            AlertDialog.Builder(requireContext())
                .setTitle(name)
                .setMessage("Aucun téléphone ni e-mail enregistré.")
                .setPositiveButton("Fermer", null).show()
            return
        }
        AlertDialog.Builder(requireContext())
            .setTitle(name)
            .setItems(options.toTypedArray()) { _, which ->
                val choice = options[which]
                try {
                    when {
                        choice.startsWith("Appeler") ->
                            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")))
                        else ->
                            startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")))
                    }
                } catch (e: Exception) {
                    android.widget.Toast.makeText(requireContext(), "Impossible : ${e.message}", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }
}

class CustomerAdapter(
    private val items: List<JSONObject>,
    private val onClick: (JSONObject) -> Unit
) : RecyclerView.Adapter<CustomerAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val name: TextView = view.findViewById(R.id.customer_name)
        val contact: TextView = view.findViewById(R.id.customer_contact)
        val meta: TextView = view.findViewById(R.id.customer_meta)
        val time: TextView = view.findViewById(R.id.customer_time)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_customer, parent, false)
        return VH(v)
    }

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val c = items[position]
        val name = "${c.optString("firstname")} ${c.optString("lastname")}".trim()
        holder.name.text = name.ifEmpty { "Client #${c.getInt("id_customer")}" }
        val phone = c.optString("phone_mobile").ifEmpty { c.optString("phone") }
        val email = c.optString("email")
        holder.contact.text = listOf(phone, email).filter { it.isNotEmpty() }.joinToString(" · ")
        val spent = NumberFormat.getNumberInstance(Locale.FRANCE).format(c.getDouble("total_spent"))
        val nb = c.getInt("nb_orders")
        holder.meta.text = "$nb commande${if (nb > 1) "s" else ""} · $spent €" +
            (c.optString("city").takeIf { it.isNotEmpty() }?.let { " · $it" } ?: "")
        holder.time.text = c.optString("date_add").substringAfter(' ').substringBeforeLast(':')
        holder.itemView.setOnClickListener { onClick(c) }
    }
}
