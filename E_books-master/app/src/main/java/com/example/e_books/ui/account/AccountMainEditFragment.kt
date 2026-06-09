package com.example.e_books.ui.account

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentAccountMainEditBinding


class AccountMainEditFragment : Fragment() {
    private var _binding: FragmentAccountMainEditBinding? = null
    private val binding get() = _binding!!


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountMainEditBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repalceFragment(AccountEditFragment())
    }
    fun repalceFragment(fragment: Fragment){
        val fragmentManager = childFragmentManager.beginTransaction()
        fragmentManager.replace(R.id.accountMainEdit, fragment)
        fragmentManager.commit()
    }

    fun addFragment(fragment: Fragment){
        val fragmentManager = childFragmentManager.beginTransaction()
        fragmentManager.apply {
            add(R.id.accountMainEdit, fragment)
            setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
            addToBackStack(null)
            commit()
        }
    }

    fun closeFragment(){
        parentFragmentManager.popBackStack()
    }
}