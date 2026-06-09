package com.example.e_books.model

data class SubscriptionPackage(
    var id: String = "",
    var title: String = "",
    var priceText: String = "",
    var priceValue: Int = 0,
    var durationDays: Int = 0
)
