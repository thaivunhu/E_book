package com.example.e_books.model

import com.google.firebase.Timestamp

data class Users(
    var email: String = "",
    var displayName: String = "",
    var premium: Boolean = false,
    var expiryDate: Timestamp? = null,
    var favoriteBookIds: List<String> = emptyList(),
    var image: String = "",
    var sessionId: String = "",   // Lưu mã của duy nhất 1 thiết bị đang dùng
    var pendingOtp: String = ""
    )
