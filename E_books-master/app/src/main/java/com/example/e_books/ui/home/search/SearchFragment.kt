package com.example.e_books.ui.home.search

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.SearchView
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentSearchBinding
import com.example.e_books.model.BookData
import com.example.e_books.ui.library.BookInLibraryAdapter
import com.example.e_books.ui.reader.BookInformationFragment
import com.example.e_books.viewmodel.SharedViewModel
import com.google.android.flexbox.FlexDirection
import com.google.android.flexbox.FlexWrap
import com.google.android.flexbox.FlexboxLayoutManager
import com.google.android.flexbox.JustifyContent
import java.util.Locale
import kotlin.getValue


class SearchFragment : Fragment() {

    private var _binding: FragmentSearchBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedViewModel by activityViewModels()

    private lateinit var searchAdapter: BookInLibraryAdapter

    private var allBookList = ArrayList<BookData>()

    private lateinit var historyAdapter: SearchHistoryAdapter


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentSearchBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupRvHistory()
        setupRvSearch()
        observeData()
        setupSearchView()
        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }
    }

    private fun setupRvHistory() {
        historyAdapter = SearchHistoryAdapter(
            arrayListOf(),
            {query ->
                binding.searchView.setQuery(query, true)
            },
            {query->
                sharedViewModel.deleteHistoryItem(query)
            }
        )

        val flexLayoutManager = FlexboxLayoutManager(requireContext()).apply {
            flexDirection = FlexDirection.ROW // Dàn theo chiều ngang
            justifyContent = JustifyContent.FLEX_START // Bắt đầu từ bên trái
            flexWrap = FlexWrap.WRAP // tự động xuống dòng khi hết không gian
        }

        binding.rvHistory.apply {
            adapter = historyAdapter
            layoutManager = flexLayoutManager
            binding.btnClearAll.setOnClickListener { sharedViewModel.clearHistory() }
        }

    }

    private fun setupRvSearch() {
        searchAdapter = BookInLibraryAdapter(
            arrayListOf(),
            { selectedBook ->

                // lấy nội dung đang gõ dở trên thanh tìm kiếm
                val currentQuery = binding.searchView.query.toString().trim()

                // nếu có nội dung, lưu ngay vào lịch sử tìm kiếm
                if (currentQuery.isNotEmpty()) {
                    sharedViewModel.addSearchHistory(currentQuery)
                }

                sharedViewModel.selectBook(selectedBook)
                val bookInformationFragment = BookInformationFragment()
                requireActivity().supportFragmentManager.beginTransaction()
                    .replace(R.id.main, bookInformationFragment)
                    .addToBackStack(null)
                    .commit()
            }
        )
        binding.rvSearch.apply {
            adapter = searchAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false)
        }
    }

    private fun observeData() {
        sharedViewModel.searchHistory.observe(viewLifecycleOwner) { history ->
            historyAdapter.updateData(history)
            if (binding.searchView.query.isNullOrEmpty() && history.isNotEmpty()) {
                binding.layoutHistory.visibility = View.VISIBLE
            } else {
                binding.layoutHistory.visibility = View.GONE
            }
        }

        sharedViewModel.bookList.observe(viewLifecycleOwner){books ->
            if (books != null ) {
                allBookList = books
                val initialSuggestions = allBookList.take(10)
                searchAdapter.updateData(ArrayList(initialSuggestions))
            }
        }
    }

    private fun setupSearchView(){
        binding.searchView.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                query?.let{
                    sharedViewModel.addSearchHistory(it)
                    filterBooks(it)
                }
                binding.searchView.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                if (newText.isNullOrEmpty()) {
                    binding.layoutHistory.visibility = if (sharedViewModel.searchHistory.value?.isNotEmpty() == true)
                        View.VISIBLE else View.GONE
                    binding.rvSearch.visibility = View.GONE
                } else {
                    binding.layoutHistory.visibility = View.GONE
                    binding.rvSearch.visibility = View.VISIBLE
                    filterBooks(newText)
                }
                return true
            }
        })
    }

    private fun filterBooks(query: String?) {
        if (query.isNullOrEmpty()){
            val initialSuggestions = allBookList.take(10)
            searchAdapter.updateData(ArrayList(initialSuggestions))
            return
        }

        val lowerCaseQuery = query.lowercase(Locale.getDefault())
        val filteredList = allBookList.filter { book ->
            val titleMatch = book.title.lowercase(Locale.getDefault()).contains(lowerCaseQuery)
            val authorMatch = book.author.lowercase(Locale.getDefault()).contains(lowerCaseQuery)
            val categoryMatch = book.nameCategory.lowercase(Locale.getDefault()).contains(lowerCaseQuery)

            titleMatch|| authorMatch || categoryMatch
        }
        searchAdapter.updateData(ArrayList(filteredList))
    }


    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }


}