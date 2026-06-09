package com.example.e_books.ui.account

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import com.example.ebooks.R
import com.example.ebooks.databinding.FragmentAccountMainBinding


class AccountMainFragment : Fragment() {

    private var _binding: FragmentAccountMainBinding? = null
    private val binding get() = _binding!!


    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        _binding = FragmentAccountMainBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val fragmentLogin = AccountLoginFragment()
        repalceFragment(fragmentLogin)
    }


    fun repalceFragment(fragment: Fragment){
        val fragmentManager = childFragmentManager.beginTransaction()
        fragmentManager.replace(R.id.accountMain, fragment)
        fragmentManager.commit()
    }
    fun addFragment(fragment: Fragment){
        val fragmentManager = childFragmentManager.beginTransaction()
        fragmentManager.apply {
            add(R.id.accountMain, fragment)
            setCustomAnimations(R.anim.slide_in, R.anim.fade_out, R.anim.fade_in, R.anim.slide_out)
            addToBackStack(null)
            commit()
        }
    }

    fun closeFragment(){
        parentFragmentManager.popBackStack()
    }

    companion object {
        /**
         * Use this factory method to create a new instance of
         * this fragment using the provided parameters.
         *
         * @param param1 Parameter 1.
         * @param param2 Parameter 2.
         * @return A new instance of fragment AccountMainFragment.
         */
        // TODO: Rename and change types and number of parameters
        @JvmStatic
        fun newInstance() =
            AccountMainFragment().apply {
                arguments = Bundle().apply {

                }
            }
    }
}