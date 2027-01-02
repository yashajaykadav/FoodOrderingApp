package com.foodordering.krishnafoods.admin.viewmodel

// Author: Yash Kadav
// Email: yashkadav52@gmail.com


import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.foodordering.krishnafoods.admin.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdminSettingsViewModel : ViewModel() {
    private val repository = UserRepository()
    private val _searchQuery = MutableStateFlow("")

    private val _events = Channel<String>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    // Auto-updates UI when DB changes OR Search text changes
    val users = combine(repository.getUsersFlow(), _searchQuery) { users, query ->
        if (query.isEmpty()) users else users.filter {
            it.name.contains(query, true) || it.email.contains(query, true)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setSearchQuery(query: String) {
        _searchQuery.value = query.trim()
    }

    fun updateUserRole(userId: String, role: String) = viewModelScope.launch {
        if (userId.isBlank()) {
            _events.send("Invalid user ID")
            return@launch
        }
        if (role != "admin" && role != "user") {
            _events.send("Invalid role")
            return@launch
        }
        try {
            repository.updateUserRole(userId, role)
            _events.send("Role updated to $role")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _events.send("Error: ${e.message ?: "Failed to update role"}")
        }
    }

    fun deleteUser(userId: String) = viewModelScope.launch {
        if (userId.isBlank()) {
            _events.send("Invalid user ID")
            return@launch
        }
        try {
            repository.deleteUserCascading(userId)
            _events.send("User deleted successfully")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _events.send("Error: ${e.message ?: "Delete failed"}")
        }
    }
}