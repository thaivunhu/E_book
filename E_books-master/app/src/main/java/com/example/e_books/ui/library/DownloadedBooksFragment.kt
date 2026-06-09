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
import com.example.ebooks.databinding.FragmentDownloadedBooksBinding
import com.example.e_books.model.BookData
import com.example.e_books.ui.reader.BookInformationFragment
import com.example.e_books.viewmodel.SharedViewModel
import kotlin.getValue


class DownloadedBooksFragment : Fragment() {

    private var _binding: FragmentDownloadedBooksBinding? = null
    private val binding get() = _binding!!
    private lateinit var bookInLibraryAdapter: BookInLibraryAdapter
    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentDownloadedBooksBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView()
        sharedViewModel.downloadedBooks.observe(viewLifecycleOwner){ downloadedList ->
            bookInLibraryAdapter.updateData(downloadedList)
            if (downloadedList.isNotEmpty()){
                binding.rvDownloadedBook.visibility = View.VISIBLE
                binding.txtNoBook.visibility = View.GONE
            } else{
                binding.rvDownloadedBook.visibility = View.GONE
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
            },{ selectedBook -> showDeleteConfirmDialog(selectedBook) }

        )
        binding.rvDownloadedBook.apply {
            adapter = bookInLibraryAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false)
        }
    }

    fun showDeleteConfirmDialog(selectedBook: BookData) {
        androidx.appcompat.app.AlertDialog.Builder(requireContext())
            .setTitle("Xóa bản tải xuống")
            .setMessage("Bạn có chắc chắn muốn xóa sách '${selectedBook.title}' khỏi máy không?")
            .setPositiveButton("Xóa") { _, _ ->
                sharedViewModel.deleteDownloadedBook(selectedBook)
                Toast.makeText(context, "Đã xóa file sách thành công", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment DownloadedBooksFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            DownloadedBooksFragment().apply {
                arguments = Bundle().apply {

                }
            }
    }
}