package si.farmshare.farmer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.res.ColorStateList
import android.os.Bundle
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import si.farmshare.R
import si.farmshare.data.Categories
import si.farmshare.data.HarvestResult
import si.farmshare.data.Product
import si.farmshare.data.Repo
import si.farmshare.data.Units
import si.farmshare.databinding.ActivityEditProductBinding
import si.farmshare.databinding.DialogRecordHarvestBinding
import si.farmshare.util.Format
import si.farmshare.util.ImageUtils
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible
import java.io.File
import java.util.Date

/**
 * Publishing a new product or editing an existing one (farmer).
 * The farmer takes the product photo with the phone camera or picks it from the gallery.
 *
 * A new product can be published as "already harvested" – then it is on sale
 * right away instead of as a pre-order. For a pre-order product the farmer
 * later records the actual harvest ("Record harvest"); if it is smaller than
 * what was ordered, the most recent orders are reduced and those buyers are asked
 * whether they still want the smaller quantity.
 */
class EditProductActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_ID = "product_id"
        private const val KEY_PHOTO_URI = "photo_uri"
        private const val KEY_IMAGE = "image"
        private const val KEY_HARVEST = "harvest"

        fun intent(context: Context, productId: String?) =
            Intent(context, EditProductActivity::class.java).putExtra(EXTRA_ID, productId)
    }

    private lateinit var b: ActivityEditProductBinding
    private var productId: String? = null
    private var existing: Product? = null
    private var imageBase64: String = ""
    private var harvestMillis: Long? = null
    private var photoUri: Uri? = null

    /** Whether the product is (or will be published as) already harvested. */
    private val isHarvested: Boolean
        get() = existing?.harvested ?: b.switchHarvested.isChecked

    /** Taking a photo with the camera – the image is saved to a temporary file (FileProvider). */
    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = photoUri
        if (ok && uri != null) loadImage(uri)
    }

    /** Picking an image from the gallery (Photo Picker, needs no permissions). */
    private val pickImage = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) loadImage(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityEditProductBinding.inflate(layoutInflater)
        setContentView(b.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        productId = intent.getStringExtra(EXTRA_ID)
        setTitle(if (productId == null) R.string.new_product else R.string.edit_product)

        // Dropdowns show translated names; the stored values stay the same keys.
        b.inputCategory.setSimpleItems(Categories.all.map(Categories::label).toTypedArray())
        b.inputUnit.setSimpleItems(Units.all.map(Units::label).toTypedArray())
        b.inputUnit.setText(Units.label(Units.all.first()), false)

        b.btnCamera.setOnClickListener { openCamera() }
        b.btnGallery.setOnClickListener {
            pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        b.inputHarvest.setOnClickListener { pickDate() }
        b.btnSave.setOnClickListener { save() }
        b.btnDelete.setOnClickListener { confirmHide() }
        b.btnHarvest.setOnClickListener { showRecordHarvest() }
        b.switchHarvested.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                // A harvested product can't have a harvest date in the future.
                val today = MaterialDatePicker.todayInUtcMilliseconds()
                if (harvestMillis == null || harvestMillis!! > today) {
                    harvestMillis = today
                    b.inputHarvest.setText(Format.date(Date(today)))
                }
            }
            updateHarvestLabels()
        }
        updateHarvestLabels()

        if (savedInstanceState != null) {
            photoUri = savedInstanceState.getString(KEY_PHOTO_URI)?.let(Uri::parse)
            // The image is too big for a Bundle, so it is kept in a temporary file.
            if (savedInstanceState.getBoolean(KEY_IMAGE)) imageBase64 = stateFile().readTextOrEmpty()
            harvestMillis = savedInstanceState.getLong(KEY_HARVEST, 0L).takeIf { it > 0 }
            ImageUtils.show(b.image, imageBase64)
            harvestMillis?.let { b.inputHarvest.setText(Format.date(Date(it))) }
        }

        productId?.let { loadProduct(it, restoring = savedInstanceState != null) }
    }

    private fun updateHarvestLabels() {
        val harvested = isHarvested
        b.layoutQuantity.hint = getString(if (harvested) R.string.quantity_for_sale else R.string.total_quantity)
        b.layoutHarvest.hint = getString(if (harvested) R.string.harvested_date else R.string.harvest_date)
    }

    private fun loadProduct(id: String, restoring: Boolean) {
        b.btnDelete.visible(true)
        b.btnSave.setText(R.string.save)
        // An existing product's harvest state is changed with "Record harvest", not with the switch.
        b.harvestedRow.visible(false)
        setLoading(true)
        lifecycleScope.launch {
            try {
                val p = Repo.getProduct(id) ?: return@launch finish()
                existing = p
                showProductState(p)
                if (restoring) return@launch // Android already restored the fields
                b.inputName.setText(p.name)
                b.inputCategory.setText(Categories.label(p.category), false)
                b.inputDescription.setText(p.description)
                b.inputPrice.setText(Format.qty(p.price))
                b.inputUnit.setText(Units.label(p.unit), false)
                b.inputQuantity.setText(Format.qty(p.totalQuantity))
                harvestMillis = p.harvestDate?.toDate()?.time
                b.inputHarvest.setText(Format.date(p.harvestDate))
                imageBase64 = p.imageBase64
                ImageUtils.show(b.image, imageBase64)
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                setLoading(false)
            }
        }
    }

    private fun showProductState(p: Product) {
        b.orderedInfo.visible(true)
        val ordered = Format.qty(p.orderedQuantity, p.unit)
        b.orderedInfo.text = when {
            p.harvested && p.plannedQuantity != null -> getString(
                R.string.harvested_info,
                Format.qty(p.totalQuantity, p.unit), Format.qty(p.plannedQuantity, p.unit), ordered
            )
            p.harvested -> getString(R.string.harvested_info_simple, ordered)
            else -> getString(R.string.already_ordered_info, ordered)
        }
        b.orderedInfo.backgroundTintList = ColorStateList.valueOf(
            getColor(if (p.harvested) R.color.success_container else R.color.surface_variant)
        )
        // Pre-order product: record the harvest. Harvest already recorded: it can be corrected (typo etc.).
        val correcting = isCorrection(p)
        b.btnHarvest.visible(!p.harvested || correcting)
        b.btnHarvest.setText(if (correcting) R.string.correct_harvest else R.string.record_harvest)
        updateHarvestLabels()
    }

    private fun openCamera() {
        val dir = File(cacheDir, "photos").apply { mkdirs() }
        val file = File(dir, "photo_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        photoUri = uri
        try {
            takePicture.launch(uri)
        } catch (e: Exception) {
            toast(getString(R.string.no_camera))
        }
    }

    private fun loadImage(uri: Uri) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                imageBase64 = ImageUtils.uriToBase64(this@EditProductActivity, uri)
                ImageUtils.show(b.image, imageBase64)
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                setLoading(false)
            }
        }
    }

    private fun pickDate() {
        val harvested = isHarvested
        // Pre-order: harvest is in the future. Already harvested: harvest date is today or earlier.
        val validator = if (harvested) DateValidatorPointBackward.now() else DateValidatorPointForward.now()
        val picker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(if (harvested) R.string.harvested_date else R.string.harvest_date)
            .setSelection(harvestMillis ?: MaterialDatePicker.todayInUtcMilliseconds())
            .setCalendarConstraints(CalendarConstraints.Builder().setValidator(validator).build())
            .build()
        picker.addOnPositiveButtonClickListener { millis ->
            harvestMillis = millis
            b.inputHarvest.setText(Format.date(Date(millis)))
            b.layoutHarvest.error = null
        }
        picker.show(supportFragmentManager, "harvest")
    }

    private fun save() {
        val name = b.inputName.text.toString().trim()
        val category = b.inputCategory.text.toString().let { if (it.isEmpty()) it else Categories.keyForLabel(it) }
        val unit = b.inputUnit.text.toString().let { if (it.isBlank()) Units.all.first() else Units.keyForLabel(it) }
        val price = Format.parseNumber(b.inputPrice.text?.toString())
        val quantity = Format.parseNumber(b.inputQuantity.text?.toString())
        val harvest = harvestMillis
        val ordered = existing?.orderedQuantity ?: 0.0

        listOf(b.layoutName, b.layoutCategory, b.layoutPrice, b.layoutQuantity, b.layoutHarvest).forEach { it.error = null }
        var valid = true
        if (name.isEmpty()) { b.layoutName.error = getString(R.string.err_required); valid = false }
        if (category.isEmpty()) { b.layoutCategory.error = getString(R.string.err_required); valid = false }
        if (price == null || price <= 0) { b.layoutPrice.error = getString(R.string.err_price); valid = false }
        if (quantity == null || quantity <= 0) {
            b.layoutQuantity.error = getString(R.string.err_quantity); valid = false
        } else if (quantity < ordered) {
            b.layoutQuantity.error = getString(R.string.err_less_than_ordered, Format.qty(ordered, unit)); valid = false
        }
        if (harvest == null) { b.layoutHarvest.error = getString(R.string.err_required); valid = false }
        if (!valid || price == null || quantity == null || harvest == null) return

        setLoading(true)
        lifecycleScope.launch {
            try {
                Repo.saveProduct(
                    productId = productId,
                    name = name,
                    description = b.inputDescription.text.toString().trim(),
                    category = category,
                    unit = unit,
                    price = price,
                    totalQuantity = quantity,
                    harvestDate = Timestamp(Date(harvest)),
                    imageBase64 = imageBase64,
                    // Only set when creating; an existing product changes state via "Record harvest".
                    harvested = if (productId == null) b.switchHarvested.isChecked else null
                )
                toast(getString(if (productId == null) R.string.product_published else R.string.saved))
                finish()
            } catch (e: Exception) {
                toast(e.userMessage())
                setLoading(false)
            }
        }
    }

    // ---------------------------------------------------------------- Record harvest

    /** The harvest was recorded with "Record harvest" (not published as already harvested). */
    private fun isCorrection(p: Product) = p.harvested && p.plannedQuantity != null

    private fun showRecordHarvest() {
        val p = existing ?: return
        val title = getString(if (isCorrection(p)) R.string.correct_harvest else R.string.record_harvest)
        val d = DialogRecordHarvestBinding.inflate(layoutInflater)
        d.planned.text = Format.qty(p.plannedQuantity ?: p.totalQuantity, p.unit)
        d.ordered.text = Format.qty(p.orderedQuantity, p.unit)
        d.layoutQuantity.hint = getString(R.string.harvested_quantity_unit, Format.unit(p.unit))
        d.layoutQuantity.suffixText = Format.unit(p.unit)
        d.inputQuantity.setText(Format.qty(p.totalQuantity))

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("$title – ${p.name}")
            .setIcon(R.drawable.ic_eco)
            .setView(d.root)
            .setPositiveButton(R.string.save, null) // set below so an invalid entry doesn't close the dialog
            .setNegativeButton(R.string.cancel, null)
            .show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val qty = Format.parseNumber(d.inputQuantity.text?.toString())
            if (qty == null || qty < 0) {
                d.layoutQuantity.error = getString(R.string.err_quantity)
                return@setOnClickListener
            }
            dialog.dismiss()
            val shortfall = p.orderedQuantity - qty
            if (shortfall > 1e-9) {
                MaterialAlertDialogBuilder(this)
                    .setTitle(title)
                    .setMessage(getString(R.string.confirm_shortfall, Format.qty(shortfall, p.unit)))
                    .setPositiveButton(R.string.yes) { _, _ -> recordHarvest(p, qty) }
                    .setNegativeButton(R.string.no, null)
                    .show()
            } else {
                recordHarvest(p, qty)
            }
        }
    }

    private fun recordHarvest(p: Product, qty: Double) {
        setLoading(true)
        lifecycleScope.launch {
            try {
                val result = Repo.recordHarvest(p.id, qty)
                showHarvestResult(p, result)
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                setLoading(false)
            }
        }
    }

    private fun showHarvestResult(p: Product, r: HarvestResult) {
        val message = when {
            r.shortfall > 1e-9 ->
                getString(R.string.harvest_recorded_short, Format.qty(r.shortfall, p.unit), r.reducedOrders, r.cancelledOrders)
            r.restoredOrders > 0 ->
                getString(R.string.harvest_restored, r.restoredOrders, Format.qty(r.availableForSale, p.unit))
            else -> getString(R.string.harvest_recorded_ok, Format.qty(r.availableForSale, p.unit))
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(if (isCorrection(p)) R.string.harvest_corrected_title else R.string.harvest_recorded_title)
            .setMessage(message)
            .setPositiveButton(R.string.ok) { _, _ -> finish() }
            .setCancelable(false)
            .show()
    }

    private fun confirmHide() {
        val id = productId ?: return
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.remove_from_offer)
            .setMessage(R.string.remove_confirm)
            .setPositiveButton(R.string.yes) { _, _ ->
                lifecycleScope.launch {
                    try {
                        Repo.hideProduct(id)
                        finish()
                    } catch (e: Exception) {
                        toast(e.userMessage())
                    }
                }
            }
            .setNegativeButton(R.string.no, null)
            .show()
    }

    private fun setLoading(loading: Boolean) {
        b.progress.visible(loading)
        b.btnSave.isEnabled = !loading
        b.btnCamera.isEnabled = !loading
        b.btnGallery.isEnabled = !loading
        b.btnHarvest.isEnabled = !loading
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_PHOTO_URI, photoUri?.toString())
        if (imageBase64.isNotEmpty()) stateFile().writeText(imageBase64)
        outState.putBoolean(KEY_IMAGE, imageBase64.isNotEmpty())
        outState.putLong(KEY_HARVEST, harvestMillis ?: 0L)
    }

    private fun stateFile() = File(cacheDir, "edit_product_image.b64")

    private fun File.readTextOrEmpty() = if (exists()) readText() else ""

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }
}
