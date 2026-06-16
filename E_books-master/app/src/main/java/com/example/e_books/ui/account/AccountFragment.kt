package com.example.e_books.ui.account

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.ebooks.R
import com.example.ebooks.databinding.DialogLogoutBinding
import com.example.ebooks.databinding.FragmentAccountBinding
import com.example.e_books.viewmodel.SharedViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date
import java.util.Locale.getDefault
import kotlin.jvm.Throws
import androidx.core.content.edit


class AccountFragment : Fragment() {
    private var _binding: FragmentAccountBinding? = null
    private val binding get() = _binding!!

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()

    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onResume() {
        super.onResume()
        updateUI()
        sharedViewModel.listenToCurrentUserData()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        setOnClick()

        sharedViewModel.listenToCurrentUserData()
        binding.swipeRefreshLayout.setOnRefreshListener {
            // Gọi lại các hàm cập nhật dữ liệu
            updateUI()
            sharedViewModel.listenToCurrentUserData()

            // Tắt hiệu ứng loading (vòng xoay)
            binding.swipeRefreshLayout.isRefreshing = false
        }
        // LẮNG NGHE DỮ LIỆU TỪ VIEWMODEL
        sharedViewModel.currentUserData.observe(viewLifecycleOwner) { user ->
            if (user != null) {

                // đăng xuất thiết bị cũ
                val sharedPref = requireContext().getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
                val localSessionId = sharedPref.getString("SESSION_ID", "")

                // Nếu có ID cục bộ nhưng ID trên Firestore đã bị máy mới ghi đè
                if (localSessionId?.isNotEmpty() == true && user.sessionId.isNotEmpty() && localSessionId != user.sessionId) {

                    // 1. Xóa dữ liệu cục bộ và ép đăng xuất
                    sharedPref.edit { remove("SESSION_ID") }
                    auth.signOut()
                    sharedViewModel.clearUserData()
                    updateUI()

                    // 2. Hiện thông báo cho người dùng biết
                    AlertDialog.Builder(requireContext())
                        .setTitle("Cảnh báo bảo mật")
                        .setMessage("Tài khoản của bạn vừa được đăng nhập trên một thiết bị khác. Thiết bị này đã bị đăng xuất.")
                        .setPositiveButton("Đóng") { dialog, _ -> dialog.dismiss() }
                        .setCancelable(false)
                        .show()

                    return@observe // Dừng thực thi các lệnh phía dưới
                }
                // Đã có dữ liệu từ Firestore
                binding.accountBeforeLogin.visibility = View.GONE
                binding.accountAfterLogin.visibility = View.VISIBLE

                binding.txtNameAccount.text = user.displayName

                // Kiểm tra gói hội viên
                val now = Date()
                val isPremiumActive =
                    user.premium && user.expiryDate != null && user.expiryDate!!.toDate().after(now)

                if (isPremiumActive) {
                    binding.txtStatus.text = "Hội viên Premium"
                    binding.txtStatus.setTextColor(resources.getColor(R.color.yellow1, null)) // Màu vàng
                    binding.tagIsMember.visibility = View.VISIBLE
                    binding.tagIsNotMember.visibility = View.GONE

                    binding.txtExpiryDate.visibility = View.VISIBLE

                    val sdf = SimpleDateFormat("dd/MM/yyyy", getDefault())
                    binding.txtExpiryDate.text = "Ngày hết hạn: ${sdf.format(user.expiryDate!!.toDate())}"

                    // Ẩn bảng khuyến cáo nâng cấp đi
                    binding.cardRegisterMember.visibility = View.GONE
                    binding.btnRegisterMember.text = "Gia hạn hội viên"
                } else {
                    binding.txtStatus.text = "Miễn phí"
                    binding.txtStatus.setTextColor(resources.getColor(R.color.dark_grey, null))
                    binding.tagIsMember.visibility = View.GONE
                    binding.tagIsNotMember.visibility = View.VISIBLE
                    binding.txtExpiryDate.visibility = View.GONE

                    // Hiện bảng yêu cầu nâng cấp
                    binding.cardRegisterMember.visibility = View.VISIBLE
                    binding.btnRegisterMember.text = "Đăng ký hội viên"
                }

            } else if (auth.currentUser == null) {
                // Chưa đăng nhập
                binding.accountBeforeLogin.visibility = View.VISIBLE
                binding.accountAfterLogin.visibility = View.GONE
            }
        }
    }

    fun setOnClick(){
        binding.btnLoginRegister.setOnClickListener {
            val fragmentAccountMain = AccountMainFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, fragmentAccountMain)
                .addToBackStack(null)
                .commit()
        }
        binding.btnLogout.setOnClickListener {
            showDialogLogout()
        }
        binding.btnEditAccount.setOnClickListener {
            val fragmentMainEdit = AccountMainEditFragment()
            requireActivity().supportFragmentManager.beginTransaction()
                .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                .replace(R.id.main, fragmentMainEdit)
                .addToBackStack(null)
                .commit()
        }
        binding.btnRegisterMember.setOnClickListener {
            val currentUser = auth.currentUser
            if (currentUser != null){
                val fragmentRegisterMember = RegisterMemberFragment()
                requireActivity().supportFragmentManager.beginTransaction()
                    .setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
                    .replace(R.id.main, fragmentRegisterMember)
                    .addToBackStack(null)
                    .commit()
            } else{
                Toast.makeText(context, "Vui lòng đăng nhập để sử dụng tính năng này", Toast.LENGTH_SHORT).show()
            }
        }

    }

    private fun updateUI() {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            Glide.with(this).load(currentUser.photoUrl).placeholder(R.drawable.logo).into(binding.imgAccountUser)

        }
    }

    private fun showDialogLogout() {
        val dialogLogoutBinding = DialogLogoutBinding.inflate(layoutInflater)
        val dialog = AlertDialog.Builder(requireContext())
            .setView(dialogLogoutBinding.root)
            .create()
        dialogLogoutBinding.btnYes.setOnClickListener {
            dialog.dismiss()
            val currentUser = auth.currentUser
            if (currentUser != null) {
                val db = FirebaseFirestore.getInstance()
                val userRef = db.collection("users").document(currentUser.uid)

                // xóa sessionId trên Firestore để trả tài khoản về trạng thái "tự do"
                userRef.update("sessionId", "").addOnSuccessListener {

                    // Sau khi cập nhật mạng xong, mới tiến hành xóa dữ liệu cục bộ
                    val sharedPref = requireContext().getSharedPreferences("AppPrefs", Context.MODE_PRIVATE)
                    sharedPref.edit { remove("SESSION_ID") }

                    // Đăng xuất Firebase và cập nhật giao diện
                    auth.signOut()
                    sharedViewModel.clearUserData()
                    updateUI()
                }.addOnFailureListener { e ->
                    Toast.makeText(context, "Lỗi khi đăng xuất: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
        dialogLogoutBinding.btnNo.setOnClickListener {
            dialog.dismiss()
        }
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
    }

}