package com.example.e_books.ui.account

import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentAccountEditBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject


class AccountEditFragment : Fragment() {

    private var _binding: FragmentAccountEditBinding? = null
    private val binding get() = _binding!!

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private var selectedImageUri: Uri? = null
    // Đăng ký bộ chọn ảnh từ Gallery
    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            // Hiển thị ảnh vừa chọn lên ImageView bằng Glide
            Glide.with(this).load(uri).into(binding.imgAvatarEdit)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadUserData()
        binding.btnChangePhoto.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        // Sự kiện lưu
        binding.btnSaveChange.setOnClickListener {
            saveChanges()
        }
        binding.btnBack.setOnClickListener {
            (parentFragment as? AccountMainEditFragment)?.closeFragment()
        }
        binding.btnChangePassword.setOnClickListener {
            (parentFragment as? AccountMainEditFragment)?.addFragment(AccountChangePasswordFragment())
        }
    }


    private fun loadUserData(){
        val user = auth.currentUser
        if (user != null) {
            binding.edtName.setText(user.displayName)
            binding.edtEmail.setText(user.email)
            Glide.with(this).load(user.photoUrl).placeholder(R.drawable.logo).into(binding.imgAvatarEdit)

            // Kiểm tra các phương thức đăng nhập của người dùng
            var isGoogleSignIn = false

            for (profile in user.providerData) {
                // Nếu tìm thấy providerId là "google.com"
                if (profile.providerId == GoogleAuthProvider.PROVIDER_ID) {
                    isGoogleSignIn = true
                    break
                }
            }

            // Ẩn/Hiện nút đổi mật khẩu dựa trên phương thức đăng nhập
            if (isGoogleSignIn) {
                binding.btnChangePassword.visibility = View.GONE
            } else {
                binding.btnChangePassword.visibility = View.VISIBLE
            }
        }
    }


    private fun saveChanges() {
        val newName = binding.edtName.text.toString().trim()

        if (newName.isEmpty()) {
            Toast.makeText(context, "Tên không được để trống", Toast.LENGTH_SHORT).show()
            return
        }

        // Hiển thị trạng thái loading
        binding.btnSaveChange.isEnabled = false
        binding.btnSaveChange.text = "Đang lưu..."

        lifecycleScope.launch {
            try {
                var finalImageUrl: String? = auth.currentUser?.photoUrl?.toString()

                // Nếu người dùng có chọn ảnh mới, tiến hành upload lên R2
                if (selectedImageUri != null) {
                    finalImageUrl = uploadImageToR2(selectedImageUri!!)
                }

                // Cập nhật Firebase Auth & Firestore với thông tin mới
                updateFirebaseProfiles(newName, finalImageUrl)

            } catch (e: Exception) {
                Toast.makeText(context, "Lỗi: ${e.message}", Toast.LENGTH_SHORT).show()
                resetSaveButton()
            }
        }
    }

    // Hàm đẩy ảnh lên Server/Worker
    private suspend fun uploadImageToR2(uri: Uri): String = withContext(Dispatchers.IO) {
        // Lấy UID của người dùng đang đăng nhập
        val userId = auth.currentUser?.uid ?: throw Exception("Người dùng chưa đăng nhập")

        // Đọc byte từ Uri
        val inputStream = requireContext().contentResolver.openInputStream(uri)
        val bytes = inputStream?.readBytes() ?: throw Exception("Không thể đọc file ảnh")

        val client = OkHttpClient()

        // Đóng gói dữ liệu gửi đi (Multipart)
        val requestBody = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            // 1. Gửi thêm trường userId lên API
            .addFormDataPart("userId", userId)
            // 2. Gửi file ảnh
            .addFormDataPart(
                "file",
                "image.jpg", // Tên file tạm thời, API sẽ tự động đổi tên lại
                bytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
            )
            .build()

        val request = Request.Builder()
            .url("https://upload-avatar-api.vuthai1504.workers.dev")
            .post(requestBody)
            .build()

        val response = client.newCall(request).execute()
        val responseData = response.body?.string()

        if (!response.isSuccessful) {
            throw Exception("Upload thất bại: $responseData")
        }

        // Đọc JSON trả về và lấy URL
        val jsonObject = org.json.JSONObject(responseData!!)
        return@withContext jsonObject.getString("url")
    }

    private fun updateFirebaseProfiles(newName: String, imageUrl: String?) {
        val user = auth.currentUser ?: return
        val db = FirebaseFirestore.getInstance()

        // Cập nhật Firebase Auth
        val profileUpdates = UserProfileChangeRequest.Builder()
            .setDisplayName(newName)
            .apply {
                imageUrl?.let { setPhotoUri(Uri.parse(it)) }
            }
            .build()

        user.updateProfile(profileUpdates).addOnCompleteListener { task ->
            if (task.isSuccessful) {
                // ập nhật vào Firestore Document tương ứng
                val userUpdates = mapOf(
                    "displayName" to newName,
                    "image" to (imageUrl ?: "")
                )

                db.collection("users").document(user.uid)
                    .update(userUpdates)
                    .addOnSuccessListener {
                        Toast.makeText(context, "Cập nhật hồ sơ thành công!", Toast.LENGTH_SHORT).show()
                        (parentFragment as? AccountMainEditFragment)?.closeFragment()
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(context, "Lỗi cập nhật CSDL: ${e.message}", Toast.LENGTH_SHORT).show()
                        resetSaveButton()
                    }
            } else {
                Toast.makeText(context, "Lỗi Auth: ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                resetSaveButton()
            }
        }
    }

    private fun resetSaveButton() {
        binding.btnSaveChange.isEnabled = true
        binding.btnSaveChange.text = "Lưu thay đổi"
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
         * @return A new instance of fragment AccountEditFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            AccountEditFragment().apply {
                arguments = Bundle().apply {

                }
            }
    }
}