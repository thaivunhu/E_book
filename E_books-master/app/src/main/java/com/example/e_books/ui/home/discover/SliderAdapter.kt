package com.example.e_books.ui.home.discover

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.ebooks.R
import com.example.ebooks.databinding.ItemSliderBinding
import com.example.e_books.model.BookData

class SliderAdapter(
    private val dsSlide: ArrayList<BookData>,
    private val onItemClick: (BookData) -> Unit // Lambda cho sự kiện click
): RecyclerView.Adapter<SliderAdapter.SliderViewHolder>() {
    class SliderViewHolder(val binding: ItemSliderBinding) : RecyclerView.ViewHolder(binding.root)
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SliderViewHolder {
        val binding = ItemSliderBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return SliderViewHolder(binding)
    }

    @SuppressLint("SetTextI18n")
    override fun onBindViewHolder(holder: SliderViewHolder, position: Int) {
        val slide = dsSlide[position]

        holder.binding.apply {
            Glide.with(imgBookSlider.context)
                .load(slide.image)
                .placeholder(R.drawable.img_placeholder)
                .error(R.drawable.img_placeholder)
                .into(imgBookSlider)
            txtCategory.text = slide.nameCategory
            txtTitle.text = slide.title
            txtAuthor.text = "Tác giả: "+ slide.author
            if(slide.epubUrl.isNotEmpty()){
                tagAudio.visibility = View.VISIBLE
            }else{
                tagAudio.visibility = View.GONE
            }

            root.setOnClickListener {
                onItemClick(slide)
            }
        }


    }

    override fun getItemCount() = dsSlide.size

    @SuppressLint("NotifyDataSetChanged")
    fun updateData(newData: ArrayList<BookData>) {
        dsSlide.clear()
        dsSlide.addAll(newData)
        notifyDataSetChanged()
    }
}