package com.example.e_books.ui.home

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentCategoryBinding
import com.example.e_books.ui.library.BookInLibraryAdapter
import com.example.e_books.ui.reader.BookInformationFragment
import com.example.e_books.viewmodel.SharedViewModel


@Suppress("DEPRECATION")
class CategoryFragment : Fragment() {

    private var _binding: FragmentCategoryBinding? = null
    private val binding get() = _binding!!

    private lateinit var categoryAdapter: CategoryAdapter
    private lateinit var bookAdapter: BookInLibraryAdapter
    private val sharedViewModel: SharedViewModel by activityViewModels()

    private var isShowingBooks = false


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentCategoryBinding.inflate(inflater, container, false)
        return binding.root
    }



    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setupAdapters()
        observeViewModel()
        handleBackButton()

        sharedViewModel.loadDataFromFirebase()
    }

    private fun setupAdapters() {
        categoryAdapter = CategoryAdapter(arrayListOf()) { selectedCategory ->
            sharedViewModel.loadBooksByCategory(selectedCategory.idCategory)
            showBooksList()
        }
        binding.rvCategory.apply {
            adapter = categoryAdapter
            layoutManager = GridLayoutManager(requireContext(),2, LinearLayoutManager.VERTICAL, false)
        }

        bookAdapter = BookInLibraryAdapter(
            arrayListOf(),
            { selectedBook ->
            sharedViewModel.selectBook(selectedBook)
            val bookInforFragment = BookInformationFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, bookInforFragment)
                .addToBackStack(null)
                .commit()
            }
        )
        binding.rvBookOfCategory.apply {
            adapter = bookAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.VERTICAL, false)
        }
    }
    private fun showCategoryList() {
        isShowingBooks = false
        binding.rvCategory.visibility = View.VISIBLE
        binding.rvBookOfCategory.visibility = View.GONE
        binding.txtEmpty.visibility = View.GONE
    }



    private fun observeViewModel() {
        sharedViewModel.categoryList.observe(viewLifecycleOwner) { categories ->
            categoryAdapter.updateData(categories)
        }

        // Lắng nghe dữ liệu sách sau khi được lọc
        sharedViewModel.booksByCategory.observe(viewLifecycleOwner) { books ->
            bookAdapter.updateData(books)

            if (isShowingBooks) {
                if (books.isEmpty()) {
                    binding.rvBookOfCategory.visibility = View.GONE
                    binding.txtEmpty.visibility = View.VISIBLE
                } else {
                    binding.rvBookOfCategory.visibility = View.VISIBLE
                    binding.txtEmpty.visibility = View.GONE
                }
            }
        }
    }

    // Hàm chuyển sang giao diện hiển thị sách của danh mục được chọn
    private fun showBooksList() {
        isShowingBooks = true
        binding.rvCategory.visibility = View.GONE
        observeViewModel()
    }

    // Xử lý khi người dùng bấm nút Back (Trở về) trên điện thoại
    private fun handleBackButton() {
        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (isShowingBooks) {
                    // Nếu đang xem sách theo thể loại -> Quay lại xem danh sách thể loại
                    showCategoryList()
                } else {
                    // Nếu đang xem danh sách thể loại -> Cho phép hệ thống xử lý Back bình thường
                    isEnabled = false
                    requireActivity().onBackPressed()
                }
            }
        }
        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, callback)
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
         * @return A new instance of fragment CategoryFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            CategoryFragment().apply {
                arguments = Bundle().apply {
                }
            }
    }
}