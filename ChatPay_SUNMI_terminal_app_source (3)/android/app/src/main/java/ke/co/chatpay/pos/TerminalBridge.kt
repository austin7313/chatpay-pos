package ke.co.chatpay.pos

import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONObject

/**
 * window.ChatPayTerminal, the object pos.php looks for (see CPPrinter in dashboard/pos.php):
 *
 *   status(): String                      JSON {ready, state, model?}    (synchronous)
 *   printEscPos(base64, requestId)        prints; the result comes back asynchronously as
 *                                         CPPrinter._done(requestId, '{"ok":true}' | '{"ok":false,"message":"..."}')
 *
 * The page only gets this object when the WebView is on the ChatPay host (see MainActivity), so no other site can print.
 */
class TerminalBridge(private val web: WebView, private val printer: SunmiPrinter) {

    @JavascriptInterface
    fun status(): String = printer.statusJson()

    @JavascriptInterface
    fun printEscPos(base64: String, requestId: String) {
        val bytes = try { Base64.decode(base64, Base64.DEFAULT) } catch (e: IllegalArgumentException) {
            reply(requestId, false, "Bad receipt data"); return
        }
        printer.printEscPos(bytes) { ok, message -> reply(requestId, ok, message) }
    }

    private fun reply(requestId: String, ok: Boolean, message: String) {
        val json = JSONObject().put("ok", ok).put("message", message).toString()
        val js = "window.CPPrinter && CPPrinter._done(" + JSONObject.quote(requestId) + "," + JSONObject.quote(json) + ")"
        web.post { web.evaluateJavascript(js, null) }
    }

    /** Tell the page the printer state changed (service connected/disconnected) so the header chip updates. */
    fun notifyChanged() {
        web.post { web.evaluateJavascript("window.CPPrinter && CPPrinter.refresh && CPPrinter.refresh()", null) }
    }
}
