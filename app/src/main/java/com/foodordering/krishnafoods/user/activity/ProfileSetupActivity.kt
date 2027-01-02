/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateLayoutParams
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.ActivityProfileSetupBinding
import com.foodordering.krishnafoods.user.util.NetworkUtil
import com.foodordering.krishnafoods.user.util.showToast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class ProfileSetupActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfileSetupBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityProfileSetupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.hide()

        setupWindowInsets()
        setupListeners()
        loadExistingProfile()
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.rootLayout) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.lottieAvatar.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                topMargin = systemBars.top + (40 * resources.displayMetrics.density).toInt()
            }
            binding.btnSave.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = systemBars.bottom + (32 * resources.displayMetrics.density).toInt()
            }
            insets
        }
    }

    private fun setupListeners() {
        val intentName = intent.getStringExtra("USER_NAME")
        if (!intentName.isNullOrEmpty()) {
            binding.textViewTitle.text = getString(R.string.profile_welcome, intentName)
        }

        binding.btnSave.setOnClickListener {
            NetworkUtil.requireInternet(this) { validateAndSave() }
        }
    }

    private fun loadExistingProfile() {
        val user = auth.currentUser ?: return
        val intentName = intent.getStringExtra("USER_NAME")
        val intentEmail = intent.getStringExtra("USER_EMAIL")

        binding.editTextName.setText(intentName?.takeIf { it.isNotBlank() } ?: user.displayName)

        firestore.collection("users").document(user.uid).get()
            .addOnSuccessListener { document ->
                if (isDestroyed || isFinishing) return@addOnSuccessListener
                if (!document.exists()) return@addOnSuccessListener

                binding.editTextName.setText(document.getString("name")?.takeIf { it.isNotBlank() }
                    ?: intentName?.takeIf { it.isNotBlank() }
                    ?: user.displayName)
                binding.editTextContact.setText(document.getString("contact"))
                binding.editTextShopName.setText(document.getString("shopName"))
                binding.editTextAddress.setText(document.getString("address"))

                if (binding.editTextName.text.isNullOrBlank() && !intentEmail.isNullOrBlank()) {
                    binding.editTextName.requestFocus()
                }
            }
            .addOnFailureListener {
                if (!isDestroyed && !isFinishing) {
                    showToast(getString(R.string.profile_load_failed))
                }
            }
    }

    private fun validateAndSave() {
        val name = binding.editTextName.text.toString().trim()
        val contact = binding.editTextContact.text.toString().trim()
        val shopName = binding.editTextShopName.text.toString().trim()
        val address = binding.editTextAddress.text.toString().trim()
        val authPhone = auth.currentUser?.phoneNumber ?: ""

        binding.layoutName.error = null
        binding.layoutContact.error = null
        binding.layoutShopName.error = null
        binding.layoutAddress.error = null

        var isValid = true

        if (name.length < 2) {
            binding.layoutName.error = getString(R.string.name_required)
            if (isValid) binding.editTextName.requestFocus()
            isValid = false
        }

        val normalizedAuthPhone = authPhone.filter(Char::isDigit).takeLast(10)
        if (contact.isEmpty() && normalizedAuthPhone.isEmpty()) {
            binding.layoutContact.error = getString(R.string.phone_required)
            isValid = false
        } else if (contact.isNotEmpty() && !contact.matches(Regex("^[0-9]{10}$"))) {
            binding.layoutContact.error = getString(R.string.phone_invalid)
            isValid = false
        }

        if (shopName.length < 3) {
            binding.layoutShopName.error = getString(R.string.shop_name_invalid)
            isValid = false
        }

        if (address.length < 10) {
            binding.layoutAddress.error = getString(R.string.address_invalid)
            isValid = false
        }

        if (isValid) {
            val finalContact = contact.ifEmpty { normalizedAuthPhone }
            saveToFirestore(name, shopName, address, finalContact)
        }
    }

    private fun saveToFirestore(name: String, shop: String, address: String, contact: String) {
        val user = auth.currentUser ?: return
        setLoading(true)

        val userRef = firestore.collection("users").document(user.uid)

        val fcmToken = intent.getStringExtra("FCM_TOKEN")

        userRef.get().addOnSuccessListener { document ->

            val safeName = name.ifBlank { user.displayName ?: intent.getStringExtra("USER_NAME") ?: "Customer" }
            val safeEmail = user.email ?: ""

            val userData = hashMapOf<String, Any>(
                "uid" to user.uid,
                "name" to safeName,
                "email" to safeEmail,
                "contact" to contact,
                "shopName" to shop,
                "address" to address,
                "profileCompleted" to true,
                "updatedAt" to System.currentTimeMillis()
            )

            if (!fcmToken.isNullOrEmpty()) {
                userData["fcmToken"] = fcmToken
            }
            if (!document.exists()) {
                userData["role"] = "user"
                userData["createdAt"] = System.currentTimeMillis()
            }

            userRef.set(userData, SetOptions.merge())
                .addOnSuccessListener {
                    if (!isDestroyed) {
                        setLoading(false)
                        showToast(getString(R.string.profile_setup_complete))
                        navigateToHome()
                    }
                }
                .addOnFailureListener { e ->
                    if (!isDestroyed) {
                        setLoading(false)
                        showToast(getString(R.string.profile_save_failed))
                    }
                }
        }.addOnFailureListener { e ->
            setLoading(false)
            showToast("Check failed: ${e.localizedMessage}")
        }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.btnSave.isEnabled = !isLoading
        binding.formContainer.isEnabled = !isLoading
        binding.btnSave.text = if (isLoading) "" else getString(R.string.save_profile)
        binding.lottieLoading.visibility = if (isLoading) View.VISIBLE else View.GONE
    }

    private fun navigateToHome() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}