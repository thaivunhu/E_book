package com.example.e_books.ui.account

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.ebooks.databinding.ItemSubscriptionPackageBinding

import com.example.e_books.model.SubscriptionPackage

class SubscriptionPackageAdapter(
    val packages: ArrayList<SubscriptionPackage>,
    private val onItemClick: (SubscriptionPackage) -> Unit
): RecyclerView.Adapter<SubscriptionPackageAdapter.SubscriptionPackageViewHolder>() {
    inner class SubscriptionPackageViewHolder(val binding: ItemSubscriptionPackageBinding) : RecyclerView.ViewHolder(binding.root){
        fun bind(pkg: SubscriptionPackage) {
            binding.apply {
                binding.txtTitle.text = pkg.title
                binding.txtPrice.text = pkg.priceText

                // Khi người dùng bấm vào thẻ, gọi hàm onItemClick và truyền đúng gói cước đó ra
                binding.cardLayout.setOnClickListener {
                    onItemClick(pkg)
                }
            }

        }
    }

    override fun getItemCount(): Int {
        return packages.size
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        position: Int
    ): SubscriptionPackageViewHolder {
        val binding = ItemSubscriptionPackageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SubscriptionPackageViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: SubscriptionPackageViewHolder,
        position: Int
    ) {
        holder.bind(packages[position])
    }

}