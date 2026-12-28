package com.example.tabletframe

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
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

class MainActivity : AppCompatActivity() {

    private val targetUrl = "https://www.uptoplay.net/playonline/"
    private val slots = mutableListOf<WebView>()
    private var activeIndex = -1

    private lateinit var stageContainer: FrameLayout
    private lateinit var tabBar: LinearLayout
    private lateinit var titleView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#0B0D12"))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(16, 12, 16, 12)
            setBackgroundColor(Color.parseColor("#141923"))
        }

        titleView = TextView(this).apply {
            text = "Hub Máy (0)"
            setTextColor(Color.WHITE)
            textSize = 14f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val addBtn = Button(this).apply {
            text = "+ Tạo máy"
            textSize = 12f
            setOnClickListener { createNewSlot() }
        }

        val reloadBtn = Button(this).apply {
            text = "Tải lại"
            textSize = 12f
            setOnClickListener {
                slots.getOrNull(activeIndex)?.loadUrl(targetUrl)
            }
        }

        val closeBtn = Button(this).apply {
            text = "Xóa"
            textSize = 12f
            setOnClickListener { removeCurrentSlot() }
        }

        topBar.addView(titleView)
        topBar.addView(addBtn)
        topBar.addView(reloadBtn)
        topBar.addView(closeBtn)

        val scrollTabs = HorizontalScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#0F131B"))
        }
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(12, 8, 12, 8)
        }
        scrollTabs.addView(tabBar)

        stageContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            setBackgroundColor(Color.BLACK)
        }

        root.addView(topBar)
        root.addView(scrollTabs)
        root.addView(stageContainer)
        setContentView(root)

        CookieManager.getInstance().setAcceptCookie(true)
        createNewSlot()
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
                          const frame = document.querySelector('div#loginx > iframe.responsive-iframe') || document.querySelectorAll('iframe')[0];
                          if (!frame) return;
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
        titleView.text = "Hub Máy (${slots.size})"
        tabBar.removeAllViews()

        slots.forEachIndexed { i, _ ->
            val btn = Button(this).apply {
                text = if (i == activeIndex) "[Máy ${i + 1}]" else "Máy ${i + 1}"
                textSize = 12f
                setOnClickListener { switchToSlot(i) }
            }
            tabBar.addView(btn)
        }
    }

    override fun onPause() {
        CookieManager.getInstance().flush()
        slots.forEach { it.onPause() }
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        slots.getOrNull(activeIndex)?.onResume()
    }

    override fun onDestroy() {
        slots.forEach { it.destroy() }
        slots.clear()
        super.onDestroy()
    }
}
