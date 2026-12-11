package si.farmshare.farmer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import si.farmshare.R
import si.farmshare.data.Farm
import si.farmshare.data.Repo
import si.farmshare.databinding.FragmentFarmProfileBinding
import si.farmshare.util.LocationUtils
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible
import java.util.Locale

/** Farm details, including the location (GPS or from the address) that buyers see on the map. */
class FarmProfileFragment : Fragment() {

    private var _b: FragmentFarmProfileBinding? = null
    private val b get() = _b!!
    private var lat: Double? = null
    private var lng: Double? = null

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result.values.any { it }) useCurrentLocation()
            else context?.toast(getString(R.string.location_denied))
        }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentFarmProfileBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        showLocation()
        b.btnCurrentLocation.setOnClickListener {
            if (LocationUtils.hasPermission(requireContext())) useCurrentLocation()
            else locationPermission.launch(LocationUtils.PERMISSIONS)
        }
        b.btnFromAddress.setOnClickListener { locationFromAddress() }
        b.btnSave.setOnClickListener { save() }

        val uid = Repo.currentUid ?: return
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val farm = Repo.getFarm(uid) ?: Farm()
                val binding = _b ?: return@launch
                binding.inputName.setText(farm.name)
                binding.inputDescription.setText(farm.description)
                binding.inputPhone.setText(farm.phone)
                binding.inputAddress.setText(farm.address)
                lat = farm.lat
                lng = farm.lng
                showLocation()
            } catch (e: Exception) {
                context?.toast(e.userMessage())
            } finally {
                setLoading(false)
            }
        }
    }

    private fun useCurrentLocation() {
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val loc = LocationUtils.current(requireContext())
            setLoading(false)
            if (loc == null) {
                context?.toast(getString(R.string.location_unavailable))
            } else {
                lat = loc.latitude
                lng = loc.longitude
                showLocation()
            }
        }
    }

    private fun locationFromAddress() {
        val address = b.inputAddress.text.toString().trim()
        if (address.isEmpty()) {
            b.inputAddress.error = getString(R.string.err_required)
            return
        }
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            val result = LocationUtils.geocode(requireContext(), address)
            setLoading(false)
            if (result == null) {
                context?.toast(getString(R.string.address_not_found))
            } else {
                lat = result.first
                lng = result.second
                showLocation()
            }
        }
    }

    private fun showLocation() {
        val binding = _b ?: return
        val la = lat
        val ln = lng
        binding.locationText.text = if (la != null && ln != null) {
            getString(R.string.location_value, String.format(Locale.US, "%.5f, %.5f", la, ln))
        } else {
            getString(R.string.location_not_set)
        }
    }

    private fun save() {
        val name = b.inputName.text.toString().trim()
        if (name.isEmpty()) {
            b.inputName.error = getString(R.string.err_required)
            return
        }
        if (lat == null) context?.toast(getString(R.string.location_recommended))

        val farm = Farm(
            name = name,
            description = b.inputDescription.text.toString().trim(),
            address = b.inputAddress.text.toString().trim(),
            phone = b.inputPhone.text.toString().trim(),
            lat = lat,
            lng = lng
        )
        setLoading(true)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                Repo.saveFarm(farm)
                context?.toast(getString(R.string.saved))
            } catch (e: Exception) {
                context?.toast(e.userMessage())
            } finally {
                setLoading(false)
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        val binding = _b ?: return
        binding.progress.visible(loading)
        binding.btnSave.isEnabled = !loading
        binding.btnCurrentLocation.isEnabled = !loading
        binding.btnFromAddress.isEnabled = !loading
    }

    override fun onDestroyView() {
        _b = null
        super.onDestroyView()
    }
}
