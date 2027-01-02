package com.foodordering.krishnafoods.user.activity

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.foodordering.krishnafoods.BuildConfig
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.core.util.getCountOrDash
import com.foodordering.krishnafoods.databinding.UserActivityProfileBinding
import com.foodordering.krishnafoods.user.util.LoadingDialog
import com.foodordering.krishnafoods.user.util.NavigationUtils
import com.foodordering.krishnafoods.user.util.loadUserAvatar
import com.foodordering.krishnafoods.user.util.showLogoutDialog
import com.foodordering.krishnafoods.user.util.showToast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

class ProfileActivity : AppCompatActivity() {

    private lateinit var binding: UserActivityProfileBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    private lateinit var loadingDialog: LoadingDialog

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = UserActivityProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        loadingDialog = LoadingDialog(this)

        setupInsets()
        setupViews()
    }

    override fun onResume() {
        super.onResume()
        checkUserSession()
    }

    private fun setupInsets() {
        val baseContentBottom = binding.profileContent.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.profileRoot) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.heroHeader.updatePadding(top = systemBars.top)
            binding.profileContent.updatePadding(bottom = baseContentBottom + systemBars.bottom)
            insets
        }
    }

    private fun checkUserSession() {
        val userId = auth.currentUser?.uid
        if (userId == null) {
            showToast(getString(R.string.session_expired))
            NavigationUtils.logoutUser(this)
        } else {
            fetchUserData(userId)
            fetchOrderStats(userId)
        }
    }

    private fun setupViews() {
        binding.btnBack.setOnClickListener { finish() }

        val openEdit = { startActivity(Intent(this, EditProfileActivity::class.java)) }
        binding.editProfileButton.setOnClickListener { openEdit() }
        binding.btnEditDetails.setOnClickListener { openEdit() }

        val openOrdersTab = {
            startActivity(Intent(this, MainActivity::class.java).apply {
                putExtra("OPEN_ORDERS_TAB", true)
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            })
            finish()
        }
        binding.statTotalOrdersCard.setOnClickListener { openOrdersTab() }
        binding.statActiveOrdersCard.setOnClickListener { openOrdersTab() }
        binding.statDeliveredOrdersCard.setOnClickListener { openOrdersTab() }
        binding.rowOrders.setOnClickListener { openOrdersTab() }

        binding.rowHelp.setOnClickListener {
            startActivity(Intent(this, UserEnquiryActivity::class.java))
        }
        binding.rowAdmin.setOnClickListener {
            NavigationUtils.verifyAdminAccess(this, loadingDialog)
        }
        binding.rowAbout.setOnClickListener {
            startActivity(Intent(this, AboutActivity::class.java))
        }

        binding.logoutButton.setOnClickListener {
            showLogoutDialog { NavigationUtils.logoutUser(this) }
        }

        binding.tvAppVersion.text =
            getString(R.string.drawer_version_format, BuildConfig.VERSION_NAME)
    }

    private fun fetchUserData(userId: String) {
        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (isDestroyed || isFinishing) return@addOnSuccessListener

                if (document.exists()) {
                    val isAdmin = document.getString("role") == "admin"
                    binding.apply {
                        userName.text = document.getString("name").validOr(
                            auth.currentUser?.displayName ?: getString(R.string.unknown_user)
                        )
                        userEmail.text = document.getString("email").validOr(auth.currentUser?.email)
                        shopName.text = document.getString("shopName").validOr(getString(R.string.no_shop_name))
                        userContact.text = document.getString("contact").validOr(null)
                        userAddress.text = document.getString("address").validOr(null)

                        roleBadge.isVisible = isAdmin
                        roleBadge.setText(R.string.drawer_role_admin)
                        rowAdmin.isVisible = isAdmin
                        adminDivider.isVisible = isAdmin

                        val photoUrl = document.getString("photoUrl")?.takeIf { it.isNotBlank() }
                            ?: auth.currentUser?.photoUrl?.toString()
                        profileImage.loadUserAvatar(photoUrl)
                    }
                } else {
                    binding.userName.text = auth.currentUser?.displayName ?: getString(R.string.unknown_user)
                    binding.userEmail.text = auth.currentUser?.email
                    binding.profileImage.loadUserAvatar(auth.currentUser?.photoUrl?.toString())
                    showToast(getString(R.string.user_profile_not_found))
                }
            }
            .addOnFailureListener { e ->
                if (!isDestroyed && !isFinishing) {
                    showToast(getString(R.string.error_loading_profile, e.localizedMessage.orEmpty()))
                }
            }
    }

    private fun fetchOrderStats(userId: String) {
        lifecycleScope.launch {
            val ordersRef = db.collection("orders").whereEqualTo("userId", userId)
            val (total, active, delivered) = coroutineScope {
                val totalDeferred = async { ordersRef.getCountOrDash() }
                val activeDeferred = async {
                    ordersRef.whereIn("status", listOf("Pending", "Accepted")).getCountOrDash()
                }
                val deliveredDeferred = async {
                    ordersRef.whereIn("status", listOf("Delivered", "Completed")).getCountOrDash()
                }
                Triple(totalDeferred.await(), activeDeferred.await(), deliveredDeferred.await())
            }
            if (!isDestroyed && !isFinishing) {
                binding.tvStatTotal.text = total
                binding.tvStatActive.text = active
                binding.tvStatDelivered.text = delivered
            }
        }
    }

    private fun String?.validOr(fallback: String?): String =
        this?.takeIf { it.isNotBlank() } ?: fallback ?: getString(R.string.not_available)
}
