package com.example.e_books.ui.reader

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Environment
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.graphics.toColorInt
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentEpubReadingBinding
import com.example.e_books.model.BookData
import com.example.e_books.model.BookmarkItem
import com.example.e_books.model.TocItem
import com.example.e_books.ui.reader.topmenu.ListNoteFragment
import com.example.e_books.viewmodel.SharedViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.navigator.DecorableNavigator
import org.readium.r2.navigator.Decoration
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.navigator.epub.EpubNavigatorFactory
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.util.DirectionalNavigationAdapter
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.streamer.parser.DefaultPublicationParser
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import androidx.core.view.isVisible
import com.example.ebooks.databinding.DialogSleepTimerBinding

// --- IMPORT CHUẨN CỦA READIUM 3.2.0 ---
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.AndroidTtsNavigatorFactory
import org.readium.navigator.media.tts.android.AndroidTtsPreferences
import androidx.core.content.edit
import com.example.e_books.model.HighlightItem
import kotlin.math.log

class EpubReadingFragment : Fragment() {

    private var _binding: FragmentEpubReadingBinding? = null
    private val binding get() = _binding!!
    private var publication: Publication? = null
    private var bookData: BookData? = null
    private lateinit var sharedViewModel: SharedViewModel
    private var isMenuVisible = false
    private var isPercentViewVisible = false

    private var navigatorFragment: EpubNavigatorFragment? = null
    private var currentFontSize = 1.0f

    private var currentLocatorJson = ""
    private var currentChapterTitle = ""
    private var currentBookId = ""


    @OptIn(ExperimentalReadiumApi::class)
    private var ttsNavigator: AndroidTtsNavigator? = null
    private var sleepTimerJob: Job? = null
    private var stopAtChapterEnd = false
    private var currentHref: String? = null // Dùng để theo dõi chuyển chương

    private var isTtsActive = false

    private var lastHighlightedText: String? = null

    private var ttsObservationJob: Job? = null

    // Biến lưu tạm ID của highlight đang được chọn để đổi màu
    private var currentEditingHighlightId: String? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEpubReadingBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        sharedViewModel = ViewModelProvider(requireActivity())[SharedViewModel::class.java]

        sharedViewModel.selectedBook.observe(viewLifecycleOwner) { book ->
            if (book != null) {
                this.bookData = book
                //Trì hoãn việc load sách để nhường đường cho Animation
                viewLifecycleOwner.lifecycleScope.launch {
                    // Thời gian delay nên bằng hoặc nhỉnh hơn một chút so với thời lượng R.anim.slide_in
                    delay(100)
                    checkAndDisplayEpub()
                }
            }
        }

        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        binding.btnListNote.setOnClickListener {
            val fragmentListNote = ListNoteFragment().apply {
                arguments = Bundle().apply {
                    putBoolean("isPdf", false)
                }
            }
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .add(R.id.main, fragmentListNote)
                .addToBackStack(null)
                .commit()

            if (isMenuVisible) toggleMenu()
        }

        binding.btnSettingReadView.setOnClickListener {
            showTextSizeDialog()
            if (isMenuVisible) toggleMenu()
        }

        setupAudioControls()
        setupColorPalette()
    }

    private fun checkAndDisplayEpub() {
        val bookTitle = bookData?.title ?: "default_id"
        val downloadedFile = File(requireContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "$bookTitle.epub")

        if (downloadedFile.exists()) {
            if (downloadedFile.length() > 1024) {
                Toast.makeText(context, "Đang mở sách offline...", Toast.LENGTH_SHORT).show()
                openEpubBook(downloadedFile)
                return
            } else {
                // File tồn tại nhưng là file rỗng do tải lỗi -> Xóa đi để tải lại từ đầu
                downloadedFile.delete()
                Toast.makeText(context, "File offline bị hỏng, đang tải lại...", Toast.LENGTH_SHORT).show()
            }
        }

        val epubUrl = bookData?.epubUrl
        if (epubUrl.isNullOrEmpty()) {
            Toast.makeText(context, "Sách này chưa có đường dẫn EPUB!", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val fileName = "book_$bookTitle.epub"
                val cacheFile = File(requireContext().cacheDir, fileName)

                if (!cacheFile.exists()) {
                    val url = URL(epubUrl)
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
                    openEpubBook(cacheFile)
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

    private fun openEpubBook(file: File) {
        // 1. Dùng applicationContext thay vì requireContext() để tránh lỗi rò rỉ bộ nhớ
        val appContext = requireContext().applicationContext

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // 2. Kiểm tra lại file một lần nữa trước khi nạp vào Readium
                if (!file.exists() || file.length() < 1024) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(appContext, "File sách không hợp lệ!", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val httpClient = DefaultHttpClient()
                val assetRetriever = AssetRetriever(appContext.contentResolver, httpClient)

                val publicationParser = DefaultPublicationParser(
                    context = appContext,
                    httpClient = httpClient,
                    assetRetriever = assetRetriever,
                    pdfFactory = null
                )

                val publicationOpener = PublicationOpener(publicationParser = publicationParser)

                // 3. Sử dụng kết quả trả về an toàn từ Readium
                val asset = assetRetriever.retrieve(file).getOrNull()
                if (asset == null) throw Exception("Không thể truy cập Asset của sách")

                val pub = publicationOpener.open(asset, allowUserInteraction = false).getOrNull()
                    ?: throw Exception("Không thể mở Publication")

                withContext(Dispatchers.Main) {
                    publication = pub
                    displayPublication(pub)
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    // Log chi tiết lỗi để tìm nguyên nhân gốc rễ
                    Toast.makeText(appContext, "Lỗi Readium: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    Log.e("EpubReadingFragment", "Lỗi Readium: ${e.localizedMessage}", e)
                }
            }
        }
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun displayPublication(publication: Publication) {
        currentBookId = bookData?.idBook ?: ""
        sharedViewModel.loadBookmarksForBook(currentBookId)

//        đọc lịch sử từ bộ nhớ máy (SharedPreferences)
        val prefs = requireContext().getSharedPreferences("TBook_History", Context.MODE_PRIVATE)
        val savedJson = prefs.getString("epub_progress_$currentBookId", null)
            ?: sharedViewModel.getEpubProgress(currentBookId) // Fallback nếu prefs trống
//        val savedJson = sharedViewModel.getEpubProgress(currentBookId)
        val initialLocator = if (!savedJson.isNullOrEmpty()) {
            try { Locator.fromJSON(JSONObject(savedJson)) } catch (e: Exception) { null }
        } else null

        // --- 1. TẠO MENU BÔI ĐEN CHỮ TÙY CHỈNH ---
        val customSelectionCallback = object : android.view.ActionMode.Callback {
            override fun onCreateActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean {
                menu?.clear()
                menu?.add(0, 101, 0, "Đánh dấu")
                menu?.add(0, 102, 0, "Sao chép")
                return true
            }

            override fun onPrepareActionMode(mode: android.view.ActionMode?, menu: android.view.Menu?): Boolean = false

            override fun onActionItemClicked(mode: android.view.ActionMode?, item: android.view.MenuItem?): Boolean {
                when (item?.itemId) {
                    101 -> {
                        viewLifecycleOwner.lifecycleScope.launch {
                            val selection = navigatorFragment?.currentSelection()

                            if (selection != null) {
                                val locator = selection.locator
                                val text = locator.text.highlight ?: ""

                                val newHighlight = HighlightItem(
                                    bookId = currentBookId,
                                    chapterTitle = currentChapterTitle,
                                    location = locator.toJSON().toString(),
                                    content = text,
                                    color = "#FFF066" // Vàng
                                )

//                                val generatedId = java.util.UUID.randomUUID().toString()
//                                newHighlight.id = generatedId
                                sharedViewModel.addHighlight(newHighlight)

                                currentEditingHighlightId = newHighlight.id
                                binding.colorPaletteLayout.visibility = View.VISIBLE
                                mode?.finish()
                            }
                        }
                        return true
                    }
                    102 -> {
                        mode?.finish()
                        return true
                    }
                }
                return false
            }

            override fun onDestroyActionMode(mode: android.view.ActionMode?) {}
        }

        // --- 2. KHỞI TẠO FACTORY VÀ TRUYỀN MENU VÀO CẤU HÌNH ---
        val navigatorFactory = EpubNavigatorFactory(publication)
        currentFontSize = sharedViewModel.getEpubFontSize()
        val initialPreferences = EpubPreferences(fontSize = currentFontSize.toDouble())

        val config = EpubNavigatorFragment.Configuration(
            selectionActionModeCallback = customSelectionCallback
        )

        val factory = navigatorFactory.createFragmentFactory(
            initialLocator = initialLocator,
            initialPreferences = initialPreferences,
            configuration = config
        )
        childFragmentManager.fragmentFactory = factory

        // Khởi tạo Fragment với cấu hình mới
        navigatorFragment = childFragmentManager.fragmentFactory.instantiate(
            requireContext().classLoader,
            EpubNavigatorFragment::class.java.name
        ) as EpubNavigatorFragment


        // --- 3. ĐĂNG KÝ SỰ KIỆN CHẠM MÀN HÌNH (Đặt sau khi Fragment đã được tạo) ---
        navigatorFragment?.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                val viewWidth = binding.root.width

                if (event.point.x > viewWidth / 3 && event.point.x < (viewWidth * 2) / 3) {
                    requireActivity().runOnUiThread {
                        if (isTtsActive) {
                            if (binding.controlAudioLayout.isVisible) {
                                binding.controlAudioLayout.visibility = View.GONE
                                if (isMenuVisible){
                                    toggleMenu()
                                    if (isPercentViewVisible) togglePercentViewVisibility()
                                }
                            } else {
                                binding.controlAudioLayout.visibility = View.VISIBLE
                                if (!isMenuVisible){
                                    toggleMenu()
                                    if (!isPercentViewVisible) togglePercentViewVisibility()
                                }
                            }
                        } else {
                            if (isMenuVisible) {
                                toggleMenu()
                                if (isPercentViewVisible) togglePercentViewVisibility()
                            } else {
                                toggleMenu()
                                togglePercentViewVisibility()
                            }
                        }
                    }
                    return true
                }

                if (isTtsActive) {
                    requireActivity().runOnUiThread {
                        Toast.makeText(requireContext(), "Đã khóa lật trang tay khi nghe sách", Toast.LENGTH_SHORT).show()
                    }
                    return true
                }

                return false
            }
        })

        navigatorFragment?.addInputListener(DirectionalNavigationAdapter(navigatorFragment!!))

        // --- 4. HIỂN THỊ FRAGMENT LÊN MÀN HÌNH ---
        childFragmentManager.beginTransaction()
            .replace(R.id.epubView, navigatorFragment!!, "EPUB_NAVIGATOR")
            .commitNow()
//        childFragmentManager.beginTransaction()
//            .replace(R.id.epubView, navigatorFragment!!, "EPUB_NAVIGATOR")
//            .commit()

        // ---KHỞI TẠO HỆ THỐNG ÂM THANH ---
        // Khởi tạo Factory để tạo ra Navigator
        val ttsFactory = AndroidTtsNavigatorFactory(
            application = requireActivity().application,
            publication = publication
        )

        if (ttsFactory != null) {
//            val startLocator = navigatorFragment?.currentLocator?.value

            // BỌC TRONG COROUTINE VÌ HÀM createNavigator LÀ SUSPEND
            viewLifecycleOwner.lifecycleScope.launch {
                // Truyền listener rỗng và mở khóa Try wrapper bằng .getOrNull()
                val result = ttsFactory.createNavigator(
                    // TRẢ LẠI TÊN GỐC: TtsNavigator.Listener
                    listener = object : TtsNavigator.Listener {
                        override fun onStopRequested() {}
                    },
                    initialLocator = initialLocator
                )

                ttsNavigator = result.getOrNull()

                if (ttsNavigator != null) {
                    AudiobookController.ttsNavigator = ttsNavigator
                    observeTtsPlayback()
                } else {
                    Toast.makeText(context, "Lỗi khi khởi tạo bộ đọc âm thanh", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(context, "Sách này không hỗ trợ định dạng đọc âm thanh", Toast.LENGTH_SHORT).show()
        }

        // --- PHẦN LƯU TIẾN ĐỘ & BOOKMARK ---
        viewLifecycleOwner.lifecycleScope.launch {
            navigatorFragment?.currentLocator?.collect { locator ->
                val progression = locator.locations.totalProgression ?: 0.0
                updateReadingProgress(progression)

                currentLocatorJson = locator.toJSON().toString()
                currentChapterTitle = locator.title ?: "Đánh dấu chương"

                if (currentBookId.isNotEmpty()) {
                    // Lưu tạm vào ViewModel
                    sharedViewModel.saveEpubProgress(currentBookId, currentLocatorJson)
                    //LƯU CHẶT VÀO MÁY: Để lần sau bật app chắc chắn còn!
                    prefs.edit { putString("epub_progress_$currentBookId", currentLocatorJson) }
                }
                updateBookmarkUI()

            }
        }

        val bookmarkClickListener = View.OnClickListener {
            if (currentLocatorJson.isNotEmpty()) {
                val item = BookmarkItem(
                    bookId = currentBookId,
                    title = currentChapterTitle,
                    location = currentLocatorJson,
                    epub = true
                )
                sharedViewModel.toggleBookmark(item)
//                updateBookmarkUI()
            }
        }
        binding.btnBookmark.setOnClickListener(bookmarkClickListener)
        binding.btnBookmarked.setOnClickListener(bookmarkClickListener)
        sharedViewModel.bookmarkList.observe(viewLifecycleOwner) {
            updateBookmarkUI()
        }

        val items = publication.tableOfContents.map {
            TocItem(
                title = it.title ?: "Chương không tên",
                location = it.href.toString(),
                isEpub = true
            )
        }
        sharedViewModel.setTocList(items)

        // --- XỬ LÝ SỰ KIỆN NHẢY TRANG (TOC, BOOKMARK, HIGHLIGHT) ---
        sharedViewModel.jumpToEvent.observe(viewLifecycleOwner) { item ->
            if (item != null && item.isEpub) {
                viewLifecycleOwner.lifecycleScope.launch {
                    try {
                        // 1. THỬ GIẢI MÃ LOCATION DƯỚI DẠNG JSON (Dành cho Bookmark và Highlight)
                        // Lệnh này sẽ giúp nhảy chính xác đến phần trăm trang hoặc vị trí bôi đen
                        val locator = Locator.fromJSON(JSONObject(item.location))
                        if (locator != null) {
                            navigatorFragment?.go(locator, animated = false)
                        } else {
                            throw Exception("Locator null") // Ném lỗi để chuyển sang cách 2
                        }
                    } catch (e: Exception) {
                        // 2. NẾU LỖI (Không phải JSON), TỨC LÀ TỪ MỤC LỤC TRUYỀN SANG
                        // Tìm đường dẫn href trong tableOfContents
                        val link = publication.tableOfContents.find { it.href.toString() == item.location }
                        link?.let { navigatorFragment?.go(it) }
                    }

                    // 3. Dọn dẹp sự kiện và đóng màn hình danh sách lại
                    sharedViewModel.clearJumpEvent()
                    requireActivity().supportFragmentManager.popBackStack()
                }
            }
        }

        // --- QUAN SÁT VÀ VẼ HIGHLIGHT LÊN SÁCH THEO ĐÚNG MÀU ---
        sharedViewModel.loadHighlightsForBook(currentBookId)

        sharedViewModel.highlightList.observe(viewLifecycleOwner) { highlights ->
            val decorableNavigator = navigatorFragment as? DecorableNavigator
            if (decorableNavigator != null) {

                val decorations = highlights.mapNotNull { item ->
                    try {
                        val locator = Locator.fromJSON(JSONObject(item.location))
                        if (locator != null) {
                            // Ép chuỗi "#FFF066" thành mã màu Android hiểu
                            val colorInt = android.graphics.Color.parseColor(item.color)

                            Decoration(
                                id = item.id,
                                locator = locator,
                                style = Decoration.Style.Highlight(tint = colorInt)
                            )
                        } else null
                    } catch (e: Exception) { null }
                }

                viewLifecycleOwner.lifecycleScope.launch {
                    // 1. Chờ Fragment gắn vào Activity an toàn (Tránh Crash)
                    while (navigatorFragment?.isAdded != true) {
                        delay(50)
                    }

                    // 2. 🔴 BÍ QUYẾT ĐỂ GIỮ HIGHLIGHT: Đợi WebView dàn trang xong
                    // Liên tục "hỏi thăm" xem sách đã hiện chữ chưa (Chờ tối đa 2 giây)
                    var isBookReady = false
                    var retries = 0
                    while (!isBookReady && retries < 20) {
                        try {
                            // Cố lấy tọa độ của chữ cái đầu tiên đang hiển thị
                            val loc = navigatorFragment?.firstVisibleElementLocator()
                            if (loc != null) {
                                isBookReady = true // Đã thấy chữ -> Sách load xong -> Dừng chờ!
                            } else {
                                delay(100) // Chưa thấy chữ -> Đợi 100ms rồi hỏi lại
                                retries++
                            }
                        } catch (e: Exception) {
                            delay(100)
                            retries++
                        }
                    }

                    // 3. Bức tường đã xây xong, tiến hành đổ màu!
                    try {
                        decorableNavigator.applyDecorations(decorations, "user_highlights")
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }

        // --- 5. LẮNG NGHE SỰ KIỆN CHẠM VÀO VỆT SÁNG HIGHLIGHT ---
        val decorable = navigatorFragment as? DecorableNavigator
        decorable?.addDecorationListener("user_highlights", object : DecorableNavigator.Listener {

            override fun onDecorationActivated(event: DecorableNavigator.OnActivatedEvent): Boolean {
                // Lấy ID của Highlight mà người dùng vừa chạm vào
                val highlightId = event.decoration.id

                requireActivity().runOnUiThread {
                    // CÁCH 1: Hiện lại Bảng chọn màu (Có chứa nút Thùng rác để xóa giống video)
                    currentEditingHighlightId = highlightId
                    binding.colorPaletteLayout.visibility = View.VISIBLE

                    /* // CÁCH 2: Nếu bạn muốn chạm vào là hiện thông báo hỏi XÓA LUÔN cho nhanh
                    // (Bỏ comment đoạn này và xóa Cách 1 đi)
                    AlertDialog.Builder(requireContext())
                        .setTitle("Xóa đánh dấu")
                        .setMessage("Bạn có muốn xóa đánh dấu này không?")
                        .setPositiveButton("Xóa") { _, _ ->
                            sharedViewModel.deleteHighlight(highlightId)
                            binding.colorPaletteLayout.visibility = View.GONE
                        }
                        .setNegativeButton("Hủy", null)
                        .show()
                    */
                }

                // 🔴 QUAN TRỌNG: Trả về 'true' để chặn sự kiện chạm.
                // Nếu không có dòng này, hệ thống sẽ tưởng bạn đang chạm vào màn hình để lật sang trang mới!
                return true
            }
        })
    }

    private fun setupColorPalette() {
        binding.colorPaletteLayout.setOnClickListener { /* Bỏ trống để nuốt sự kiện chạm */ }
        // Hàm phụ trợ để đổi màu
        fun changeHighlightColor(colorCode: String) {
            currentEditingHighlightId?.let { id ->
                // Gọi SharedViewModel để cập nhật trường 'color' của Document này trên Firestore
                sharedViewModel.updateHighlightColor(id, colorCode)
            }
            // Đổi xong thì ẩn bảng màu đi
            binding.colorPaletteLayout.visibility = View.GONE
        }

        binding.colorYellow.setOnClickListener { changeHighlightColor("#FFF066") }
        binding.colorGreen.setOnClickListener { changeHighlightColor("#81C784") }
        binding.colorBlue.setOnClickListener { changeHighlightColor("#64B5F6") }
        binding.colorRed.setOnClickListener { changeHighlightColor("#E57373") }

        // Bấm nút thùng rác -> Xóa highlight
        binding.btnDeleteHighlight.setOnClickListener {
            currentEditingHighlightId?.let { id ->
                sharedViewModel.deleteHighlight(id)
            }
            binding.colorPaletteLayout.visibility = View.GONE
        }

        // Nếu người dùng chạm vào chỗ khác trên màn hình sách, ẩn bảng màu đi
        navigatorFragment?.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                if (binding.colorPaletteLayout.isVisible) {
                    requireActivity().runOnUiThread {
                        binding.colorPaletteLayout.visibility = View.GONE
                    }
                    // Nếu chạm vào bảng màu để ẩn, trả về false để sách không bị lật trang
                    return false
                }
                // ... (Logic onTap cũ của bạn giữ nguyên bên dưới)
                return false
            }
        })
    }

    // --- HÀM LẮNG NGHE TTS TỪ READIUM ---
    @SuppressLint("SetTextI18n")
    @OptIn(ExperimentalReadiumApi::class)
    private fun observeTtsPlayback() {
        // Hủy luồng lắng nghe cũ nếu có
        ttsObservationJob?.cancel()

        ttsObservationJob = viewLifecycleOwner.lifecycleScope.launch {
            // Trạng thái Play/Pause
            launch {
                ttsNavigator?.playback?.collectLatest { playback ->
                    val isPlaying = playback.playWhenReady
                    updatePlayPauseUI(isPlaying)
                    //CHỈ HIỆN/CẬP NHẬT THÔNG BÁO KHI PHIÊN AUDIO ĐANG ĐƯỢC BẬT
                    if (isTtsActive) {
                        AudiobookController.updateNotification(requireContext(), isPlaying, currentChapterTitle)
                    }
                }
            }

            // Vị trí câu đọc
            launch {
                ttsNavigator?.location?.collectLatest { location ->
                    if (!isTtsActive) {
                        return@collectLatest
                    }

                    val utteranceLocator = location.utteranceLocator
                    val highlightText = utteranceLocator.text.highlight

                    if (highlightText.isNullOrEmpty()) return@collectLatest

                    if (currentHref == utteranceLocator.href.toString() && lastHighlightedText == highlightText) {
                        return@collectLatest
                    }

                    val newHref = utteranceLocator.href.toString()
                    if (currentHref != null && currentHref != newHref && stopAtChapterEnd) {
                        ttsNavigator?.pause()
                        binding.txtTimer.text = "Hẹn giờ: Tắt"
                        stopAtChapterEnd = false
                    }
                    currentHref = newHref
                    lastHighlightedText = highlightText

                    navigatorFragment?.go(utteranceLocator, animated = true)


                    // // Highlight câu đang đọc
                    val decorableNavigator = navigatorFragment as? DecorableNavigator
                    if (decorableNavigator != null) {
                        val decoration = Decoration(
                            id = "audio-highlight",
                            locator = utteranceLocator,
                            style = Decoration.Style.Highlight(tint = "#00FFFF".toColorInt())
                        )
                        decorableNavigator.applyDecorations(listOf(decoration), "audio")
                    }
                }
            }
        }
    }

    private fun updateBookmarkUI() {
        if (sharedViewModel.isBookmarked(currentBookId, currentLocatorJson)) {
            binding.btnBookmark.visibility = View.GONE
            binding.btnBookmarked.visibility = View.VISIBLE
        } else {
            binding.btnBookmark.visibility = View.VISIBLE
            binding.btnBookmarked.visibility = View.GONE
        }
    }

    @SuppressLint("SetTextI18n")
    private fun updateReadingProgress(progression: Double) {
        val percentInt = (progression * 100).toInt()
        binding.txtPercent.text = "${percentInt}%"

        val params = binding.percentView.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        params.matchConstraintPercentWidth = progression.toFloat()
        binding.percentView.layoutParams = params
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

    // --- THAY THẾ CHỨC NĂNG CÁC NÚT ĐIỀU KHIỂN ---
    @OptIn(ExperimentalReadiumApi::class)
    private fun setupAudioControls() {
        binding.btnAudio.setOnClickListener {

            //  Khóa nút Audio để tránh bấm nhiều lần
            binding.btnAudio.isEnabled = false
            binding.btnAudio.alpha = 0.5f

            binding.controlAudioLayout.visibility = View.VISIBLE
            if (isMenuVisible) toggleMenu()
            if (isPercentViewVisible) togglePercentViewVisibility()

            viewLifecycleOwner.lifecycleScope.launch {
                // TẮT VÀ HỦY HOÀN TOÀN ENGINE CŨ ĐỂ DIỆT "BÓNG MA"
                isTtsActive = false
                ttsObservationJob?.cancel()
                ttsNavigator?.pause()
                ttsNavigator?.close()
                ttsNavigator = null

                lastHighlightedText = null

                // Dọn sạch vệt sáng xanh cũ
                val decorableNavigator = navigatorFragment as? DecorableNavigator
                decorableNavigator?.applyDecorations(emptyList(), "audio")

                // LẤY VỊ TRÍ HIỆN TẠI (Thêm delay nhỏ để WebView cập nhật chính xác nếu bạn vừa vuốt nhanh)
                delay(150)
                val preciseLocator = navigatorFragment?.firstVisibleElementLocator()
                    ?: navigatorFragment?.currentLocator?.value

                val pub = publication ?: return@launch

                // TẠO ENGINE MỚI NGAY TẠI VỊ TRÍ CHUẨN XÁC
                val ttsFactory = AndroidTtsNavigatorFactory(
                    application = requireActivity().application,
                    publication = pub
                )

                val result = ttsFactory?.createNavigator(
                    listener = object : TtsNavigator.Listener {
                        override fun onStopRequested() {}
                    },
                    initialLocator = preciseLocator
                )

                ttsNavigator = result?.getOrNull()
                AudiobookController.ttsNavigator = ttsNavigator

                if (ttsNavigator != null) {
                    //KẾT NỐI LẠI VÀ PHÁT ÂM THANH
                    isTtsActive = true
                    observeTtsPlayback()
                    ttsNavigator?.play()
                } else {
                    Toast.makeText(context, "Lỗi khởi tạo Audio", Toast.LENGTH_SHORT).show()
                }

                binding.btnAudio.isEnabled = true
                binding.btnAudio.alpha = 1.0f
            }
        }

        binding.btnPlay.setOnClickListener {
            ttsNavigator?.play()
        }

        binding.btnPause.setOnClickListener {
            ttsNavigator?.pause()
        }

        //BẮT TÍN HIỆU TỪ THÔNG BÁO
        AudiobookController.onStopFromNotification = {
            // Lệnh này giả lập y hệt như việc người dùng lấy ngón tay chạm vào nút Stop trên màn hình
            binding.btnStop.performClick()
        }

        binding.btnStop.setOnClickListener {
            // CHỐT CHẶN VÒNG LẶP: Nếu Audio đã tắt, NGAY LẬP TỨC bỏ qua lệnh này để chặn vòng lặp vô hạn!
            if (!isTtsActive) return@setOnClickListener

            //RESET CỜ KHI DỪNG: Để lần sau bấm Play không bị kẹt bóng ma
            isTtsActive = false
            lastHighlightedText = null

            binding.btnAudio.isEnabled = true
            binding.btnAudio.alpha = 1.0f

            ttsNavigator?.pause()
            binding.controlAudioLayout.visibility = View.GONE
            AudiobookController.stopService(requireContext())

            viewLifecycleOwner.lifecycleScope.launch {
                val decorableNavigator = navigatorFragment as? DecorableNavigator
                decorableNavigator?.applyDecorations(emptyList(), "audio")
            }
        }

        binding.btnSpeed.setOnClickListener {
            val speeds = arrayOf("0.5x", "0.75x", "1.0x (Mặc định)", "1.25x", "1.5x", "2.0x")
            val speedValues = doubleArrayOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0)

            AlertDialog.Builder(requireContext())
                .setTitle("Tốc độ đọc")
                .setItems(speeds) { _, which ->
                    val selectedSpeed = speedValues[which]
//                    ttsNavigator?.setRate(selectedSpeed)
                    // Dùng submitPreferences thay cho setRate
                    ttsNavigator?.submitPreferences(
                        AndroidTtsPreferences(speed = selectedSpeed)
                    )
                    Toast.makeText(context, "Đã đổi tốc độ sang ${speeds[which]}", Toast.LENGTH_SHORT).show()
                }
                .show()
        }

        binding.txtTimer.setOnClickListener{
            showCustomTimerDialog()
        }
    }

    // --- TÍCH HỢP HẸN GIỜ TRỰC TIẾP (BẰNG COROUTINE) ---
    @OptIn(ExperimentalReadiumApi::class)
    @SuppressLint("SetTextI18n", "DefaultLocale")
    private fun startSleepTimer(totalSeconds: Int) {
        sleepTimerJob?.cancel()
        stopAtChapterEnd = false

        if (totalSeconds <= 0) {
            binding.txtTimer.text = "Hẹn giờ: Tắt"
            return
        }

        sleepTimerJob = viewLifecycleOwner.lifecycleScope.launch {
            var remaining = totalSeconds
            while (remaining >= 0) {
                val h = remaining / 3600
                val m = (remaining % 3600) / 60
                val s = remaining % 60
                val timeStr = if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)

                binding.txtTimer.text = "Hẹn giờ: $timeStr"

                if (remaining == 0) {
                    ttsNavigator?.pause()
                    binding.txtTimer.text = "Hẹn giờ: Tắt"
                    break
                }
                delay(1000)
                remaining--
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun showCustomTimerDialog() {
        val sleepTimerBinding = DialogSleepTimerBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(sleepTimerBinding.root)
            .create()

        sleepTimerBinding.apply {
            pickerHour.minValue = 0; pickerHour.maxValue = 23
            pickerMinute.minValue = 0; pickerMinute.maxValue = 59
            pickerSecond.minValue = 0; pickerSecond.maxValue = 59
        }

        sleepTimerBinding.btn15m.setOnClickListener {
            sleepTimerBinding.apply { pickerHour.value = 0; pickerMinute.value = 15; pickerSecond.value = 0 }
        }
        sleepTimerBinding.btn30m.setOnClickListener {
            sleepTimerBinding.apply { pickerHour.value = 0; pickerMinute.value = 30; pickerSecond.value = 0 }
        }
        sleepTimerBinding.btnEndChapter.setOnClickListener {
            stopAtChapterEnd = true
            sleepTimerJob?.cancel()
            binding.txtTimer.text = "Hẹn giờ: Hết chương"
            dialog.dismiss()
        }

        sleepTimerBinding.btnStartTimer.setOnClickListener {
            val totalSeconds = (sleepTimerBinding.pickerHour.value * 3600) + (sleepTimerBinding.pickerMinute.value * 60) + sleepTimerBinding.pickerSecond.value
            startSleepTimer(totalSeconds)
            dialog.dismiss()
        }

        sleepTimerBinding.btnCancelTimer.setOnClickListener {
            startSleepTimer(0)
            dialog.dismiss()
        }
        sleepTimerBinding.btnClose.setOnClickListener {
            dialog.dismiss()
        }

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

    private fun updatePlayPauseUI(isPlaying: Boolean) {
        if (isPlaying) {
            binding.btnPlay.visibility = View.GONE
            binding.btnPause.visibility = View.VISIBLE
        } else {
            binding.btnPlay.visibility = View.VISIBLE
            binding.btnPause.visibility = View.GONE
        }
    }

    @OptIn(ExperimentalReadiumApi::class)
    private fun showTextSizeDialog() {
        val options = arrayOf("A- (Giảm cỡ chữ)", "A+ (Tăng cỡ chữ)", "Mặc định")

        AlertDialog.Builder(requireContext())
            .setTitle("Tùy chỉnh cỡ chữ")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> currentFontSize -= 0.2f
                    1 -> currentFontSize += 0.2f
                    2 -> currentFontSize = 1.0f
                }

                if (currentFontSize < 0.5f) currentFontSize = 0.5f
                if (currentFontSize > 3.0f) currentFontSize = 3.0f

                sharedViewModel.saveEpubFontSize(currentFontSize)

                val newPrefs = EpubPreferences(fontSize = currentFontSize.toDouble())
                navigatorFragment?.submitPreferences(newPrefs)
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    @OptIn(ExperimentalReadiumApi::class)
    override fun onResume() {
        super.onResume()
        // --- PHỤC HỒI UI NẾU AUDIO ĐANG CHẠY NGẦM ---
        val isPlaying = ttsNavigator?.playback?.value?.playWhenReady == true
        if (isPlaying) {
            isTtsActive = true // Phục hồi lại cờ

            // Tiếp tục khóa nút Audio
            binding.btnAudio.isEnabled = false
            binding.btnAudio.alpha = 0.5f

            binding.controlAudioLayout.visibility = View.VISIBLE
            updatePlayPauseUI(true)
        }
    }

    @OptIn(ExperimentalReadiumApi::class)
    override fun onDestroyView() {
        super.onDestroyView()
        AudiobookController.onStopFromNotification = null // Dọn dẹp cầu nối
        // --- DỌN DẸP SẠCH SẼ THEO CHUẨN MỚI ---
        ttsNavigator?.pause()
        ttsNavigator?.close()
        ttsObservationJob?.cancel() // Thêm dòng này
        sleepTimerJob?.cancel()

        AudiobookController.ttsNavigator = null
        publication?.close()
        _binding = null
    }

//    private fun isNetworkAvailable(): Boolean {
//        val connectivityManager = requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
//        val network = connectivityManager.activeNetwork ?: return false
//        val activeNetwork = connectivityManager.getNetworkCapabilities(network) ?: return false
//        return when {
//            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> true
//            activeNetwork.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> true
//            else -> false
//        }
//    }
}