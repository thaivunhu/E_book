package com.example.e_books.ui.reader.topmenu

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.e_books.model.TocItem
import com.example.e_books.viewmodel.SharedViewModel
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentHighlightBinding

class HighlightFragment : Fragment() {

    private var _binding: FragmentHighlightBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentHighlightBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 1. Khởi tạo Adapter với 2 hành động (Nhảy trang và Xóa)
        val adapter = HighlightAdapter(
            onItemClick = { highlightItem ->
                // Tận dụng lại hàm jumpTo của SharedViewModel bằng cách chuyển đổi sang TocItem
                val tocItem = TocItem(
                    title = highlightItem.chapterTitle,
                    location = highlightItem.location,
                    isEpub = true
                )
                sharedViewModel.jumpTo(tocItem)
            },
            onDeleteClick = { highlightItem ->
                // Gọi lệnh xóa trên Firestore
                sharedViewModel.deleteHighlight(highlightItem.id)
            }
        )

        binding.rvHighlight.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHighlight.adapter = adapter

        // 2. Quan sát danh sách Highlight từ Firestore
        sharedViewModel.highlightList.observe(viewLifecycleOwner) { list ->
            // Truyền danh sách mới vào Adapter. Nó sẽ tự động có hiệu ứng!
            adapter.submitList(list)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}