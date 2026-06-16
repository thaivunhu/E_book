package com.example.e_books.ui.reader

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.fragment.app.activityViewModels
import com.bumptech.glide.Glide
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentBookInformationBinding
import com.example.e_books.model.BookData
import com.example.e_books.viewmodel.SharedViewModel
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.auth.FirebaseAuth
import androidx.core.net.toUri
import com.example.e_books.ui.account.RegisterMemberFragment
import com.example.ebooks.databinding.UpgradeDialogBinding
import java.util.Date


class BookInformationFragment : Fragment() {

    private var _binding: FragmentBookInformationBinding? = null
    private val binding get() = _binding!!
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private var bookData: BookData? = null
    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentBookInformationBinding.inflate(inflater, container, false)
        return binding.root
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedViewModel.selectedBook.observe(viewLifecycleOwner) { book ->
            if (book != null) {
                this.bookData = book
                bindBookData(book)
                addAdapter(book)
            }
        }
        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }
    }

    @SuppressLint("SetTextI18n")
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun bindBookData(book: BookData) {
        bookData?.let{ book ->
            binding.txtTitle.text = book.title
            binding.txtAuthor.text = book.author
            binding.txtCategory.text = book.nameCategory


            Glide.with(this)
                .load(book.image)
                .placeholder(R.drawable.img_placeholder)
                .error(R.drawable.img_placeholder)
                .into(binding.imgBook)
            Glide.with(this)
                .load(book.image)
                .placeholder(R.drawable.img_placeholder)
                .error(R.drawable.img_placeholder)
                .into(binding.bgBook)

            if(sharedViewModel.recentBooks.value?.any { it.idBook == book.idBook } == true){
                binding.btnRead.text = "Đọc tiếp"
            }

            //Lắng nghe sự thay đổi của danh sách yêu thích TỪ NGOÀI
            sharedViewModel.favoriteBooks.observe(viewLifecycleOwner) {
                updateFavoriteUI(sharedViewModel.isFavorite(book))
            }
            // Xử lý sự kiện click vào layout chứa nút tim
            binding.btnFavoriteLayout.setOnClickListener {
                val currentUser = auth.currentUser
                if (currentUser != null) {
                    // Chỉ cần gọi toggle, UI sẽ tự update thông qua observe ở trên
                    sharedViewModel.toggleFavorite(book)
                } else {
                    Toast.makeText(context, "Vui lòng đăng nhập để sử dụng tính năng này", Toast.LENGTH_SHORT).show()
                }
            }


            updateDownloadUI(sharedViewModel.isDownloaded(book))
            binding.btnDownload.setOnClickListener {
                val user = sharedViewModel.currentUserData.value
                val isPremiumActive = user?.premium == true &&
                        user.expiryDate != null &&
                        user.expiryDate!!.toDate().after(Date())
                if (isPremiumActive){
                    if (!sharedViewModel.isDownloaded(book)) {
                        val hasEpub = book.epubUrl.isNotEmpty()
                        val hasPdf = book.url.isNotEmpty()

                        // Kiểm tra xem sách có link nào hợp lệ không
                        if (!hasEpub && !hasPdf) {
                            Toast.makeText(context, "Lỗi: Không tìm thấy link tải sách!", Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }

                        // Truyền cờ hasEpub để hàm download biết cần tải loại file nào
                        startDownloadFile(book, hasEpub)

                        // Lưu thông tin sách vào danh sách offline
                        sharedViewModel.addDownloadedBook(book)

                        // Cập nhật lại giao diện nút
                        updateDownloadUI(true)
                        Toast.makeText(context, "Bắt đầu tải xuống...", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "Sách này đã được tải!", Toast.LENGTH_SHORT).show()
                    }
                } else{
                    Toast.makeText(context, "Đăng ký hội viên để sử dụng tính năng này", Toast.LENGTH_SHORT).show()
                }

            }

            binding.btnRead.setOnClickListener {
                if (auth.currentUser != null) {
                    if (bookData == null) return@setOnClickListener

                    val user = sharedViewModel.currentUserData.value
                    val isPremiumActive = user?.premium == true &&
                            user.expiryDate != null &&
                            user.expiryDate!!.toDate().after(Date())

                    val hasEpub = book.epubUrl.isNotEmpty()
                    val hasPdf = book.url.isNotEmpty()

                    var fragmentToOpen: Fragment? = null

                    if (hasEpub) {
                        // Trường hợp 2: Sách CHỈ CÓ EPUB (Sách độc quyền)
                        if (isPremiumActive) {
                            fragmentToOpen = EpubReadingFragment()
                        } else {
                            // Free -> Chặn lại và hiện bảng gọi mua VIP
                            showUpgradeDialog()
                            return@setOnClickListener // Dừng lại, không cho lưu vào lịch sử đọc
                        }
                    } else if (hasPdf) {
                        // Trường hợp 3: Sách CHỈ CÓ PDF
                        fragmentToOpen = PdfReadingFragment() // Ai cũng đọc được
                    } else {
                        Toast.makeText(context, "Lỗi: Sách chưa có dữ liệu file!", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }

                    // 4. MỞ SÁCH VÀ LƯU LỊCH SỬ (Nếu code chạy được tới đây)
                    sharedViewModel.addRecentBook(book)
                    sharedViewModel.incrementReadCount(book.idBook)

                    requireActivity().supportFragmentManager.beginTransaction()
                        .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                        .replace(R.id.main, fragmentToOpen)
                        .addToBackStack(null)
                        .commit()
                } else {
                    Toast.makeText(context, "Vui lòng đăng nhập để đọc sách", Toast.LENGTH_SHORT).show()
                }

            }
        }
    }



    private fun showUpgradeDialog() {
        val upgradeDialogBinding = UpgradeDialogBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(upgradeDialogBinding.root)
            .create()

        upgradeDialogBinding.btnLater.setOnClickListener {
            dialog.dismiss()
        }
        upgradeDialogBinding.btnUpgrade.setOnClickListener {
            dialog.dismiss()
            val fragment = RegisterMemberFragment()
                requireActivity().supportFragmentManager.beginTransaction()
                    .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                    .replace(R.id.main, fragment)
                    .addToBackStack(null)
                    .commit()
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()

//        AlertDialog.Builder(requireContext())
//            .setTitle("Dành riêng cho Hội viên")
//            .setMessage("Cuốn sách này sử dụng định dạng EPUB chất lượng cao độc quyền. Vui lòng nâng cấp VIP để trải nghiệm!")
//            .setPositiveButton("Nâng cấp ngay") { dialog, _ ->
//                dialog.dismiss()
//                // Chuyển hướng người dùng sang màn hình mua gói VIP
//                val fragment = RegisterMemberFragment()
//                requireActivity().supportFragmentManager.beginTransaction()
//                    .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
//                    .replace(R.id.main, fragment)
//                    .addToBackStack(null)
//                    .commit()
//            }
//            .setNegativeButton("Để sau", null)
//            .show()
    }

    private fun updateFavoriteUI(isFavorite: Boolean) {
        if (isFavorite) {
            binding.btnFavorite1.visibility = View.GONE
            binding.btnFavorite2.visibility = View.VISIBLE
        } else {
            binding.btnFavorite1.visibility = View.VISIBLE
            binding.btnFavorite2.visibility = View.GONE
        }
    }

    // Hàm gọi trình quản lý tải xuống của Android
    private fun startDownloadFile(book: BookData, isEpub: Boolean) {
        // Dựa vào việc sách là EPUB hay PDF để lấy đúng link và đuôi file
        val downloadUrl = if (isEpub) book.epubUrl else book.url
        val fileExtension = if (isEpub) "epub" else "pdf"

        try {
            val request = DownloadManager.Request(downloadUrl.toUri())
                .setTitle(book.title)
                .setDescription("Đang tải sách định dạng ${fileExtension.uppercase()}...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                // Lưu file với định dạng tương ứng.
                // Nếu 2 sách cùng tên nhưng khác định dạng, chúng sẽ nằm song song: "TenSach.epub" và "TenSach.pdf"
                .setDestinationInExternalFilesDir(
                    requireContext(),
                    Environment.DIRECTORY_DOWNLOADS,
                    "${book.title}.$fileExtension"
                )

            val downloadManager = requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            downloadManager.enqueue(request)
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi: Link tải sách không hợp lệ!", Toast.LENGTH_SHORT).show()
            e.printStackTrace()
        }
    }

    // Hàm cập nhật trạng thái nút tải (làm mờ đi nếu đã tải rồi)
    private fun updateDownloadUI(isDownloaded: Boolean) {
        if (isDownloaded) {
            binding.btnDownload.alpha = 0.4f // Làm mờ nút
            binding.btnDownload.isEnabled = false // Khóa nút không cho bấm nữa
        } else {
            binding.btnDownload.alpha = 1.0f
            binding.btnDownload.isEnabled = true
        }
    }


    private fun addAdapter(book: BookData){
        val adapter= ViewPagerAdapterInfor(childFragmentManager, lifecycle, bookData)
        binding.viewPagerInfor.adapter = adapter

        TabLayoutMediator(binding.tbLayout, binding.viewPagerInfor) { tab, page ->
            when (page) {
                0 -> {
                    tab.text = "Giới thiệu"
                }
                else -> {
                    tab.text = "Tương tự"
                }
            }
        }.attach()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

}