package com.example.e_books.helper

import com.example.e_books.model.BookData

object BookSortHelper {

    fun sortNewestById(books: List<BookData>): List<BookData> {
        return books.sortedByDescending { book ->
            // Dùng Regex xóa mọi ký tự không phải là số, sau đó chuyển sang Int
            val numberString = book.idBook.replace(Regex("[^0-9]"), "")
            numberString.toIntOrNull() ?: 0 // Giá trị mặc định nếu chuyển đổi không thành công
        }
    }

    fun sortTrendingByReadCount(books: List<BookData>): List<BookData> {
        return books.sortedByDescending { it.readCount }
    }

    fun sortHintByFrequentCategories(allBooks: List<BookData>, recentBooks: List<BookData>): List<BookData> {
        if (recentBooks.isEmpty()) {
            return allBooks.shuffled() // Nếu chưa đọc sách nào, hiển thị ngẫu nhiên
        }

        // Đếm số lần xuất hiện của từng idCategory trong lịch sử đọc
        val categoryScores = recentBooks.groupingBy { it.idCategory }.eachCount()

        // Sắp xếp toàn bộ sách dựa trên điểm số của thể loại đó
        // (Sách có thể loại được đọc nhiều nhất sẽ lên đầu)
        val sortedList = allBooks.sortedByDescending { book ->
            categoryScores[book.idCategory] ?: 0
        }

        //Loại bỏ những cuốn đã đọc khỏi danh sách gợi ý
        val recentIds = recentBooks.map { it.idBook }
        return sortedList.filterNot { recentIds.contains(it.idBook) }
    }


}