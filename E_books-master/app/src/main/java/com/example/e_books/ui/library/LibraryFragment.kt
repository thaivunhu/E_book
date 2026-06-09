package com.example.e_books.ui.library

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.ebooks.databinding.FragmentLibraryBinding
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.auth.FirebaseAuth


class LibraryFragment : Fragment() {
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private var _binding: FragmentLibraryBinding? = null
    private val binding get() = _binding!!

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {

        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentLibraryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addAdapter()
    }

    override fun onResume() {
        super.onResume()
        updateUI()
    }

    private fun addAdapter() {
        val adapter = ViewPagerAdapterLibrary(childFragmentManager, lifecycle)
        binding.viewPagerLibrary.adapter = adapter
        binding.viewPagerLibrary.isUserInputEnabled = false
        TabLayoutMediator(binding.tbLayout, binding.viewPagerLibrary) { tab, page ->
            when (page) {
                0 -> { tab.text = "Yêu thích" }
                1 -> { tab.text = "Đã tải" }
                else -> { tab.text = "Yêu thích" }
            }
        }.attach()
    }

    private fun updateUI(){
        val currentUser = auth.currentUser
        if (currentUser != null) {
            binding.layoutFavoriteBeforeLogin.visibility = View.GONE
            binding.layoutFavoriteAfterLogin.visibility = View.VISIBLE
        } else{
            binding.layoutFavoriteBeforeLogin.visibility = View.VISIBLE
            binding.layoutFavoriteAfterLogin.visibility = View.GONE
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment LibraryFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            LibraryFragment().apply {
                arguments = Bundle().apply {
                }
            }
    }
}