package com.example.e_books.ui.reader

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.ebooks.databinding.FragmentInforIntroduceBinding


class InforIntroduceFragment : Fragment() {
    private var _binding: FragmentInforIntroduceBinding? = null
    private val binding get() = _binding!!

    private var introduceText: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        arguments?.let {
            introduceText = it.getString(ARG_INTRODUCE)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentInforIntroduceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.txtIntroduce.text = introduceText ?: "Không có thông tin giới thiệu"
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    companion object {
        private const val ARG_INTRODUCE = "introduce"

        @JvmStatic
        fun newInstance(introduce: String) =
            InforIntroduceFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_INTRODUCE, introduce)
                }
            }
    }
}