/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.activity

import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.ActivityEditProfileBinding
import com.foodordering.krishnafoods.user.util.NetworkUtil
import com.foodordering.krishnafoods.user.util.loadUserAvatar
import com.foodordering.krishnafoods.user.util.showToast
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class EditProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditProfileBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    private var initialName = ""
    private var initialShop = ""
    private var initialContact = ""
    private var initialAddress = ""
    private var isDataLoaded = false
    private var isSaving = false

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightStatusBars = false

        setupInsets()
        setupBackHandling()

        val user = auth.currentUser
        if (user == null) {
            showToast(getString(R.string.session_expired))
            finish()
            return
        }

        val email = user.email.orEmpty().ifBlank { getString(R.string.not_available) }
        binding.tvHeaderEmail.text = user.displayName?.takeIf { it.isNotBlank() } ?: getString(R.string.your_account)
        binding.tvReadOnlyEmail.text = email
        binding.profileImage.loadUserAvatar(user.photoUrl?.toString())

        setupListeners()
        fetchUserData(user.uid)
    }

    private fun setupInsets() {
        val baseBarBottom = binding.bottomActionBar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            binding.heroHeader.updatePadding(top = systemBars.top)
            // Float sticky Save bar cleanly above whichever is taller: keyboard or gesture nav bar
            val bottomInset = maxOf(systemBars.bottom, ime.bottom)
            binding.bottomActionBar.updatePadding(bottom = baseBarBottom + bottomInset)
            insets
        }
    }

    private fun setupBackHandling() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                attemptExit()
            }
        })
    }

    private fun setupListeners() {
        binding.btnBack.setOnClickListener { attemptExit() }
        binding.cancelButton.setOnClickListener { attemptExit() }

        binding.saveButton.setOnClickListener {
            if (!isSaving && hasUnsavedChanges()) {
                NetworkUtil.requireInternet(this) { validateAndSaveProfile() }
            }
        }

        // Clear inline errors & update dirty Save button state as the user types
        binding.userNameEditText.doAfterTextChanged {
            binding.nameInputLayout.error = null
            val typed = it?.toString()?.trim().orEmpty()
            if (typed.isNotEmpty()) binding.tvHeaderEmail.text = typed
            updateSaveButtonState()
        }
        binding.shopNameEditText.doAfterTextChanged {
            binding.shopInputLayout.error = null
            updateSaveButtonState()
        }
        binding.userContactEditText.doAfterTextChanged {
            binding.phoneInputLayout.error = null
            updateSaveButtonState()
        }
        binding.userAddressEditText.doAfterTextChanged {
            binding.addressInputLayout.error = null
            updateSaveButtonState()
        }
    }

    private fun hasUnsavedChanges(): Boolean {
        if (!isDataLoaded) return false
        return binding.userNameEditText.text.toString().trim() != initialName ||
            binding.shopNameEditText.text.toString().trim() != initialShop ||
            binding.userContactEditText.text.toString().trim() != initialContact ||
            binding.userAddressEditText.text.toString().trim() != initialAddress
    }

    private fun updateSaveButtonState() {
        val enabled = isDataLoaded && !isSaving && hasUnsavedChanges()
        binding.saveButton.isEnabled = enabled
        binding.saveButton.alpha = if (enabled || isSaving) 1f else 0.55f
    }

    private fun attemptExit() {
        if (isSaving) return
        if (hasUnsavedChanges()) {
            MaterialAlertDialogBuilder(this)
                .setTitle(R.string.discard_changes_title)
                .setMessage(R.string.discard_changes_message)
                .setNegativeButton(R.string.keep_editing, null)
                .setPositiveButton(R.string.discard) { _, _ -> finish() }
                .show()
        } else {
            finish()
        }
    }

    private fun fetchUserData(userId: String) {
        binding.loadingIndicator.isVisible = true
        updateSaveButtonState()

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (isDestroyed || isFinishing) return@addOnSuccessListener
                binding.loadingIndicator.isVisible = false

                if (document.exists()) {
                    initialName = document.getString("name")?.trim().orEmpty()
                    initialShop = document.getString("shopName")?.trim().orEmpty()
                    initialContact = document.getString("contact")?.trim().orEmpty()
                    initialAddress = document.getString("address")?.trim().orEmpty()

                    binding.apply {
                        userNameEditText.setText(initialName)
                        shopNameEditText.setText(initialShop)
                        userContactEditText.setText(initialContact)
                        userAddressEditText.setText(initialAddress)

                        val email = document.getString("email")?.takeIf { it.isNotBlank() }
                            ?: auth.currentUser?.email.orEmpty()
                        if (email.isNotBlank()) {
                            tvReadOnlyEmail.text = email
                        }
                        if (initialName.isNotBlank()) {
                            tvHeaderEmail.text = initialName
                        }

                        val photoUrl = document.getString("photoUrl")?.takeIf { it.isNotBlank() }
                            ?: auth.currentUser?.photoUrl?.toString()
                        profileImage.loadUserAvatar(photoUrl)
                    }
                }
                isDataLoaded = true
                updateSaveButtonState()
            }
            .addOnFailureListener {
                if (!isDestroyed && !isFinishing) {
                    binding.loadingIndicator.isVisible = false
                    isDataLoaded = true
                    updateSaveButtonState()
                    Snackbar.make(
                        binding.rootLayout,
                        R.string.profile_load_failed,
                        Snackbar.LENGTH_SHORT
                    ).show()
                }
            }
    }

    private fun validateAndSaveProfile() {
        val name = binding.userNameEditText.text.toString().trim()
        val shop = binding.shopNameEditText.text.toString().trim()
        val contact = binding.userContactEditText.text.toString().trim()
        val address = binding.userAddressEditText.text.toString().trim()

        binding.nameInputLayout.error = null
        binding.shopInputLayout.error = null
        binding.phoneInputLayout.error = null
        binding.addressInputLayout.error = null

        var hasError = false
        if (name.length < 2) {
            binding.nameInputLayout.error = getString(R.string.name_short_error)
            if (!hasError) binding.userNameEditText.requestFocus()
            hasError = true
        }
        if (shop.length < 3) {
            binding.shopInputLayout.error = getString(R.string.shop_name_invalid)
            if (!hasError) binding.shopNameEditText.requestFocus()
            hasError = true
        }
        // Firestore Rule: Contact matches '^[0-9]{10}$'
        if (!contact.matches(Regex("^[0-9]{10}$"))) {
            binding.phoneInputLayout.error = getString(R.string.phone_invalid)
            if (!hasError) binding.userContactEditText.requestFocus()
            hasError = true
        }
        if (address.length < 10) {
            binding.addressInputLayout.error = getString(R.string.address_invalid)
            if (!hasError) binding.userAddressEditText.requestFocus()
            hasError = true
        }

        if (hasError) return
        saveToFirebase(name, shop, contact, address)
    }

    private fun saveToFirebase(name: String, shop: String, contact: String, address: String) {
        val userId = auth.currentUser?.uid ?: return

        isSaving = true
        setInputsEnabled(false)
        binding.saveButton.text = getString(R.string.saving)
        binding.saveProgress.isVisible = true
        updateSaveButtonState()

        // Only update Firestore-allowed profile fields
        val updates = mapOf(
            "name" to name,
            "shopName" to shop,
            "contact" to contact,
            "address" to address
        )

        db.collection("users").document(userId)
            .update(updates)
            .addOnSuccessListener {
                if (!isDestroyed && !isFinishing) {
                    initialName = name
                    initialShop = shop
                    initialContact = contact
                    initialAddress = address
                    showToast(getString(R.string.profile_setup_complete))
                    finish()
                }
            }
            .addOnFailureListener {
                if (!isDestroyed && !isFinishing) {
                    isSaving = false
                    setInputsEnabled(true)
                    binding.saveButton.text = getString(R.string.save_changes)
                    binding.saveProgress.isVisible = false
                    updateSaveButtonState()
                    Snackbar.make(
                        binding.rootLayout,
                        R.string.profile_save_failed,
                        Snackbar.LENGTH_LONG
                    ).show()
                }
            }
    }

    private fun setInputsEnabled(enabled: Boolean) {
        binding.userNameEditText.isEnabled = enabled
        binding.shopNameEditText.isEnabled = enabled
        binding.userContactEditText.isEnabled = enabled
        binding.userAddressEditText.isEnabled = enabled
        binding.cancelButton.isEnabled = enabled
    }
}
