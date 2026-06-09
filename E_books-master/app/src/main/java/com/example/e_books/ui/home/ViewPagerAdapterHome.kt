package com.example.e_books.ui.home

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.e_books.ui.home.discover.DiscoverFragment

class ViewPagerAdapterHome(fragmentManager: FragmentManager, lifecycle: Lifecycle): FragmentStateAdapter(fragmentManager, lifecycle) {

    override fun createFragment(position: Int): Fragment {
        return when (position){
            0-> {
                DiscoverFragment()
            }
            1-> {
                NewBooksFragment()
            }
            2-> {
                TrendingBooksFragment()
            }
            3-> {
                CategoryFragment()
            }
            else -> {
                DiscoverFragment()
            }
        }
    }

    override fun getItemCount(): Int {
        return 4
    }

}