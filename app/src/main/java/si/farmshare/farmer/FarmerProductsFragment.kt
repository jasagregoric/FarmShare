package si.farmshare.farmer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.firebase.firestore.ListenerRegistration
import si.farmshare.data.OrderStatus
import si.farmshare.data.Repo
import si.farmshare.databinding.FragmentFarmerProductsBinding
import si.farmshare.ui.ProductAdapter
import si.farmshare.util.Format
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

/**
 * The farmer's products with a demand overview: number of products on offer,
 * new (not yet confirmed) orders and the total value of active orders.
 */
class FarmerProductsFragment : Fragment() {

    private var _b: FragmentFarmerProductsBinding? = null
    private val b get() = _b!!
    private val registrations = mutableListOf<ListenerRegistration>()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, s: Bundle?): View {
        _b = FragmentFarmerProductsBinding.inflate(inflater, container, false)
        return b.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val adapter = ProductAdapter(showFarm = false) { p ->
            startActivity(EditProductActivity.intent(requireContext(), p.id))
        }
        b.list.layoutManager = LinearLayoutManager(requireContext())
        b.list.adapter = adapter
        b.fabAdd.setOnClickListener { startActivity(EditProductActivity.intent(requireContext(), null)) }

        val uid = Repo.currentUid ?: return
        val onError: (Exception) -> Unit = { context?.toast(it.userMessage()) }

        registrations += Repo.listenFarmProducts(uid, { products ->
            val binding = _b ?: return@listenFarmProducts
            adapter.submitList(products)
            binding.empty.visible(products.isEmpty())
            binding.statProducts.text = products.size.toString()
        }, onError)

        registrations += Repo.listenFarmOrders(uid, { orders ->
            val binding = _b ?: return@listenFarmOrders
            val active = orders.filter { it.statusEnum.isActive }
            binding.statOrders.text = orders.count { it.statusEnum == OrderStatus.PLACED }.toString()
            binding.statValue.text = Format.price(active.sumOf { it.totalPrice })
        }, onError)
    }

    override fun onDestroyView() {
        registrations.forEach { it.remove() }
        registrations.clear()
        _b = null
        super.onDestroyView()
    }
}
