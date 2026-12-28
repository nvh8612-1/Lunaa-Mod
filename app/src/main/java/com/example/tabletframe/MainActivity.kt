package com.example.tabletframe

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs

class MainActivity : AppCompatActivity() {

    private val targetUrl = "https://www.uptoplay.net/playonline/"
    private val prefsName = "tablet_hub_prefs"
    private val maxSlots = 5
    private val overlayRequestCode = 7001

    private val slots = mutableListOf<WebView>()
    private val slotUrls = mutableListOf<String>()
    private var activeIndex = -1
    private var pendingStartFloat = false
    private var floatServiceRunning = false

    private lateinit var root: FrameLayout
    private lateinit var stageContainer: FrameLayout
    private lateinit var hubDrawer: LinearLayout
    private lateinit var tabBar: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var bubbleBtn: Button
    private lateinit var modBtn: Button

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
                if (slots.size >= maxSlots) {
                    Toast.makeText(this@MainActivity, "Tối đa $maxSlots máy", Toast.LENGTH_SHORT).show()
                } else {
                    createNewSlot(targetUrl)
                }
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

        val density = resources.displayMetrics.density
        val bubbleSize = (52 * density).toInt()
        val modSize = (46 * density).toInt()

        bubbleBtn = Button(this).apply {
            text = "HUB"
            textSize = 10f
            setTextColor(Color.WHITE)
            alpha = 0.88f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC1E293B"))
            }
            layoutParams = FrameLayout.LayoutParams(bubbleSize, bubbleSize).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = 72
                rightMargin = 24
            }
            attachDraggableBubble(this)
        }

        modBtn = Button(this).apply {
            text = "MOD"
            textSize = 10f
            setTextColor(0xFFFFD600.toInt())
            alpha = 0.92f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF161616.toInt())
                setStroke((1 * density).toInt(), 0x55FFD600)
            }
            layoutParams = FrameLayout.LayoutParams(modSize, modSize).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = 75
                rightMargin = 88
            }
            setOnClickListener {
                hubDrawer.visibility = View.GONE
                captureActiveFrameUrls()
                val summary = "Máy ${activeIndex + 1}/${slots.size}"
                ModMenuDialog.show(
                    context = this@MainActivity,
                    summaryText = summary,
                    onNewSlot = {
                        if (slots.size >= maxSlots) {
                            Toast.makeText(this@MainActivity, "Tối đa $maxSlots máy", Toast.LENGTH_SHORT).show()
                        } else {
                            createNewSlot(targetUrl)
                        }
                    },
                    onReloadFull = {
                        val wv = slots.getOrNull(activeIndex)
                        val url = slotUrls.getOrNull(activeIndex) ?: targetUrl
                        wv?.loadUrl(url)
                        hideSystemBars()
                    },
                    onRemoveSlot = { removeCurrentSlot() },
                    onToggleFloat = { toggleFloatServiceWithPermission() },
                    onCopyStreamUrl = { copyActiveStreamUrl() }
                )
            }
        }

        root.addView(stageContainer)
        root.addView(hubDrawer)
        root.addView(modBtn)
        root.addView(bubbleBtn)
        setContentView(root)

        CookieManager.getInstance().setAcceptCookie(true)
        restoreSavedSlots()
        hideSystemBars()
    }

    private fun toggleFloatServiceWithPermission() {
        if (floatServiceRunning) {
            stopService(Intent(this, FloatBoxService::class.java))
            floatServiceRunning = false
            Toast.makeText(this, "Đã tắt cửa sổ nổi", Toast.LENGTH_SHORT).show()
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            pendingStartFloat = true
            Toast.makeText(this, "Hãy bật Quyền hiển thị trên ứng dụng khác", Toast.LENGTH_LONG).show()
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            @Suppress("DEPRECATION")
            startActivityForResult(intent, overlayRequestCode)
            return
        }

        startFloatService()
    }

    private fun startFloatService() {
        startService(Intent(this, FloatBoxService::class.java))
        floatServiceRunning = true
        Toast.makeText(this, "Đã bật cửa sổ nổi", Toast.LENGTH_SHORT).show()
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == overlayRequestCode) {
            val shouldStart = pendingStartFloat
            pendingStartFloat = false
            if (shouldStart && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
                startFloatService()
            }
        }
    }

    private fun copyActiveStreamUrl() {
        val url = slotUrls.getOrNull(activeIndex) ?: slots.getOrNull(activeIndex)?.url ?: targetUrl
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("stream_url", url))
        Toast.makeText(this, "Đã chép URL phiên", Toast.LENGTH_SHORT).show()
    }

    private fun restoreSavedSlots() {
        val prefs = getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val count = prefs.getInt("slot_count", 0).coerceIn(0, maxSlots)
        val savedActive = prefs.getInt("active_index", 0)

        if (count <= 0) {
            createNewSlot(targetUrl)
            return
        }

        for (i in 0 until count) {
            val url = prefs.getString("slot_url_$i", targetUrl) ?: targetUrl
            createNewSlot(url, selectImmediately = false)
        }
        switchToSlot(savedActive.coerceIn(0, slots.lastIndex))
    }

    private fun saveSlotsState() {
        val prefs = getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit()
        prefs.putInt("slot_count", slots.size)
        prefs.putInt("active_index", activeIndex.coerceAtLeast(0))
        slots.forEachIndexed { i, wv ->
            val current = slotUrls.getOrNull(i)?.takeIf { it.contains("stream.uptoplay.net") }
                ?: wv.url
                ?: targetUrl
            slotUrls[i] = current
            prefs.putString("slot_url_$i", current)
        }
        prefs.apply()
    }

    private fun captureActiveFrameUrls() {
        val js = """
            (() => {
              const frames = [...document.querySelectorAll('iframe')];
              const f = frames.find(x => (x.src || '').includes('stream.uptoplay.net'))
                || document.querySelector('div#loginx > iframe.responsive-iframe');
              return f ? (f.src || '') : '';
            })();
        """.trimIndent()

        slots.forEachIndexed { i, wv ->
            wv.evaluateJavascript(js) { raw ->
                val src = raw?.trim('"')?.takeIf { it.contains("stream.uptoplay.net") }
                if (!src.isNullOrBlank() && i in slotUrls.indices) {
                    slotUrls[i] = src
                    saveSlotsState()
                }
            }
        }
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
                    modBtn.translationX = v.translationX
                    modBtn.translationY = v.translationY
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
    private fun createNewSlot(initialUrl: String, selectImmediately: Boolean = true) {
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
                    val idx = slots.indexOf(this@apply)
                    if (idx >= 0 && !url.isNullOrBlank()) {
                        if (!slotUrls[idx].contains("stream.uptoplay.net")) {
                            slotUrls[idx] = url
                        }
                        saveSlotsState()
                    }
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
                    captureActiveFrameUrls()
                }
            }
        }

        slots.add(webView)
        slotUrls.add(initialUrl)
        stageContainer.addView(webView)
        if (selectImmediately) {
            switchToSlot(slots.lastIndex)
        } else {
            webView.visibility = View.GONE
            rebuildTabs()
        }
        saveSlotsState()
        webView.loadUrl(initialUrl)
    }

    private fun switchToSlot(index: Int) {
        if (index !in slots.indices) return
        activeIndex = index

        slots.forEachIndexed { i, wv ->
            val isSelected = i == index
            wv.visibility = if (isSelected) View.VISIBLE else View.GONE
            if (isSelected) wv.onResume() else wv.onPause()
        }

        saveSlotsState()
        rebuildTabs()
    }

    private fun removeCurrentSlot() {
        if (activeIndex !in slots.indices) return
        val removed = slots.removeAt(activeIndex)
        slotUrls.removeAt(activeIndex)
        stageContainer.removeView(removed)
        removed.destroy()

        if (slots.isEmpty()) {
            activeIndex = -1
            createNewSlot(targetUrl)
        } else {
            switchToSlot(activeIndex.coerceAtMost(slots.lastIndex))
            saveSlotsState()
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
        captureActiveFrameUrls()
        saveSlotsState()
        CookieManager.getInstance().flush()
        slots.forEach { it.onPause() }
        super.onPause()
    }

    override fun onDestroy() {
        captureActiveFrameUrls()
        saveSlotsState()
        slots.forEach { it.destroy() }
        slots.clear()
        slotUrls.clear()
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
