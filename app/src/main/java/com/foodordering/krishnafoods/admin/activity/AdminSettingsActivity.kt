// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.activity

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.adapter.UserAction
import com.foodordering.krishnafoods.admin.adapter.UserManagementAdapter
import com.foodordering.krishnafoods.admin.model.User
import com.foodordering.krishnafoods.admin.viewmodel.AdminSettingsViewModel
import com.foodordering.krishnafoods.core.util.ThemePreference
import com.foodordering.krishnafoods.core.util.applyEdgeToEdge
import com.foodordering.krishnafoods.databinding.ActivityAdminSettingsBinding
import com.foodordering.krishnafoods.user.activity.LoginActivity
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AdminSettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminSettingsBinding
    private val viewModel: AdminSettingsViewModel by viewModels()
    private val auth by lazy { FirebaseAuth.getInstance() }

    // Adapter with click callbacks
    private val adapter by lazy {
        UserManagementAdapter(auth.currentUser?.uid) { user, action ->
            when (action) {
                UserAction.DELETE -> confirmDelete(user)
                UserAction.MAKE_ADMIN -> updateRole(user, "admin")
                UserAction.MAKE_USER -> updateRole(user, "user")
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminSettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUI()
        observeData()
    }

    private fun setupUI() {
        applyEdgeToEdge(binding.root, binding.toolbar) // Custom Extension

        binding.apply {
            rvUserManagement.layoutManager = LinearLayoutManager(this@AdminSettingsActivity)
            rvUserManagement.adapter = adapter

            toolbar.setNavigationOnClickListener { finish() }

            switchDarkMode.isChecked = ThemePreference.isDarkMode(this@AdminSettingsActivity)
            switchDarkMode.setOnCheckedChangeListener { _, isChecked ->
                ThemePreference.setDarkMode(this@AdminSettingsActivity, isChecked)
            }

            btnLogout.setOnClickListener { logout() }

            etSearch.addTextChangedListener { text ->
                viewModel.setSearchQuery(text.toString())
            }
        }
    }

    private fun observeData() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.users.collectLatest { userList ->
                        adapter.submitList(userList)
                        binding.emptyStateUsers.isVisible = userList.isEmpty()
                    }
                }
                launch {
                    viewModel.events.collect { message ->
                        showToast(message)
                    }
                }
            }
        }
    }

    private fun updateRole(user: User, role: String) {
        if (user.id == auth.currentUser?.uid) {
            showToast(getString(R.string.cannot_change_own_role))
            return
        }
        viewModel.updateUserRole(user.id, role)
    }

    private fun confirmDelete(user: User) {
        if (user.id == auth.currentUser?.uid) {
            showToast(getString(R.string.cannot_delete_own_account))
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(getString(R.string.delete_user_confirm_title, user.name))
            .setMessage(getString(R.string.delete_user_confirm_message))
            .setPositiveButton(R.string.delete) { _, _ ->
                viewModel.deleteUser(user.id)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun logout() {
        auth.signOut()
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
        finishAffinity()
    }

    private fun showToast(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }
}
