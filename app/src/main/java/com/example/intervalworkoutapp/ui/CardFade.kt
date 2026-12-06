package com.example.intervalworkoutapp.ui

import androidx.recyclerview.widget.RecyclerView

/**
 * Fades each card as it reaches the top (header edge) or the bottom (footer edge) of its list,
 * one card at a time. The fade eases off as the list runs out of content at an edge, so the
 * first card at rest and the last card are always solid.
 */
object CardFade {

    fun attach(list: RecyclerView) {
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                update(list)
            }
        })
        list.post { update(list) }
    }

    fun update(list: RecyclerView) {
        // One visible card is the fade band; it starts a card's height above the footer.
        val band = list.getChildAt(0)?.height?.takeIf { it > 0 }?.toFloat()
            ?: (FALLBACK_DP * list.resources.displayMetrics.density)
        val offset = list.computeVerticalScrollOffset()
        val remaining =
            list.computeVerticalScrollRange() - offset - list.height
        val bottomStrength = (remaining.toFloat() / band).coerceIn(0f, 1f)
        // Nothing is hidden under the header until the list has been scrolled.
        val topStrength = (offset.toFloat() / band).coerceIn(0f, 1f)
        val footerTop = list.bottom
        for (index in 0 until list.childCount) {
            val card = list.getChildAt(index)
            // Measured from the card's top, so the bottom-most card fades as it leaves
            // and the next one starts only after it.
            val bottomDistance = (footerTop - card.top).coerceAtLeast(0)
            val bottomProximity = 1f - (bottomDistance.toFloat() / band).coerceIn(0f, 1f)
            // Mirrored for the header: measured from the card's bottom as it slides up
            // behind the header edge.
            val topDistance = card.bottom.coerceAtLeast(0)
            val topProximity = 1f - (topDistance.toFloat() / band).coerceIn(0f, 1f)
            card.alpha = minOf(
                1f - bottomStrength * bottomProximity,
                1f - topStrength * topProximity
            )
        }
    }

    private const val FALLBACK_DP = 72f
}
