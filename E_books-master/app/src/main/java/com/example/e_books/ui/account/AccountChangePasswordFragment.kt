package com.example.e_books.ui.account

import android.annotation.SuppressLint
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentAccountChangePasswordBinding
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException


class AccountChangePasswordFragment : Fragment() {

    private var _binding: FragmentAccountChangePasswordBinding? = null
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
        _binding = FragmentAccountChangePasswordBinding.inflate(inflater, container, false)
        return binding.root
    }


    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnBack.setOnClickListener {
            parentFragmentManager.popBackStack()
        }
        binding.btnClose.setOnClickListener {
            (parentFragment as? AccountMainEditFragment)?.closeFragment()
        }
        binding.btnChangePassword.setOnClickListener {
            changePassword()
        }

    }

    @SuppressLint("SetTextI18n")
    private fun changePassword() {
        val currentPassword = binding.edtRecentPassword.text.toString().trim()
        val newPassword = binding.edtNewPassword.text.toString().trim()
        val confirmPassword = binding.edtCNewPassword.text.toString().trim()

        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(context, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPassword.length < 6) {
            Toast.makeText(requireContext(), "Mật khẩu mới phải có ít nhất 6 ký tự", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPassword.length > 20){
            Toast.makeText(requireContext(), "Mật khẩu mới không được quá 20 ký tự", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPassword != confirmPassword) {
            Toast.makeText(context, "Mật khẩu xác nhận không khớp", Toast.LENGTH_SHORT).show()
            return
        }


        val user = auth.currentUser
        val email = user?.email

        if (user != null && email != null) {
            // Vô hiệu hóa nút bấm trong lúc chờ mạng xử lý để tránh spam click
            binding.btnChangePassword.isEnabled = false
            binding.btnChangePassword.text = "Đang xử lý..."

            //Tạo thông tin xác thực từ Email và Mật khẩu hiện tại
            val credential = EmailAuthProvider.getCredential(email, currentPassword)

            // Xác thực lại người dùng (Re-authenticate)
            user.reauthenticate(credential).addOnCompleteListener { reAuthTask ->
                if (reAuthTask.isSuccessful) {
                    // Xác thực thành công -> Bắt đầu cập nhật mật khẩu mới
                    user.updatePassword(newPassword).addOnCompleteListener { updateTask ->
                        if (updateTask.isSuccessful) {
                            (parentFragment as? AccountMainEditFragment)?.closeFragment()
                            auth.signOut()
                            Toast.makeText(requireContext(), "Đổi mật khẩu thành công!", Toast.LENGTH_SHORT).show()
                            val fragmentAccountMain = AccountMainFragment()
                            requireActivity().supportFragmentManager.beginTransaction()
                                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                                .replace(R.id.main, fragmentAccountMain)
                                .addToBackStack(null)
                                .commit()
                        } else {
                            Toast.makeText(requireContext(), "Lỗi cập nhật: ${updateTask.exception?.message}", Toast.LENGTH_SHORT).show()
                            resetButton()
                        }
                    }
                } else {
                    // Xác thực thất bại (Sai mật khẩu hiện tại)
                    resetButton()
                    if (reAuthTask.exception is FirebaseAuthInvalidCredentialsException) {
                        Toast.makeText(requireContext(), "Mật khẩu hiện tại không đúng!", Toast.LENGTH_SHORT).show()
                        binding.edtRecentPassword.requestFocus()
                    } else {
                        Toast.makeText(requireContext(), "Lỗi: ${reAuthTask.exception?.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun resetButton() {
        binding.btnChangePassword.isEnabled = true
        binding.btnChangePassword.text = "Đổi mật khẩu"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment AccountChangePasswordFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            AccountChangePasswordFragment().apply {
                arguments = Bundle().apply {
                }
            }
    }
}