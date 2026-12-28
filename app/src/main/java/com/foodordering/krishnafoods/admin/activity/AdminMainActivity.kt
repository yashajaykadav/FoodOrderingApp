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
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false

        // Gate admin UI and dashboard Firestore reads until role == "admin" is confirmed
        verifyAdminAccessAndInflate()
    }

    private fun verifyAdminAccessAndInflate() {
        val uid = firebaseAuth.currentUser?.uid ?: run {
            finish()
            return
        }

        firestore.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                if (isDestroyed || isFinishing) return@addOnSuccessListener
                if (doc.getString("role") == "admin") {
                    binding = ActivityAdminMainBinding.inflate(layoutInflater)
                    setContentView(binding.root)
                } else {
                    finish()
                }
            }
            .addOnFailureListener {
                if (!isDestroyed && !isFinishing) finish()
            }
    }
}