package com.example.e_books.ui.library

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter

class ViewPagerAdapterLibrary(fragmentManager: FragmentManager, lifecycle: Lifecycle): FragmentStateAdapter(fragmentManager, lifecycle) {
    override fun createFragment(p0: Int): Fragment {
        return when(p0){
            0->{
                FavoriteBooksFragment()
            }
            1-> {
                DownloadedBooksFragment()
            } else -> {
                FavoriteBooksFragment()
            }
        }
    }

    override fun getItemCount(): Int {
        return 2
    }
}