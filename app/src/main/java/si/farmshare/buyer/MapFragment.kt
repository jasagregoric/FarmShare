package si.farmshare.buyer

import android.content.ActivityNotFoundException
import android.content.Intent
import android.location.Location
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.TileSystem
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.overlay.CopyrightOverlay
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import si.farmshare.BuildConfig
import si.farmshare.R
import si.farmshare.data.Categories
import si.farmshare.data.Farm
import si.farmshare.data.Product
import si.farmshare.data.Repo
import si.farmshare.databinding.FragmentMapBinding
import si.farmshare.util.Format
import si.farmshare.util.LocationUtils
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible
import kotlin.math.log2
import kotlin.math.max

/**
 * Map of farms. Every farm with at least one product on offer gets a pin;
 * tapping a pin shows a preview card (rating, distance, products) with buttons to
 * open the farm page or get directions. Products can be filtered by category.
 */
class MapFragment : Fragment() {

    companion object {
        /**
         * Clean, light basemap (CARTO Voyager, built on OpenStreetMap data).
         * CARTO needs an API key (?key=...), read from local.properties via BuildConfig.
         * Attribution is required and shown on the map.
         * The name is also the on-device cache name; it was changed so tiles cached
         * before the key was added ("API KEY REQUIRED") are not shown again.
         */
        private val BASEMAP = object : XYTileSource(
            "CartoVoyagerKey", 0, 20, 256, ".png",
            arrayOf("https://basemaps.cartocdn.com/rastertiles/voyager/"),
            "© OpenStreetMap contributors, © CARTO"
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String =
                baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex) + "/" +
                        MapTileIndex.getY(pMapTileIndex) + mImageFilenameEnding + "?key=" + BuildConfig.CARTO_API_KEY
        }
        private const val FOCUS_ZOOM = 12.0
    }

    private var _b: FragmentMapBinding? = null
    private val b get() = _b!!
    private val registrations = mutableListOf<ListenerRegistration>()

    private var products: List<Product> = emptyList()
    private var farms: Map<String, Farm> = emptyMap()
    private var selectedCategory: String? = null
    private var selectedFarmId: String? = null
    private var userLocation: Location? = null
    private var myMarker: Marker? = null
    private val farmMarkers = mutableMapOf<String, Marker>()

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) showMyLocation(animate = true)
            else context?.toast(getString(R.string.location_denied))
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentMapBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val map = b.map
        map.setTileSource(BASEMAP)
        map.setTilesScaledToDpi(true) // readable labels on high-density screens
        map.setMultiTouchControls(true)
        map.zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
        map.controller.setZoom(8.5)
        map.controller.setCenter(GeoPoint(46.1, 14.8)) // Slovenia
        limitToOneWorld()

        // Tapping the map outside a pin closes the preview.
        map.overlays.add(0, MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                selectFarm(null)
                return false
            }

            override fun longPressHelper(p: GeoPoint?) = false
        }))
        map.overlays.add(CopyrightOverlay(requireContext()).apply {
            setTextSize(10)
            setAlignRight(true)
        })

        b.btnZoomIn.setOnClickListener { map.controller.zoomIn() }
        b.btnZoomOut.setOnClickListener { map.controller.zoomOut() }
        b.fabMyLocation.setOnClickListener {
            if (LocationUtils.hasPermission(requireContext())) showMyLocation(animate = true)
            else locationPermission.launch(LocationUtils.PERMISSIONS)
        }
        b.btnClosePreview.setOnClickListener { selectFarm(null) }
        setupCategories()

        // With the permission already granted, show distances without moving the map.
        if (LocationUtils.hasPermission(requireContext())) showMyLocation(animate = false)

        registrations += Repo.listenActiveProducts(
            onChange = { products = it; showFarms() },
            onError = { context?.toast(it.userMessage()) }
        )
        registrations += Repo.listenFarms { farms = it; showPreview() }
    }

    /**
     * By default osmdroid repeats the world map, so zooming all the way out shows
     * several copies side by side. Show the world only once, keep panning inside it
     * and don't allow zooming out further than one world filling the screen.
     */
    private fun limitToOneWorld() {
        val map = b.map
        map.isHorizontalMapRepetitionEnabled = false
        map.isVerticalMapRepetitionEnabled = false
        map.setScrollableAreaLimitLatitude(TileSystem.MaxLatitude, TileSystem.MinLatitude, 0)
        map.setScrollableAreaLimitLongitude(-180.0, 180.0, 0)

        // The minimum zoom depends on the screen size, so compute it once the map has its size.
        map.addOnFirstLayoutListener { _, _, _, _, _ ->
            val projection = map.projection
            val worldSize = projection.worldMapSize // world size in pixels at the current zoom
            val viewSize = max(map.width, map.height).toDouble()
            if (worldSize <= 0 || viewSize <= 0) return@addOnFirstLayoutListener
            // Each zoom level doubles the world size: find the zoom where the world just fills the view.
            val minZoom = projection.zoomLevel + log2(viewSize / worldSize)
            map.minZoomLevel = minZoom
            if (map.zoomLevelDouble < minZoom) map.controller.setZoom(minZoom)
        }
    }

    private fun setupCategories() {
        val all = listOf(getString(R.string.all)) + Categories.all
        all.forEachIndexed { index, name ->
            val chip = Chip(requireContext()).apply {
                text = if (index == 0) name else Categories.label(name)
                isCheckable = true
                isChecked = index == 0
                id = View.generateViewId()
                elevation = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 2f, resources.displayMetrics)
                setOnCheckedChangeListener { _, checked ->
                    if (checked) {
                        selectedCategory = if (index == 0) null else name
                        showFarms()
                    }
                }
            }
            b.categoryGroup.addView(chip)
        }
    }

    /** Products in the selected category that have a location, grouped by farm. */
    private fun visibleFarms(): Map<String, List<Product>> = products
        .filter { it.lat != null && it.lng != null }
        .filter { selectedCategory == null || it.category == selectedCategory }
        .groupBy { it.farmId }

    private fun showFarms() {
        val binding = _b ?: return
        val map = binding.map
        map.overlays.removeAll(farmMarkers.values.toSet())
        farmMarkers.clear()

        val byFarm = visibleFarms()
        for ((farmId, farmProducts) in byFarm) {
            val first = farmProducts.first()
            farmMarkers[farmId] = Marker(map).apply {
                position = GeoPoint(first.lat!!, first.lng!!)
                setAnchor(Marker.ANCHOR_CENTER, 0.94f) // tip of the pin
                title = first.farmName
                infoWindow = null // we show our own preview card instead
                setOnMarkerClickListener { marker, _ ->
                    selectFarm(farmId)
                    map.controller.animateTo(marker.position)
                    true
                }
            }
        }
        // Pins below the "my location" dot and the attribution.
        val insertAt = map.overlays.indexOfFirst { it is CopyrightOverlay || it === myMarker }
            .takeIf { it >= 0 } ?: map.overlays.size
        map.overlays.addAll(insertAt, farmMarkers.values)

        if (selectedFarmId !in byFarm) selectedFarmId = null
        updatePinIcons()
        showPreview()
        binding.hint.text = getString(R.string.map_farms_count, farmMarkers.size)
        map.invalidate()
    }

    private fun selectFarm(farmId: String?) {
        selectedFarmId = farmId
        updatePinIcons()
        showPreview()
        _b?.map?.invalidate()
    }

    private fun updatePinIcons() {
        val ctx = context ?: return
        for ((farmId, marker) in farmMarkers) {
            marker.icon = ContextCompat.getDrawable(
                ctx, if (farmId == selectedFarmId) R.drawable.ic_map_pin_selected else R.drawable.ic_map_pin
            )
        }
        // The selected pin is drawn on top of the others.
        val selected = farmMarkers[selectedFarmId] ?: return
        val overlays = _b?.map?.overlays ?: return
        val index = overlays.indexOf(selected)
        val lastPin = overlays.indexOfLast { it in farmMarkers.values }
        if (index in 0 until lastPin) {
            overlays.removeAt(index)
            overlays.add(lastPin, selected)
        }
    }

    /** Fills the preview card for the selected farm, or hides it. */
    private fun showPreview() {
        val binding = _b ?: return
        val farmId = selectedFarmId
        val farmProducts = farmId?.let { visibleFarms()[it] }
        if (farmId == null || farmProducts.isNullOrEmpty()) {
            binding.preview.visible(false)
            return
        }
        val first = farmProducts.first()
        val farm = farms[farmId]

        binding.preview.visible(true)
        binding.previewName.text = first.farmName
        binding.previewRating.text = if (farm != null && farm.ratingCount > 0) {
            "★ " + getString(R.string.rating_value, Format.rating(farm.averageRating), farm.ratingCount)
        } else {
            getString(R.string.rating_none)
        }

        val meta = mutableListOf(getString(R.string.map_products_count, farmProducts.size))
        val availableNow = farmProducts.count { it.harvested && it.availableQuantity > 0 }
        if (availableNow > 0) meta += getString(R.string.map_available_now, availableNow)
        Format.distanceBetween(userLocation, first.lat, first.lng)?.let { meta += Format.distance(it) }
        binding.previewMeta.text = meta.joinToString(" · ")

        binding.previewProducts.text = farmProducts.joinToString(", ") {
            it.name + " (" + getString(R.string.price_per_unit, Format.price(it.price), Format.unit(it.unit)) + ")"
        }

        binding.btnPreviewOpen.setOnClickListener { startActivity(FarmActivity.intent(requireContext(), farmId)) }
        binding.btnPreviewDirections.setOnClickListener {
            val lat = first.lat ?: return@setOnClickListener
            val lng = first.lng ?: return@setOnClickListener
            val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(first.farmName)})")
            try {
                startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (e: ActivityNotFoundException) {
                context?.toast(getString(R.string.no_maps_app))
            }
        }
    }

    private fun showMyLocation(animate: Boolean) {
        viewLifecycleOwner.lifecycleScope.launch {
            val loc = LocationUtils.current(requireContext())
            val binding = _b ?: return@launch
            if (loc == null) {
                if (animate) context?.toast(getString(R.string.location_unavailable))
                return@launch
            }
            userLocation = loc
            val point = GeoPoint(loc.latitude, loc.longitude)
            myMarker?.let { binding.map.overlays.remove(it) }
            val marker = Marker(binding.map).apply {
                position = point
                title = getString(R.string.my_location)
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_my_location_dot)
                infoWindow = null
                setOnMarkerClickListener { _, _ -> true }
            }
            myMarker = marker
            // Above the pins, below the attribution.
            val copyright = binding.map.overlays.indexOfFirst { it is CopyrightOverlay }
            if (copyright >= 0) binding.map.overlays.add(copyright, marker) else binding.map.overlays.add(marker)
            if (animate) binding.map.controller.animateTo(point, FOCUS_ZOOM, 800L)
            showPreview() // the distance may now be known
            binding.map.invalidate()
        }
    }

    override fun onResume() {
        super.onResume()
        _b?.map?.onResume()
    }

    override fun onPause() {
        _b?.map?.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        registrations.forEach { it.remove() }
        registrations.clear()
        farmMarkers.clear()
        myMarker = null
        _b?.map?.onDetach()
        _b = null
        super.onDestroyView()
    }
}
