package com.example.e_books.ui.account

import android.os.Bundle
import android.util.Log
import android.util.Patterns
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import com.example.e_books.common.USERS_COLLECTION
import com.example.ebooks.databinding.FragmentAccountRegisterBinding
import com.example.e_books.model.Users
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions


class AccountRegisterFragment : Fragment() {

    private  var _binding: FragmentAccountRegisterBinding? = null
    private val binding get() = _binding!!
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initView()

    }

    fun initView() {
        binding.btnRegister.setOnClickListener {
            val email = binding.edtEmail.text.toString().trim()
            val password = binding.edtPassword.text.toString().trim()
            val confirmPassword = binding.edtConfirmPassword.text.toString().trim()
            if (email.isEmpty() || password.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(context, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(context, "Email không hợp lệ", Toast.LENGTH_SHORT).show()
                binding.edtEmail.requestFocus()
                return@setOnClickListener
            }
            if (password.length < 6) {
                Toast.makeText(context, "Mật khẩu phải có tối thiểu 6 ký tự", Toast.LENGTH_SHORT)
                    .show()
                binding.edtPassword.requestFocus()
                return@setOnClickListener
            }
            if (password.length > 20){
                Toast.makeText(context, "Mật khẩu không được quá 20 ký tự", Toast.LENGTH_SHORT)
                    .show()
                binding.edtPassword.requestFocus()
                return@setOnClickListener
            }
            if (password != confirmPassword) {
                Toast.makeText(context, "Mật khẩu xác nhận không khớp", Toast.LENGTH_SHORT).show()
                binding.edtConfirmPassword.requestFocus()
                return@setOnClickListener
            }
            auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(requireActivity()) { task ->
                    if (task.isSuccessful) {
                        val user = auth.currentUser
                        //Tạo chuỗi ngẫu nhiên 6 ký tự (chữ hoa, chữ thường, số)
                        val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
                        val randomString = (1..6).map { chars.random() }.joinToString("")
                        val defaultName = "user$randomString"

                        //Cập nhật tên (DisplayName) lên Firebase
                        val profileUpdates = UserProfileChangeRequest.Builder()
                            .setDisplayName(defaultName)
                            .build()

//                        gửi email xác thực
                        user?.sendEmailVerification()?.addOnCompleteListener { verifyTask ->
                            if (verifyTask.isSuccessful) {
                                saveUserToFirestore(user.uid, email, defaultName)
                                Toast.makeText(context, "Đăng ký thành công, vui lòng kiểm tra email để xác thực tài khoản", Toast.LENGTH_SHORT).show()
                                binding.edtEmail.text?.clear()
                                binding.edtPassword.text?.clear()
                                binding.edtConfirmPassword.text?.clear()
                                val fragmentLogin = AccountLoginFragment()
                                (parentFragment as? AccountMainFragment)?.addFragment(fragmentLogin)
                            }
                        }
                    } else {
                        val exception = task.exception
                        if (exception is FirebaseAuthUserCollisionException) {
                            Toast.makeText(requireContext(), "Email này đã được đăng ký!", Toast.LENGTH_LONG).show()
                            binding.edtEmail.requestFocus() // Đưa con trỏ chuột về lại ô nhập email
                        } else {
                            Toast.makeText(requireContext(), "Lỗi: ${exception?.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }

        }

        binding.txtHaveAccount.setOnClickListener {
            val fragmentLogin = AccountLoginFragment()
            (parentFragment as? AccountMainFragment)?.addFragment(fragmentLogin)
        }
        binding.btnClose.setOnClickListener {
            (parentFragment as? AccountMainFragment)?.closeFragment()
        }

    }

    private fun saveUserToFirestore(uid: String, email: String, displayName: String) {
        val db = FirebaseFirestore.getInstance()
        val userRef = db.collection(USERS_COLLECTION).document(uid)

        userRef.get().addOnSuccessListener { document ->
            if (!document.exists()) {
                // TRƯỜNG HỢP 1: Tài khoản mới tinh -> Tạo dữ liệu mặc định
                val userModel = Users(
                    email = email,
                    displayName = displayName,
                    premium = false,
                    expiryDate = null,
                    favoriteBookIds = emptyList(),
                    image = ""
                )
                userRef.set(userModel)
                    .addOnFailureListener { e -> Log.e("Firestore", "Lỗi tạo thông tin user", e) }
            } else {
                // TRƯỜNG HỢP 2: User cũ đăng nhập lại -> Chỉ cập nhật thông tin cơ bản
                // Không dùng class Users ở đây để tránh ghi đè isPremium và expiryDate
                val updates = hashMapOf<String, Any>(
                    "email" to email,
                    "displayName" to displayName
                )
                userRef.update(updates)
                    .addOnFailureListener { e -> Log.e("Firestore", "Lỗi cập nhật user", e) }
            }
        }.addOnFailureListener { e ->
            Log.e("Firestore", "Lỗi kiểm tra user", e)
        }
    }


    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment AccountRegisterFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            AccountRegisterFragment().apply {
                arguments = Bundle().apply {
                }
            }
    }
}