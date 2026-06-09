package com.example.e_books.ui

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.e_books.ui.account.AccountFragment
import com.example.e_books.ui.home.HomeFragment
import com.example.e_books.ui.library.LibraryFragment

class ViewPagerAdapterMain(fragmentManager: FragmentManager, lifecycle: Lifecycle): FragmentStateAdapter(fragmentManager, lifecycle) {


    override fun createFragment(position: Int): Fragment {
        return when(position){
            0-> {
                HomeFragment()
            }
            1-> {
                LibraryFragment()
            }
            2-> {
                AccountFragment()
            }
            else -> {
                HomeFragment()
            }
        }
    }

    override fun getItemCount(): Int {
        return 3
    }
}