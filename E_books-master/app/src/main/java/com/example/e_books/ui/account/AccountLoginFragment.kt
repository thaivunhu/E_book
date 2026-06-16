package com.example.e_books.ui.account

import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.util.Log
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.lifecycleScope
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentAccountLoginBinding
import com.example.e_books.model.Users
import com.example.ebooks.databinding.OtpDialogBinding
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import com.example.ebooks.BuildConfig


class AccountLoginFragment : Fragment() {

    private var _binding: FragmentAccountLoginBinding? = null
    private val binding get() = _binding!!

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private lateinit var credentialManager: CredentialManager




    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        credentialManager = CredentialManager.create(requireContext())

        initView()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun initView() {
        binding.btnLogin.setOnClickListener {
            val email = binding.edtEmail.text.toString().trim()
            val password = binding.edtPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(context, "Vui lòng nhập đầy đủ thông tin", Toast.LENGTH_SHORT).show()
                return@setOnClickListener

            }

            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(requireActivity()) { task ->
                    if (task.isSuccessful) {
                        val user = auth.currentUser
                        if (user?.isEmailVerified == true) {
                            // Xử lý tạo tên ngẫu nhiên nếu chưa có
                            val currentName = user.displayName
                            val nameToSave = if (currentName.isNullOrEmpty()) {
                                val chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
                                "user" + (1..6).map { chars.random() }.joinToString("")
                            } else {
                                currentName
                            }

                            val profileUpdates = UserProfileChangeRequest.Builder()
                                .setDisplayName(nameToSave)
                                .build()

                            user.updateProfile(profileUpdates).addOnCompleteListener {
                                // Xóa text trên màn hình
                                binding.edtEmail.text?.clear()
                                binding.edtPassword.text?.clear()

                                // GỌI HÀM LƯU/KIỂM TRA THIẾT BỊ.
                                // Hàm này tự biết lúc nào cần đóng Fragment, ta KHÔNG đóng ở đây nữa!
                                saveUserToFirestore(user.uid, user.email ?: "", nameToSave)
                            }
                        }else{
                            Toast.makeText(context, "Vui lòng xác thực email hoặc đăng ký tài khoản", Toast.LENGTH_SHORT).show()
                            auth.signOut()
                        }
                    } else{
                        Toast.makeText(context, "Kiểm tra lại email hoặc mật khẩu", Toast.LENGTH_SHORT).show()
                    }

                }
        }

        binding.txtForgotPassword.setOnClickListener {
            val fragmentForgotPassword = AccountForgotPasswordFragment()
            (parentFragment as? AccountMainFragment)?.addFragment(fragmentForgotPassword)
        }

        binding.txtRegister.setOnClickListener {
            val fragmentRegister = AccountRegisterFragment()
            (parentFragment as? AccountMainFragment)?.addFragment(fragmentRegister)
        }
        binding.btnClose.setOnClickListener {
            (parentFragment as? AccountMainFragment)?.closeFragment()
        }

        binding.btnLoginWithGoogle.setOnClickListener {
            signInWithGoogle()
        }

    }


    // Hàm thực hiện gọi Google Sign-In UI bằng CredentialManager
    private fun signInWithGoogle() {
        lifecycleScope.launch {
            try {
                // Tạo Option để lấy ID Token của Google
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false) // false để luôn hiện bảng chọn tài khoản
                    .setServerClientId(getString(R.string.default_web_client_id))
                    .setAutoSelectEnabled(true)
                    .build()

                // Tạo Request
                val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

                // Mở Bottom Sheet để người dùng chọn tài khoản Google
                val result = credentialManager.getCredential(requireContext(), request)
                val credential = result.credential

                // Lấy ID Token và gửi cho Firebase
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdTokenCredential.idToken
                    firebaseAuthWithGoogle(idToken)
                }
            } catch (e: Exception) {
                // Xử lý khi người dùng hủy chọn hoặc có lỗi xảy ra
                Toast.makeText(context, "Đã hủy đăng nhập Google", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(requireActivity()) { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val email = user?.email ?: ""
                    val displayName = user?.displayName?: ""

                    saveUserToFirestore(user?.uid?:"", email, displayName)

//                    Toast.makeText(context, "Đăng nhập Google thành công!", Toast.LENGTH_SHORT).show()
//                    (parentFragment as? AccountMainFragment)?.closeFragment()
                } else {
                    Toast.makeText(context, "Lỗi Firebase: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun saveUserToFirestore(uid: String, email: String, displayName: String) {
        val db = FirebaseFirestore.getInstance()
        val userRef = db.collection("users").document(uid)

        val sharedPref = requireContext().getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        val localSessionId = sharedPref.getString("SESSION_ID", "")

        userRef.get().addOnSuccessListener { document ->
            if (!document.exists()) {
                // tài khoản mới -> Cho phép đăng nhập luôn
                allowLogin(uid, email, displayName, userRef)
            } else {
                // tài khoản cũ -> Kiểm tra thiết bị
                val existingSession = document.getString("sessionId") ?: ""

                if (existingSession.isEmpty() || existingSession == localSessionId) {
                    // Máy cũ chưa ai đăng nhập, hoặc  chính là thiết bị này đang đăng nhập lại
                    allowLogin(uid, email, displayName, userRef)
                } else {
                    // có thiết bị khác đăng nhập -> Gửi OTP
                    val otpCode = (100000..999999).random().toString() // Tạo OTP 6 số

                    // Lưu OTP lên Firestore
                    userRef.update("pendingOtp", otpCode).addOnSuccessListener {

                        // TODO: Gọi API gửi Email chứa otpCode đến người dùng
                        sendEmailOtp(email, otpCode)

                        // Hiện hộp thoại nhập OTP
                        showOtpDialog(uid, email, displayName, userRef, otpCode)
                    }
                }
            }
        }.addOnFailureListener { e ->
            Log.e("Firestore", "Lỗi kiểm tra user", e)
        }
//            if (!document.exists()) {
//                // TRƯỜNG HỢP 1: Tài khoản mới tinh -> Tạo dữ liệu mặc định
//                val userModel = Users(
//                    email = email,
//                    displayName = displayName,
//                    premium = false,
//                    expiryDate = null,
//                    favoriteBookIds = emptyList(),
//                    image = document.getString("image") ?: ""
//                )
//                userRef.set(userModel)
//                    .addOnFailureListener { e -> Log.e("Firestore", "Lỗi tạo thông tin user", e) }
//            } else {
//                // TRƯỜNG HỢP 2: User cũ đăng nhập lại -> Chỉ cập nhật thông tin cơ bản
//                // không dùng class Users ở đây để tránh ghi đè isPremium và expiryDate
//                val updates = hashMapOf<String, Any>(
//                    "email" to email,
//                    "displayName" to displayName
//                )
//                userRef.update(updates)
//                    .addOnFailureListener { e -> Log.e("Firestore", "Lỗi cập nhật user", e) }
//            }
//        }.addOnFailureListener { e ->
//            Log.e("Firestore", "Lỗi kiểm tra user", e)
//        }
    }

    // Hàm cấp quyền đăng nhập và ghi đè sessionId mới
    private fun allowLogin(uid: String, email: String, displayName: String, userRef: com.google.firebase.firestore.DocumentReference) {
        if (!isAdded) return

        val newSessionId = UUID.randomUUID().toString()
        val sharedPref = requireContext().getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
        sharedPref.edit().putString("SESSION_ID", newSessionId).apply()

        // Ghi đè sessionId mới (Máy cũ sẽ tự động bị văng ra) và xóa pendingOtp
        val updates = hashMapOf<String, Any>(
            "email" to email,
            "displayName" to displayName,
            "sessionId" to newSessionId,
            "pendingOtp" to ""
        )
        userRef.set(updates, SetOptions.merge()).addOnSuccessListener {
            if (isAdded) {
                Toast.makeText(context, "Đăng nhập thành công!", Toast.LENGTH_SHORT).show()
                (parentFragment as? AccountMainFragment)?.closeFragment()
            }
        }
    }
    // Hiển thị hộp thoại nhập OTP
    private fun showOtpDialog(uid: String, email: String, displayName: String, userRef: com.google.firebase.firestore.DocumentReference, correctOtp: String) {
        val otpDialogBinding = OtpDialogBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(otpDialogBinding.root)
            .setCancelable(false)
            .create()

        otpDialogBinding.txtContent.text = "Tài khoản này đang được đăng nhập trên một thiết bị khác. Một mã OTP đã được gửi đến email $email. Vui lòng nhập mã để tiếp tục."
        otpDialogBinding.btnConfirm.setOnClickListener {
            val enteredOtp = otpDialogBinding.edtOtp.text.toString().trim()
            if (enteredOtp == correctOtp) {
                // mã đúng-> Cho phép đăng nhập và đăng xuất
                dialog.dismiss()
                allowLogin(uid, email, displayName, userRef)
            } else {
                // mã sai -> Hủy đăng nhập
                Toast.makeText(context, "Mã OTP không đúng!", Toast.LENGTH_SHORT).show()
                auth.signOut()
            }
        }
        otpDialogBinding.btnClose.setOnClickListener {
            auth.signOut()
            dialog.dismiss()
        }
        otpDialogBinding.reSendOtp.setOnClickListener {
            sendEmailOtp(email, correctOtp)
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()

    }



    // Hàm gọi API gửi Email
    private fun sendEmailOtp(email: String, otp: String) {
        // Hiển thị thông báo đang gửi
        Toast.makeText(context, "Đang gửi mã OTP đến $email...", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch {
            try {
                // Nhận thông báo lỗi chi tiết từ hàm sendEmailJsApi
                val resultMessage = sendEmailJsApi(email, otp)

                if (resultMessage == "SUCCESS") {
                    Toast.makeText(context, "Đã gửi mã OTP thành công!", Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, "Lỗi EmailJS: $resultMessage", Toast.LENGTH_LONG).show()
                    Log.e("EMAILJS_ERROR", "Chi tiết lỗi: $resultMessage")
                }
            } catch (e: Exception) {
                Log.e("EMAILJS_ERROR", "Lỗi hệ thống/Mạng: ${e.message}")
                Toast.makeText(context, "Lỗi mạng: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
    // Hàm thực hiện gọi mạng (chạy dưới background)
    private suspend fun sendEmailJsApi(email: String, otp: String): String {
        return withContext(Dispatchers.IO) {
            val client = OkHttpClient()

            // 1. CHUẨN BỊ DỮ LIỆU JSON
            val jsonBody = JSONObject().apply {
                put("service_id", BuildConfig.EMAILJS_SERVICE_ID)
                put("template_id", BuildConfig.EMAILJS_TEMPLATE_ID)
                put("user_id", BuildConfig.EMAILJS_USER_ID)
                put("accessToken", BuildConfig.EMAILJS_ACCESS_TOKEN)


                val calendar = Calendar.getInstance()
                calendar.add(Calendar.MINUTE, 15)
                val sdf = SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault())
                val expiryTime = sdf.format(calendar.time)

                // Khối biến truyền vào Template
                val templateParams = JSONObject().apply {
                    put("to_email", email)
                    put("otp_code", otp)
                    put("time", expiryTime)
                }
                put("template_params", templateParams)
            }

            // 2. GỌI API BẰNG OKHTTP
            val requestBody =
                jsonBody.toString().toRequestBody("application/json".toMediaTypeOrNull())

            val request = Request.Builder()
                .url("https://api.emailjs.com/api/v1.0/email/send") // Endpoint chuẩn của EmailJS
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()

            // KIỂM TRA KẾT QUẢ TRẢ VỀ
            if (response.isSuccessful) {
                return@withContext "SUCCESS"
            } else {
                val errorBody = response.body?.string() ?: "Lỗi không xác định từ Server"
                return@withContext errorBody
            }
        }
    }

}