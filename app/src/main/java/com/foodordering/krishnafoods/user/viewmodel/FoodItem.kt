// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.user.viewmodel

import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName

@IgnoreExtraProperties
data class FoodItem(
    @DocumentId
    var id: String = "",

    @get:PropertyName("imageUrl")
    @set:PropertyName("imageUrl")
    var imageUrl: String = "",

    @get:PropertyName("name")
    @set:PropertyName("name")
    var name: String = "",

    @get:PropertyName("originalPrice")
    @set:PropertyName("originalPrice")
    var originalPrice: Int = 0,

    @get:PropertyName("offerPrice")
    @set:PropertyName("offerPrice")
    var offerPrice: Int = 0,

    @get:PropertyName("weight")
    @set:PropertyName("weight")
    var weight: String = "",

    @get:PropertyName("category")
    @set:PropertyName("category")
    var category: String = "",

    // In-memory cart quantity, not read/written as product catalog stock
    var quantity: Int = 1,

    @get:PropertyName("description")
    @set:PropertyName("description")
    var description: String = ""
) {
    // A no-arg constructor is required by Firestore for deserialization.
    constructor() : this(id = "")

    @get:Exclude
    val hasValidOffer: Boolean
        get() = offerPrice > 0 && offerPrice < originalPrice

    @get:Exclude
    val effectivePrice: Int
        get() = if (hasValidOffer) offerPrice else originalPrice

    @get:Exclude
    val discountPercent: Int
        get() = if (hasValidOffer && originalPrice > 0) {
            ((originalPrice - offerPrice) * 100) / originalPrice
        } else {
            0
        }
}