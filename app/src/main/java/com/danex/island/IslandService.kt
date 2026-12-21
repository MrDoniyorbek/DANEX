package com.danex.island

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

object IslandBus {
    @Volatile
    var service: IslandService? = null
}

class IslandService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var root: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var iconView: ImageView
    private lateinit var titleView: TextView
    private lateinit var textView: TextView
    private lateinit var bg: GradientDrawable
    private lateinit var params: WindowManager.LayoutParams

    private val handler = Handler(Looper.getMainLooper())
    private val collapseTask = Runnable { animate(false) }
    private var animator: ValueAnimator? = null
    private var tapIntent: PendingIntent? = null
    private var expanded = false
    private var attached = false

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private val collapsedW get() = dp(100)
    private val collapsedH get() = dp(32)
    private val expandedH get() = dp(76)
    private val expandedW
        get() = minOf(resources.displayMetrics.widthPixels - dp(24), dp(380))

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return
        }
        startAsForeground()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        buildView()
        IslandBus.service = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    private fun startAsForeground() {
        val channelId = "island"
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(channelId, "DANEX Island", NotificationManager.IMPORTANCE_LOW)
        )
        val notification = Notification.Builder(this, channelId)
            .setContentTitle("DANEX Island ishlayapti")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, notification)
        }
    }

    private fun buildView() {
        bg = GradientDrawable().apply {
            setColor(Color.BLACK)
            cornerRadius = collapsedH / 2f
        }
        root = FrameLayout(this).apply {
            background = bg
            visibility = View.GONE
            setOnClickListener {
                try {
                    tapIntent?.send()
                } catch (_: Exception) {
                }
                handler.removeCallbacks(collapseTask)
                animate(false)
            }
        }

        iconView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        titleView = TextView(this).apply {
            setTextColor(Color.WHITE)
            textSize = 14f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        textView = TextView(this).apply {
            setTextColor(Color.parseColor("#BBBBBB"))
            textSize = 12f
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(titleView)
            addView(textView)
        }
        content = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(8))
            alpha = 0f
            addView(iconView, LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
            addView(texts, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(
            content,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        params = WindowManager.LayoutParams(
            collapsedW,
            collapsedH,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(getSharedPreferences("island", MODE_PRIVATE).getInt("y", 8))
        }
        wm.addView(root, params)
        attached = true
    }

    fun applyOffset() {
        handler.post {
            if (!attached) return@post
            params.y = dp(getSharedPreferences("island", MODE_PRIVATE).getInt("y", 8))
            wm.updateViewLayout(root, params)
        }
    }

    fun show(title: String, text: String, intent: PendingIntent?, icon: Drawable?) {
        handler.post {
            if (!attached) return@post
            titleView.text = title
            textView.text = text
            textView.visibility = if (text.isBlank()) View.GONE else View.VISIBLE
            iconView.setImageDrawable(icon)
            iconView.visibility = if (icon == null) View.GONE else View.VISIBLE
            tapIntent = intent
            root.visibility = View.VISIBLE
            animate(true)
            handler.removeCallbacks(collapseTask)
            handler.postDelayed(collapseTask, 4500)
        }
    }

    private fun animate(expand: Boolean) {
        if (!attached) return
        if (!expand && !expanded && root.visibility == View.GONE) return
        animator?.cancel()
        expanded = expand

        val fromW = params.width
        val fromH = params.height
        val toW = if (expand) expandedW else collapsedW
        val toH = if (expand) expandedH else collapsedH
        val maxRadius = dp(32).toFloat()

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 350
            interpolator = DecelerateInterpolator(1.6f)
            addUpdateListener {
                val t = it.animatedValue as Float
                params.width = (fromW + (toW - fromW) * t).toInt()
                params.height = (fromH + (toH - fromH) * t).toInt()
                bg.cornerRadius = minOf(params.height / 2f, maxRadius)
                content.alpha = if (expand) t else 1f - t
                try {
                    wm.updateViewLayout(root, params)
                } catch (_: Exception) {
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false
                override fun onAnimationCancel(a: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(a: Animator) {
                    if (!expand && !cancelled) root.visibility = View.GONE
                }
            })
            start()
        }
    }

    override fun onDestroy() {
        IslandBus.service = null
        handler.removeCallbacksAndMessages(null)
        animator?.cancel()
        if (attached) {
            try {
                wm.removeView(root)
            } catch (_: Exception) {
            }
            attached = false
        }
        super.onDestroy()
    }
}
