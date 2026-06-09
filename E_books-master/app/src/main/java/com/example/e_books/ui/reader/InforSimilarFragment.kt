package com.example.e_books.ui.reader

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentInforSimilarBinding
import com.example.e_books.helper.BookSortHelper
import com.example.e_books.ui.home.BookAdapter
import com.example.e_books.viewmodel.SharedViewModel


class InforSimilarFragment : Fragment() {

    private var _binding: FragmentInforSimilarBinding? = null
    private val binding get() = _binding!!

    private lateinit var bookAdapter: BookAdapter
    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentInforSimilarBinding.inflate(inflater, container, false)
        return binding.root

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addBook()
        sharedViewModel.selectedBook.observe(viewLifecycleOwner) { book ->
            val similarBooks = sharedViewModel.getSimilarBooks(book)
            val sortedSimilarBooks = BookSortHelper.sortNewestById(similarBooks)
            bookAdapter.updateData(ArrayList(sortedSimilarBooks))
        }
        sharedViewModel.loadDataFromFirebase()
    }

    private fun addBook(){
        bookAdapter = BookAdapter(arrayListOf()) { selectedBook  ->
            sharedViewModel.selectBook(selectedBook)
            val bookInforFragment = BookInformationFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, bookInforFragment)
                .addToBackStack(null)
                .commit()
        }
        binding.rvSimilar.adapter = bookAdapter
        val isTablet = resources.configuration.smallestScreenWidthDp >= 600
        val spanCount = if (isTablet) 5 else 3
        binding.rvSimilar.layoutManager =
            GridLayoutManager(requireContext(), spanCount, LinearLayoutManager.VERTICAL, false)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }


}