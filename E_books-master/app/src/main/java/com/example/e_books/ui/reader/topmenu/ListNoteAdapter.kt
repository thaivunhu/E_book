package com.example.e_books.ui.reader.topmenu

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.Lifecycle
import androidx.viewpager2.adapter.FragmentStateAdapter

class ListNoteAdapter(
    fragmentManager: FragmentManager,
    lifecycle: Lifecycle,
    private val pdf: Boolean
) : FragmentStateAdapter(fragmentManager, lifecycle) {
    override fun createFragment(p0: Int): Fragment {
        return when (p0) {
            0 -> {
                TocFragment()
            }
            1 -> {
                BookmarkFragment()
            }
            2 ->{
                HighlightFragment()
            }else -> {
                TocFragment()
            }
        }
    }

    override fun getItemCount(): Int {
        return if (pdf) 2 else 3
    }
}