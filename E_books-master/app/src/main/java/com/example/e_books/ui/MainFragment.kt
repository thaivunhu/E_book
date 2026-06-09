package com.example.e_books.ui

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentMainBinding
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


class MainFragment : Fragment() {

    private var _binding: FragmentMainBinding? = null
    private val binding get() = _binding!!

    private var doubleBackToExitPressedOnce = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentMainBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        replaceView()
        // Đăng ký sự kiện lắng nghe nút Back/Vuốt điều hướng
        requireActivity().onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (doubleBackToExitPressedOnce) {
                    // Nếu đã nhấn 1 lần rồi, nhấn lần nữa sẽ thoát app
                    requireActivity().finish()
                    return
                }

                // Đánh dấu là đã nhấn lần 1
                doubleBackToExitPressedOnce = true
                Toast.makeText(context, "Nhấn Back lần nữa để thoát", Toast.LENGTH_SHORT).show()

                // Reset lại biến sau 2 giây (2000 ms)
                lifecycleScope.launch {
                    delay(2000L)
                    doubleBackToExitPressedOnce = false
                }
            }
        })
    }

    private fun replaceView() {
        val adapter= ViewPagerAdapterMain(childFragmentManager, lifecycle)
        binding.viewMain.adapter = adapter
        binding.viewMain.isUserInputEnabled = false
        binding.bottomNavView.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.menu_home ->{
                    binding.viewMain.setCurrentItem(0, false)
                    true
                }
                R.id.menu_library -> {
                    binding.viewMain.setCurrentItem(1, false)
                    true
                }
                R.id.menu_acount ->{
                    binding.viewMain.setCurrentItem(2, false)
                    true
                }
                else -> false
            }

        }
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment MainFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance(param1: String, param2: String) =
            MainFragment().apply {
                arguments = Bundle().apply {
                }
            }
    }
}