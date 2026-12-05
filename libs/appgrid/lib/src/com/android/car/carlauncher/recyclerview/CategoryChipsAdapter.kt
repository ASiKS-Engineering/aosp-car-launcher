/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.car.carlauncher.recyclerview

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.android.car.carlauncher.R
import com.android.car.carlauncher.datasources.Category

class CategoryChipsAdapter(
    private val context: Context,
    private var selectedCategory: Category,
    private val onCategorySelected: (Category) -> Unit
) : RecyclerView.Adapter<CategoryChipsAdapter.ViewHolder>() {

    private var categories: List<Category> = emptyList()

    fun setCategories(newCategories: List<Category>) {
        categories = newCategories
        notifyDataSetChanged()
    }

    fun updateSelectedCategory(category: Category) {
        val oldSelected = selectedCategory
        selectedCategory = category
        val oldIndex = categories.indexOf(oldSelected)
        val newIndex = categories.indexOf(selectedCategory)
        if (oldIndex != -1) notifyItemChanged(oldIndex)
        if (newIndex != -1) notifyItemChanged(newIndex)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(context).inflate(
            R.layout.category_item,
            parent,
            false
        )
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val category = categories[position]
        holder.bind(category, category == selectedCategory, position == 0)
    }

    override fun getItemCount(): Int = categories.size

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val categoryChipRoot: View = itemView.findViewById(R.id.category_chip_root)
        private val categoryText: TextView = itemView.findViewById(R.id.category_name)
        private val categoryIcon: ImageView = itemView.findViewById(R.id.category_icon)
        private val categoryDivider: View = itemView.findViewById(R.id.category_divider)

        fun bind(category: Category, isSelected: Boolean, isFirstItem: Boolean) {
            categoryText.text = context.getString(category.nameRes)
            categoryIcon.setImageResource(category.iconRes)
            categoryChipRoot.isSelected = isSelected
            categoryDivider.visibility = if (isFirstItem) View.VISIBLE else View.GONE
            categoryChipRoot.setOnClickListener {
                onCategorySelected(category)
            }
        }
    }
}
