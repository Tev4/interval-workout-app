package com.example.intervalworkoutapp.ui

import android.graphics.Rect
import android.view.View
import androidx.recyclerview.widget.RecyclerView

/** Adds half of [spacingDp] around every cell so neighbouring grid cards keep a gap. */
fun addGridSpacing(list: RecyclerView, spacingDp: Int) {
    val spacing = (spacingDp * list.resources.displayMetrics.density).toInt()
    val half = spacing / 2
    list.addItemDecoration(object : RecyclerView.ItemDecoration() {
        override fun getItemOffsets(
            outRect: Rect,
            view: View,
            parent: RecyclerView,
            state: RecyclerView.State
        ) {
            outRect.left = half
            outRect.right = half
            outRect.top = half
            outRect.bottom = half
        }
    })
}
