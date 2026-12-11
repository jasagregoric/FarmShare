package si.farmshare.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import si.farmshare.R
import si.farmshare.data.Review
import si.farmshare.databinding.ItemReviewBinding
import si.farmshare.util.Format
import si.farmshare.util.visible

/** Buyers' reviews of a farm (shown on the farm page). */
class ReviewAdapter : ListAdapter<Review, ReviewAdapter.VH>(DIFF) {

    inner class VH(val b: ItemReviewBinding) : RecyclerView.ViewHolder(b.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val r = getItem(position)
        val ctx = holder.itemView.context
        with(holder.b) {
            initial.text = r.buyerName.trim().firstOrNull()?.uppercase() ?: "?"
            stars.text = Format.stars(r.rating)
            meta.text = ctx.getString(R.string.review_meta, r.buyerName, Format.date(r.createdAt))
            comment.text = r.comment
            comment.visible(r.comment.isNotBlank())
            product.text = ctx.getString(R.string.review_product, r.productName)
            product.visible(r.productName.isNotBlank())
        }
    }

    companion object {
        val DIFF = object : DiffUtil.ItemCallback<Review>() {
            override fun areItemsTheSame(a: Review, b: Review) = a.id == b.id
            override fun areContentsTheSame(a: Review, b: Review) = a == b
        }
    }
}
