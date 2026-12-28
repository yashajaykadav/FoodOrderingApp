package com.foodordering.krishnafoods.user.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.foodordering.krishnafoods.user.repository.FoodRepository

class FoodViewModel : ViewModel() {
    private val repository = FoodRepository()

    private val _foodItems = MutableLiveData<List<FoodItem>>()
    val foodItems: LiveData<List<FoodItem>> get() = _foodItems

    private val _categories = MutableLiveData<List<String>>()
    val categories: LiveData<List<String>> get() = _categories

    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> get() = _errorMessage

    private val _selectedCategory = MutableLiveData<String?>(null)
    val selectedCategory: LiveData<String?> get() = _selectedCategory

    private val _searchQuery = MutableLiveData("")
    val searchQuery: LiveData<String> get() = _searchQuery

    fun startListeningToFoodItems() {
        repository.listenToFoodItems(
            onResult = { foodList ->
                val sortedList = foodList.sortedBy { it.name.lowercase() }
                _errorMessage.value = null
                _foodItems.value = sortedList

                // Derive categories directly from the live product stream (avoids extra Firestore read)
                val derivedCategories = sortedList
                    .map { normalizeCategory(it.category) }
                    .filter { it.isNotEmpty() }
                    .distinctBy { it.lowercase() }
                    .sorted()
                if (_categories.value != derivedCategories) {
                    _categories.value = derivedCategories
                }

                // Clear active category only if it no longer exists in the catalog
                val currentCategory = _selectedCategory.value
                if (currentCategory != null && currentCategory !in derivedCategories) {
                    _selectedCategory.value = null
                }
            },
            onError = { err ->
                _errorMessage.value = err.message ?: "Failed to load products"
                if (_foodItems.value == null) {
                    _foodItems.value = emptyList()
                }
            }
        )
    }

    fun stopListening() {
        repository.stopListening()
    }

    fun setSelectedCategory(category: String?) {
        _selectedCategory.value = category?.let(::normalizeCategory)?.takeIf { it.isNotEmpty() }
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun clearFilters() {
        _selectedCategory.value = null
        _searchQuery.value = ""
    }

    fun getFilteredItems(): List<FoodItem> {
        val allItems = _foodItems.value.orEmpty()
        val category = _selectedCategory.value
        val query = _searchQuery.value.orEmpty().trim().lowercase()

        return allItems.filter { item ->
            val matchesCategory = category == null || normalizeCategory(item.category).equals(category, ignoreCase = true)
            val matchesQuery = query.isEmpty() ||
                item.name.lowercase().contains(query) ||
                item.category.lowercase().contains(query) ||
                item.weight.lowercase().contains(query)
            matchesCategory && matchesQuery
        }
    }

    private fun normalizeCategory(category: String): String {
        val cleaned = category.trim().replace(Regex("\\s+"), " ")
        return if (cleaned.equals("drink", ignoreCase = true) || cleaned.equals("drinks", ignoreCase = true)) {
            "Drinks"
        } else {
            cleaned
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.stopListening()
    }
}
