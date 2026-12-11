package si.farmshare.buyer

import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import si.farmshare.R
import si.farmshare.data.Categories
import si.farmshare.data.Farm
import si.farmshare.data.Product
import si.farmshare.data.Repo
import si.farmshare.databinding.ActivityProductDetailBinding
import si.farmshare.util.Format
import si.farmshare.util.ImageUtils
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

/**
 * Product details and placing an order (buyer). A product that is not harvested yet
 * is pre-ordered; an already harvested one can be ordered for pickup right away.
 */
class ProductDetailActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_ID = "product_id"
        fun intent(context: Context, productId: String) =
            Intent(context, ProductDetailActivity::class.java).putExtra(EXTRA_ID, productId)
    }

    private lateinit var b: ActivityProductDetailBinding
    private var registration: ListenerRegistration? = null
    private var farmRegistration: ListenerRegistration? = null
    private var product: Product? = null
    private var farm: Farm? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityProductDetailBinding.inflate(layoutInflater)
        setContentView(b.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val id = intent.getStringExtra(EXTRA_ID) ?: return finish()
        registration = Repo.listenProduct(id) { p ->
            if (p == null) {
                toast(getString(R.string.product_missing))
                finish()
            } else {
                product = p
                if (farmRegistration == null) {
                    farmRegistration = Repo.listenFarm(p.farmId) { f ->
                        farm = f
                        product?.let(::showFarmButton)
                    }
                }
                show(p)
            }
        }

        b.inputQuantity.doAfterTextChanged { updateTotal() }
        b.btnOrder.setOnClickListener { placeOrder() }
    }

    private fun show(p: Product) {
        title = p.name
        ImageUtils.show(b.image, p.imageBase64)
        b.name.text = p.name
        b.price.text = getString(R.string.price_per_unit, Format.price(p.price), Format.unit(p.unit))
        showFarmButton(p)
        b.btnFarm.setOnClickListener { startActivity(FarmActivity.intent(this, p.farmId)) }
        b.info.text = getString(
            if (p.harvested) R.string.product_info_harvested else R.string.product_info,
            Categories.label(p.category), Format.date(p.harvestDate)
        )
        val planned = p.plannedQuantity
        if (p.harvested && planned != null && planned != p.totalQuantity) {
            b.info.append(
                "\n" + getString(
                    R.string.planned_harvested_value, Format.qty(planned, p.unit), Format.qty(p.totalQuantity, p.unit)
                )
            )
        }
        b.description.text = p.description
        b.description.visible(p.description.isNotBlank())

        b.progressOrdered.progress = p.orderedPercent
        b.quantities.text = getString(
            R.string.ordered_available,
            Format.qty(p.orderedQuantity), Format.qty(p.totalQuantity, p.unit),
            Format.qty(p.availableQuantity, p.unit)
        )
        b.layoutQuantity.hint = getString(R.string.quantity_unit, Format.unit(p.unit))
        b.orderSection.setText(if (p.harvested) R.string.order_now_section else R.string.preorder)
        b.badge.setText(if (p.harvested) R.string.badge_available_now else R.string.badge_preorder)
        b.badge.setTextColor(getColor(if (p.harvested) R.color.success_text else R.color.warning_text))

        val soldOut = p.availableQuantity <= 0 || !p.active
        b.btnOrder.isEnabled = !soldOut
        b.btnOrder.setText(
            when {
                soldOut -> R.string.sold_out
                p.harvested -> R.string.place_order_now
                else -> R.string.place_preorder
            }
        )
        updateTotal()
    }

    /** "Farm name · ★ 4.5 (12)" */
    private fun showFarmButton(p: Product) {
        val f = farm
        b.btnFarm.text = if (f != null && f.ratingCount > 0) {
            p.farmName + " · ★ " + getString(R.string.rating_value, Format.rating(f.averageRating), f.ratingCount)
        } else {
            p.farmName
        }
    }

    private fun updateTotal() {
        val p = product ?: return
        val qty = Format.parseNumber(b.inputQuantity.text?.toString())
        b.total.text = if (qty != null && qty > 0) getString(R.string.total_value, Format.price(qty * p.price)) else ""
    }

    private fun placeOrder() {
        val p = product ?: return
        b.layoutQuantity.error = null
        val qty = Format.parseNumber(b.inputQuantity.text?.toString())
        if (qty == null || qty <= 0) {
            b.layoutQuantity.error = getString(R.string.err_quantity)
            return
        }
        when {
            qty > p.availableQuantity -> {
                b.layoutQuantity.error = getString(R.string.err_too_much, Format.qty(p.availableQuantity, p.unit))
                return
            }
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirm_order_title)
            .setMessage(
                if (p.harvested) getString(
                    R.string.confirm_order_now_msg, Format.qty(qty, p.unit), p.name, Format.price(qty * p.price)
                ) else getString(
                    R.string.confirm_order_msg, Format.qty(qty, p.unit), p.name,
                    Format.price(qty * p.price), Format.date(p.harvestDate)
                )
            )
            .setPositiveButton(if (p.harvested) R.string.place_order_now else R.string.place_preorder) { _, _ -> submit(p, qty) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun submit(p: Product, qty: Double) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                Repo.placeOrder(p.id, qty, b.inputNote.text.toString().trim())
                MaterialAlertDialogBuilder(this@ProductDetailActivity)
                    .setTitle(R.string.order_placed_title)
                    .setMessage(R.string.order_placed_msg)
                    .setPositiveButton(R.string.ok) { _, _ -> finish() }
                    .setCancelable(false)
                    .show()
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        b.progress.visible(loading)
        b.btnOrder.isEnabled = !loading
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onDestroy() {
        registration?.remove()
        farmRegistration?.remove()
        super.onDestroy()
    }
}
