package com.example.e_books.ui.reader

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Environment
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
            val fragmentListNote = ListNoteFragment()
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
    }

    private fun checkAndDisplayEpub() {
        val bookTitle = bookData?.title ?: "default_id"
        val downloadedFile = File(requireContext().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "$bookTitle.epub")

        if (downloadedFile.exists()) {
            Toast.makeText(context, "Đang mở sách offline...", Toast.LENGTH_SHORT).show()
            openEpubBook(downloadedFile)
            return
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
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val httpClient = DefaultHttpClient()
                val assetRetriever = AssetRetriever(requireContext().contentResolver, httpClient)

                val publicationParser = DefaultPublicationParser(
                    context = requireContext(),
                    httpClient = httpClient,
                    assetRetriever = assetRetriever,
                    pdfFactory = null
                )

                val publicationOpener = PublicationOpener(publicationParser = publicationParser)
                val asset = assetRetriever.retrieve(file).getOrNull()

                if (asset != null) {
                    val pub = publicationOpener.open(
                        asset = asset,
                        allowUserInteraction = false
                    ).getOrNull()

                    if (pub != null) {
                        publication = pub
                        withContext(Dispatchers.Main) {
                            displayPublication(pub)
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "Lỗi: Không thể giải mã file EPUB!", Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(context, "Lỗi: Không tìm thấy file sách!", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Đã xảy ra lỗi khi mở sách!", Toast.LENGTH_SHORT).show()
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

        val navigatorFactory = EpubNavigatorFactory(publication)
        currentFontSize = sharedViewModel.getEpubFontSize()
        val initialPreferences = EpubPreferences(fontSize = currentFontSize.toDouble())

        val factory = navigatorFactory.createFragmentFactory(initialLocator = initialLocator, initialPreferences = initialPreferences)
        childFragmentManager.fragmentFactory = factory

        navigatorFragment = childFragmentManager.fragmentFactory.instantiate(
            requireContext().classLoader,
            EpubNavigatorFragment::class.java.name
        ) as EpubNavigatorFragment


        navigatorFragment?.addInputListener(object : InputListener {
            override fun onTap(event: TapEvent): Boolean {
                val viewWidth = binding.root.width

                if (event.point.x > viewWidth / 3 && event.point.x < (viewWidth * 2) / 3) {
                    requireActivity().runOnUiThread {
                        if (isTtsActive) {
                            // khi đang nghe sách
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
                                } // Hiện lại cả thanh Top Menu để người dùng có thể bấm nút Back thoát ra

                            }
                        } else {
                            // khi đọc sách bình thường
                            // Hoạt động ẩn/hiện Menu chương và tiến trình đọc như cũ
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
                    return true // chặn không cho sách thực hiện lật trang
                }

                return false
            }
        })

        navigatorFragment?.addInputListener(DirectionalNavigationAdapter(navigatorFragment!!))

        childFragmentManager.beginTransaction()
            .replace(R.id.epubView, navigatorFragment!!, "EPUB_NAVIGATOR")
            .commit()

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
                    isEpub = true
                )
                sharedViewModel.toggleBookmark(item)
                updateBookmarkUI()
            }
        }
        binding.btnBookmark.setOnClickListener(bookmarkClickListener)
        binding.btnBookmarked.setOnClickListener(bookmarkClickListener)

        val items = publication.tableOfContents.map {
            TocItem(
                title = it.title ?: "Chương không tên",
                location = it.href.toString(),
                isEpub = true
            )
        }
        sharedViewModel.setTocList(items)

        sharedViewModel.jumpToEvent.observe(viewLifecycleOwner) { item ->
            if (item != null && item.isEpub) {
                val link = publication.tableOfContents.find { it.href.toString() == item.location }
                link?.let { navigatorFragment!!.go(it) }
                sharedViewModel.clearJumpEvent()
                requireActivity().supportFragmentManager.popBackStack()
            }
        }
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