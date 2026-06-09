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

        val adapter = TocAdapter { tocItem ->
            sharedViewModel.jumpTo(tocItem)
        }

        binding.rvBookmark.layoutManager = LinearLayoutManager(context)
        binding.rvBookmark.adapter = adapter

        // Quan sát danh sách bookmark
        sharedViewModel.bookmarkList.observe(viewLifecycleOwner) { list ->
            // Chuyển BookmarkItem sang TocItem để dùng chung Adapter và hàm JumpTo
            val mappedList = list.map {
                TocItem(title = it.title, location = it.location, isEpub = it.isEpub)
            }
            adapter.submitList(mappedList)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}