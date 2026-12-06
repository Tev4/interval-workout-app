package com.example.intervalworkoutapp.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView

/**
 * The backdrop for the card popups: the screen is blurred and dimmed exactly like it is behind
 * the add-step overlay, the confirm prompt and the colour picker, and the card the popup belongs
 * to is drawn above the blur so it stays sharp.
 */
object CardLift {

    private const val DIM_TAG = "cardLiftDim"
    private const val CARD_TAG = "cardLiftCard"

    /** [surface] is blurred, while the scrim and the lifted card live in [root], above it. */
    fun show(root: ViewGroup, surface: View, card: View, scrimColor: Int) {
        if (card.width == 0 || card.height == 0) return
        clearNow(root, surface)

        val snapshot = Bitmap.createBitmap(card.width, card.height, Bitmap.Config.ARGB_8888)
        card.draw(Canvas(snapshot))

        val cardLocation = IntArray(2)
        card.getLocationOnScreen(cardLocation)
        val rootLocation = IntArray(2)
        root.getLocationOnScreen(rootLocation)

        val scrim = View(root.context).apply {
            tag = DIM_TAG
            setBackgroundColor(scrimColor)
            alpha = 0f
        }
        root.addView(
            scrim,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )

        val lift = ImageView(root.context).apply {
            tag = CARD_TAG
            scaleType = ImageView.ScaleType.FIT_XY
            setImageBitmap(snapshot)
            alpha = 0f
        }
        root.addView(
            lift,
            FrameLayout.LayoutParams(card.width, card.height).apply {
                leftMargin = cardLocation[0] - rootLocation[0]
                topMargin = cardLocation[1] - rootLocation[1]
            }
        )

        Blur.level(surface, 0f)
        Blur.ramp(surface, 0f, 1f) { t ->
            scrim.alpha = t
            lift.alpha = t
            Blur.level(surface, t)
        }
    }

    fun hide(root: ViewGroup, surface: View) {
        val scrim = root.findViewWithTag<View>(DIM_TAG)
        val lift = root.findViewWithTag<View>(CARD_TAG)
        if (scrim == null || lift == null) {
            Blur.clear(surface)
            return
        }
        Blur.ramp(surface, 1f, 0f, onFrame = { t ->
            scrim.alpha = t
            lift.alpha = t
            Blur.level(surface, t)
        }, onEnd = {
            root.removeView(lift)
            root.removeView(scrim)
            Blur.clear(surface)
        })
    }

    /** Removes any backdrop without animating, e.g. when a second popup takes over. */
    private fun clearNow(root: ViewGroup, surface: View) {
        root.findViewWithTag<View>(CARD_TAG)?.let { root.removeView(it) }
        root.findViewWithTag<View>(DIM_TAG)?.let { root.removeView(it) }
        Blur.clear(surface)
    }
}
