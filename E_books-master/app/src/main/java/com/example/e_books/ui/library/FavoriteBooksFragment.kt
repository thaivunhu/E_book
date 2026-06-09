package com.example.e_books.ui.library

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentFavoriteBooksBinding
import com.example.e_books.ui.reader.BookInformationFragment
import com.example.e_books.viewmodel.SharedViewModel
import kotlin.getValue


class FavoriteBooksFragment : Fragment() {

    private var _binding: FragmentFavoriteBooksBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedViewModel by activityViewModels()

    private lateinit var bookInLibraryAdapter: BookInLibraryAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentFavoriteBooksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView()
        sharedViewModel.favoriteBooks.observe(viewLifecycleOwner) { favbooks ->
            bookInLibraryAdapter.updateData(favbooks)
            if (favbooks.isNotEmpty()){
                binding.rvFavorite.visibility = View.VISIBLE
                binding.txtNoBook.visibility = View.GONE
            } else{
                binding.rvFavorite.visibility = View.GONE
                binding.txtNoBook.visibility = View.VISIBLE
            }
        }
    }

    private fun initView() {
        bookInLibraryAdapter = BookInLibraryAdapter(
            arrayListOf(),
            { selectedBook ->
                sharedViewModel.selectBook(selectedBook)
                val bookInforFragment = BookInformationFragment()
                requireActivity().supportFragmentManager.beginTransaction()
                    .replace(R.id.main, bookInforFragment)
                    .addToBackStack(null)
                    .commit()
            },
            { selectedBook ->
                // Logic khi bấm thùng rác: Hủy tim (xóa khỏi ds yêu thích)
                sharedViewModel.toggleFavorite(selectedBook)
                Toast.makeText(context, "Đã xóa khỏi mục yêu thích", Toast.LENGTH_SHORT).show()
            })
        binding.rvFavorite.apply {
            adapter = bookInLibraryAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false)
        }

    }


    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment FavoriteBooksFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            FavoriteBooksFragment().apply {
                arguments = Bundle().apply {

                }
            }
    }
}