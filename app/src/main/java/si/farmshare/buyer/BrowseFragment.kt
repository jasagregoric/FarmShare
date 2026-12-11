package si.farmshare.buyer

import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import si.farmshare.R
import si.farmshare.data.Categories
import si.farmshare.data.Product
import si.farmshare.data.Repo
import si.farmshare.databinding.FragmentBrowseBinding
import si.farmshare.ui.ProductAdapter
import si.farmshare.util.Format
import si.farmshare.util.LocationUtils
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

/** Offer from all farms: search, category filter and sorting by distance. */
class BrowseFragment : Fragment() {

    private var _b: FragmentBrowseBinding? = null
    private val b get() = _b!!

    private var registration: ListenerRegistration? = null
    private var farmsRegistration: ListenerRegistration? = null
    private var products: List<Product> = emptyList()
    private var userLocation: Location? = null
    private var selectedCategory: String? = null
    private lateinit var adapter: ProductAdapter

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) loadLocation()
            else {
                _b?.chipNearest?.isChecked = false
                context?.toast(getString(R.string.location_denied))
            }
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentBrowseBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        adapter = ProductAdapter(showFarm = true) { p ->
            startActivity(ProductDetailActivity.intent(requireContext(), p.id))
        }
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter

        setupCategories()
        b.inputSearch.doAfterTextChanged { render() }
        b.chipNearest.setOnCheckedChangeListener { _, checked ->
            if (checked && userLocation == null) requestLocation() else render()
        }

        // If location permission is already granted, show distances right away.
        if (LocationUtils.hasPermission(requireContext())) loadLocation()

        farmsRegistration = Repo.listenFarms { adapter.farms = it }

        registration = Repo.listenActiveProducts(
            onChange = { list ->
                products = list
                _b?.progress?.visible(false)
                render()
            },
            onError = { e ->
                _b?.progress?.visible(false)
                context?.toast(e.userMessage())
            }
        )
    }

    private fun setupCategories() {
        val all = listOf(getString(R.string.all)) + Categories.all
        all.forEachIndexed { index, name ->
            val chip = Chip(requireContext()).apply {
                // Shown translated; filtering uses the stored key.
                text = if (index == 0) name else Categories.label(name)
                isCheckable = true
                isChecked = index == 0
                id = View.generateViewId()
                setOnCheckedChangeListener { _, checked ->
                    if (checked) {
                        selectedCategory = if (index == 0) null else name
                        render()
                    }
                }
            }
            b.categoryGroup.addView(chip)
        }
    }

    private fun requestLocation() {
        if (LocationUtils.hasPermission(requireContext())) loadLocation()
        else locationPermission.launch(LocationUtils.PERMISSIONS)
    }

    private fun loadLocation() {
        viewLifecycleOwner.lifecycleScope.launch {
            userLocation = LocationUtils.current(requireContext())
            if (userLocation == null && _b?.chipNearest?.isChecked == true) {
                context?.toast(getString(R.string.location_unavailable))
            }
            adapter.userLocation = userLocation
            render()
        }
    }

    private fun render() {
        val binding = _b ?: return
        val query = binding.inputSearch.text?.toString()?.trim()?.lowercase().orEmpty()

        var shown = products.filter { p ->
            (selectedCategory == null || p.category == selectedCategory) &&
                    (query.isEmpty() || p.name.lowercase().contains(query) ||
                            p.farmName.lowercase().contains(query) ||
                            p.description.lowercase().contains(query))
        }
        if (binding.chipNearest.isChecked && userLocation != null) {
            shown = shown.sortedBy { Format.distanceBetween(userLocation, it.lat, it.lng) ?: Float.MAX_VALUE }
        }

        adapter.submitList(shown)
        binding.count.text = getString(R.string.products_count, shown.size)
        binding.empty.visible(shown.isEmpty() && !binding.progress.isShown)
    }

    override fun onDestroyView() {
        registration?.remove()
        registration = null
        farmsRegistration?.remove()
        farmsRegistration = null
        _b = null
        super.onDestroyView()
    }
}
