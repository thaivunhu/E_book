package com.example.e_books.ui.reader.topmenu

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.databinding.FragmentBookmarkBinding
import com.example.e_books.model.TocItem
import com.example.e_books.viewmodel.SharedViewModel


class BookmarkFragment : Fragment() {
    private var _binding: FragmentBookmarkBinding? = null
    private val binding get() = _binding!!
    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentBookmarkBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Sử dụng BookmarkAdapter thay cho TocAdapter cũ
        val adapter = BookmarkAdapter(
            onItemClick = { bookmarkItem ->
                // Mượn TocItem để truyền tọa độ cho hàm nhảy trang
                val tocItem = TocItem(
                    title = bookmarkItem.title,
                    location = bookmarkItem.location,
                    isEpub = bookmarkItem.epub
                )
                sharedViewModel.jumpTo(tocItem)
            },
            onDeleteClick = { bookmarkItem ->
                // Gọi toggleBookmark để xóa dữ liệu trên Firebase (logic đã có sẵn trong ViewModel)
                sharedViewModel.toggleBookmark(bookmarkItem)
            }
        )

        binding.rvBookmark.layoutManager = LinearLayoutManager(context)
        binding.rvBookmark.adapter = adapter

        // 2. Quan sát danh sách bookmark từ Firestore và cập nhật UI
        sharedViewModel.bookmarkList.observe(viewLifecycleOwner) { list ->
            // Truyền trực tiếp list vào Adapter (không cần map sang TocItem nữa)
            adapter.submitList(list.toList())
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}