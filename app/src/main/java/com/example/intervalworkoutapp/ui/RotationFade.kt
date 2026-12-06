package com.example.intervalworkoutapp.ui

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView

/**
 * Turning the phone rebuilds each screen, which would otherwise snap from one layout to the
 * other. The outgoing screen is captured while the activity is being recreated for the
 * orientation change and cross-faded over the rebuilt one.
 */
object RotationFade {

    private const val FADE_MS = 220L

    private var snapshot: Bitmap? = null

    /** Frees a capture that no rebuilt screen is going to cross-fade, e.g. after backgrounding. */
    fun discard() {
        snapshot?.recycle()
        snapshot = null
    }

    /** Called while the activity is being torn down for a configuration change. */
    fun capture(activity: Activity) {
        val decor = activity.window?.decorView ?: return
        if (decor.width == 0 || decor.height == 0) return
        val bitmap = runCatching {
            Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
                .also { decor.draw(Canvas(it)) }
        }.getOrNull() ?: return
        snapshot?.recycle()
        snapshot = bitmap
    }

    /** Cross-fades the captured screen out over the now rebuilt layout. */
    fun fadeIn(activity: Activity) {
        val bitmap = snapshot ?: return
        snapshot = null
        // The activity's own root spans the window, including the space behind the system bars.
        val content = activity.findViewById<ViewGroup>(android.R.id.content)
        val decor = (content?.getChildAt(0) as? ViewGroup) ?: content
        if (decor == null) {
            bitmap.recycle()
            return
        }
        val image = ImageView(activity).apply {
            setImageBitmap(bitmap)
            // Fill the new window so the old frame reads as the same screen, not a shrunk card.
            scaleType = ImageView.ScaleType.CENTER_CROP
            isClickable = false
            isFocusable = false
            alpha = 1f
        }
        decor.addView(
            image,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        image.post {
            image.animate()
                .alpha(0f)
                .setDuration(FADE_MS)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    decor.removeView(image)
                    bitmap.recycle()
                }
                .start()
        }
    }
}
