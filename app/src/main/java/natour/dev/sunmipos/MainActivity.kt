package natour.dev.sunmipos

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.sunmi.scalelibrary.ScaleManager
import com.sunmi.scalelibrary.ScaleResult
import natour.dev.sunmipos.databinding.ActivityMainBinding
import android.os.RemoteException
import android.graphics.Color
import android.view.View
import android.widget.Toast
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity


class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var scaleManager: ScaleManager
    private var isConnected = false
    private var webViewActivity: WebViewActivity? = null
    private var isPrinterConnected = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        initializeUI()
        initializeScale()
        binding.goToWebviewButton.setOnClickListener {
            if (isConnected) {
                val intent = Intent(this, WebViewActivity::class.java)
                startActivity(intent)
            } else {
                showToast("Please connect to the scale first.")
            }
        }
        
        // Register MainActivity for printer status updates
        WebViewActivitySingleton.registerMainActivity(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        WebViewActivitySingleton.unregisterMainActivity(this)
    }

    private fun initializeUI() = with(binding) {
        weightDisplay.text = "0.000"
        updateStatusBar("Disconnected", isError = true)
        connectButton.text = "Connect"
        connectButton.setOnClickListener { onConnectToggle() }
        getDataButton.setOnClickListener { onGetDataClick() }
        tareButton.setOnClickListener { onTareClick() }
        zeroButton.setOnClickListener { onZeroClick() }
        setFunctionButtonsEnabled(false)
        
        // Initialize status indicators
        updateStatusIndicators()
    }

    private fun setFunctionButtonsEnabled(enabled: Boolean) = with(binding) {
        tareButton.isEnabled = enabled
        zeroButton.isEnabled = enabled
        getDataButton.isEnabled = enabled
    }

    private fun initializeScale() {
        scaleManager = ScaleManager.getInstance(this)
    }

    private fun onConnectToggle() {
        if (isConnected) {
            try {
                scaleManager.disconnectService()
            } catch (e: Exception) {
                updateStatusBar("Disconnect error: ${e.message}", isError = true)
            }
            serviceDisconnected()
        } else {
            try {
                scaleManager.connectService(object : ScaleManager.ScaleServiceConnection {
                    override fun onServiceConnected() {
                        serviceConnected()
                    }
                    override fun onServiceDisconnect() {
                        serviceDisconnected()
                    }
                })
            } catch (e: Exception) {
                updateStatusBar("Connect error: ${e.message}", isError = true)
            }
        }
    }

    private fun serviceConnected() {
        isConnected = true
        binding.connectButton.text = "Disconnect"
        updateStatusBar("Connected", isError = false)
        setFunctionButtonsEnabled(true)
        binding.goToWebviewButton.isEnabled = true
    }

    private fun serviceDisconnected() {
        isConnected = false
        binding.connectButton.text = "Connect"
        updateStatusBar("Disconnected", isError = true)
        setFunctionButtonsEnabled(false)
        binding.weightDisplay.text = "0.000"
        binding.goToWebviewButton.isEnabled = false
    }

    private fun onGetDataClick() {
        if (!isConnected) {
            showToast("Not connected to scale")
            return
        }
        try {
            scaleManager.getData(ScaleResultImpl())
        } catch (e: RemoteException) {
            updateStatusBar("Get data error: ${e.message}", isError = true)
        }
    }

    private fun onTareClick() {
        if (!isConnected) {
            showToast("Not connected to scale")
            return
        }
        try {
            scaleManager.tare()
            updateStatusBar("Tare sent", isError = false)
        } catch (e: RemoteException) {
            updateStatusBar("Tare error: ${e.message}", isError = true)
        }
    }

    private fun onZeroClick() {
        if (!isConnected) {
            showToast("Not connected to scale")
            return
        }
        try {
            scaleManager.zero()
            updateStatusBar("Zero sent", isError = false)
        } catch (e: RemoteException) {
            updateStatusBar("Zero error: ${e.message}", isError = true)
        }
    }

    private fun updateStatusBar(message: String, isError: Boolean) {
        binding.statusBar.text = message
        binding.statusBar.visibility = if (message.isNotEmpty()) View.VISIBLE else View.GONE
        binding.statusBar.setBackgroundColor(
            if (isError) Color.parseColor("#B00020")
            else Color.parseColor("#388E3C")
        )
        updateStatusIndicators()
    }

    private fun updateStatusIndicators() {
        // Update scale status
        val scaleStatus = if (isConnected) "Scale connected" else "Scale not connected"
        val scaleColor = if (isConnected) Color.parseColor("#388E3C") else Color.parseColor("#B00020")
        
        // Update printer status
        val printerStatus = if (isPrinterConnected) "Printer ready" else "Printer disconnected"
        val printerColor = if (isPrinterConnected) Color.parseColor("#388E3C") else Color.parseColor("#B00020")
        
        // Create status text with colored circles
        val statusText = "● $scaleStatus    ● $printerStatus"
        binding.statusBar.text = statusText
        
        // Create a custom drawable with both colors
        val drawable = GradientDrawable()
        drawable.shape = GradientDrawable.RECTANGLE
        drawable.cornerRadius = 8f
        drawable.setColor(if (isConnected && isPrinterConnected) Color.parseColor("#388E3C") else Color.parseColor("#B00020"))
        binding.statusBar.background = drawable
    }

    // Update printer status from WebViewActivity
    fun updatePrinterStatus(connected: Boolean) {
        isPrinterConnected = connected
        updateStatusIndicators()
    }

    private fun showToast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }



    inner class ScaleResultImpl : ScaleResult() {
        override fun getResult(net: Int, tare: Int, isStable: Boolean) {
            runOnUiThread {
                val weight = String.format("%.3f", net / 1000.0)
                binding.weightDisplay.text = weight
                updateStatusBar(if (isStable) "Stable" else "Unstable", isError = !isStable)
                // Forward to webview if active
                WebViewActivitySingleton.updateWeight(weight)
            }
        }
        override fun getStatus(
            isLightWeight: Boolean,
            overload: Boolean,
            clearZeroErr: Boolean,
            calibrationErr: Boolean
        ) {
            runOnUiThread {
                when {
                    overload -> updateStatusBar("Overload! Remove weight.", isError = true)
                    clearZeroErr -> updateStatusBar("Zeroing error!", isError = true)
                    calibrationErr -> updateStatusBar("Calibration error!", isError = true)
                    isLightWeight -> updateStatusBar("Weight too light", isError = true)
                    else -> updateStatusBar("Ready", isError = false)
                }
            }
        }
        override fun getPrice(
            net: Int,
            tare: Int,
            unit: Int,
            unitPrice: String?,
            totalPrice: String?,
            isStable: Boolean,
            isLightWeight: Boolean
        ) {
            // Not used for basic weighing, but could be shown if needed
        }
    }
}

// Singleton to allow MainActivity to forward weight to WebViewActivity
object WebViewActivitySingleton {
    private var activity: WebViewActivity? = null
    private var mainActivity: MainActivity? = null
    
    fun register(activity: WebViewActivity) { this.activity = activity }
    fun unregister(activity: WebViewActivity) { if (this.activity == activity) this.activity = null }
    fun updateWeight(weight: String) { activity?.updateWeight(weight) }
    
    fun registerMainActivity(mainActivity: MainActivity) { this.mainActivity = mainActivity }
    fun unregisterMainActivity(mainActivity: MainActivity) { if (this.mainActivity == mainActivity) this.mainActivity = null }
    fun updatePrinterStatus(connected: Boolean) { mainActivity?.updatePrinterStatus(connected) }
}
