package com.example.e_books

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.ebooks.R
import com.example.ebooks.databinding.ActivityMainBinding
import com.example.e_books.ui.MainFragment
import com.example.e_books.ui.account.ResetPasswordFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState == null) {
            val fragMain = MainFragment()
            supportFragmentManager.beginTransaction()
                .replace(R.id.main, fragMain)
                .commit()

            // Ép FragmentManager thực hiện việc nạp MainFragment ngay lập tức
            supportFragmentManager.executePendingTransactions()
        }

        handleDeepLink(intent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        val action = intent?.action
        val data: Uri? = intent?.data

        Log.d("DEEPLINK_DEBUG", "Action: $action")
        Log.d("DEEPLINK_DEBUG", "Data URL: $data")

        if (Intent.ACTION_VIEW == action && data != null) {
            // Thử lấy trực tiếp lớp ngoài cùng
            var mode = data.getQueryParameter("mode")
            var oobCode = data.getQueryParameter("oobCode")

            // Nếu bị null (do Firebase bọc link), tiến hành bóc lớp bên trong
            if (mode == null || oobCode == null) {
                val nestedLink = data.getQueryParameter("link")
                if (nestedLink != null) {
                    // Ép kiểu chuỗi link ẩn thành Uri để lấy tham số
                    val nestedUri = Uri.parse(nestedLink)
                    mode = nestedUri.getQueryParameter("mode")
                    oobCode = nestedUri.getQueryParameter("oobCode")

                    Log.d("DEEPLINK_DEBUG", "Link thật được giấu bên trong: $nestedUri")
                }
            }

            Log.d("DEEPLINK_DEBUG", "Mode bắt được cuối cùng: $mode")
            Log.d("DEEPLINK_DEBUG", "OobCode bắt được cuối cùng: $oobCode")

            // Kiểm tra và mở màn hình
            if (mode == "resetPassword" && !oobCode.isNullOrEmpty()) {
                Log.d("DEEPLINK_DEBUG", "Thỏa mãn điều kiện -> Tiến hành mở ResetPasswordFragment")
                openResetPasswordFragment(oobCode)
            } else {
                Log.d("DEEPLINK_DEBUG", "Không mở màn hình vì sai mode hoặc thiếu oobCode")
            }
        }
    }

    private fun openResetPasswordFragment(oobCode: String) {
        val bundle = Bundle().apply {
            putString("OOB_CODE", oobCode)
        }
        val fragment = ResetPasswordFragment().apply {
            arguments = bundle
        }

        supportFragmentManager.beginTransaction()
            .replace(R.id.main, fragment)
            .addToBackStack(null)
            .commit()
    }
}