package si.farmshare.ui

import android.content.res.ColorStateList
import android.location.Location
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import si.farmshare.R
import si.farmshare.data.Categories
import si.farmshare.data.Farm
import si.farmshare.data.Product
import si.farmshare.databinding.ItemProductBinding
import si.farmshare.util.Format
import si.farmshare.util.ImageUtils

/**
 * List of products – used for the buyer (browse, farm page) and for the farmer (my products).
 * Each product shows how much has already been ordered and how much is still available.
 */
class ProductAdapter(
    private val showFarm: Boolean = true,
    private val onClick: (Product) -> Unit
) : ListAdapter<Product, ProductAdapter.VH>(DIFF) {

    /** Farms by ID, used to show each farm's average rating next to its name. */
    var farms: Map<String, Farm> = emptyMap()
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    /** The user's location, used to show the distance to the farm. */
    var userLocation: Location? = null
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    inner class VH(val b: ItemProductBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemProductBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = getItem(position)
        val ctx = holder.itemView.context
        with(holder.b) {
            name.text = p.name
            price.text = ctx.getString(R.string.price_per_unit, Format.price(p.price), Format.unit(p.unit))

            // "Farm name · ★ 4.5 (12) · 3.2 km"
            farm.text = if (!showFarm) Categories.label(p.category) else {
                val parts = mutableListOf(p.farmName)
                farms[p.farmId]?.takeIf { it.ratingCount > 0 }?.let {
                    parts += "★ " + ctx.getString(R.string.rating_value, Format.rating(it.averageRating), it.ratingCount)
                }
                Format.distanceBetween(userLocation, p.lat, p.lng)?.let { parts += Format.distance(it) }
                parts.joinToString(" · ")
            }
            harvest.text = ctx.getString(
                if (p.harvested) R.string.available_now_value else R.string.harvest_date_value,
                Format.date(p.harvestDate)
            )
            // Badge: green "Available now" for harvested products, neutral for pre-orders.
            harvest.setTextColor(
                ContextCompat.getColor(ctx, if (p.harvested) R.color.success_text else R.color.text_secondary)
            )
            harvest.backgroundTintList = ColorStateList.valueOf(
                ContextCompat.getColor(ctx, if (p.harvested) R.color.success_container else R.color.surface_variant)
            )

            progressOrdered.progress = p.orderedPercent
            quantities.text = ctx.getString(
                R.string.ordered_available,
                Format.qty(p.orderedQuantity), Format.qty(p.totalQuantity, p.unit),
                Format.qty(p.availableQuantity, p.unit)
            )
            ImageUtils.show(image, p.imageBase64)
            root.setOnClickListener { onClick(p) }
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Product>() {
            override fun areItemsTheSame(a: Product, b: Product) = a.id == b.id
            override fun areContentsTheSame(a: Product, b: Product) = a == b
        }
    }
}
