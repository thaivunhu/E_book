package com.example.e_books.ui.home

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentTrendingBooksBinding
import com.example.e_books.helper.BookSortHelper
import com.example.e_books.ui.reader.BookInformationFragment
import com.example.e_books.viewmodel.SharedViewModel
import kotlin.getValue


class TrendingBooksFragment : Fragment() {

    private var _binding: FragmentTrendingBooksBinding? = null
    private val binding get() = _binding!!
    private val sharedViewModel: SharedViewModel by activityViewModels()
    private lateinit var bookAdapter: BookAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentTrendingBooksBinding.inflate(inflater, container, false)
        return binding.root
    }
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addBook()

        sharedViewModel.bookList.observe(viewLifecycleOwner) { books ->
            val trendingBooks = BookSortHelper.sortTrendingByReadCount(books)
            bookAdapter.updateData(ArrayList(trendingBooks))
        }
        sharedViewModel.loadDataFromFirebase()
    }

    fun addBook(){
        bookAdapter = BookAdapter(arrayListOf()) { selectedBook  ->
            sharedViewModel.selectBook(selectedBook)
            val bookInforFragment = BookInformationFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, bookInforFragment)
                .addToBackStack(null) // Để có thể ấn nút Back quay lại
                .commit()
        }
        binding.lsTrendingBook.adapter = bookAdapter
        val isTablet = resources.configuration.smallestScreenWidthDp >= 600
        val spanCount = if (isTablet) 5 else 3
        binding.lsTrendingBook.layoutManager = GridLayoutManager(requireContext(), spanCount, LinearLayoutManager.VERTICAL, false)
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment TrendingBooksFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            TrendingBooksFragment().apply {
                arguments = Bundle().apply {
                }
            }
    }
}