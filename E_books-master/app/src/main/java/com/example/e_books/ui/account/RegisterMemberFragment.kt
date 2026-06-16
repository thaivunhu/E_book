package com.example.e_books.ui.account

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.bumptech.glide.Glide
import com.example.ebooks.databinding.FragmentRegisterMemberBinding
import com.example.ebooks.databinding.QrPayDialogBinding
import com.example.e_books.model.SubscriptionPackage
import com.example.e_books.viewmodel.SharedViewModel
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import java.util.Date
import kotlin.getValue
import androidx.core.net.toUri
import com.example.ebooks.BuildConfig


class RegisterMemberFragment : Fragment() {
   private var _binding: FragmentRegisterMemberBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedViewModel by activityViewModels()

    private lateinit var packageAdapter: SubscriptionPackageAdapter
    private val myBankName = BuildConfig.MY_BANK_NAME
    private val myAccountNumber= BuildConfig.MY_ACCOUNT_NUMBER

    private var paymentDialog: AlertDialog? = null

    private var selectedPackage: SubscriptionPackage? = null

    private var isTransactionSaved = false
    private var oldExpiryDate: Date? = null

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentRegisterMemberBinding.inflate(inflater, container, false)
        return binding.root
    }

    @SuppressLint("SetTextI18n")
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }
        binding.rvSubscriptionPackage.layoutManager = LinearLayoutManager(requireContext())
        loadPackagesFromFirebase()

        sharedViewModel.isLoadingUser.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) {
                binding.pbLoadingUser.visibility = View.VISIBLE
            } else {
                binding.pbLoadingUser.visibility = View.GONE
            }
        }

        sharedViewModel.currentUserData.observe(viewLifecycleOwner) { user ->
//            if (user != null) {
//                val now = Date()
//                val isPremiumActive = user.premium && user.expiryDate != null && user.expiryDate!!.toDate().after(now)
//
//                if (isPremiumActive) {
//                    if (paymentDialog?.isShowing == true) {
//                        handlePaymentSuccess()
//                    }
//                }
//            }
            if (user != null) {
                // Lưu lại ngày hết hạn cũ ngay khi load lần đầu và chưa có Dialog nào hiện lên
                if (paymentDialog?.isShowing != true) {
                    oldExpiryDate = user.expiryDate?.toDate()
                }

                // Logic kiểm tra khi đang mở form thanh toán
                if (paymentDialog?.isShowing == true) {
                    val newExpiryDate = user.expiryDate?.toDate()

                    // Nếu ngày hết hạn mới tồn tại VÀ nó diễn ra SAU ngày hết hạn cũ (hoặc tài khoản Free lần đầu có ngày hết hạn)
                    val hasExpiryDateIncreased = newExpiryDate != null && (oldExpiryDate == null || newExpiryDate.after(oldExpiryDate))

                    if (user.premium && hasExpiryDateIncreased) {
                        handlePaymentSuccess()
                    }
                }
            }
            if(user != null && user.premium){
                binding.txtTitle.text = "Gia hạn hội viên"
            } else{
                binding.txtTitle.text = "Đăng ký hội viên"
            }
        }

    }

    override fun onResume() {
        super.onResume()
        sharedViewModel.listenToCurrentUserData()
    }


    private fun loadPackagesFromFirebase() {
        val db = FirebaseFirestore.getInstance()

        db.collection("packages")
            .orderBy("priceValue", Query.Direction.ASCENDING)
            .get().addOnSuccessListener { result ->
                // Nếu _binding null, dừng việc update UI lại
                if (_binding == null) return@addOnSuccessListener

                val packages = ArrayList<SubscriptionPackage>()
                for (document in result) {
                    val pkg = document.toObject(SubscriptionPackage::class.java)
                    pkg.id = document.id
                    packages.add(pkg)
                }
                packageAdapter = SubscriptionPackageAdapter(packages) { pkg ->
                    showPaymentDialog(pkg)
                }
                binding.rvSubscriptionPackage.adapter = packageAdapter
        }.addOnFailureListener {
            Toast.makeText(context, "Không thể tải bảng giá", Toast.LENGTH_SHORT).show()
        }
    }

    private fun downloadQRCode(qrUrl: String, pkgId: String) {
        try {
            val request = DownloadManager.Request(qrUrl.toUri())
                .setTitle("QR_Ebooks_$pkgId.jpg")
                .setDescription("Đang tải mã QR thanh toán...")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(true)
                .setDestinationInExternalPublicDir(
                    android.os.Environment.DIRECTORY_DOWNLOADS,
                    "QR_Ebooks_$pkgId.jpg"
                )

            val downloadManager = requireContext().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            downloadManager.enqueue(request)

            Toast.makeText(context, "Đang tải ảnh QR về máy", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Lỗi tải ảnh: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    @SuppressLint("SetTextI18n")
    private fun showPaymentDialog(pkg: SubscriptionPackage) {

        selectedPackage = pkg
        val uid = FirebaseAuth.getInstance().currentUser?.uid

        val content = "VIP $uid ${pkg.id}"

        // Tạo link VietQR API
        val qrUrl = "https://qr.sepay.vn/img?" +
                "acc=${myAccountNumber}" +
                "&bank=$myBankName" +
                "&amount=${pkg.priceValue}" +
                "&des=${Uri.encode(content)}"

        val qrPayDialogBinding = QrPayDialogBinding.inflate(layoutInflater)
        paymentDialog = AlertDialog.Builder(requireContext())
                    .setView(qrPayDialogBinding.root)
                    .create()


        qrPayDialogBinding.btnClose.setOnClickListener {
            paymentDialog?.dismiss()
        }
        qrPayDialogBinding.btnDownload.setOnClickListener {
            downloadQRCode(qrUrl, pkg.id)
        }
        qrPayDialogBinding.txtPrice.text = "%,d".format(pkg.priceValue) + " VND"
        Glide.with(qrPayDialogBinding.imgQR.context).load(qrUrl).into(qrPayDialogBinding.imgQR)

        paymentDialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        paymentDialog?.show()
    }

    private fun handlePaymentSuccess() {
        if (isTransactionSaved) return // Nếu đã chạy rồi thì bỏ qua
        isTransactionSaved = true

        paymentDialog?.dismiss()

        // Hàm lưu giao dịch thanh toán vào Firestore
        selectedPackage?.let { pkg ->
            sharedViewModel.saveTransactionRecord(
                amount = pkg.priceValue.toDouble(),
                packageName = pkg.title
            )
        }

        val isRenewing = binding.txtTitle.text.toString().contains("Gia hạn")
        val successMessage = if (isRenewing) {
            "Gia hạn hội viên thành công!"
        } else {
            "Đăng ký hội viên thành công!"
        }

        Toast.makeText(requireContext(), successMessage, Toast.LENGTH_SHORT).show()
        sharedViewModel.listenToCurrentUserData()
        requireActivity().supportFragmentManager.popBackStack()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}