package com.example.e_books.viewmodel


import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Environment
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.example.e_books.model.BookData
import com.example.e_books.model.CategoryData
import com.example.e_books.model.TocItem
import com.google.common.reflect.TypeToken
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.gson.Gson
import java.io.File
import androidx.core.content.edit
import com.example.e_books.model.BookmarkItem
import com.example.e_books.model.HighlightItem
import com.example.e_books.model.Users
import kotlin.collections.arrayListOf

class SharedViewModel(application: Application): AndroidViewModel(application) {
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    // Biến chứa danh sách sách (dùng MutableLiveData để có thể thay đổi dữ liệu bên trong)
    private val _bookList = MutableLiveData<ArrayList<BookData>>()
    // Biến LiveData chỉ đọc để Fragment quan sát (bảo vệ dữ liệu không bị sửa bậy)
    val bookList: LiveData<ArrayList<BookData>> get() = _bookList
    private val _recentBooks = MutableLiveData<ArrayList<BookData>>(arrayListOf())
    val recentBooks: LiveData<ArrayList<BookData>> get() = _recentBooks
    private val _favoriteBooks = MutableLiveData<ArrayList<BookData>>()
    val favoriteBooks: LiveData<ArrayList<BookData>> get() = _favoriteBooks

    private var favoriteIds = mutableListOf<String>()

    private val _downloadedBooks = MutableLiveData<ArrayList<BookData>>(arrayListOf())
    val downloadedBooks: LiveData<ArrayList<BookData>> get() = _downloadedBooks

//
    private val prefs = application.getSharedPreferences("EBookPrefs", Context.MODE_PRIVATE)
    private val gson = Gson()

    private val _searchHistory = MutableLiveData<ArrayList<String>>(arrayListOf())
    val searchHistory: LiveData<ArrayList<String>> get() = _searchHistory


    private var favoriteListenerRegistration: com.google.firebase.firestore.ListenerRegistration? = null
    private val _selectedBook = MutableLiveData<BookData>()
    val selectedBook: LiveData<BookData> get() = _selectedBook

    // Biến lưu danh sách mục lục
    private val _tocList = MutableLiveData<List<TocItem>>()
    val tocList: LiveData<List<TocItem>> get() = _tocList

//    biên lưu vị trí đọc
    private val progressPrefs = application.getSharedPreferences("BookProgress", Context.MODE_PRIVATE)

//    Biến lưu bookmark
    private val _bookmarkList = MutableLiveData<List<BookmarkItem>>()
    val bookmarkList: LiveData<List<BookmarkItem>> get() = _bookmarkList

    // LiveData phục vụ cho tab hoặc màn hình hiển thị theo thể loại
    private val _booksByCategory = MutableLiveData<ArrayList<BookData>>()
    val booksByCategory: LiveData<ArrayList<BookData>> get() = _booksByCategory

    private val _categoryList = MutableLiveData<ArrayList<CategoryData>>()
    val categoryList: LiveData<ArrayList<CategoryData>> get() = _categoryList

    // Biến xử lý sự kiện nhảy đến trang/chương
    private val _jumpToEvent = MutableLiveData<TocItem?>()
    val jumpToEvent: LiveData<TocItem?> get() = _jumpToEvent

    private val _currentUserData = MutableLiveData<Users?>()
    val currentUserData: LiveData<Users?> get() = _currentUserData
    private var userListenerRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    private var bookmarkListenerRegistration: com.google.firebase.firestore.ListenerRegistration? = null

    // Thêm LiveData quản lý trạng thái loading trạng thái tài khoản
    private val _isLoadingUser = MutableLiveData<Boolean>()
    val isLoadingUser: LiveData<Boolean> get() = _isLoadingUser

    private val _highlightList = MutableLiveData<ArrayList<HighlightItem>>(arrayListOf())
    val highlightList: LiveData<ArrayList<HighlightItem>> get() = _highlightList

    init {
        auth.addAuthStateListener { firebaseAuth ->
            if (firebaseAuth.currentUser != null) {
                // Khi có người đăng nhập: Tải thông tin user
                listenToCurrentUserData()

                // Tải lại sách yêu thích của tài khoản mới (nếu danh sách gốc đã được tải)
                if (_bookList.value != null && _bookList.value!!.isNotEmpty()) {
                    fetchFavoriteIds()
                }
                loadDownloadedBooksFromLocal()
                loadRecentBooksFromLocal()
                loadSearchHistory()
            } else {
                // Khi đăng xuất: Xóa toàn bộ dữ liệu tạm thời
                clearUserData()
//                loadRecentBooksFromLocal()
                loadDownloadedBooksFromLocal()
                loadSearchHistory()
            }
        }
    }

    // Hàm lắng nghe sự thay đổi của User trên CSDL
    fun listenToCurrentUserData() {
        val uid = auth.currentUser?.uid?: return
        _isLoadingUser.value = true

        userListenerRegistration?.remove()
        userListenerRegistration = db.collection("users").document(uid)
            .addSnapshotListener { snapshot, e ->

                _isLoadingUser.value = false
                if (e != null) {
                    Log.w("SharedViewModel", "Lỗi tải User", e)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    val user = snapshot.toObject(Users::class.java)
                    _currentUserData.value = user
                } else {
                    _currentUserData.value = null
                    auth.signOut()
                }
            }
    }
    // Hàm lấy userId
    private fun getUserId(): String {
        return auth.currentUser?.uid ?: "GUEST"
    }

    // Gọi hàm này khi đăng xuất
    fun clearUserData() {
        _currentUserData.value = null
        userListenerRegistration?.remove()

        favoriteIds.clear()
        _favoriteBooks.value = arrayListOf()
        favoriteListenerRegistration?.remove()

        _recentBooks.value = arrayListOf()
        _downloadedBooks.value = arrayListOf()
        _searchHistory.value = arrayListOf()
        bookmarkListenerRegistration?.remove()
    }

    fun getSimilarBooks(currentBook: BookData): List<BookData> {
        val allBooks = _bookList.value ?: return emptyList()
        return allBooks.filter {
            it.idCategory == currentBook.idCategory && it.idBook != currentBook.idBook
        }
    }
    /**
     * Lọc sách theo mã thể loại và cập nhật vào LiveData (dùng cho tab Thể loại)
     */
    fun loadBooksByCategory(categoryId: String) {
        val allBooks = _bookList.value ?: return
        val filteredList = allBooks.filter { it.idCategory == categoryId }
        _booksByCategory.value = ArrayList(filteredList)
    }

    // LƯU CỠ CHỮ EPUB (Mặc định là 1.0f tương đương 100%)
    fun saveEpubFontSize(size: Float) {
        progressPrefs.edit { putFloat("epub_font_size", size) }
    }

    fun getEpubFontSize(): Float {
        return progressPrefs.getFloat("epub_font_size", 1.0f)
    }


    // Lưu vị trí EPUB dưới dạng JSON String
    fun saveEpubProgress(bookId: String, locatorJson: String) {
        progressPrefs.edit { putString("epub_v2_$bookId", locatorJson) }
    }

    // Lấy vị trí đã lưu
    fun getEpubProgress(bookId: String): String? {
        return progressPrefs.getString("epub_v2_$bookId", null)
    }

    fun selectBook(book: BookData) {
        _selectedBook.value = book
    }

//  Hàm đếm lượt đọc
    fun incrementReadCount(bookId: String) {
        // Hàm FieldValue.increment(1) của Firebase giúp tăng giá trị an toàn mà không cần đọc dữ liệu về trước
        db.collection("book").document(bookId)
            .update("readCount", FieldValue.increment(1))
            .addOnFailureListener { e ->
                Log.e("SharedViewModel", "Lỗi tăng lượt đọc", e)
            }
    }

    // Hàm tải danh sách Highlight của 1 cuốn sách
    fun loadHighlightsForBook(bookId: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).collection("highlights")
            .whereEqualTo("bookId", bookId)
            .addSnapshotListener { snapshot, e ->
                if (e != null || snapshot == null) return@addSnapshotListener

                val list = ArrayList<HighlightItem>()
                for (doc in snapshot.documents) {
                    val item = doc.toObject(HighlightItem::class.java)
                    if (item != null) {
                        item.id = doc.id
                        list.add(item)
                    }
                }
                // Sắp xếp theo thời gian bôi đen (mới nhất lên đầu)
                list.sortByDescending { it.timestamp }
                _highlightList.value = list
            }
    }

    // Thêm Highlight mới lên Firestore
    fun addHighlight(item: HighlightItem) {
        val uid = auth.currentUser?.uid ?: return
        val docRef = db.collection("users").document(uid).collection("highlights").document()
        item.id = docRef.id // Gán ID ngẫu nhiên của Firestore cho Item
        docRef.set(item)
    }

    // Xóa Highlight
    fun deleteHighlight(highlightId: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid).collection("highlights").document(highlightId).delete()
    }

    // Cập nhật màu của Highlight
    fun updateHighlightColor(highlightId: String, newColor: String) {
        val uid = auth.currentUser?.uid ?: return
        db.collection("users").document(uid)
            .collection("highlights").document(highlightId)
            .update("color", newColor)
            .addOnFailureListener { Log.e("SharedViewModel", "Lỗi đổi màu", it) }
    }

    // Hàm load dấu trang của MỘT cuốn sách cụ thể
    fun loadBookmarksForBook(bookId: String) {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _bookmarkList.value = arrayListOf()
            return
        }

        // Xóa listener cũ (nếu đang nghe sách khác) trước khi nghe sách mới
        bookmarkListenerRegistration?.remove()

        // Truy vấn vào sub-collection "bookmarks" của user hiện tại
        bookmarkListenerRegistration = db.collection("users").document(uid)
            .collection("bookmarks")
            .whereEqualTo("bookId", bookId)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.w("SharedViewModel", "Lỗi tải dấu trang từ Firebase", e)
                    return@addSnapshotListener
                }

                if (snapshot != null) {
                    val list = ArrayList<BookmarkItem>()
                    for (doc in snapshot.documents) {
                        val item = doc.toObject(BookmarkItem::class.java)
                        if (item != null) {
                            item.id = doc.id // Lấy ID của Document lưu vào object
                            list.add(item)
                        }
                    }
                    // Sắp xếp dấu trang mới nhất lên đầu và đẩy vào LiveData
                    _bookmarkList.value = list.sortedByDescending { it.timestamp }
                }
            }
    }

    // Kiểm tra xem vị trí hiện tại đã được đánh dấu chưa
    fun isBookmarked(bookId: String, location: String): Boolean {
        val currentList = _bookmarkList.value ?: return false
        return currentList.any { it.location == location }
    }

    // Bật/tắt đánh dấu trang
    fun toggleBookmark(item: BookmarkItem) {
        val uid = auth.currentUser?.uid ?: return
        val bookmarkRef = db.collection("users").document(uid).collection("bookmarks")

        val currentList = _bookmarkList.value ?: arrayListOf()
        val existingItem = currentList.find { it.location == item.location }

        if (existingItem != null) {
            // TRƯỜNG HỢP: Đã có dấu trang -> XÓA khỏi Firebase
            if (existingItem.id.isNotEmpty()) {
                bookmarkRef.document(existingItem.id).delete()
                    .addOnFailureListener { e -> Log.e("SharedViewModel", "Lỗi xóa dấu trang", e) }
            } else {
                // Backup phòng hờ nếu id bị rỗng
                bookmarkRef.whereEqualTo("bookId", item.bookId)
                    .whereEqualTo("location", item.location)
                    .get()
                    .addOnSuccessListener { snapshot ->
                        for (doc in snapshot.documents) {
                            doc.reference.delete()
                        }
                    }
            }
        } else {
            // TRƯỜNG HỢP: Chưa có dấu trang -> THÊM VÀO Firebase
            val newDocRef = bookmarkRef.document() // Firestore tự động sinh ID ngẫu nhiên
            item.id = newDocRef.id // Gắn ID đó ngược lại vào object

            newDocRef.set(item)
                .addOnFailureListener { e -> Log.e("SharedViewModel", "Lỗi thêm dấu trang", e) }
        }
    }

//    Các hàm xử lý sự kiện nhảy đến trang/chương
    fun setTocList(list: List<TocItem>) {
        _tocList.value = list
    }

    fun jumpTo(item: TocItem) {
        _jumpToEvent.value = item
    }

    fun clearJumpEvent() {
        _jumpToEvent.value = null
    }


//    Các hàm xử lý sự kiện tìm kiếm
    private fun loadSearchHistory() {
        val key = "SEARCH_HISTORY_${getUserId()}"
        val json = prefs.getString(key, null)
        if (json != null) {
            val type = object : TypeToken<ArrayList<String>>() {}.type
            _searchHistory.value = gson.fromJson(json, type)
        } else {
            _searchHistory.value = arrayListOf()
        }
    }

    fun addSearchHistory(query: String) {
        if (query.isBlank()) return

        val currentList = _searchHistory.value ?: arrayListOf()
        currentList.remove(query)
        currentList.add(0, query)

        if (currentList.size > 10){
            currentList.removeAt(currentList.size-1)
        }
        _searchHistory.value = currentList
        val key = "SEARCH_HISTORY_${getUserId()}"
        prefs.edit { putString(key, gson.toJson(currentList)) }
    }

    fun deleteHistoryItem(query: String) {
        val currentList = _searchHistory.value ?: arrayListOf()
        currentList.remove(query)
        _searchHistory.value = currentList
        val key = "SEARCH_HISTORY_${getUserId()}"
        prefs.edit { putString(key, gson.toJson(currentList)) }
    }

    fun clearHistory() {
        _searchHistory.value = arrayListOf()
        val key = "SEARCH_HISTORY_${getUserId()}"
        prefs.edit { remove(key) }
    }

    // Hàm public để bên ngoài gọi tải dữ liệu
    fun loadDataFromFirebase() {
        // Nếu đã có dữ liệu rồi thì không tải lại nữa (tránh tốn mạng khi chuyển qua lại giữa các tab)
        if (_bookList.value != null && _bookList.value!!.isNotEmpty()) {
            return
        }
        fetchCategories()
    }

    private fun fetchCategories() {
        db.collection("category").get()
            .addOnSuccessListener { result ->
                val categories = ArrayList<CategoryData>()
                for (document in result) {
                    categories.add(document.toObject(CategoryData::class.java))
                }
                // Cập nhật LiveData cho CategoryFragment
                _categoryList.value = categories

                // Tải xong danh mục thì tải sách
                fetchBooks(categories)
            }
            .addOnFailureListener { e ->
                Log.e("SharedViewModel", "Lỗi tải danh mục", e)
            }
    }

    private fun fetchBooks(categories: ArrayList<CategoryData>) {
        db.collection("book").get()
            .addOnSuccessListener { result ->
                val books = ArrayList<BookData>()
                val categoryMap = categories.associateBy({ it.idCategory }, { it.category })

                for (document in result) {
                    val book = document.toObject(BookData::class.java)
                    // Đảm bảo idBook có dữ liệu (lấy document.id nếu field idBook trên Firebase bị trống)
                    val bookWithId = if (book.idBook.isEmpty()) book.copy(idBook = document.id) else book

                    bookWithId.nameCategory = categoryMap[bookWithId.idCategory] ?: "Khác"
                    books.add(bookWithId)
                }

                // CẬP NHẬT DỮ LIỆU LÊN LIVEDATA
                // Khi dòng này chạy, tất cả các Fragment đang lắng nghe sẽ tự động được update
                _bookList.value = books
                // Sau khi tải xong danh sách sách, gọi hàm tải sách yêu thích
                fetchFavoriteIds()
            }
            .addOnFailureListener { e ->
                Log.e("SharedViewModel", "Lỗi tải sách", e)
            }
    }

//
    private fun loadRecentBooksFromLocal() {
        val key = "RECENT_BOOKS_${getUserId()}"
        val json = prefs.getString(key, null)
        if (json != null) {
            val type = object : TypeToken<ArrayList<BookData>>() {}.type
            val savedBooks: ArrayList<BookData> = gson.fromJson(json, type)
            _recentBooks.value = savedBooks
        } else{
            _recentBooks.value = arrayListOf()
        }
    }

    //  Hàm thêm sách vào danh sách Đã đọc
    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun addRecentBook(book: BookData) {
        val currentList = _recentBooks.value ?: arrayListOf()

        // Nếu sách đã có trong danh sách rồi -> Xóa nó đi để tí nữa đẩy nó lên đầu tiên
        currentList.removeIf { it.idBook == book.idBook }

        // Thêm sách vào VỊ TRÍ ĐẦU TIÊN (index = 0) của mảng
        currentList.add(0, book)

        // Xóa bớt nếu danh sách quá dài (Ví dụ: Chỉ lưu 10 cuốn gần nhất để nhẹ máy)
        if (currentList.size > 10) {
            currentList.removeLast()
        }

        // Cập nhật giao diện và lưu xuống máy
        _recentBooks.value = currentList
        val key = "RECENT_BOOKS_${getUserId()}"
        prefs.edit { putString(key, gson.toJson(currentList)) }
    }


    // Tải mảng ID sách yêu thích từ Firestore của User hiện tại
    private fun fetchFavoriteIds() {
        val uid = auth.currentUser?.uid ?: return

        favoriteListenerRegistration?.remove()

        // addSnapshotListener giúp tự động update UI nếu người dùng bấm thích sách ở thiết bị khác
        db.collection("users").document(uid)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.w("SharedViewModel", "Lỗi tải danh sách yêu thích", e)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val ids = snapshot.get("favoriteBookIds") as? List<String> ?: emptyList()
                    favoriteIds.clear()
                    favoriteIds.addAll(ids)
                } else {
                    favoriteIds.clear()
                }

                updateFavoriteBooksList()
            }
    }

    // Bổ sung hàm override onCleared() để dọn dẹp khi ViewModel bị hủy
    override fun onCleared() {
        super.onCleared()
        favoriteListenerRegistration?.remove()
    }

    // Lọc ra các BookData trùng khớp với danh sách ID yêu thích
    private fun updateFavoriteBooksList() {
        val allBooks = _bookList.value ?: return
        val favBooks = allBooks.filter { favoriteIds.contains(it.idBook) }
        _favoriteBooks.value = ArrayList(favBooks)
    }

    fun isFavorite(book: BookData): Boolean {
        return favoriteIds.contains(book.idBook)
    }

    fun toggleFavorite(book: BookData) {
        val uid = auth.currentUser?.uid ?: return
        val userRef = db.collection("users").document(uid)
        val isAlreadyFav = isFavorite(book)

        // 1. Cập nhật UI và mảng nội bộ ngay lập tức (Optimistic Update) để app phản hồi mượt mà
        if (isAlreadyFav) {
            favoriteIds.remove(book.idBook)
        } else {
            favoriteIds.add(book.idBook)
        }
        updateFavoriteBooksList()

        // 2. Gửi request cập nhật lên Firestore
        val updateData = hashMapOf(
            "favoriteBookIds" to if (isAlreadyFav) {
                FieldValue.arrayRemove(book.idBook)
            } else {
                FieldValue.arrayUnion(book.idBook)
            }
        )

        // Dùng SetOptions.merge() để đảm bảo Document được tự động tạo mới nếu User này mới tạo tài khoản
        userRef.set(updateData, SetOptions.merge())
            .addOnFailureListener { e ->
                Log.e("SharedViewModel", "Lỗi cập nhật Firestore", e)
            }
    }

//    Ham xu ly sach tai xuong
    private fun loadDownloadedBooksFromLocal() {
        val key = "DOWNLOAD_BOOKS_${getUserId()}"
        val json = prefs.getString(key, null)
        if (json != null) {
            val type = object : TypeToken<ArrayList<BookData>>() {}.type
            val savedBooks: ArrayList<BookData> = gson.fromJson(json, type)
            _downloadedBooks.value = savedBooks
        } else{
            _downloadedBooks.value = arrayListOf()
        }
    }

    fun isDownloaded(book: BookData): Boolean {
        // Nên so sánh bằng idBook để chính xác nhất
        return _downloadedBooks.value?.any { it.idBook == book.idBook } == true
    }

    fun addDownloadedBook(book: BookData) {
        val currentList = _downloadedBooks.value ?: arrayListOf()
        if (!isDownloaded(book)) {
            currentList.add(book)
            _downloadedBooks.value = currentList
            // Lưu mảng mới nhất xuống thiết bị
            val key = "DOWNLOAD_BOOKS_${getUserId()}"
            prefs.edit { putString(key, gson.toJson(currentList)) }
        }
    }

    fun deleteDownloadedBook(book: BookData) {
        val currentList = _downloadedBooks.value ?: arrayListOf()

        // 1. Xóa khỏi danh sách trong LiveData
        val iterator = currentList.iterator()
        while (iterator.hasNext()) {
            if (iterator.next().idBook == book.idBook) {
                iterator.remove()
                break
            }
        }
        _downloadedBooks.value = currentList

        // 2. Cập nhật lại SharedPreferences
        val key = "DOWNLOAD_BOOKS_${getUserId()}"
        prefs.edit { putString(key, gson.toJson(currentList)) }

        // 3. Xóa file vật lý trong thư mục Private của app
        val fileExtension = if (book.epubUrl.isNotEmpty()) "epub" else "pdf"
        val file = File(
            getApplication<Application>().getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            "${book.title}.$fileExtension"
        )
        if (file.exists()) {
            file.delete()
        }
    }

    fun saveTransactionRecord(amount: Double, packageName: String) {
        val transaction = hashMapOf(
            "uid" to (auth.currentUser?.uid ?: "unknown"),
            "amount" to amount,
            "packageName" to packageName,
            "createdAt" to FieldValue.serverTimestamp() // BẮT BUỘC dùng serverTimestamp để Admin Panel nhóm đúng tháng
        )

        db.collection("transactions").add(transaction)
            .addOnSuccessListener {
                Log.d("Payment", "Đã lưu lịch sử giao dịch để Admin thống kê")
            }
    }
}