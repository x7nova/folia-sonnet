package top.izuna.foliamajor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

// android/app/src/main/java/top/izuna/foliamajor/FoliaIslandOverlay.kt
//
// 屏幕顶部的「灵动岛」：一条圆角胶囊，显示封面、歌名/歌手，以及上一首 / 播放暂停 / 下一首。
//
// 数据源是 FoliaPlaybackService.snapshot()（服务里已经缓存好了标题、封面位图和播放状态），
// 因此这里**不订阅任何东西**：挂一个 700ms 的轮询，读快照、刷界面。播放服务本来就只在
// 播放期间活着，轮询窗口跟它同寿命，开销可以忽略；反过来做订阅要维护生命周期，收益不大。
//
// 按钮不自己发命令，直接复用 FoliaPlaybackService.sendPlaybackCommand —— 那套命令
// （previous / play / pause / next）通知栏已经在用，走的是同一条验证过的路径。
//
// ⚠ 三个必须记住的点（和 FoliaOverlayNotice 一致）：
//   1. WindowManager 全部在主线程调用，插件/服务里别从别的线程碰。
//   2. 上下文用 Application：服务可能在 Activity 已经没了之后还挂着。
//   3. 没有悬浮窗权限就**静默不挂**，绝不弹任何东西 —— 权限是用户自己的事。

object FoliaIslandOverlay {
    private const val TAG = "FoliaIsland"

    private var added = false
    private var container: FrameLayout? = null
    private var cover: ImageView? = null
    private var titleView: TextView? = null
    private var artistView: TextView? = null
    private var playPause: ImageView? = null
    private var wm: WindowManager? = null
    private var params: WindowManager.LayoutParams? = null
    private var appContext: Context? = null
    private var lastArtwork: Bitmap? = null
    /** 挂上之后的头十几秒即使没在播放也显示一行占位字，方便确认窗口到底有没有建起来。 */
    private var placeholderUntil = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            render()
            if (added) handler.postDelayed(this, 700L)
        }
    }

    /** 落到文件里的一句诊断，用户用文件管理器就能读到。 */
    private fun note(context: Context, text: String) {
        try {
            val dir = context.getExternalFilesDir(null) ?: context.filesDir
            java.io.File(dir, "island.log").appendText(
                java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date()) +
                    "  " + text + "\n")
        } catch (error: Throwable) {
            Log.w(TAG, "could not write the island note", error)
        }
    }

    private fun dp(ctx: Context, value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), ctx.resources.displayMetrics).toInt()

    @JvmStatic
    fun canDraw(context: Context): Boolean = try {
        Settings.canDrawOverlays(context)
    } catch (error: Throwable) {
        Log.w(TAG, "could not read the overlay permission", error); false
    }

    /** 服务起来时调用：有权限就挂上去。重复调用安全。 */
    @JvmStatic
    fun attach(context: Context) {
        val app = context.applicationContext
        if (!canDraw(app)) {
            Log.i(TAG, "overlay permission not granted; island stays off")
            note(app, "跳过：没有悬浮窗权限")
            return
        }
        note(app, "准备挂载（已有权限）")
        if (added) return
        placeholderUntil = android.os.SystemClock.elapsedRealtime() + 15000L
        handler.post {
            try {
                addIsland(app)
                note(app, "已挂上窗口")
            } catch (error: Throwable) {
                Log.w(TAG, "could not add the island", error)
                note(app, "添加窗口失败：" + error::class.java.simpleName + " " + (error.message ?: ""))
                removeIsland()
            }
        }
    }

    /** 服务销毁时调用：摘掉并且停掉轮询。幂等。 */
    @JvmStatic
    fun detach() {
        handler.removeCallbacks(tick)
        handler.post { removeIsland() }
    }

    private fun addIsland(context: Context) {
        if (added) return
        val wmLocal = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 6), dp(context, 6), dp(context, 10), dp(context, 6))
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 26).toFloat()
                setColor(Color.parseColor("#F21A1A1E"))
                setStroke(dp(context, 1), Color.parseColor("#33FFFFFF"))
            }
        }

        val coverView = ImageView(context).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 18).toFloat()
                setColor(Color.parseColor("#33FFFFFF"))
            }
        }
        pill.addView(coverView, LinearLayout.LayoutParams(dp(context, 36), dp(context, 36)))

        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 8), 0, dp(context, 8), 0)
        }
        val title = TextView(context).apply {
            setTextColor(Color.WHITE)
            textSize = 13f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val artist = TextView(context).apply {
            setTextColor(Color.parseColor("#B3FFFFFF"))
            textSize = 10f
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        texts.addView(title)
        texts.addView(artist)
        pill.addView(texts, LinearLayout.LayoutParams(dp(context, 132), LinearLayout.LayoutParams.WRAP_CONTENT))

        val prev = iconButton(context, R.drawable.folia_skip_previous)
        val play = iconButton(context, R.drawable.folia_play)
        val next = iconButton(context, R.drawable.folia_skip_next)
        pill.addView(prev, LinearLayout.LayoutParams(dp(context, 32), dp(context, 32)))
        pill.addView(play, LinearLayout.LayoutParams(dp(context, 32), dp(context, 32)))
        pill.addView(next, LinearLayout.LayoutParams(dp(context, 32), dp(context, 32)))

        prev.setOnClickListener { FoliaPlaybackService.sendPlaybackCommand(context, "previous") }
        next.setOnClickListener { FoliaPlaybackService.sendPlaybackCommand(context, "next") }
        play.setOnClickListener {
            val snapshot = FoliaPlaybackService.snapshot()
            val playing = snapshot?.playing == true
            FoliaPlaybackService.sendPlaybackCommand(context, if (playing) "pause" else "play")
        }

        val frame = FrameLayout(context).apply { addView(pill) }
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = statusBarHeight(context) + dp(context, 4)
        }

        wmLocal.addView(frame, lp)
        wm = wmLocal
        params = lp
        container = frame
        cover = coverView
        titleView = title
        artistView = artist
        playPause = play
        appContext = context
        added = true
        render()
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, 700L)
    }

    private fun iconButton(context: Context, res: Int): ImageView = ImageView(context).apply {
        setImageResource(res)
        setColorFilter(Color.WHITE)
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        val pad = dp(context, 6)
        setPadding(pad, pad, pad, pad)
        alpha = 0.92f
    }

    private fun statusBarHeight(context: Context): Int {
        val id = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (id > 0) context.resources.getDimensionPixelSize(id) else dp(context, 24)
    }

    private fun render() {
        if (!added) return
        val snapshot = try { FoliaPlaybackService.snapshot() } catch (error: Throwable) { null }
        if (snapshot == null) {
            if (android.os.SystemClock.elapsedRealtime() < placeholderUntil) {
                container?.alpha = 1f
                titleView?.text = "灵动岛已就位"
                artistView?.text = "当前没有在播放"
            } else {
                // 没在播放就把窗口藏起来（不摘，摘了轮询就停了，下一首歌不会自己回来）
                container?.alpha = 0f
            }
            return
        }
        container?.alpha = 1f
        titleView?.text = snapshot.title.ifBlank { "正在播放" }
        artistView?.text = snapshot.artist.ifBlank { " " }
        val bitmap = snapshot.artwork
        if (bitmap != null && bitmap !== lastArtwork) {
            cover?.setImageBitmap(bitmap)
            lastArtwork = bitmap
        }
        playPause?.setImageResource(if (snapshot.playing) R.drawable.folia_pause else R.drawable.folia_play)
    }

    private fun removeIsland() {
        handler.removeCallbacks(tick)
        val frame = container
        val manager = wm
        if (frame != null && manager != null) {
            try { manager.removeView(frame) } catch (error: Throwable) { Log.w(TAG, "removeView failed", error) }
        }
        container = null; wm = null; params = null; cover = null
        titleView = null; artistView = null; playPause = null; appContext = null
        lastArtwork = null
        added = false
    }
}
