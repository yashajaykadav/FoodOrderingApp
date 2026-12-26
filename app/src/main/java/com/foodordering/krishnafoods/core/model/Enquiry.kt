/*
 * Developed by: Yash Kadav
 * Email: yashkadav52@gmail.com
 * Project: Krishna Foods (ADCET CSE 2026)
 */

package com.foodordering.krishnafoods.core.model

import androidx.annotation.Keep
import com.google.firebase.firestore.Exclude

@Keep
data class Enquiry(

    // Firestore document ID (Populated manually in ViewModel/Repo)
    val id: String = "",

    val userId: String = "",
    val message: String = "",
    val reply: String = "",

    // Default 0L prevents null pointer exceptions during deserialization
    val timestamp: Long = 0L,

    // Admin-only: Used to display the user's name in the Admin List.
    // @get:Exclude prevents this field from being written to Firestore.
    @get:Exclude
    val userName: String = ""
)