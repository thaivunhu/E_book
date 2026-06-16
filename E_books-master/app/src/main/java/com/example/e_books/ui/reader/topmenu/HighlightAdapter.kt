package com.example.e_books.ui.reader.topmenu

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.e_books.model.HighlightItem
import com.example.ebooks.databinding.HighlightItemBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HighlightAdapter(
    private val onItemClick: (HighlightItem) -> Unit,
    private val onDeleteClick: (HighlightItem) -> Unit
): ListAdapter<HighlightItem, HighlightAdapter.HighlightViewHolder>(DiffCallback()) {
    // Kế thừa ListAdapter yêu cầu DiffCallback để so sánh dữ liệu tự động
    class DiffCallback : DiffUtil.ItemCallback<HighlightItem>() {
        override fun areItemsTheSame(oldItem: HighlightItem, newItem: HighlightItem): Boolean {
            return oldItem.id == newItem.id // So sánh ID
        }

        override fun areContentsTheSame(oldItem: HighlightItem, newItem: HighlightItem): Boolean {
            return oldItem == newItem // So sánh toàn bộ nội dung
        }
    }

    inner class HighlightViewHolder(val binding: HighlightItemBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: HighlightItem) {
            // Đổ dữ liệu vào giao diện
            binding.txtChapter.text = item.chapterTitle
            binding.txtContent.text = item.content

            // Chuyển đổi Timestamp (Long) sang chuỗi ngày giờ dễ đọc
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            binding.txtTimer.text = dateFormat.format(Date(item.timestamp))

            // Xử lý sự kiện bấm vào toàn bộ Item (Để nhảy tới đoạn văn bản)
            binding.root.setOnClickListener {
                onItemClick(item)
            }

            // Xử lý sự kiện bấm vào nút Thùng rác
            binding.imageButton.setOnClickListener {
                onDeleteClick(item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): HighlightViewHolder {
        val binding = HighlightItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return HighlightViewHolder(binding)
    }

    override fun onBindViewHolder(holder: HighlightViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}