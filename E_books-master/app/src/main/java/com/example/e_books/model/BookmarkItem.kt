package com.example.e_books.model

class BookmarkItem(
    var id : String = "",
    val bookId: String = "",
    val title: String = "",
    val location: String = "",
    val epub: Boolean = true,
    val timestamp: Long = System.currentTimeMillis()
) {
}