package com.example.e_books.ui.home

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.ebooks.databinding.ItemCategoryBinding
import com.example.e_books.model.CategoryData

class CategoryAdapter(
    val categories: ArrayList<CategoryData>,
    private val onItemClick: (CategoryData) -> Unit
) : RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder>() {
    class CategoryViewHolder(val binding: ItemCategoryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onBindViewHolder(holder: CategoryViewHolder, position: Int) {
        val category = categories[position]
        holder.binding.apply {

            txtCategory.text = category.category

            root.setOnClickListener {
                onItemClick(category)
            }
        }
    }
    override fun getItemCount(): Int {
        return categories.size
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CategoryViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        val binding = ItemCategoryBinding.inflate(inflater, parent, false)
        return CategoryViewHolder(binding)
    }


    // Hàm tiện ích để cập nhật dữ liệu từ Firebase
    @SuppressLint("NotifyDataSetChanged")
    fun updateData(newData: ArrayList<CategoryData>) {
        categories.clear()
        categories.addAll(newData)
        notifyDataSetChanged() // Báo cho RecyclerView vẽ lại giao diện
    }


}