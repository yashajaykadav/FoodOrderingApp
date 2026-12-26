/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.user.activity

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.databinding.ActivityEditProfileBinding
import com.foodordering.krishnafoods.user.util.loadUrl
import com.foodordering.krishnafoods.user.util.showToast
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class EditProfileActivity : AppCompatActivity() {

    private lateinit var binding: ActivityEditProfileBinding
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val db by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityEditProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        // Check session immediately
        val userId = auth.currentUser?.uid
        if (userId == null) {
            showToast("Session expired.")
            finish()
            return
        }

        fetchUserData(userId)
        setupListeners()
    }

    private fun setupToolbar() {
        binding.profileToolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupListeners() {
        binding.saveButton.setOnClickListener {
            validateAndSaveProfile()
        }
        binding.cancelButton.setOnClickListener { finish() }
    }

    private fun fetchUserData(userId: String) {
        binding.saveButton.isEnabled = false

        db.collection("users").document(userId).get()
            .addOnSuccessListener { document ->
                if (isDestroyed) return@addOnSuccessListener

                if (document.exists()) {
                    binding.apply {
                        userNameEditText.setText(document.getString("name"))
                        shopNameEditText.setText(document.getString("shopName"))
                        userContactEditText.setText(document.getString("contact"))
                        userAddressEditText.setText(document.getString("address"))
                        profileImage.loadUrl(document.getString("photoUrl"))
                    }
                }
                binding.saveButton.isEnabled = true
            }
            .addOnFailureListener {
                if (!isDestroyed) binding.saveButton.isEnabled = true
            }
    }

    private fun validateAndSaveProfile() {
        val name = binding.userNameEditText.text.toString().trim()
        val shop = binding.shopNameEditText.text.toString().trim()
        val contact = binding.userContactEditText.text.toString().trim()
        val address = binding.userAddressEditText.text.toString().trim()

        // 1. Validation Logic (Must match Firestore Rules)
        if (name.isEmpty()) {
            binding.userNameEditText.error = "Name is required"
            return
        }

        if (shop.length < 3) {
            binding.shopNameEditText.error = "Shop name must be 3+ chars"
            return
        }

        // Firestore Rule: Contact matches '^[0-9]{10}$'
        if (!contact.matches(Regex("^[0-9]{10}$"))) {
            binding.userContactEditText.error = "Enter valid 10-digit number"
            return
        }

        if (address.length < 10) {
            binding.userAddressEditText.error = "Address must be complete (10+ chars)"
            return
        }

        saveToFirebase(name, shop, contact, address)
    }

    private fun saveToFirebase(name: String, shop: String, contact: String, address: String) {
        val userId = auth.currentUser?.uid ?: return

        // UI Feedback: Show "Saving..."
        val originalText = binding.saveButton.text
        binding.saveButton.text = "Saving..."
        binding.saveButton.isEnabled = false

        val updates = mapOf(
            "name" to name,
            "shopName" to shop,
            "contact" to contact,
            "address" to address
            // Note: We do NOT update 'role' here. Good security.
        )

        db.collection("users").document(userId)
            .update(updates)
            .addOnSuccessListener {
                if (!isDestroyed) {
                    showToast("Profile updated!")
                    finish()
                }
            }
            .addOnFailureListener { e ->
                if (!isDestroyed) {
                    showToast("Update failed: ${e.localizedMessage}")
                    binding.saveButton.text = originalText
                    binding.saveButton.isEnabled = true
                }
            }
    }
}