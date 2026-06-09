package com.example.e_books.ui.reader


import android.content.Context
import android.content.Intent
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.r2.shared.ExperimentalReadiumApi


// Dùng object (Singleton) để dễ dàng gọi từ bất cứ đâu
object AudiobookController {
    @OptIn(ExperimentalReadiumApi::class)
    var ttsNavigator: AndroidTtsNavigator? = null

    // nhận tín hiệu Stop từ thanh thông báo
    var onStopFromNotification: (() -> Unit)? = null

    // Hàm gọi từ UI để báo cho Service biết trạng thái đổi (Play/Pause)
    fun updateNotification(context: Context, isPlaying: Boolean, bookTitle: String) {
        val intent = Intent(context, AudiobookService::class.java).apply {
            action = if (isPlaying) "ACTION_PLAY" else "ACTION_PAUSE"
            putExtra("BOOK_TITLE", bookTitle)
        }
        context.startService(intent)
    }

    // Hàm gọi từ UI để tắt hẳn Service
    fun stopService(context: Context) {
        val intent = Intent(context, AudiobookService::class.java).apply {
            action = "ACTION_STOP"
        }
        context.startService(intent)
    }
}