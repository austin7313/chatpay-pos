package ke.co.chatpay.pos

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.app.Activity

/**
 * Full-screen kiosk shell around the ChatPay POS page. All payment, order and receipt logic stays on the server;
 * this app only (1) shows the page without browser chrome, (2) adds "ChatPayTerminal" to the user agent so the server
 * knows it is a terminal, and (3) connects the page to the built-in SUNMI printer.
 */
class MainActivity : Activity() {

    private lateinit var web: WebView
    private lateinit var printer: SunmiPrinter
    private var bridge: TerminalBridge? = null
    private val startHost: String = Uri.parse(BuildConfig.START_URL).host ?: ""

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        web = WebView(this)
        setContentView(web)

        printer = SunmiPrinter(this) { bridge?.notifyChanged() }
        bridge = TerminalBridge(web, printer)

        with(web.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true                  // localStorage: printer choice, auto-print
            cacheMode = WebSettings.LOAD_DEFAULT
            mediaPlaybackRequiresUserGesture = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(false)
            userAgentString = userAgentString + " ChatPayTerminal/" + BuildConfig.VERSION_NAME
        }
        CookieManager.getInstance().setAcceptCookie(true)      // staff stay signed in across restarts
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, false)
        if (BuildConfig.DEBUG) WebView.setWebContentsDebuggingEnabled(true)

        // Only the ChatPay host gets the printer bridge, and only it can be browsed here.
        web.addJavascriptInterface(bridge!!, "ChatPayTerminal")
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                if (uri.host == startHost && uri.scheme == "https") return false
                try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Throwable) {}
                return true
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) view.loadData(OFFLINE_HTML, "text/html", "utf-8")
            }
        }

        printer.bind()
        if (savedInstanceState == null) web.loadUrl(BuildConfig.START_URL) else web.restoreState(savedInstanceState)
    }

    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); web.saveState(outState) }

    override fun onResume() { super.onResume(); goImmersive(); bridge?.notifyChanged() }

    private fun goImmersive() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_FULLSCREEN
            or (if (Build.VERSION.SDK_INT >= 19) View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY else 0))
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) goImmersive() }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (web.canGoBack()) web.goBack() }     // never closes the terminal by accident

    override fun onDestroy() { printer.unbind(); web.destroy(); super.onDestroy() }

    private val OFFLINE_HTML: String get() =
        "<html><body style='background:#0a0e14;color:#e8edf4;font-family:sans-serif;text-align:center;padding:48px 24px'>" +
        "<h2>No connection</h2><p>ChatPay POS needs the internet to take payments.</p>" +
        "<p><a style='color:#0db347;font-size:22px;font-weight:bold' href='" + BuildConfig.START_URL + "'>Try again</a></p></body></html>"
}
