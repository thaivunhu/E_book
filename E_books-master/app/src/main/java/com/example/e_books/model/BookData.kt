package com.example.e_books.model

data class BookData(
    val idBook: String = "",
    val image: String = "",
    val idCategory: String = "",
    val title: String ="",
    val author: String = "",
    val url: String ="",
    val epubUrl: String = "",
    val introduce: String = "",
    var nameCategory: String = "",
    var readCount: Int = 0
)

