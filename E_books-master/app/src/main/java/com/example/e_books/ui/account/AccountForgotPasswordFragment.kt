package com.example.e_books.ui.account

import android.os.Bundle
import android.util.Patterns
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.example.ebooks.databinding.FragmentAccountForgotPasswordBinding
import com.google.firebase.auth.ActionCodeSettings
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.actionCodeSettings
import com.google.firebase.firestore.FirebaseFirestore


class AccountForgotPasswordFragment : Fragment() {

    private  var _binding: FragmentAccountForgotPasswordBinding? = null
    private val binding get() = _binding!!

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountForgotPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun initView() {
        binding.btnClose.setOnClickListener {
            (parentFragment as? AccountMainFragment)?.closeFragment()
        }
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        binding.btnVerify.setOnClickListener {
            val email = binding.edtEmail.text.toString().trim()
            if (email.isEmpty()) {
                Toast.makeText(context, "Vui lòng nhập email của bạn vào ô trên để nhận link đặt lại mật khẩu", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(context, "Định dạng email không hợp lệ. Vui lòng kiểm tra lại!", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val db = FirebaseFirestore.getInstance()
            db.collection("users")
                .whereEqualTo("email", email)
                .get()
                .addOnSuccessListener { documents ->
                    if (!documents.isEmpty) {
                        // Tồn tại document có chứa email này -> Tiến hành gửi link
                        sendPasswordResetEmail(email)
                    } else {
                        // Không tìm thấy -> Email chưa đăng ký
                        Toast.makeText(context, "Email này chưa được đăng ký trong hệ thống!", Toast.LENGTH_LONG).show()
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(context, "Lỗi kiểm tra dữ liệu: ${e.message}", Toast.LENGTH_SHORT).show()
                }

        }
    }

    private fun sendPasswordResetEmail(email: String) {
        val actionCodeSettings = ActionCodeSettings.newBuilder()
            .setUrl("https://e-book-ad26a.firebaseapp.com/__/auth/action")
            .setHandleCodeInApp(true) // Bắt buộc phải là true để mở app
            .setAndroidPackageName(
                "com.example.ebooks",
                true,                  // installIfNotAvailable
                "1"                    // minimumVersion
            )
            .build()

        auth.sendPasswordResetEmail(email, actionCodeSettings)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Toast.makeText(context, "Đã gửi link đặt lại mật khẩu. Vui lòng kiểm tra hộp thư!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Lỗi gửi email: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }


}