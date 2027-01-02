/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.admin.repository

import android.util.Log

import com.foodordering.krishnafoods.admin.model.Feedback
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class FeedbackRepository {

    private val db = FirebaseFirestore.getInstance()
    private val pageSize = 10L

    /**
     * Fetches a page of feedback and populates user names manually.
     * Returns: Pair(List of Items, Last Document for next page)
     */
    suspend fun getFeedback(lastDoc: DocumentSnapshot?): Pair<List<Feedback>, DocumentSnapshot?> {

        // 1. Construct Query (Pagination)
        var query = db.collection("feedback")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .limit(pageSize)

        if (lastDoc != null) {
            query = query.startAfter(lastDoc)
        }

        // 2. Fetch Feedbacks
        val snapshot = query.get().await()
        if (snapshot.isEmpty) return Pair(emptyList(), lastDoc)

        val newLastDoc = snapshot.documents.last()

        // Map initial data (without names yet)
        val feedbacks = snapshot.documents.map { doc ->
            Feedback(
                feedbackId = doc.id,
                userId = doc.getString("userId") ?: "",
                // Ensure this matches your DB field ("feedback" or "message")
                message = doc.getString("feedback") ?: doc.getString("message") ?: "",
                rating = (doc.get("rating") as? Number)?.toInt()?.coerceIn(0, 5) ?: 0,
                timestamp = (doc.get("timestamp") as? Number)?.toLong()
                    ?: doc.getTimestamp("timestamp")?.toDate()?.time
                    ?: 0L
            )
        }

        // 3. Populate User Names (The "Join")
        val userIds = feedbacks.map { it.userId }.filter { it.isNotEmpty() }.distinct()

        if (userIds.isNotEmpty()) {
            val userMap = mutableMapOf<String, String>()

            // Firestore 'whereIn' supports max 10 values, so we chunk requests
            userIds.chunked(10).forEach { batchIds ->
                try {
                    val users = db.collection("users")
                        .whereIn(FieldPath.documentId(), batchIds)
                        .get()
                        .await()

                    users.forEach { userDoc ->
                        userMap[userDoc.id] = userDoc.getString("name") ?: "Unknown"
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("FeedbackRepository", "Failed to load user name for feedback", e)
                }
            }

            // Update the local objects with fetched names
            feedbacks.forEach { feedback ->
                feedback.userName = userMap[feedback.userId] ?: "Unknown User"
            }
        }

        return Pair(feedbacks, newLastDoc)
    }
}