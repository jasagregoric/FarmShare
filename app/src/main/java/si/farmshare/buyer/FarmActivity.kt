package si.farmshare.buyer

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.ListenerRegistration
import si.farmshare.R
import si.farmshare.data.Farm
import si.farmshare.data.Repo
import si.farmshare.databinding.ActivityFarmBinding
import si.farmshare.ui.ProductAdapter
import si.farmshare.ui.ReviewAdapter
import si.farmshare.util.Format
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

/** Farm page: details and rating, call, directions to the farm, its offer and buyers' reviews. */
class FarmActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_ID = "farm_id"
        fun intent(context: Context, farmId: String) =
            Intent(context, FarmActivity::class.java).putExtra(EXTRA_ID, farmId)
    }

    private lateinit var b: ActivityFarmBinding
    private val registrations = mutableListOf<ListenerRegistration>()
    private val productAdapter = ProductAdapter(showFarm = false) { p ->
        startActivity(ProductDetailActivity.intent(this, p.id))
    }
    private val reviewAdapter = ReviewAdapter()
    private var reviewCount = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityFarmBinding.inflate(layoutInflater)
        setContentView(b.root)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)

        val farmId = intent.getStringExtra(EXTRA_ID) ?: return finish()

        b.list.layoutManager = LinearLayoutManager(this)
        b.list.adapter = productAdapter
        b.tabReviews.text = getString(R.string.tab_reviews, 0)
        b.tabs.addOnButtonCheckedListener { _, _, _ -> showTab() }

        val onError: (Exception) -> Unit = { toast(it.userMessage()) }
        registrations += Repo.listenFarmProducts(farmId, { productAdapter.submitList(it) }, onError)
        registrations += Repo.listenFarmReviews(farmId, { reviews ->
            reviewAdapter.submitList(reviews)
            reviewCount = reviews.size
            b.tabReviews.text = getString(R.string.tab_reviews, reviewCount)
            showTab()
        }, onError)
        // Listen to the farm so a new rating shows up right away.
        registrations += Repo.listenFarm(farmId) { farm ->
            if (farm == null) toast(getString(R.string.farm_missing)) else showFarm(farm)
        }
    }

    private fun showTab() {
        val reviews = b.tabs.checkedButtonId == R.id.tabReviews
        val adapter = if (reviews) reviewAdapter else productAdapter
        if (b.list.adapter !== adapter) b.list.adapter = adapter
        b.emptyReviews.visible(reviews && reviewCount == 0)
    }

    private fun showFarm(farm: Farm) {
        title = farm.name
        b.name.text = farm.name
        b.rating.text = if (farm.ratingCount > 0) {
            getString(R.string.rating_value_long, Format.rating(farm.averageRating), farm.ratingCount)
        } else {
            getString(R.string.rating_none)
        }
        b.description.text = farm.description
        b.description.visible(farm.description.isNotBlank())
        b.address.text = farm.address
        b.address.visible(farm.address.isNotBlank())

        b.btnCall.visible(farm.phone.isNotBlank())
        b.btnCall.setOnClickListener {
            startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${farm.phone}")))
        }

        b.btnNavigate.visible(farm.hasLocation)
        b.btnNavigate.setOnClickListener {
            // Opens an external maps app (Google Maps etc.).
            val uri = Uri.parse("geo:${farm.lat},${farm.lng}?q=${farm.lat},${farm.lng}(${Uri.encode(farm.name)})")
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (e: ActivityNotFoundException) {
                toast(getString(R.string.no_maps_app))
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onDestroy() {
        registrations.forEach { it.remove() }
        super.onDestroy()
    }
}
