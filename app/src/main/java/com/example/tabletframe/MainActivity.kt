package com.example.tabletframe

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private val targetUrl = "https://www.uptoplay.net/playonline/"
    private val slots = mutableListOf<WebView>()
    private var activeIndex = -1

    private lateinit var root: FrameLayout
    private lateinit var stageContainer: FrameLayout
    private lateinit var hubDrawer: LinearLayout
    private lateinit var tabBar: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var bubbleBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        stageContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
        }

        // Menu xổ ra khi bấm nút tròn (mặc định ẩn để không che game)
        hubDrawer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(16, 16, 16, 16)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6141923"))
                cornerRadius = 28f
            }
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = 148
                rightMargin = 24
            }
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        titleView = TextView(this).apply {
            text = "Hub (0)"
            setTextColor(Color.WHITE)
            textSize = 13f
            setPadding(0, 0, 16, 0)
        }

        val addBtn = Button(this).apply {
            text = "+ Máy"
            textSize = 12f
            setOnClickListener {
                createNewSlot()
                hubDrawer.visibility = View.GONE
            }
        }

        val reloadBtn = Button(this).apply {
            text = "Tải lại"
            textSize = 12f
            setOnClickListener {
                slots.getOrNull(activeIndex)?.loadUrl(targetUrl)
                hubDrawer.visibility = View.GONE
            }
        }

        val closeBtn = Button(this).apply {
            text = "Xóa"
            textSize = 12f
            setOnClickListener {
                removeCurrentSlot()
                hubDrawer.visibility = View.GONE
            }
        }

        topBar.addView(titleView)
        topBar.addView(addBtn)
        topBar.addView(reloadBtn)
        topBar.addView(closeBtn)

        val scrollTabs = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 8, 0, 0)
        }
        scrollTabs.addView(tabBar)

        hubDrawer.addView(topBar)
        hubDrawer.addView(scrollTabs)

        // 1 nút tròn nổi: bấm mở/đóng menu, kéo để dời chỗ
        val sizePx = (52 * resources.displayMetrics.density).toInt()
        bubbleBtn = Button(this).apply {
            text = "HUB"
            textSize = 10f
            setTextColor(Color.WHITE)
            alpha = 0.85f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1E293B"))
            }
            layoutParams = FrameLayout.LayoutParams(sizePx, sizePx).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = 72
                rightMargin = 24
            }
            attachDraggableBubble(this)
        }

        root.addView(stageContainer)
        root.addView(hubDrawer)
        root.addView(bubbleBtn)
        setContentView(root)

        CookieManager.getInstance().setAcceptCookie(true)
        createNewSlot()
        hideSystemBars()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDraggableBubble(view: View) {
        var downX = 0f
        var downY = 0f
        var startTx = 0f
        var startTy = 0f
        var moved = false

        view.setOnTouchListener { v, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downY = ev.rawY
                    startTx = v.translationX
                    startTy = v.translationY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = ev.rawX - downX
                    val dy = ev.rawY - downY
                    if (abs(dx) > 12 || abs(dy) > 12) moved = true
                    v.translationX = startTx + dx
                    v.translationY = startTy + dy
                    hubDrawer.translationX = v.translationX
                    hubDrawer.translationY = v.translationY
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        hubDrawer.visibility =
                            if (hubDrawer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                    }
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createNewSlot() {
        val webView = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)

            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            settings.userAgentString = settings.userAgentString.replace("; wv", "")

            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val host = request?.url?.host ?: return false
                    return !host.endsWith("uptoplay.net")
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    val js = """
                        (() => {
                          const frames = [...document.querySelectorAll('iframe')];
                          const frame =
                            frames.find(f => (f.src || '').includes('stream.uptoplay.net')) ||
                            document.querySelector('div#loginx > iframe.responsive-iframe');
                          if (!frame || !(frame.src || '').includes('uptoplay.net')) return;

                          Object.assign(frame.style, {
                            position: 'fixed',
                            top: '0',
                            left: '0',
                            width: '100vw',
                            height: '100vh',
                            zIndex: '2147483647',
                            border: '0',
                            background: '#000',
                            display: 'block'
                          });
                        })();
                    """.trimIndent()
                    view?.evaluateJavascript(js, null)
                }
            }
        }

        slots.add(webView)
        stageContainer.addView(webView)
        switchToSlot(slots.lastIndex)
        webView.loadUrl(targetUrl)
    }

    private fun switchToSlot(index: Int) {
        if (index !in slots.indices) return
        activeIndex = index

        slots.forEachIndexed { i, wv ->
            val isSelected = i == index
            wv.visibility = if (isSelected) View.VISIBLE else View.GONE
            if (isSelected) wv.onResume() else wv.onPause()
        }

        rebuildTabs()
    }

    private fun removeCurrentSlot() {
        if (activeIndex !in slots.indices) return
        val removed = slots.removeAt(activeIndex)
        stageContainer.removeView(removed)
        removed.destroy()

        if (slots.isEmpty()) {
            activeIndex = -1
            createNewSlot()
        } else {
            switchToSlot(activeIndex.coerceAtMost(slots.lastIndex))
        }
    }

    private fun rebuildTabs() {
        titleView.text = "Hub (${slots.size})"
        tabBar.removeAllViews()

        slots.forEachIndexed { i, _ ->
            val btn = Button(this).apply {
                text = if (i == activeIndex) "[Máy ${i + 1}]" else "Máy ${i + 1}"
                textSize = 12f
                setOnClickListener {
                    switchToSlot(i)
                    hubDrawer.visibility = View.GONE
                }
            }
            tabBar.addView(btn)
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        slots.getOrNull(activeIndex)?.onResume()
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        slots.forEach { it.onPause() }
        super.onPause()
    }

    override fun onDestroy() {
        slots.forEach { it.destroy() }
        slots.clear()
        super.onDestroy()
    }

    private fun hideSystemBars() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
    }
}
