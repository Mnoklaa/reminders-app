package com.mohamed.reminders.notify

import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.TranslateAnimation
import android.widget.LinearLayout
import android.widget.TextView
import com.mohamed.reminders.data.Item
import com.mohamed.reminders.ui.Lang
import com.mohamed.reminders.ui.MainActivity
import com.mohamed.reminders.ui.Strings

object OverlayCard {

    const val ACTION_DONE = "done"
    const val ACTION_STOP = "stop"
    const val ACTION_SNOOZE_3H = "snooze3h"
    const val ACTION_SNOOZE_MORNING = "snoozeMorning"

    private var card: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private var hideRunnable: Runnable? = null

    fun show(
        context: Context,
        item: Item,
        s: Strings,
        onAction: (String) -> Unit,
        onClosed: () -> Unit,
        autoHideMillis: Long = 45_000L
    ) {
        hide()

        val night = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val surface = if (night) Color.parseColor("#141F1B") else Color.WHITE
        val stroke = if (night) Color.parseColor("#2A3A34") else Color.parseColor("#E3EEE9")
        val textColor = if (night) Color.parseColor("#E2EFE9") else Color.parseColor("#101C18")
        val subColor = if (night) Color.parseColor("#B4C6BF") else Color.parseColor("#4F605A")
        val primary = if (night) Color.parseColor("#6FD8BC") else Color.parseColor("#0E7C66")
        val onPrimary = if (night) Color.parseColor("#00382C") else Color.WHITE

        val d = context.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (s.lang == Lang.AR) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setPadding(dp(20), dp(18), dp(20), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(22).toFloat()
                setColor(surface)
                setStroke(dp(1), stroke)
            }
            elevation = dp(10).toFloat()
        }

        val header = TextView(context).apply {
            text = if (item.isRecurring) s["type_recurring"] else s["notif_fixed"]
            setTextColor(primary)
            textSize = 13f
            setTypeface(typeface, Typeface.BOLD)
        }

        val title = TextView(context).apply {
            text = item.displayTitle.ifBlank { s["untitled"] }
            setTextColor(textColor)
            textSize = 20f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(6), 0, 0)
            maxLines = 2
        }

        val bodyText = if (item.kind == Item.KIND_LINK && item.url.isNotBlank()) item.url else item.body
        val body = TextView(context).apply {
            text = bodyText
            visibility = if (bodyText.isBlank()) View.GONE else View.VISIBLE
            setTextColor(subColor)
            textSize = 14f
            setPadding(0, dp(4), 0, 0)
            maxLines = 3
        }

        fun rowParams(density: Float): LinearLayout.LayoutParams {
            val p = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            p.marginStart = (8 * density).toInt()
            return p
        }

        fun pill(label: String, filled: Boolean, action: () -> Unit): TextView = TextView(context).apply {
            text = label
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(if (filled) onPrimary else textColor)
            setPadding(dp(22), dp(10), dp(22), dp(10))
            background = GradientDrawable().apply {
                cornerRadius = dp(20).toFloat()
                setColor(if (filled) primary else Color.TRANSPARENT)
                if (!filled) setStroke(dp(1), stroke)
            }
            setOnClickListener { action() }
        }

        root.addView(header)
        root.addView(title)
        root.addView(body)

        if (!item.isRecurring) {
            val secondary = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.END
                setPadding(0, dp(12), 0, 0)
            }
            secondary.addView(pill(s["snooze_3h_short"], false) { onAction(ACTION_SNOOZE_3H) }, rowParams(d))
            secondary.addView(pill(s["snooze_morning_short"], false) { onAction(ACTION_SNOOZE_MORNING) }, rowParams(d))
            root.addView(secondary)
        }

        val primaryRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(8), 0, 0)
        }
        primaryRow.addView(pill(s["card_close"], false) { onClosed() }, rowParams(d))
        if (item.isRecurring) {
            primaryRow.addView(pill(s["stop"], true) { onAction(ACTION_STOP) }, rowParams(d))
        } else {
            primaryRow.addView(pill(s["action_done"], true) { onAction(ACTION_DONE) }, rowParams(d))
        }
        root.addView(primaryRow)

        var touchStartY = 0f
        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    touchStartY = event.rawY
                    false
                }
                android.view.MotionEvent.ACTION_UP -> {
                    if (event.rawY - touchStartY > dp(90)) onClosed()
                    false
                }
                else -> false
            }
        }

        root.setOnClickListener {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(Notifications.EXTRA_ITEM_ID, item.id)
            }
            context.startActivity(intent)
            onClosed()
        }

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP
            y = dp(40)
            horizontalMargin = 0.05f
        }

        try {
            wm.addView(root, params)
        } catch (e: Exception) {
            return
        }

        card = root
        root.startAnimation(TranslateAnimation(0f, 0f, -dp(160).toFloat(), 0f).apply { duration = 280 })

        val autoHide = Runnable { onClosed() }
        hideRunnable = autoHide
        handler.postDelayed(autoHide, autoHideMillis)
    }

    fun hide() {
        hideRunnable?.let { handler.removeCallbacks(it) }
        hideRunnable = null
        val view = card ?: return
        card = null
        try {
            val wm = view.context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            wm.removeView(view)
        } catch (e: Exception) {
            // already detached
        }
    }
}
