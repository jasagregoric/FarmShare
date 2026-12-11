package si.farmshare.farmer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.firebase.firestore.ListenerRegistration
import si.farmshare.R
import si.farmshare.data.Farm
import si.farmshare.data.Order
import si.farmshare.data.OrderStatus
import si.farmshare.data.Repo
import si.farmshare.databinding.FragmentStatsBinding
import si.farmshare.databinding.ItemTopProductBinding
import si.farmshare.ui.MonthlyBarChartView
import si.farmshare.util.Format
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible
import java.util.Calendar

/**
 * Farmer statistics: headline numbers, the value of orders per month (last 6 months,
 * picked up vs. still open) and the most ordered products.
 * Everything is computed on the device from the farm's orders.
 */
class StatsFragment : Fragment() {

    companion object {
        private const val MONTHS = 6
        private const val TOP_PRODUCTS = 5
    }

    private var _b: FragmentStatsBinding? = null
    private val b get() = _b!!
    private val registrations = mutableListOf<ListenerRegistration>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentStatsBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val uid = Repo.currentUid ?: return
        registrations += Repo.listenFarmOrders(uid, ::showOrders) { context?.toast(it.userMessage()) }
        registrations += Repo.listenFarm(uid, ::showRating)
    }

    private fun showOrders(all: List<Order>) {
        val binding = _b ?: return
        // Cancelled and rejected orders were never sold, so they don't count.
        val orders = all.filter { it.statusEnum != OrderStatus.CANCELLED && it.statusEnum != OrderStatus.REJECTED }
        val pickedUp = orders.filter { it.statusEnum == OrderStatus.PICKED_UP }

        binding.statSold.text = Format.price(pickedUp.sumOf { it.totalPrice })
        binding.statOrders.text = orders.size.toString()
        binding.empty.visible(orders.isEmpty())
        binding.cardMonths.visible(orders.isNotEmpty())
        binding.cardTop.visible(orders.isNotEmpty())

        binding.chart.months = monthlyTotals(orders)
        showTopProducts(orders)
    }

    /** Last [MONTHS] months (oldest first) by the month the order was placed. */
    private fun monthlyTotals(orders: List<Order>): List<MonthlyBarChartView.Month> {
        val cal = Calendar.getInstance()
        fun key(c: Calendar) = c.get(Calendar.YEAR) * 12 + c.get(Calendar.MONTH)
        val byMonth = orders.groupBy { o ->
            o.createdAt?.toDate()?.let { cal.time = it; key(cal) } ?: key(Calendar.getInstance())
        }
        val month = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(MONTHS - 1))
        }
        return (0 until MONTHS).map {
            val inMonth = byMonth[key(month)].orEmpty()
            MonthlyBarChartView.Month(
                label = Format.monthShort(month.time),
                pickedUp = inMonth.filter { it.statusEnum == OrderStatus.PICKED_UP }.sumOf { it.totalPrice },
                open = inMonth.filter { it.statusEnum.isActive }.sumOf { it.totalPrice }
            ).also { month.add(Calendar.MONTH, 1) }
        }
    }

    /** Top products by order value; the bar length is relative to the best one. */
    private fun showTopProducts(orders: List<Order>) {
        val binding = _b ?: return
        data class Total(val name: String, val unit: String, val quantity: Double, val value: Double)

        val top = orders.groupBy { it.productId }
            .map { (_, list) ->
                Total(list.first().productName, list.first().unit, list.sumOf { it.quantity }, list.sumOf { it.totalPrice })
            }
            .sortedByDescending { it.value }
            .take(TOP_PRODUCTS)
        val best = top.firstOrNull()?.value?.takeIf { it > 0 } ?: 1.0

        binding.topList.removeAllViews()
        for (t in top) {
            val row = ItemTopProductBinding.inflate(layoutInflater, binding.topList, true)
            row.name.text = t.name
            row.value.text = getString(R.string.top_product_value, Format.qty(t.quantity, t.unit), Format.price(t.value))
            row.bar.progress = ((t.value / best) * 1000).toInt().coerceIn(8, 1000)
        }
    }

    private fun showRating(farm: Farm?) {
        val binding = _b ?: return
        binding.statRating.text = if (farm != null && farm.ratingCount > 0) {
            "★ " + Format.rating(farm.averageRating)
        } else {
            "–"
        }
    }

    override fun onDestroyView() {
        registrations.forEach { it.remove() }
        registrations.clear()
        _b = null
        super.onDestroyView()
    }
}
