package com.example.e_books.ui.reader.topmenu

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.ebooks.databinding.BookmarkItemBinding
import com.example.e_books.model.BookmarkItem
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BookmarkAdapter(
    private val onItemClick: (BookmarkItem) -> Unit,
    private val onDeleteClick: (BookmarkItem) -> Unit
) : ListAdapter<BookmarkItem, BookmarkAdapter.BookmarkViewHolder>(DiffCallback()) {

    class DiffCallback : DiffUtil.ItemCallback<BookmarkItem>() {
        override fun areItemsTheSame(oldItem: BookmarkItem, newItem: BookmarkItem): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: BookmarkItem, newItem: BookmarkItem): Boolean {
            return oldItem.location == newItem.location && oldItem.timestamp == newItem.timestamp
        }
    }

    inner class BookmarkViewHolder(val binding: BookmarkItemBinding) : RecyclerView.ViewHolder(binding.root) {
        @SuppressLint("SetTextI18n")
        fun bind(item: BookmarkItem) {
            binding.txtChapter.text = item.title


            if (item.epub) {
                // 1. Trích xuất phần trăm đọc từ chuỗi JSON location của Readium
                try {
                    val locator = Locator.fromJSON(JSONObject(item.location))
                    val progression = locator?.locations?.totalProgression ?: 0.0
                    binding.txtPercent.text = "${(progression * 100).toInt()}%"
                } catch (e: Exception) {
                    binding.txtPercent.text = "0%"
                }
            } else {
                // Nếu là sách PDF: location chính là số thứ tự trang (0, 1, 2...)
                val pageIndex = item.location.toIntOrNull() ?: 0
                binding.txtPercent.text = "Trang ${pageIndex + 1}"
            }

            // 2. Chuyển đổi timestamp sang ngày giờ
            val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            binding.txtTimer.text = dateFormat.format(Date(item.timestamp))

            // 3. Xử lý click chọn Bookmark để nhảy trang
            binding.root.setOnClickListener {
                onItemClick(item)
            }

            // 4. Xử lý click nút Thùng rác để xóa
            binding.imageButton.setOnClickListener {
                onDeleteClick(item)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookmarkViewHolder {
        val binding = BookmarkItemBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return BookmarkViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookmarkViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}