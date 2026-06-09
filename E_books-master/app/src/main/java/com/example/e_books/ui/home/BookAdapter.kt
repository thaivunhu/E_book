package com.example.e_books.ui.home

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.ebooks.R
import com.example.ebooks.databinding.BookItemBinding
import com.example.e_books.model.BookData

class BookAdapter(
    var ds: ArrayList<BookData>,
    private val isHorizontal: Boolean = false,
    private val onItemClick: (BookData) -> Unit // Lambda cho sự kiện click
) : RecyclerView.Adapter<BookAdapter.BookViewHolder>() {
    class BookViewHolder(val binding: BookItemBinding) : RecyclerView.ViewHolder(binding.root)


    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BookViewHolder {
        val inflater = LayoutInflater.from(parent.context)

        val view = if (isHorizontal) {
            inflater.inflate(R.layout.book_item_horizontal, parent, false)
        } else {
            inflater.inflate(R.layout.book_item, parent, false)
        }


        val binding = BookItemBinding.bind(view)
        return BookViewHolder(binding)
    }

    override fun onBindViewHolder(holder: BookViewHolder, position: Int) {
        val book = ds[position]

        holder.binding.apply {
            Glide.with(imgBook1.context)
                .load(book.image)
                .placeholder(R.drawable.img_placeholder)
                .error(R.drawable.img_placeholder)
                .into(imgBook1)
            txtTagCategory.text = book.nameCategory
            txtTitle.text = book.title
            txtAuthor.text = book.author
            if(book.epubUrl.isNotEmpty()){
                tagAudio.visibility = View.VISIBLE
            }else{
                tagAudio.visibility = View.GONE
            }

            root.setOnClickListener {
                onItemClick(book)
            }

        }
    }

    override fun getItemCount(): Int {
        return ds.size
    }

    // Hàm tiện ích để cập nhật dữ liệu từ Firebase
    @SuppressLint("NotifyDataSetChanged")
    fun updateData(newData: ArrayList<BookData>) {
        ds.clear()
        ds.addAll(newData)
        notifyDataSetChanged() // Báo cho RecyclerView vẽ lại giao diện
    }


}