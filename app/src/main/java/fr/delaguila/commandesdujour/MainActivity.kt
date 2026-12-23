package fr.delaguila.commandesdujour

import android.app.DatePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.tabs.TabLayout
import com.google.android.material.tabs.TabLayoutMediator
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var pager: ViewPager2
    private lateinit var pagerAdapter: PagerAdapter
    private val cal = Calendar.getInstance()

    fun currentDate(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

    fun displayDate(): String = SimpleDateFormat("EEEE d MMMM", Locale.FRANCE).format(cal.time)

    inner class PagerAdapter : FragmentStateAdapter(this) {
        val fragments = arrayOfNulls<Fragment>(2)
        override fun getItemCount() = 2
        override fun createFragment(position: Int): Fragment {
            val f: Fragment = if (position == 0) OrdersFragment() else CustomersFragment()
            fragments[position] = f
            return f
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        if (!Prefs.isConfigured()) {
            startActivity(Intent(this, ConfigActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_main)

        val toolbar = findViewById<MaterialToolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.title = Prefs.shopName.ifEmpty { getString(R.string.app_name) }

        pager = findViewById(R.id.pager)
        pagerAdapter = PagerAdapter()
        pager.adapter = pagerAdapter
        pager.offscreenPageLimit = 1
        val tabs = findViewById<TabLayout>(R.id.tabs)
        TabLayoutMediator(tabs, pager) { tab, position ->
            tab.text = if (position == 0) getString(R.string.tab_orders) else getString(R.string.tab_customers)
        }.attach()

        refreshAll()
    }

    fun refreshAll() {
        (pagerAdapter.fragments.getOrNull(0) as? OrdersFragment)?.reload()
        (pagerAdapter.fragments.getOrNull(1) as? CustomersFragment)?.reload()
    }

    fun showPaidTotal(json: org.json.JSONObject) {
        val nf = java.text.NumberFormat.getNumberInstance(Locale.FRANCE)
        nf.minimumFractionDigits = 2

        fun fmtMap(obj: org.json.JSONObject?): String {
            if (obj == null || obj.length() == 0) return "0,00"
            if (obj.length() == 1) {
                val iso = obj.keys().next()
                return "${nf.format(obj.getDouble(iso))} $iso"
            }
            return buildString {
                for (k in obj.keys()) append("${nf.format(obj.getDouble(k))} $k ·")
                setLength(length - 1)
            }
        }

        val subtitle = "Jour : ${fmtMap(json.optJSONObject("paid_by_currency"))}" +
            " · Mois : ${fmtMap(json.optJSONObject("month_paid_by_currency"))}"
        runOnUiThread { supportActionBar?.subtitle = subtitle }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onPrepareOptionsMenu(menu: Menu): Boolean {
        menu.findItem(R.id.action_date)?.title = displayDate()
        return super.onPrepareOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_date -> {
                DatePickerDialog(
                    this,
                    { _, y, m, d ->
                        cal.set(y, m, d)
                        invalidateOptionsMenu()
                        refreshAll()
                    },
                    cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)
                ).apply { setTitle("Choisir une date") }.show()
                true
            }
            R.id.action_search -> {
                startActivity(Intent(this, SearchActivity::class.java))
                true
            }
            R.id.action_settings -> {
                startActivity(Intent(this, ConfigActivity::class.java).putExtra("manual", true))
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }
}
