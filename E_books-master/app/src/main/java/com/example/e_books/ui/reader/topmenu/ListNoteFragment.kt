package com.example.e_books.ui.reader.topmenu

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.ebooks.databinding.FragmentListNoteBinding
import com.google.android.material.tabs.TabLayoutMediator


class ListNoteFragment : Fragment() {

    private var _binding: FragmentListNoteBinding? = null
    private val binding get() = _binding!!
    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentListNoteBinding.inflate(inflater, container, false)
        return binding.root

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        addAdapter()
        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }
    }

    private fun addAdapter() {
        val adapter= ListNoteAdapter(childFragmentManager, lifecycle)
        binding.viewPagerListNote.adapter = adapter
        binding.viewPagerListNote.isUserInputEnabled = false
        TabLayoutMediator(binding.tbLayoutListNote, binding.viewPagerListNote){tab, page ->
            when(page){
                0->{tab.text = "Mục lục"}
                1->{tab.text = "Đánh dấu"}
                else ->{tab.text = "Mục lục"}
            }
        }.attach()
    }

}