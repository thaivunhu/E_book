package com.example.e_books.ui.reader

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.support.v4.media.session.MediaSessionCompat
import androidx.core.app.NotificationCompat
import com.example.ebooks.R
import org.readium.r2.shared.ExperimentalReadiumApi

@Suppress("DEPRECATION")
class AudiobookService : Service() {

    private val CHANNEL_ID = "AudiobookDirectChannel"
    private val NOTIFICATION_ID = 1001
    private lateinit var mediaSession: MediaSessionCompat

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        // Khởi tạo một Session ảo siêu nhẹ để kích hoạt được giao diện MediaStyle
        mediaSession = MediaSessionCompat(this, "AudiobookServiceSession")
    }

    @OptIn(ExperimentalReadiumApi::class)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val bookTitle = intent?.getStringExtra("BOOK_TITLE") ?: "Đang đọc sách"

        when (action) {
            "ACTION_PLAY" -> {
                AudiobookController.ttsNavigator?.play()
                showNotification(isPlaying = true, title = bookTitle)
            }
            "ACTION_PAUSE" -> {
                AudiobookController.ttsNavigator?.pause()
                showNotification(isPlaying = false, title = bookTitle)
            }
            "ACTION_STOP" -> {
                // Gửi tín hiệu về Fragment để giao diện App tự động dọn dẹp
                AudiobookController.onStopFromNotification?.invoke()

                // Ép hệ thống HỦY thông báo (Trị bệnh kẹt thông báo lúc Pause)
                val manager = getSystemService(NotificationManager::class.java)
                manager.cancel(NOTIFICATION_ID)

                // Tắt Service ngầm
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                } else {
                    @Suppress("DEPRECATION")
                    stopForeground(true)
                }
                stopSelf()
            }
        }
        
        return START_NOT_STICKY
    }

    private fun showNotification(isPlaying: Boolean, title: String) {
        // Tự động tìm và mở lại Activity chính của ứng dụng
        val openAppIntent = packageManager.getLaunchIntentForPackage(packageName)?.apply {
            this.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingOpenApp = PendingIntent.getActivity(this, 0, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val playPauseIntent = Intent(this, AudiobookService::class.java).apply {
            action = if (isPlaying) "ACTION_PAUSE" else "ACTION_PLAY"
            putExtra("BOOK_TITLE", title)
        }
        val pendingPlayPause = PendingIntent.getService(this, 1, playPauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val stopIntent = Intent(this, AudiobookService::class.java).apply {
            action = "ACTION_STOP"
        }
        val pendingStop = PendingIntent.getService(this, 2, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        val icon = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_headphones2)
            .setContentTitle("Sách nói")
            .setContentText(title)
            .setOngoing(isPlaying)
            .setContentIntent(pendingOpenApp) // Bấm vào thông báo để mở app
            .addAction(NotificationCompat.Action(icon, if (isPlaying) "Tạm dừng" else "Phát", pendingPlayPause))
            .addAction(NotificationCompat.Action(R.drawable.ic_stop, "Dừng", pendingStop))
            .setStyle(androidx.media.app.NotificationCompat.MediaStyle()
                .setShowActionsInCompactView(0, 1)
                .setMediaSession(mediaSession.sessionToken))
            .build()

        if (isPlaying) {
            // Khi Đang phát -> Đẩy Service lên Foreground để chống bị kill ngầm
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } else {
            // Khi Tạm dừng -> Gỡ Foreground (để người dùng có thể vuốt xóa), nhưng vẫn update giao diện sang nút Play
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_DETACH)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Audiobook Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        mediaSession.release()
    }
}