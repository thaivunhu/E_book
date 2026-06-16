package com.example.e_books.model

data class HighlightItem(
    var id: String = "",
    val bookId: String = "",
    val chapterTitle: String = "",
    val location: String = "",
    val content: String = "",
    var color: String = "#FFF066",
    val timestamp: Long = System.currentTimeMillis()
)
