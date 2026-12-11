package si.farmshare.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import si.farmshare.R
import si.farmshare.data.Order
import si.farmshare.data.OrderStatus
import si.farmshare.data.Repo
import si.farmshare.databinding.DialogRateFarmBinding
import si.farmshare.databinding.FragmentOrdersBinding
import si.farmshare.util.Format
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

/** List of orders – "My orders" for a buyer, "Received orders" for a farmer. */
class OrdersFragment : Fragment() {

    companion object {
        private const val ARG_FARMER = "farmer"
        fun newInstance(farmerMode: Boolean) = OrdersFragment().apply {
            arguments = bundleOf(ARG_FARMER to farmerMode)
        }
    }

    private var _b: FragmentOrdersBinding? = null
    private val b get() = _b!!
    private var registration: ListenerRegistration? = null
    private var allOrders: List<Order> = emptyList()
    private lateinit var adapter: OrderAdapter

    private val farmerMode get() = arguments?.getBoolean(ARG_FARMER) ?: false

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentOrdersBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = OrderAdapter(
            farmerMode = farmerMode,
            onAction = ::confirmChange,
            onCall = { phone -> startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))) },
            onRate = ::showRateDialog
        )
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter
        b.filterGroup.setOnCheckedStateChangeListener { _, _ -> render() }
        if (!farmerMode) b.empty.setText(R.string.no_orders_buyer)

        val uid = Repo.currentUid ?: return
        val onChange: (List<Order>) -> Unit = { allOrders = it; render() }
        val onError: (Exception) -> Unit = { context?.toast(it.userMessage()) }
        registration = if (farmerMode) Repo.listenFarmOrders(uid, onChange, onError)
        else Repo.listenBuyerOrders(uid, onChange, onError)
    }

    private fun render() {
        val binding = _b ?: return
        val onlyActive = binding.filterGroup.checkedChipId == R.id.chipActive
        // "Active" also keeps picked-up orders the buyer hasn't rated yet, so the rating isn't forgotten.
        val shown = if (onlyActive) allOrders.filter { it.statusEnum.isActive || (!farmerMode && it.canBeRated) } else allOrders
        adapter.submitList(shown)
        binding.empty.visible(shown.isEmpty())

        val active = allOrders.filter { it.statusEnum.isActive }
        binding.summary.text = getString(
            R.string.orders_summary, active.size, Format.price(active.sumOf { it.totalPrice })
        )
    }

    private fun confirmChange(order: Order, newStatus: OrderStatus) {
        val reduced = order.statusEnum == OrderStatus.REDUCED
        val message = when {
            reduced && newStatus == OrderStatus.CONFIRMED -> getString(
                R.string.confirm_accept_reduced,
                Format.qty(order.quantity, order.unit), order.productName,
                Format.qty(order.originalQuantity ?: order.quantity, order.unit)
            )
            reduced && newStatus == OrderStatus.CANCELLED -> getString(R.string.confirm_decline_reduced, order.productName)
            else -> getString(R.string.confirm_status, order.productName, getString(newStatus.labelRes))
        }
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(message)
            .setPositiveButton(R.string.yes) { _, _ -> changeStatus(order, newStatus) }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    /** Star rating (1–5) and an optional comment for the farm of a picked-up order. */
    private fun showRateDialog(order: Order) {
        val d = DialogRateFarmBinding.inflate(layoutInflater)
        val labels = resources.getStringArray(R.array.rating_labels)
        d.subtitle.text = getString(R.string.rate_farm_subtitle, order.productName)
        d.ratingLabel.text = labels[0]
        d.ratingBar.setOnRatingBarChangeListener { _, rating, _ ->
            d.ratingLabel.text = labels[rating.toInt().coerceIn(0, 5)]
            d.ratingLabel.setTextColor(requireContext().getColor(if (rating >= 1) R.color.text_primary else R.color.text_secondary))
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.rate_farm_title, order.farmName))
            .setView(d.root)
            .setPositiveButton(R.string.review_submit, null) // set below so the dialog stays open without stars
            .setNegativeButton(R.string.cancel, null)
            .show()
        dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val stars = d.ratingBar.rating.toInt()
            if (stars < 1) {
                d.ratingLabel.setTextColor(requireContext().getColor(R.color.danger))
                return@setOnClickListener
            }
            dialog.dismiss()
            viewLifecycleOwner.lifecycleScope.launch {
                try {
                    Repo.submitReview(order, stars, d.inputComment.text.toString().trim())
                    context?.toast(getString(R.string.review_thanks))
                } catch (e: Exception) {
                    context?.toast(e.userMessage())
                }
            }
        }
    }

    private fun changeStatus(order: Order, newStatus: OrderStatus) {
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                Repo.updateOrderStatus(order.id, newStatus)
            } catch (e: Exception) {
                context?.toast(e.userMessage())
            }
        }
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        _b = null
        super.onDestroyView()
    }
}
