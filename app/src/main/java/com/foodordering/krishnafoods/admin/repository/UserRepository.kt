package com.foodordering.krishnafoods.admin.repository

// Author: Yash Kadav
// Email: yashkadav52@gmail.com

import android.util.Log
import com.foodordering.krishnafoods.admin.model.User
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class UserRepository {
    private val db = FirebaseFirestore.getInstance()

    // Real-time user list
    fun getUsersFlow() = callbackFlow {
        val listener = db.collection("users")
            .orderBy("name", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e("UserRepository", "Error listening to users", error)
                    return@addSnapshotListener
                }
                val users = snapshot?.documents?.mapNotNull { doc ->
                    doc.toObject(User::class.java)?.apply { id = doc.id }
                } ?: emptyList()
                trySend(users)
            }
        awaitClose { listener.remove() }
    }

    suspend fun updateUserRole(userId: String, newRole: String) {
        if (newRole != "admin" && newRole != "user") {
            throw IllegalArgumentException("Invalid role")
        }
        db.collection("users").document(userId).update("role", newRole).await()
    }

    // Parallel fetching + chunked batch delete (respects Firestore 500-op batch limit)
    suspend fun deleteUserCascading(userId: String) = coroutineScope {
        val userRef = db.collection("users").document(userId)

        val ordersDeferred = async { db.collection("orders").whereEqualTo("userId", userId).get().await() }
        val feedbackDeferred = async { db.collection("feedback").whereEqualTo("userId", userId).get().await() }
        val enquiriesDeferred = async { userRef.collection("enquiries").get().await() }

        val refsToDelete = buildList {
            add(userRef)
            addAll(ordersDeferred.await().documents.map { it.reference })
            addAll(feedbackDeferred.await().documents.map { it.reference })
            addAll(enquiriesDeferred.await().documents.map { it.reference })
        }

        // Firestore limits each WriteBatch to 500 operations
        refsToDelete.chunked(450).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it) }
            batch.commit().await()
        }
    }
}