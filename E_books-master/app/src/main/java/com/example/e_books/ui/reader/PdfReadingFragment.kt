package com.example.e_books.ui.reader

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.annotation.RequiresExtension
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentPdfReadingBinding
import com.example.e_books.model.BookData
import com.example.e_books.model.BookmarkItem
import com.example.e_books.model.TocItem
import com.example.e_books.ui.reader.topmenu.ListNoteFragment
import com.example.e_books.viewmodel.SharedViewModel
import com.github.barteksc.pdfviewer.scroll.DefaultScrollHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL


class PdfReadingFragment : Fragment() {
    private var _binding: FragmentPdfReadingBinding? = null
    private val binding get() = _binding!!


    private var bookData: BookData? = null
    private var isMenuVisible = false

    private var isPercentViewVisible = false

    private lateinit var sharedViewModel: SharedViewModel

    private var currentPageIndex = 0
    private var currentBookId = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentPdfReadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    @RequiresExtension(extension = Build.VERSION_CODES.S, version = 13)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        sharedViewModel = ViewModelProvider(requireActivity())[SharedViewModel::class.java]

        sharedViewModel.jumpToEvent.observe(viewLifecycleOwner) { item ->
            if (item != null) {
                try {
                    // Thử ép kiểu location sang số nguyên (để lấy số trang PDF)
                    // Cách này miễn nhiễm hoàn toàn với lỗi sai cờ isEpub từ Firebase!
                    val pageIndex = item.location.toInt()
                    binding.pdfView.jumpTo(pageIndex)
                    sharedViewModel.clearJumpEvent()
                    requireActivity().supportFragmentManager.popBackStack()
                } catch (e: Exception) {
                    // Nếu bị lỗi (nghĩa là location chứa chuỗi JSON của Epub), thì bỏ qua an toàn!
                }
            }
        }

        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }
        sharedViewModel.selectedBook.observe(viewLifecycleOwner) { book ->
            if (book != null) {
                this.bookData = book
                checkAndDisplayPdf() // Gọi hàm hiển thị PDF khi đã có data
            }
        }
        binding.btnListNote.setOnClickListener {
            val fragmentListNote = ListNoteFragment().apply {
                arguments = Bundle().apply {
                    putBoolean("pdf", true)
                }
            }
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .add(R.id.main, fragmentListNote)
                .addToBackStack(null)
                .commit()

            if (isMenuVisible) {
                toggleMenu()
            }
        }
        checkAndDisplayPdf()

    }


    private fun checkAndDisplayPdf() {
        val bookTitle = bookData?.title ?: "default_id"

        // 1. KIỂM TRA XEM SÁCH ĐÃ ĐƯỢC TẢI OFFLINE CHƯA
        // Đường dẫn này phải TRÙNG KHỚP với đường dẫn bạn đã lưu ở BookInformationFragment
        val downloadedFile = File(requireContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "$bookTitle.pdf")

        if (downloadedFile.exists()) {
            // Đã tải sách -> Đọc offline ngay lập tức
//            Toast.makeText(context, "Đang mở sách offline...", Toast.LENGTH_SHORT).show()
            displayPdfFromFile(downloadedFile, bookTitle)
            return
        }

        // 2. NẾU CHƯA TẢI OFFLINE -> TIẾN HÀNH TẢI TẠM THỜI ĐỂ ĐỌC ONLINE
        val pdfUrl = bookData?.url

        if (pdfUrl.isNullOrEmpty()) {
//            Toast.makeText(context, "Sách này chưa có đường dẫn URL!", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Lưu tạm vào cacheDir để đọc online
                val fileName = "book_$bookTitle.pdf"
                val cacheFile = File(requireContext().cacheDir, fileName)

                if (!cacheFile.exists()) {
                    val url = URL(pdfUrl)
                    val connection = url.openConnection() as HttpURLConnection
                    connection.requestMethod = "GET"
                    connection.connect()

                    if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                        val inputStream = connection.inputStream
                        val outputStream = FileOutputStream(cacheFile)
                        inputStream.copyTo(outputStream)
                        outputStream.close()
                        inputStream.close()
                    } else {
                        throw Exception("Lỗi mạng: ${connection.responseCode}")
                    }
                }

                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    displayPdfFromFile(cacheFile, bookTitle)
                }

            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    Toast.makeText(context, "Lỗi tải sách: Vui lòng kiểm tra kết nối mạng!", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }


    // Tách riêng hàm hiển thị PDF cho code gọn gàng, dùng chung cho cả Offline và Online
    private fun displayPdfFromFile(file: File, bookId: String) {
        this.currentBookId = bookId
        val savedPage = getSavedPageNumber(bookId)

        sharedViewModel.loadBookmarksForBook(bookId)

        binding.pdfView.fromFile(file)
            .enableSwipe(true)
            .swipeHorizontal(false)
            .enableDoubletap(true)
            .defaultPage(savedPage) // Mở đúng trang đã lưu
            .scrollHandle(DefaultScrollHandle(requireContext()))
            .onPageChange { page, pageCount ->
                saveCurrentPageNumber(bookId, page)
                currentPageIndex = page // Lưu lại trang hiện tại
                updateReadingProgress(page, pageCount)
                updateBookmarkUI() // Cập nhật icon mỗi khi lật trang
            }
            .onTap { e ->
                toggleMenu()
                togglePercentViewVisibility()
                true
            }
            .onLoad { nbPages -> // Thêm tham số nbPages -> để trình biên dịch hiểu
                // Thêm callback khi load xong
                val items = binding.pdfView.tableOfContents.map { bookmark -> // Đổi tên phần tử thành bookmark
                    TocItem(
                        title = bookmark.title ?: "Chương không tên",
                        location = bookmark.pageIdx.toString(),
                        isEpub = false
                    )
                }
                sharedViewModel.setTocList(items)
            }
            .load()


        val bookmarkClickListener = View.OnClickListener {
            val item = BookmarkItem(
                bookId = currentBookId,
                title = "Đánh dấu tại trang ${currentPageIndex + 1}",
                location = currentPageIndex.toString(),
                epub = false
            )
            sharedViewModel.toggleBookmark(item)
        }

        binding.btnBookmark.setOnClickListener(bookmarkClickListener)
        binding.btnBookmarked.setOnClickListener(bookmarkClickListener)

        sharedViewModel.bookmarkList.observe(viewLifecycleOwner) {
            updateBookmarkUI()
        }

        // Observe sự kiện nhảy trang
        sharedViewModel.jumpToEvent.observe(viewLifecycleOwner) { item ->
            if (item != null && !item.isEpub) {
                binding.pdfView.jumpTo(item.location.toInt())
                sharedViewModel.clearJumpEvent()
                requireActivity().supportFragmentManager.popBackStack()
            }
        }

    }

    private fun updateBookmarkUI() {
        if (sharedViewModel.isBookmarked(currentBookId, currentPageIndex.toString())) {
            binding.btnBookmark.visibility = View.GONE
            binding.btnBookmarked.visibility = View.VISIBLE
        } else {
            binding.btnBookmark.visibility = View.VISIBLE
            binding.btnBookmarked.visibility = View.GONE
        }
    }


    // --- CÁC HÀM LƯU VÀ ĐỌC SỐ TRANG ---

    private fun saveCurrentPageNumber(bookId: String, pageNumber: Int) {
        val sharedPref = requireActivity().getSharedPreferences("BookProgress", Context.MODE_PRIVATE)
        with(sharedPref.edit()) {
            putInt("page_$bookId", pageNumber)
            apply() // Lưu bất đồng bộ
        }
    }

    private fun getSavedPageNumber(bookId: String): Int {
        val sharedPref = requireActivity().getSharedPreferences("BookProgress", Context.MODE_PRIVATE)
        return sharedPref.getInt("page_$bookId", 0) // Mặc định trả về 0 (Trang đầu tiên) nếu chưa đọc
    }

    private fun toggleMenu() {
        isMenuVisible = !isMenuVisible
        if (isMenuVisible) {
            binding.topMenu.visibility = View.VISIBLE
            binding.topMenu.translationY = -binding.topMenu.height.toFloat()
            binding.topMenu.animate().translationY(0f).setDuration(200).start()
        } else {
            binding.topMenu.animate().translationY(-binding.topMenu.height.toFloat())
                .setDuration(200)
                .withEndAction { binding.topMenu.visibility = View.GONE }
                .start()
        }
    }

    @SuppressLint("SetTextI18n")
    // Cập nhật thanh tiến độ
    private fun updateReadingProgress(currentPageIndex: Int, totalPages: Int) {
        if (totalPages == 0) return

        // Tính % (phải cộng 1 vì trang bắt đầu từ 0)
        val percentFloat = (currentPageIndex + 1).toFloat() / totalPages.toFloat()
        val percentInt = (percentFloat * 100).toInt()

        // Cập nhật chữ
        binding.txtPercent.text = "${percentInt}%"

        // Cập nhật độ rộng thanh xanh bằng ConstraintLayout.LayoutParams
        val params = binding.percentView.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        params.matchConstraintPercentWidth = percentFloat
        binding.percentView.layoutParams = params
    }
    private fun togglePercentViewVisibility() {
        isPercentViewVisible = !isPercentViewVisible
        if (isPercentViewVisible) {
            binding.layoutPercentView.visibility = View.VISIBLE
            binding.layoutPercentView.translationY = -binding.layoutPercentView.height.toFloat()
            binding.layoutPercentView.animate().translationY(0f).setDuration(200).start()
        } else {
            binding.layoutPercentView.animate().translationY(-binding.layoutPercentView.height.toFloat())
                .setDuration(200)
                .withEndAction { binding.layoutPercentView.visibility = View.GONE }
                .start()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }


}