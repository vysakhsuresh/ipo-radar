package com.layerbit.iporadar

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import org.json.JSONObject

/**
 * The "Check allotment" view: the registrar's own status page in a second WebView
 * under a header that the IPO Radar page draws (title, copy-name chip, PAN chip,
 * "Open in browser", close). Native only stacks the two: the main WebView shrinks
 * to the header's height and the registrar page fills the rest.
 *
 * What it does NOT do, by design: solve, skip or pre-fetch the captcha, send any
 * query itself, or talk to any server other than the registrar's page the person
 * is looking at. The registrar WebView has no JavaScript bridge.
 *
 * After every page load it runs the page-supplied fill script (selectors live in
 * site/app.js, REGISTRARS) with the saved PAN, if the person opted in: it picks
 * "PAN" as the search type, the IPO in the company list when the match is
 * unambiguous, and types the PAN. Results go back to the page as events:
 * `window.ipoRadarCheck({state, progress, fill, url, host, can_back})`
 * with state = loading | loaded | slow | error | filled | closed.
 */
class AllotmentCheck(
    private val act: MainActivity,
    private val root: FrameLayout,
    private val swipe: SwipeRefreshLayout,
    private val emit: (JSONObject) -> Unit,
) {
    private var box: FrameLayout? = null
    private var web: WebView? = null
    private var fillJs: String = ""
    private var ipoName: String = ""
    private var headerPx = 0
    private var finishedOnce = false
    private val ui = Handler(Looper.getMainLooper())
    private var failed = false

    /** A failed main-frame load: hide WebView's own error page; the header says what happened in plain words. */
    private fun fail(view: WebView, detail: String?) {
        failed = true
        cancelFills()
        ui.removeCallbacks(slow)
        view.visibility = View.INVISIBLE
        event("error", detail = detail)
    }

    private val slow = Runnable { if (web != null && !finishedOnce) event("slow") }
    private val fillRetries = ArrayList<Runnable>()

    val isOpen: Boolean get() = box != null

    private fun px(css: Int): Int = (css.coerceIn(48, 900) * act.resources.displayMetrics.density).toInt()

    /** {url, ipo, fill (JS function source), header (CSS px)} from the page. */
    @SuppressLint("SetJavaScriptEnabled")
    fun open(json: String) {
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return
        val url = o.optString("url")
        if (!(url.startsWith("https://") || url.startsWith("http://"))) return
        fillJs = o.optString("fill")
        ipoName = o.optString("ipo")
        headerPx = px(o.optInt("header", 150))
        close(silent = true)
        finishedOnce = false

        val w = WebView(act)
        with(w.settings) {
            javaScriptEnabled = true          // the registrar pages need it; no bridge is added
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            textZoom = 100
            setSupportMultipleWindows(false)
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, false)
        w.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val s = request.url.scheme?.lowercase()
                if (s == "http" || s == "https") return false
                act.openExternalUrl(request.url.toString())
                return true
            }
            override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
                failed = false; view.visibility = View.VISIBLE
                cancelFills(); event("loading", url = url)
            }
            override fun onPageFinished(view: WebView, url: String) {
                if (web !== view) return
                finishedOnce = true
                ui.removeCallbacks(slow)
                // WebView calls this after a failed load too: keep the error, skip the fill
                if (failed) return
                event("loaded", url = url)
                scheduleFills()
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) fail(view, error.description?.toString())
            }
            override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, resp: WebResourceResponse) {
                if (request.isForMainFrame && resp.statusCode >= 500) fail(view, "HTTP ${resp.statusCode}")
            }
        }
        w.webChromeClient = object : WebChromeClient() {
            private var last = -1
            override fun onProgressChanged(view: WebView, p: Int) {
                // a late 100% after onPageFinished must not put the header back to "Opening…"
                if (!failed && p < 100 && p / 20 != last / 20) { last = p; event("loading", progress = p) }
            }
        }
        w.setDownloadListener { u, _, _, _, _ -> act.openExternalUrl(u) }

        val b = FrameLayout(act)
        // the page's own background colour, so dark mode does not flash white and a failed load is not a white void
        b.setBackgroundColor(runCatching { Color.parseColor(o.optString("bg")) }.getOrDefault(0xFFFFFFFF.toInt()))
        b.addView(w, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(b, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply { topMargin = headerPx })
        swipe.isEnabled = false
        swipe.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, headerPx)
        box = b; web = w
        ui.postDelayed(slow, 20_000)
        event("loading", progress = 0, url = url)
        w.loadUrl(url)
    }

    /** The page's header grew or shrank (e.g. the PAN form opened). */
    fun setHeader(css: Int) {
        val b = box ?: return
        headerPx = px(css)
        swipe.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, headerPx)
        b.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT).apply { topMargin = headerPx }
    }

    fun reload() { val w = web ?: return; finishedOnce = false; ui.removeCallbacks(slow); ui.postDelayed(slow, 20_000); w.reload() }

    fun currentUrl(): String? = web?.url

    /** Fill again now, e.g. right after the PAN was saved. */
    fun refill() { if (web != null && finishedOnce) scheduleFills() }

    /** System back: the registrar page's own history first, then close. */
    fun back(): Boolean {
        val w = web ?: return false
        if (w.canGoBack()) { w.goBack(); return true }
        close(silent = false)
        return true
    }

    fun close(silent: Boolean) {
        val b = box ?: return
        cancelFills(); ui.removeCallbacks(slow)
        box = null
        web?.let { w -> w.stopLoading(); (w.parent as? ViewGroup)?.removeView(w); w.destroy() }
        web = null
        root.removeView(b)
        swipe.layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        swipe.isEnabled = true
        if (!silent) event("closed")
    }

    private fun cancelFills() { fillRetries.forEach { ui.removeCallbacks(it) }; fillRetries.clear() }

    /** Pages built with React/Angular draw their form late: try at once, then twice more. */
    private fun scheduleFills() {
        cancelFills()
        for (delay in longArrayOf(150, 1_500, 4_000)) {
            val r = Runnable { runFill() }
            fillRetries.add(r); ui.postDelayed(r, delay)
        }
    }

    private fun runFill() {
        val w = web ?: return
        if (fillJs.isBlank()) return
        val pan = PanVault.load(act)
        val js = "(function(){try{return (" + fillJs + ")(" + JSONObject.quote(pan ?: "") + "," + JSONObject.quote(ipoName) + ");}catch(e){return JSON.stringify({error:String(e)});}})()"
        w.evaluateJavascript(js) { res ->
            if (web !== w) return@evaluateJavascript
            // evaluateJavascript hands back the returned string JSON-encoded
            val inner = runCatching { org.json.JSONTokener(res).nextValue() as? String }.getOrNull() ?: return@evaluateJavascript
            val fill = runCatching { JSONObject(inner) }.getOrNull() ?: return@evaluateJavascript
            val done = fill.optString("pan") != "nofield" && fill.optString("ipo") != "nolist"
            if (done) cancelFills()
            emit(base("filled").put("fill", fill))
        }
    }

    private fun base(state: String): JSONObject {
        val w = web
        return JSONObject().put("state", state)
            .put("url", w?.url ?: JSONObject.NULL)
            .put("host", w?.url?.let { runCatching { android.net.Uri.parse(it).host }.getOrNull() } ?: JSONObject.NULL)
            .put("can_back", w?.canGoBack() == true)
    }

    private fun event(state: String, progress: Int? = null, url: String? = null, detail: String? = null) {
        val o = base(state)
        progress?.let { o.put("progress", it) }
        url?.let { o.put("url", it); o.put("host", runCatching { android.net.Uri.parse(it).host }.getOrNull() ?: JSONObject.NULL) }
        detail?.let { o.put("detail", it) }
        o.put("online", act.isOnline())
        emit(o)
    }

    fun destroy() { close(silent = true) }

}
