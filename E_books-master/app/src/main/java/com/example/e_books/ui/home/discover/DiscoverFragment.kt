package com.example.e_books.ui.home.discover

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.viewpager2.widget.CompositePageTransformer
import androidx.viewpager2.widget.MarginPageTransformer
import androidx.viewpager2.widget.ViewPager2
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentDiscoverBinding
import com.example.e_books.helper.BookSortHelper
import com.example.e_books.ui.home.BookAdapter
import com.example.e_books.ui.reader.BookInformationFragment
import com.example.e_books.viewmodel.SharedViewModel
import com.google.firebase.auth.FirebaseAuth
import kotlin.getValue


class DiscoverFragment : Fragment() {
    private var _binding: FragmentDiscoverBinding? = null
    private val binding get() = _binding!!
    private val sharedViewModel: SharedViewModel by activityViewModels()

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private lateinit var bookHintAdapter: BookAdapter
    private lateinit var bookRecentAdapter: BookAdapter
    private lateinit var sliderAdapter: SliderAdapter
    private val sliderHandler = Handler(Looper.getMainLooper())
    private val sliderRunnable = Runnable {
        _binding?.let {
            val count = it.slider.adapter?.itemCount ?: 0
            // chỉ thực hiện chuyển ảnh nếu danh sách banner có dữ liệu
            if (count > 0) {
                val nextItem = (it.slider.currentItem + 1) % count
                it.slider.currentItem = nextItem
            }
        }
    }


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentDiscoverBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        sliderHandler.removeCallbacks(sliderRunnable)
        _binding = null
    }

    override fun onPause() {
        super.onPause()
        sliderHandler.removeCallbacks(sliderRunnable)
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            sliderHandler.postDelayed(sliderRunnable, 3000)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        showBook()
        Slideshow()
        observeRecentBooks()
        sharedViewModel.loadDataFromFirebase()

        binding.swipeRefreshLayout.setOnRefreshListener {
            showBook()
            Slideshow()
            observeRecentBooks()
            sharedViewModel.loadDataFromFirebase()
            binding.swipeRefreshLayout.isRefreshing = false
        }

    }

    fun showBook() {
        bookHintAdapter = BookAdapter(arrayListOf(), true) { selectedBook ->
            sharedViewModel.selectBook(selectedBook)
            val bookInforFragment = BookInformationFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, bookInforFragment)
                .addToBackStack(null)
                .commit()
        }

        binding.rvHintBook.apply {
            adapter = bookHintAdapter
            layoutManager = GridLayoutManager(requireContext(),2,  GridLayoutManager.HORIZONTAL,  false)
        }

        bookRecentAdapter = BookAdapter(arrayListOf(), true) { selectedBook ->
            sharedViewModel.selectBook(selectedBook)
            val bookInforFragment = BookInformationFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, bookInforFragment)
                .addToBackStack(null)
                .commit()
        }

        binding.rvRecentlyBook.apply {
            adapter = bookRecentAdapter
            layoutManager = LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        }
    }

    private fun observeRecentBooks() {
        if(auth.currentUser == null){
            binding.recently.visibility = View.GONE
        } else{
            sharedViewModel.recentBooks.observe(viewLifecycleOwner) { recentList ->
                bookRecentAdapter.updateData(recentList)
                if (recentList.isEmpty()) {
                    binding.recently.visibility = View.GONE
                } else {
                    binding.recently.visibility = View.VISIBLE
                }
            }
        }
    }
    fun Slideshow() {
        sliderAdapter = SliderAdapter(arrayListOf()) { selectedBook ->
            sharedViewModel.selectBook(selectedBook)
            val bookInfoFragment = BookInformationFragment()

            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, bookInfoFragment)
                .addToBackStack(null)
                .commit()

        }
        setupSlider()

        sharedViewModel.bookList.observe(viewLifecycleOwner) { books ->

            val recentList = sharedViewModel.recentBooks.value ?: arrayListOf()

            val hintBooks = BookSortHelper.sortHintByFrequentCategories(books, recentList)
            bookHintAdapter.updateData(ArrayList(hintBooks.take(12)))

            if (books.isNotEmpty()) {
                val bannerBooks = ArrayList(books.take(5))
                sliderAdapter.updateData(bannerBooks)
            }
        }
    }

    private fun setupSlider() {
        binding.slider.apply {
            adapter = sliderAdapter
            offscreenPageLimit = 3
            clipToPadding = false
            clipChildren = false

            val compositePageTransformer = CompositePageTransformer()
            compositePageTransformer.addTransformer(MarginPageTransformer(40))
            compositePageTransformer.addTransformer { page, position ->
                val r = 1 - Math.abs(position)
                page.scaleY = 0.85f + r * 0.15f
            }
            setPageTransformer(compositePageTransformer)

            registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    sliderHandler.removeCallbacks(sliderRunnable)
                    sliderHandler.postDelayed(sliderRunnable, 3000)
                }
            })
        }
    }


}