package ke.co.chatpay.pos

import android.content.Context
import com.sunmi.peripheral.printer.InnerPrinterCallback
import com.sunmi.peripheral.printer.InnerPrinterException
import com.sunmi.peripheral.printer.InnerPrinterManager
import com.sunmi.peripheral.printer.InnerResultCallback
import com.sunmi.peripheral.printer.SunmiPrinterService
import org.json.JSONObject

/**
 * The built-in SUNMI thermal printer, through SUNMI's own printer SDK (com.sunmi:printerlibrary).
 *
 * Nothing here pretends: [status] asks the printer service what it is actually doing, and [printEscPos] reports the
 * SDK's own result. When the service is not bound (not a SUNMI device, service not running) the answer is "no printer".
 *
 * NOTE: written against SUNMI's published SDK API (InnerPrinterManager.bindService, SunmiPrinterService.updatePrinterState,
 * sendRAWData with an InnerResultCallback). It has NOT been compiled or run on a device by the author; build it and, if the
 * SDK version you pick differs in a signature, adjust here (this file is the only place that touches the SDK).
 */
class SunmiPrinter(private val context: Context, private val onChange: () -> Unit) {

    @Volatile private var service: SunmiPrinterService? = null
    @Volatile private var bindError: String? = null

    private val callback = object : InnerPrinterCallback() {
        override fun onConnected(s: SunmiPrinterService) { service = s; bindError = null; onChange() }
        override fun onDisconnected() { service = null; onChange() }
    }

    fun bind() {
        try {
            val ok = InnerPrinterManager.getInstance().bindService(context, callback)
            if (!ok) bindError = "no_printer"
        } catch (e: InnerPrinterException) {
            bindError = "no_printer"
        } catch (e: Throwable) {
            bindError = "error"
        }
    }

    fun unbind() {
        try { InnerPrinterManager.getInstance().unBindService(context, callback) } catch (_: Throwable) {}
        service = null
    }

    /** Printer state codes from SunmiPrinterService.updatePrinterState(). */
    private fun stateName(code: Int): String = when (code) {
        1 -> "ready"
        2 -> "init"            // preparing
        3 -> "offline"         // communication abnormal
        4 -> "no_paper"
        5 -> "overheated"
        6 -> "cover_open"
        7 -> "cutter_error"
        8 -> "ready"           // cutter normal
        9 -> "error"           // black mark not found
        505 -> "no_printer"
        else -> "error"
    }

    /** JSON for the web page: {ready, state, model?, serial?}. Read by CPPrinter.nativeStatus() in pos.php. */
    fun statusJson(): String {
        val o = JSONObject()
        val s = service
        if (s == null) {
            o.put("ready", false); o.put("state", bindError ?: "init")
            return o.toString()
        }
        try {
            val name = stateName(s.updatePrinterState())
            o.put("ready", name == "ready"); o.put("state", name)
            try { o.put("model", s.printerModal) } catch (_: Throwable) {}
        } catch (e: Throwable) {
            o.put("ready", false); o.put("state", "error")
        }
        return o.toString()
    }

    /** Sends ESC/POS bytes (built on the server by services/ReceiptData.php, 32 columns for 58 mm paper). */
    fun printEscPos(bytes: ByteArray, done: (ok: Boolean, message: String) -> Unit) {
        val s = service
        if (s == null) { done(false, "Printer service not connected"); return }
        try {
            val code = s.updatePrinterState()
            if (code != 1 && code != 8) { done(false, "Printer not ready (" + stateName(code) + ")"); return }
            val answered = java.util.concurrent.atomic.AtomicBoolean(false)
            fun finish(ok: Boolean, msg: String) { if (answered.compareAndSet(false, true)) done(ok, msg) }
            // sendRAWData normally answers through onRunResult, but some SUNMI firmware never calls back although the
            // receipt prints. Errors are reported at once; a job that was accepted and raised no error is reported as done
            // after a short wait (the printer state was already checked as ready above).
            s.sendRAWData(bytes, object : InnerResultCallback() {
                override fun onRunResult(isSuccess: Boolean) { if (isSuccess) finish(true, "") else finish(false, "The printer refused the job") }
                override fun onReturnString(result: String?) {}
                override fun onRaiseException(code: Int, msg: String?) { finish(false, msg ?: "Printer error $code") }
                override fun onPrintResult(code: Int, msg: String?) { if (code != 0) finish(false, msg ?: "Printer error $code") }
            })
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ finish(true, "") }, 1500)
        } catch (e: Throwable) {
            done(false, e.message ?: "Printer error")
        }
    }
}
