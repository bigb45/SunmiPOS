package natour.dev.sunmipos

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.appcompat.app.AppCompatActivity

class WebViewActivity : AppCompatActivity() {
    private lateinit var webView: WebView
    private var transmitting = false
    private var lastWeight: String = "0.000"

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webView = WebView(this)
        setContentView(webView)
        webView.settings.javaScriptEnabled = true
        webView.webViewClient = WebViewClient()
        webView.webChromeClient = WebChromeClient()
        webView.addJavascriptInterface(JSBridge(), "AndroidBridge")
        webView.loadUrl("file:///android_asset/scale_webview.html")
    }

    override fun onResume() {
        super.onResume()
        WebViewActivitySingleton.register(this)
    }
    override fun onPause() {
        WebViewActivitySingleton.unregister(this)
        super.onPause()
    }

    // Call this from MainActivity to update the weight in the webview
    fun updateWeight(weight: String) {
        lastWeight = weight
        if (transmitting) {
            runOnUiThread {
                webView.evaluateJavascript("updateWeight('" + weight + "')", null)
            }
        }
    }

    inner class JSBridge {
        @JavascriptInterface
        fun startTransmission() {
            transmitting = true
            // Immediately send the last known weight
            runOnUiThread {
                webView.evaluateJavascript("updateWeight('" + lastWeight + "')", null)
            }
        }
        @JavascriptInterface
        fun stopTransmission() {
            transmitting = false
        }
    }
}
