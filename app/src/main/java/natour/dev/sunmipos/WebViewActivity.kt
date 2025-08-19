package natour.dev.sunmipos

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity
import android.widget.Toast
import com.sunmi.peripheral.printer.InnerPrinterCallback
import com.sunmi.peripheral.printer.InnerPrinterException
import com.sunmi.peripheral.printer.InnerPrinterManager
import com.sunmi.peripheral.printer.SunmiPrinterService
import android.os.RemoteException
import android.util.Log

class WebViewActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var lastWeight: String = "0.000"
    private var mSunmiPrinterService: SunmiPrinterService? = null
    private var isPrinterConnected = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(JSBridge(), "AndroidBridge")
//        webView.loadUrl("file:///android_asset/scale_webview.html")
        webView.loadUrl("https://pos.sts.ps")

        // Initialize printer
        initPrinter()
    }

    private fun initPrinter() {
        try {
            val result = InnerPrinterManager.getInstance().bindService(this, innerPrinterCallback)
            if (!result) {
                Toast.makeText(this, "Failed to bind printer service", Toast.LENGTH_SHORT).show()
            }
        } catch (e: InnerPrinterException) {
            e.printStackTrace()
            Toast.makeText(this, "Printer initialization error: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private val innerPrinterCallback = object : InnerPrinterCallback() {
        override fun onConnected(service: SunmiPrinterService) {
            mSunmiPrinterService = service
            isPrinterConnected = true
            runOnUiThread {
                Toast.makeText(this@WebViewActivity, "Printer connected", Toast.LENGTH_SHORT).show()
                // Notify MainActivity of printer status change
                WebViewActivitySingleton.updatePrinterStatus(true)
            }
        }

        override fun onDisconnected() {
            mSunmiPrinterService = null
            isPrinterConnected = false
            runOnUiThread {
                Toast.makeText(this@WebViewActivity, "Printer disconnected", Toast.LENGTH_SHORT).show()
                // Notify MainActivity of printer status change
                WebViewActivitySingleton.updatePrinterStatus(false)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        WebViewActivitySingleton.register(this)
    }

    override fun onPause() {
        super.onPause()
        WebViewActivitySingleton.unregister(this)
    }

    // Call this from MainActivity to update the weight in the webview
    fun updateWeight(weight: String) {
        lastWeight = weight
        // Always update the web page with new weight
        runOnUiThread {
            webView.evaluateJavascript("updateWeight('" + weight + "')", null)
        }
    }

    // Get current weight for JS bridge
    fun getCurrentWeight(): String {
        Log.d("Test", "getting weight")
        return lastWeight
    }

    // Print weight using Sunmi printer
    fun printWeightUsingPrinter(weight: String) {
        Log.d("Test", "Printing weight")

        if (!isPrinterConnected || mSunmiPrinterService == null) {
            runOnUiThread {
                Toast.makeText(this, "Printer not connected", Toast.LENGTH_SHORT).show()
            }
            return
        }

        try {
            val printText = "The weight on the scale is $weight KG\n\n"
            mSunmiPrinterService!!.printText(printText, null)
            mSunmiPrinterService!!.lineWrap(3, null)
            mSunmiPrinterService!!.cutPaper(null)
            runOnUiThread {
                Toast.makeText(this, "Printing weight: $weight", Toast.LENGTH_SHORT).show()
            }
        } catch (e: RemoteException) {
            e.printStackTrace()
            runOnUiThread {
                Toast.makeText(this, "Print error: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Get printer status for JS bridge
    fun getPrinterStatusInternal(): String {
        return if (isPrinterConnected) "ready" else "disconnected"
    }

    inner class JSBridge {
        // Remove startTransmission and stopTransmission methods
        
        @JavascriptInterface
        fun getWeight(): String {
            return getCurrentWeight()
        }

        @JavascriptInterface
        fun printWeight(weight: String) {
            printWeightUsingPrinter(weight)
        }

        @JavascriptInterface
        fun getPrinterStatus(): String {
            return getPrinterStatusInternal()
        }
    }
}
