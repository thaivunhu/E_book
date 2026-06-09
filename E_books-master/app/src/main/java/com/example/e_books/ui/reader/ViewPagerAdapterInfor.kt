package com.example.e_books.ui.reader

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.example.e_books.model.BookData

class ViewPagerAdapterInfor(fragmentManager: FragmentManager, lifecycle: Lifecycle, private val bookData: BookData?): FragmentStateAdapter(fragmentManager, lifecycle){

    override fun createFragment(position: Int): Fragment {
        return when(position){
            0 -> {
                InforIntroduceFragment.newInstance(bookData?.introduce ?: "")
            }
            1 -> {
                InforSimilarFragment()
            }
            else -> {
                InforIntroduceFragment.newInstance(bookData?.introduce ?: "")
            }
        }
    }

    override fun getItemCount(): Int {
        return 2
    }

}