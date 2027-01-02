// Author: Yash Kadav
// Email: yashkadav52@gmail.com
package com.foodordering.krishnafoods.admin.adapter

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.foodordering.krishnafoods.R
import com.foodordering.krishnafoods.admin.model.User
import com.foodordering.krishnafoods.admin.util.loadUrl
import com.foodordering.krishnafoods.databinding.ItemUserManagementBinding

// Enum stays the same
enum class UserAction { DELETE, MAKE_ADMIN, MAKE_USER }

class UserManagementAdapter(
    private val currentUserId: String?,
    private val onActionClick: (User, UserAction) -> Unit
) : ListAdapter<User, UserManagementAdapter.UserViewHolder>(UserDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): UserViewHolder {
        // Inflate using ViewBinding
        val binding = ItemUserManagementBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return UserViewHolder(binding)
    }

    override fun onBindViewHolder(holder: UserViewHolder, position: Int) {
        holder.bind(getItem(position), onActionClick)
    }

    inner class UserViewHolder(private val binding: ItemUserManagementBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(user: User, onAction: (User, UserAction) -> Unit) {
            binding.apply {
                val context = root.context
                tvUserName.text = user.name
                tvUserEmail.text = user.email

                // Optimization: Use the modular extension for images
                ivProfilePhoto.loadUrl(user.photoUrl)

                // Role badge with tonal colors
                val isAdmin = user.role.equals("admin", ignoreCase = true)
                tvUserRole.text = context.getString(if (isAdmin) R.string.role_admin else R.string.role_user)
                val badgeBg = if (isAdmin) R.color.brand_primary_soft else R.color.surface_tinted
                val badgeText = if (isAdmin) R.color.brand_primary else R.color.text_secondary
                tvUserRole.setTextColor(ContextCompat.getColor(context, badgeText))
                ViewCompat.setBackgroundTintList(
                    tvUserRole,
                    ColorStateList.valueOf(ContextCompat.getColor(context, badgeBg))
                )

                // Hide actions on the current admin's own card
                layoutButtons.isVisible = user.id != currentUserId

                // Logic: Toggle Button Visibility using KTX
                btnMakeAdmin.isVisible = !isAdmin
                btnMakeUser.isVisible = isAdmin

                // Click Listeners
                btnMakeAdmin.setOnClickListener { onAction(user, UserAction.MAKE_ADMIN) }
                btnMakeUser.setOnClickListener { onAction(user, UserAction.MAKE_USER) }
                btnDeleteUser.setOnClickListener { onAction(user, UserAction.DELETE) }
            }
        }
    }
}

class UserDiffCallback : DiffUtil.ItemCallback<User>() {
    override fun areItemsTheSame(oldItem: User, newItem: User) = oldItem.id == newItem.id
    override fun areContentsTheSame(oldItem: User, newItem: User) = oldItem == newItem
}
