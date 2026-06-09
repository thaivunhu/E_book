package com.example.e_books.ui.reader.topmenu

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.ebooks.databinding.FragmentTocBinding
import com.example.e_books.viewmodel.SharedViewModel


class TocFragment : Fragment() {
    private var _binding: FragmentTocBinding? = null
    private val binding get() = _binding!!

    private val sharedViewModel: SharedViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentTocBinding.inflate(inflater, container, false)
        return binding.root

    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val adapter = TocAdapter { item ->
            sharedViewModel.jumpTo(item)
        }

        binding.rvToc.layoutManager = LinearLayoutManager(context)
        binding.rvToc.adapter = adapter

        sharedViewModel.tocList.observe(viewLifecycleOwner) { list ->
            adapter.submitList(list)
        }
    }
}
