package com.foodordering.krishnafoods.admin.util

// Author: Yash Kadav
// Email: yashkadav52@gmail.com

import com.google.firebase.firestore.FirebaseFirestore
import java.util.concurrent.ConcurrentHashMap

object UserCache {
    private val cache = ConcurrentHashMap<String, Pair<String, String>>() // ID -> (Name, Address)
    private val db = FirebaseFirestore.getInstance()

    fun getUserDetails(userId: String, onResult: (name: String, address: String) -> Unit) {
        cache[userId]?.let { (name, address) ->
            onResult(name, address)
            return
        }

        db.collection("users").document(userId).get()
            .addOnSuccessListener { doc ->
                val name = doc.getString("name") ?: "Unknown"
                val address = doc.getString("address") ?: "Not Specified"
                cache[userId] = Pair(name, address)
                onResult(name, address)
            }
            .addOnFailureListener {
                onResult("Unknown", "Not Specified")
            }
    }
}
