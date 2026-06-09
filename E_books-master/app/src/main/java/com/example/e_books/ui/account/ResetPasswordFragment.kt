package com.example.e_books.ui.account

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentResetPasswordBinding
import com.google.firebase.auth.FirebaseAuth


class ResetPasswordFragment : Fragment() {

    private var _binding: FragmentResetPasswordBinding? = null
    private val binding get() = _binding!!

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private var oobCode: String? = null


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Nhận oobCode được truyền từ MainActivity
        oobCode = arguments?.getString("OOB_CODE")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentResetPasswordBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnSetNewPassword.setOnClickListener {
            val newPassword = binding.edtNewPassword.text.toString()
            val confirmPassword = binding.edtCNewPassword.text.toString()


            if (newPassword.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(context, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newPassword.length < 6) {
                Toast.makeText(context, "Mật khẩu phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (newPassword.length > 20) {
                Toast.makeText(context, "Mật khẩu không vượt quá 20 ký tự", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (newPassword != confirmPassword) {
                Toast.makeText(context, "Mật khẩu xác nhận không khớp", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (oobCode != null) {
                auth.confirmPasswordReset(oobCode!!, newPassword)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            Toast.makeText(context, "Đặt mật khẩu thành công!", Toast.LENGTH_LONG).show()

                            val fragment = AccountMainFragment()
                            parentFragmentManager.beginTransaction()
                                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                                .replace(R.id.main, fragment)
                                .commit()
                        } else {
                            Toast.makeText(context, "Lỗi: Link đã hết hạn hoặc không hợp lệ.", Toast.LENGTH_LONG).show()
                        }
                    }
            } else {
                Toast.makeText(context, "Lỗi hệ thống: Không tìm thấy mã xác thực.", Toast.LENGTH_SHORT).show()
            }

        }
    }
}