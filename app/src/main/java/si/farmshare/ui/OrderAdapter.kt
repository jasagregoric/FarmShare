package si.farmshare.ui

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import si.farmshare.R
import si.farmshare.data.Order
import si.farmshare.data.OrderStatus
import si.farmshare.databinding.ItemOrderBinding
import si.farmshare.util.Format
import si.farmshare.util.visible

/**
 * List of orders. The buttons depend on the role and status:
 *  farmer: Placed -> Confirm / Reject, Confirmed -> Ready, Ready -> Picked up
 *  buyer:  Placed or Confirmed -> Cancel order,
 *          Reduced (smaller harvest) -> Accept / Decline
 */
class OrderAdapter(
    private val farmerMode: Boolean,
    private val onAction: (Order, OrderStatus) -> Unit,
    private val onCall: (String) -> Unit,
    private val onRate: (Order) -> Unit = {}
) : ListAdapter<Order, OrderAdapter.VH>(DIFF) {

    inner class VH(val b: ItemOrderBinding) : RecyclerView.ViewHolder(b.root)

    /** A possible status change with its button label. */
    private data class Action(val target: OrderStatus, @StringRes val label: Int)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemOrderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val o = getItem(position)
        val ctx = holder.itemView.context
        val status = o.statusEnum
        with(holder.b) {
            product.text = o.productName
            this.status.setText(status.labelRes)
            this.status.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, status.pillColorRes))
            this.status.setTextColor(ContextCompat.getColor(ctx, status.textColorRes))
            amount.text = if (o.wasReduced && status != OrderStatus.REJECTED) {
                ctx.getString(
                    R.string.amount_reduced,
                    Format.qty(o.quantity, o.unit), Format.qty(o.originalQuantity ?: o.quantity, o.unit),
                    Format.price(o.totalPrice)
                )
            } else {
                "${Format.qty(o.quantity, o.unit)} · ${Format.price(o.totalPrice)}"
            }
            party.text = if (farmerMode) {
                ctx.getString(R.string.buyer_value, o.buyerName)
            } else {
                ctx.getString(R.string.farm_value, o.farmName)
            }
            dates.text = ctx.getString(
                R.string.order_dates, Format.date(o.createdAt), Format.date(o.pickupDate)
            )
            note.text = o.note
            note.visible(o.note.isNotBlank())

            // Message about a smaller harvest
            farmerMessage.text = when {
                status == OrderStatus.REDUCED && farmerMode -> ctx.getString(R.string.waiting_for_buyer)
                // Written in the reader's language from the order's own numbers.
                status == OrderStatus.REDUCED -> ctx.getString(
                    R.string.msg_reduced,
                    Format.qty(o.quantity, o.unit), Format.qty(o.originalQuantity ?: o.quantity, o.unit)
                )
                status == OrderStatus.REJECTED && o.originalQuantity != null -> ctx.getString(R.string.msg_rejected_shortage)
                o.wasReduced -> ctx.getString(R.string.reduced_info, Format.qty(o.originalQuantity ?: 0.0, o.unit))
                else -> ""
            }
            farmerMessage.visible(farmerMessage.text.isNotBlank())
            // Orange while something still needs attention, green once the reduced order was settled.
            val attention = status == OrderStatus.REDUCED || status == OrderStatus.REJECTED
            farmerMessage.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(ctx, if (attention) R.color.warning_container else R.color.success_container)
            )
            farmerMessage.setTextColor(ContextCompat.getColor(ctx, if (attention) R.color.warning_text else R.color.success_text))
            TextViewCompat.setCompoundDrawableTintList(
                farmerMessage,
                ColorStateList.valueOf(ContextCompat.getColor(ctx, if (attention) R.color.warning else R.color.success))
            )

            btnCall.visible(farmerMode && o.buyerPhone.isNotBlank())
            btnCall.setOnClickListener { onCall(o.buyerPhone) }

            // Possible status changes
            val (primary, secondary) = when {
                farmerMode && status == OrderStatus.PLACED ->
                    Action(OrderStatus.CONFIRMED, R.string.action_confirm) to Action(OrderStatus.REJECTED, R.string.action_reject)
                farmerMode && status == OrderStatus.CONFIRMED ->
                    Action(OrderStatus.READY, R.string.action_ready) to null
                farmerMode && status == OrderStatus.READY ->
                    Action(OrderStatus.PICKED_UP, R.string.action_picked_up) to null
                !farmerMode && status == OrderStatus.REDUCED ->
                    Action(OrderStatus.CONFIRMED, R.string.action_accept) to Action(OrderStatus.CANCELLED, R.string.action_decline)
                !farmerMode && (status == OrderStatus.PLACED || status == OrderStatus.CONFIRMED) ->
                    null to Action(OrderStatus.CANCELLED, R.string.action_cancel)
                else -> null to null
            }
            bindButton(btnPrimary, primary, o)
            bindButton(btnSecondary, secondary, o)

            // Rating: the buyer rates the farm after pickup; both sides then see the stars.
            val rateNow = !farmerMode && o.canBeRated
            if (rateNow) {
                btnPrimary.visible(true)
                btnPrimary.setText(R.string.rate_farm)
                btnPrimary.setOnClickListener { onRate(o) }
            }
            val rating = o.rating
            ratingText.visible(rating != null)
            if (rating != null) {
                ratingText.text = ctx.getString(
                    if (farmerMode) R.string.buyer_rating else R.string.your_rating, Format.stars(rating)
                )
            }
            actions.visible(primary != null || secondary != null || rateNow || btnCall.visibility == View.VISIBLE)
        }
    }

    private fun bindButton(button: MaterialButton, action: Action?, order: Order) {
        button.visible(action != null)
        if (action == null) return
        button.setText(action.label)
        button.setOnClickListener { onAction(order, action.target) }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Order>() {
            override fun areItemsTheSame(a: Order, b: Order) = a.id == b.id
            override fun areContentsTheSame(a: Order, b: Order) = a == b
        }
    }
}
