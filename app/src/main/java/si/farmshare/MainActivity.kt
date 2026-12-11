package si.farmshare

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import si.farmshare.auth.LoginActivity
import si.farmshare.buyer.BrowseFragment
import si.farmshare.buyer.MapFragment
import si.farmshare.data.AppUser
import si.farmshare.data.Repo
import si.farmshare.databinding.ActivityMainBinding
import si.farmshare.farmer.FarmProfileFragment
import si.farmshare.farmer.FarmerProductsFragment
import si.farmshare.farmer.StatsFragment
import si.farmshare.ui.OrdersFragment
import si.farmshare.ui.ProfileFragment
import si.farmshare.util.Notifications
import si.farmshare.util.OrderWatcher
import si.farmshare.util.toast
import si.farmshare.util.userMessage
import si.farmshare.util.visible

/**
 * Main screen with bottom navigation. The tabs depend on the role:
 *  - buyer:  Browse, Map, Orders, Profile
 *  - farmer: My products, Orders, Stats, Farm, Profile
 */
class MainActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_OPEN_ORDERS = "open_orders"
        private const val KEY_SELECTED = "selected_tab"
    }

    private lateinit var b: ActivityMainBinding
    private var user: AppUser? = null
    private var watcher: OrderWatcher? = null

    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Repo.currentUid == null) {
            openLogin()
            return
        }

        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        val selected = savedInstanceState?.getInt(KEY_SELECTED, 0) ?: 0
        b.progress.visible(true)
        lifecycleScope.launch {
            try {
                val me = Repo.me(forceReload = true)
                if (me == null) {
                    Repo.logout()
                    openLogin()
                    return@launch
                }
                user = me
                setupNavigation(me, selected)
                if (intent.getBooleanExtra(EXTRA_OPEN_ORDERS, false)) b.bottomNav.selectedItemId = R.id.nav_orders
            } catch (e: Exception) {
                toast(e.userMessage())
            } finally {
                b.progress.visible(false)
            }
        }
    }

    private fun setupNavigation(me: AppUser, selected: Int) {
        b.bottomNav.menu.clear()
        b.bottomNav.inflateMenu(if (me.isFarmer) R.menu.menu_farmer else R.menu.menu_buyer)
        b.bottomNav.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        b.bottomNav.selectedItemId =
            if (selected != 0 && b.bottomNav.menu.findItem(selected) != null) selected
            else b.bottomNav.menu.getItem(0).itemId
        // Tapping the selected tab again doesn't reload the screen.
        b.bottomNav.setOnItemReselectedListener { }

        watcher = OrderWatcher(applicationContext, me).also { it.start() }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !Notifications.canNotify(this)) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun showTab(itemId: Int) {
        val farmer = user?.isFarmer == true
        val (fragment: Fragment, title: Int) = when (itemId) {
            R.id.nav_browse -> BrowseFragment() to R.string.nav_browse
            R.id.nav_map -> MapFragment() to R.string.nav_map
            R.id.nav_orders -> OrdersFragment.newInstance(farmer) to
                    (if (farmer) R.string.received_orders else R.string.my_orders)
            R.id.nav_my_products -> FarmerProductsFragment() to R.string.nav_my_products
            R.id.nav_stats -> StatsFragment() to R.string.stats_title
            R.id.nav_farm -> FarmProfileFragment() to R.string.my_farm
            else -> ProfileFragment() to R.string.nav_profile
        }
        supportActionBar?.setTitle(title)
        supportFragmentManager.commit { replace(R.id.container, fragment) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_ORDERS, false) && user != null) {
            b.bottomNav.selectedItemId = R.id.nav_orders
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        if (::b.isInitialized) outState.putInt(KEY_SELECTED, b.bottomNav.selectedItemId)
    }

    override fun onDestroy() {
        watcher?.stop()
        super.onDestroy()
    }

    /** Called from ProfileFragment. */
    fun logout() {
        watcher?.stop()
        Repo.logout()
        openLogin()
    }

    private fun openLogin() {
        startActivity(
            Intent(this, LoginActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}
