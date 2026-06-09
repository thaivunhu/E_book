package com.example.e_books.ui.reader.topmenu

import android.R
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.e_books.model.TocItem

@Suppress("DEPRECATION")
class TocAdapter (private val onClick: (TocItem) -> Unit): ListAdapter<TocItem, TocAdapter.ViewHolder>(DiffCallback()){
    inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val title: TextView = view.findViewById(R.id.text1)
        init {
            view.setOnClickListener { onClick(getItem(adapterPosition)) }
            title.setPadding(40, 40, 40, 40)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.simple_list_item_1, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.title.text = getItem(position).title
    }

    class DiffCallback : DiffUtil.ItemCallback<TocItem>() {
        override fun areItemsTheSame(oldItem: TocItem, newItem: TocItem) = oldItem.location == newItem.location
        override fun areContentsTheSame(oldItem: TocItem, newItem: TocItem) = oldItem == newItem
    }
}