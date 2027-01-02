/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 */

package com.foodordering.krishnafoods.user.activity

import android.content.Intent
import android.os.Bundle
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.get
import androidx.core.view.updatePadding
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.viewpager2.widget.ViewPager2
import com.foodordering.krishnafoods.BuildConfig
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.NavHeaderBinding
import com.foodordering.krishnafoods.databinding.UserActivityMainBinding
import com.foodordering.krishnafoods.user.manager.CartManager
import com.foodordering.krishnafoods.user.util.LoadingDialog
import com.foodordering.krishnafoods.user.util.NavigationUtils
import com.foodordering.krishnafoods.user.util.ViewPagerAdapter
import com.foodordering.krishnafoods.user.util.loadUserAvatar
import com.foodordering.krishnafoods.user.util.showLogoutDialog
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: UserActivityMainBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private lateinit var loadingDialog: LoadingDialog
    private lateinit var drawerHeaderBinding: NavHeaderBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        binding = UserActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadingDialog = LoadingDialog(this)
        drawerHeaderBinding = NavHeaderBinding.bind(binding.navigationView.getHeaderView(0))
        CartManager.loadCart(this)

        setupWindowInsets()
        setupUI()
        observeCartBadge()
        handleNotificationIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val openOrders = intent?.getBooleanExtra("OPEN_ORDERS_TAB", false) == true ||
            intent?.getStringExtra("NAVIGATE_TO") == "ORDERS"
        if (openOrders) {
            binding.viewPager.currentItem = 2
            intent?.removeExtra("OPEN_ORDERS_TAB")
            intent?.removeExtra("NAVIGATE_TO")
        }
    }

    private fun setupWindowInsets() {
        val dockParams = binding.dockCard.layoutParams as ViewGroup.MarginLayoutParams
        val initialDockMargin = dockParams.bottomMargin
        val scrimParams = binding.bottomFadeScrim.layoutParams
        val initialScrimHeight = scrimParams.height
        val initialHeaderTop = drawerHeaderBinding.drawerHeaderRoot.paddingTop
        val initialFooterBottom = binding.drawerFooter.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(binding.drawerLayout) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.appBarLayout.updatePadding(top = systemBars.top)
            dockParams.bottomMargin = initialDockMargin + systemBars.bottom
            binding.dockCard.layoutParams = dockParams
            scrimParams.height = initialScrimHeight + systemBars.bottom
            binding.bottomFadeScrim.layoutParams = scrimParams
            drawerHeaderBinding.drawerHeaderRoot.updatePadding(top = initialHeaderTop + systemBars.top)
            binding.drawerFooter.updatePadding(bottom = initialFooterBottom + systemBars.bottom)
            insets
        }
    }

    private fun setupUI() {
        binding.btnOpenDrawer.setOnClickListener {
            binding.drawerLayout.openDrawer(GravityCompat.START)
        }
        binding.addressContainer.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }
        binding.toolbarProfileImage.loadUserAvatar(auth.currentUser?.photoUrl?.toString())
        binding.toolbarProfileImage.setOnClickListener {
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        setupNavigation()
        setupDrawer()
        loadDeliveryAddress()

        binding.btnEnquiry.setOnClickListener {
            startActivity(Intent(this, UserEnquiryActivity::class.java))
        }
    }

    private fun observeCartBadge() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                CartManager.cartFlow.collect { items ->
                    val distinctCount = items.size
                    binding.bottomNavigationView.getOrCreateBadge(R.id.nav_cart).apply {
                        isVisible = distinctCount > 0
                        number = distinctCount
                        backgroundColor = getColor(R.color.brand_primary)
                        badgeTextColor = getColor(R.color.white)
                    }
                }
            }
        }
    }

    private fun loadDeliveryAddress() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            binding.deliveryAddressText.setText(R.string.delivery_address_unavailable)
            return
        }

        FirebaseFirestore.getInstance().collection("users").document(uid).get()
            .addOnSuccessListener { snapshot ->
                val address = snapshot.getString("address")?.trim().orEmpty()
                binding.deliveryAddressText.text =
                    address.ifBlank { getString(R.string.delivery_address_unavailable) }

                val shopName = snapshot.getString("shopName")?.trim().orEmpty()
                val profileName = snapshot.getString("name")?.trim().orEmpty()
                val isAdmin = snapshot.getString("role") == "admin"

                if (profileName.isNotEmpty()) {
                    drawerHeaderBinding.userName.text = profileName
                }
                val fallbackSub = auth.currentUser?.email.orEmpty()
                drawerHeaderBinding.userSubtitle.text = shopName.ifBlank { fallbackSub }
                drawerHeaderBinding.drawerRoleBadge.setText(
                    if (isAdmin) R.string.drawer_role_admin else R.string.drawer_role_partner
                )
                binding.navigationView.menu.findItem(R.id.nav_admin_dashboard).isVisible = isAdmin
            }
            .addOnFailureListener {
                binding.deliveryAddressText.setText(R.string.delivery_address_unavailable)
            }
    }

    private fun setupDrawer() {
        auth.currentUser?.let { user ->
            drawerHeaderBinding.userName.text =
                user.displayName?.takeIf { it.isNotBlank() } ?: getString(R.string.your_account)
            drawerHeaderBinding.userSubtitle.text = user.email.orEmpty()
            drawerHeaderBinding.profileImage.loadUserAvatar(user.photoUrl?.toString())
        }

        drawerHeaderBinding.drawerHeaderRoot.setOnClickListener {
            binding.drawerLayout.closeDrawers()
            startActivity(Intent(this, ProfileActivity::class.java))
        }

        // Disable global icon tint so Logout can use muted red while others stay neutral
        val neutralIconColor = ContextCompat.getColor(this, R.color.text_secondary)
        val dangerColor = ContextCompat.getColor(this, R.color.status_rejected_text)
        binding.navigationView.itemIconTintList = null
        val menu = binding.navigationView.menu
        for (i in 0 until menu.size()) {
            val menuItem = menu[i]
            val tint = if (menuItem.itemId == R.id.nav_logout) dangerColor else neutralIconColor
            menuItem.icon?.mutate()?.setTint(tint)
            if (menuItem.itemId == R.id.nav_logout) {
                val span = SpannableString(menuItem.title)
                span.setSpan(ForegroundColorSpan(dangerColor), 0, span.length, 0)
                menuItem.title = span
            }
        }

        // Version footer
        binding.drawerVersionText.text =
            getString(R.string.drawer_version_format, BuildConfig.VERSION_NAME)

        binding.navigationView.setNavigationItemSelectedListener { item ->
            binding.drawerLayout.closeDrawers()
            when (item.itemId) {
                R.id.nav_profile -> startActivity(Intent(this, ProfileActivity::class.java))
                R.id.nav_drawer_orders -> binding.viewPager.currentItem = 2
                R.id.nav_drawer_enquiry -> startActivity(Intent(this, UserEnquiryActivity::class.java))
                R.id.nav_settings -> startActivity(Intent(this, AboutActivity::class.java))
                R.id.nav_admin_dashboard -> NavigationUtils.verifyAdminAccess(this, loadingDialog)
                R.id.nav_logout -> showLogoutDialog { NavigationUtils.logoutUser(this) }
            }
            true
        }
    }

    private fun setupNavigation() {
        val adapter = ViewPagerAdapter(this)
        binding.viewPager.adapter = adapter
        binding.viewPager.offscreenPageLimit = 3

        binding.bottomNavigationView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_menu -> binding.viewPager.currentItem = 0
                R.id.nav_cart -> binding.viewPager.currentItem = 1
                R.id.nav_orders -> binding.viewPager.currentItem = 2
            }
            true
        }

        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                binding.bottomNavigationView.menu[position].isChecked = true
            }
        })
    }

    override fun onResume() {
        super.onResume()
        loadDeliveryAddress()
    }
}
