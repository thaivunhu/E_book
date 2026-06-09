package com.example.e_books.ui.library

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.ebooks.R
import com.example.ebooks.databinding.BookItemLibraryBinding
import com.example.e_books.model.BookData

class BookInLibraryAdapter(
    var dsLibrary: ArrayList<BookData>,
    private val onItemClick: (BookData) -> Unit,
    private val onDeleteClick: ((BookData) -> Unit)? = null // Đổi tên ở đây
): RecyclerView.Adapter<BookInLibraryAdapter.BookLibraryViewHolder>() {
    class BookLibraryViewHolder(val binding: BookItemLibraryBinding) : RecyclerView.ViewHolder(binding.root)

    override fun getItemCount(): Int {
        return dsLibrary.size
    }

    override fun onCreateViewHolder(
        p0: ViewGroup,
        p1: Int
    ): BookLibraryViewHolder {
        val binding = BookItemLibraryBinding.inflate(LayoutInflater.from(p0.context), p0, false)
        return BookLibraryViewHolder(binding)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(
        holder: BookLibraryViewHolder,
        position: Int
    ) {
        val book = dsLibrary[position]
        holder.binding.apply {
            Glide.with(imgBookLibrary.context)
                .load(book.image)
                .placeholder(R.drawable.img_placeholder)
                .error(R.drawable.img_placeholder)
                .into(imgBookLibrary)
            txtTitle.text = book.title
            txtAuthor.text = book.author
            txtCategory.text = book.nameCategory
            if(book.epubUrl.isNotEmpty()){
                tagAudio.visibility = View.VISIBLE
            }else{
                tagAudio.visibility = View.GONE
            }

            // Kích thước của nút thùng rác (80dp chuyển sang pixel)
            val density = root.context.resources.displayMetrics.density
            val deleteWidthPx = 80 * density

            mainCard.setOnClickListener {
                if (mainCard.translationX != 0f) {
                    // Nếu đang mở hở thùng rác ra thì bấm vào sẽ đóng lại
                    mainCard.animate().translationX(0f).setDuration(150).start()
                } else {
                    onItemClick(book)
                }
            }

            // Chỉ bật tính năng vuốt nếu có truyền hàm xóa (onDeleteClick != null)
            if (onDeleteClick != null) {

                layoutDelete.setOnClickListener {
                    onDeleteClick.invoke(book)
                    mainCard.animate().translationX(0f).setDuration(150).start()
                }

                // vuốt item sang trái để xóa
                var startX = 0f
                var startY = 0f
                var isSwiping = false

                mainCard.setOnTouchListener { view, event ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.rawX
                            startY = event.rawY
                            isSwiping = false
                            false
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dX = event.rawX - startX
                            val dY = event.rawY - startY

                            if (Math.abs(dX) > Math.abs(dY) && Math.abs(dX) > 10f) {
                                isSwiping = true
                                view.parent.requestDisallowInterceptTouchEvent(true)
                            }

                            if (isSwiping) {
                                if (dX < 0) {
                                    view.translationX = Math.max(dX, -deleteWidthPx)
                                } else {
                                    view.translationX = 0f
                                }
                                true
                            } else {
                                false
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            if (isSwiping) {
                                val dX = event.rawX - startX
                                if (dX < -(deleteWidthPx / 2)) {
                                    view.animate().translationX(-deleteWidthPx).setDuration(150).start()
                                } else {
                                    view.animate().translationX(0f).setDuration(150).start()
                                }
                            }
                            isSwiping
                        }
                        else -> false
                    }
                }
            } else {
                // Tắt hoàn toàn sự kiện vuốt và click thùng rác nếu ở màn hình Category/Search
                mainCard.setOnTouchListener(null)
                layoutDelete.setOnClickListener(null)
            }
        }
    }


    // Hàm tiện ích để cập nhật dữ liệu từ Firebase
    @SuppressLint("NotifyDataSetChanged")
    fun updateData(newData: ArrayList<BookData>) {
        dsLibrary.clear()
        dsLibrary.addAll(newData)
        notifyDataSetChanged() // Báo cho RecyclerView vẽ lại giao diện
    }
}