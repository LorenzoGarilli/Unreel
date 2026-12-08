package app.unreel.service

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.unreel.R

/**
 * Small branded banner shown at the top of the screen when a reel is closed.
 * Drawn as an accessibility overlay: no "draw over other apps" permission needed.
 * Not touchable and not focusable, so it never gets in the way.
 */
class Banner(private val service: Context) {
    private val wm = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private var root: View? = null
    private var title: TextView? = null
    private var subtitle: TextView? = null
    private val hide = Runnable { dismiss() }

    private fun dp(v: Float) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, service.resources.displayMetrics).toInt()

    fun show(titleText: String, subtitleText: String) {
        try {
            if (root == null) attach()
            title?.text = titleText
            subtitle?.text = subtitleText
            root?.contentDescription = "$titleText. $subtitleText"
            root?.animate()?.translationY(0f)?.alpha(1f)?.setDuration(220)
                ?.setInterpolator(DecelerateInterpolator())?.start()
            handler.removeCallbacks(hide)
            handler.postDelayed(hide, 2600)
        } catch (_: Exception) {
            // Overlay not allowed right now (e.g. during a system transition): skip silently.
            root = null
        }
    }

    /** Builds the banner view (also used by screenshot tests). */
    fun buildView(titleText: String = "", subtitleText: String = ""): View {
        val ctx = service
        val card = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12f), dp(10f), dp(18f), dp(10f))
            background = GradientDrawable().apply {
                cornerRadius = dp(22f).toFloat()
                setColor(Color.parseColor("#F217181E"))
                setStroke(dp(1f), Color.parseColor("#33FFFFFF"))
            }
            elevation = dp(8f).toFloat()
        }
        val badge = FrameLayout(ctx).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FF4D5E"), Color.parseColor("#B4245A")),
            ).apply { shape = GradientDrawable.OVAL }
            addView(ImageView(ctx).apply { setImageResource(R.drawable.ic_launcher_foreground) },
                FrameLayout.LayoutParams(dp(40f), dp(40f), Gravity.CENTER))
        }
        card.addView(badge, LinearLayout.LayoutParams(dp(38f), dp(38f)))
        val texts = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        title = TextView(ctx).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            typeface = Typeface.DEFAULT_BOLD
        }
        subtitle = TextView(ctx).apply {
            setTextColor(Color.parseColor("#3DDC97"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        }
        texts.addView(title)
        texts.addView(subtitle)
        card.addView(texts, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(12f) })
        title?.text = titleText
        subtitle?.text = subtitleText
        return card
    }

    private fun attach() {
        val card = buildView()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(44f)
        }
        card.alpha = 0f
        card.translationY = -dp(80f).toFloat()
        wm.addView(card, params)
        root = card
    }

    fun dismiss() {
        val v = root ?: return
        v.animate().translationY(-dp(80f).toFloat()).alpha(0f).setDuration(200).withEndAction {
            try { wm.removeView(v) } catch (_: Exception) {}
            if (root === v) root = null
        }.start()
    }

    fun release() {
        handler.removeCallbacks(hide)
        root?.let { try { wm.removeViewImmediate(it) } catch (_: Exception) {} }
        root = null
    }
}
