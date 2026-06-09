package com.example.e_books.ui.home.search

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.ebooks.databinding.ItemSearchHistoryBinding

class SearchHistoryAdapter(
    private var historyList: List<String>,
    private val onItemClick: (String) -> Unit,
    private val onDeleteClick: (String) -> Unit
): RecyclerView.Adapter<SearchHistoryAdapter.SearchHistoryViewHolder>() {
    class SearchHistoryViewHolder(val binding: ItemSearchHistoryBinding) : RecyclerView.ViewHolder(binding.root)
    override fun getItemCount(): Int {
        return historyList.size
    }

    override fun onCreateViewHolder(
        p0: ViewGroup,
        p1: Int
    ): SearchHistoryViewHolder {
        val binding = ItemSearchHistoryBinding.inflate(LayoutInflater.from(p0.context), p0, false)
        return SearchHistoryViewHolder(binding)
    }

    override fun onBindViewHolder(
        holder: SearchHistoryViewHolder,
        position: Int
    ) {
        val query = historyList[position]
        holder.binding.apply {
            txtHistory.text = query
            root.setOnClickListener {
                onItemClick(query)
            }
            btnDeleteHistoryItem.setOnClickListener {
                onDeleteClick(query)
            }
        }
    }

    @SuppressLint("NotifyDataSetChanged")
    fun updateData(newList: List<String>) {
        historyList = newList
        notifyDataSetChanged()
    }

}