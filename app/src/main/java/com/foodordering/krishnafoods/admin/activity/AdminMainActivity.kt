// Author: Yash Kadav
// Email: yashkadav52@gmail.com

package com.foodordering.krishnafoods.admin.activity

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import com.foodordering.krishnafoods.databinding.ActivityAdminMainBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AdminMainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminMainBinding
    private val firebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val firestore by lazy { FirebaseFirestore.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityAdminMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        verifyAdminAccess()

    }

    private fun verifyAdminAccess() {
        val uid = firebaseAuth.currentUser?.uid ?: run {
            finish()
            return
        }

        firestore.collection("users").document(uid).get()
            .addOnSuccessListener {
                if (it.getString("role") != "admin") {
                    finish()
                }
            }
            .addOnFailureListener {
                finish()
            }
    }
}