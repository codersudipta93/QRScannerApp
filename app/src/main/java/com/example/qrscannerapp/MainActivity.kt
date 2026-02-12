package com.example.qrscannerapp

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.qrscannerapp.ui.theme.QRScannerAppTheme
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.*
import android.content.Intent
class MainActivity : ComponentActivity() {

    private val bluetoothHelper = BluetoothHelper()
    private var decryptedResult by mutableStateOf("")
    private var connectionStatus by mutableStateOf("Connecting...")  // Live status
    private var reconnectJob: Job? = null
    private lateinit var dbHelper: DatabaseHelper
    private var InvalidQRResult by mutableStateOf("")



//    private val barcodeLauncher = registerForActivityResult(ScanContract()) { result ->
//        if (result.contents != null) {
//            val scannedText = result.contents
//            Log.d("QR_RESULT", "Raw: $scannedText")
//
//            val decrypted = AESUtil.decrypt(scannedText, "b2df428b9929d3aie7c598bbf4awfis@")
//            decryptedResult = decrypted
//            Log.d("QR_RESULT", "Decrypted: $decrypted")
//
//            CoroutineScope(Dispatchers.IO).launch {
//                val success = bluetoothHelper.ensureConnectedAndTrigger(1)
//                withContext(Dispatchers.Main) {
//                    connectionStatus = if (success) "Connected ✅" else "Not Connected ❌"
//                }
//            }
//        }
//    }



    // ✅ Add this inside MainActivity (before saveScanLog)
    private fun validateQrExpiry(qrText: String): Boolean {
        try {
            // Example decrypted format: "245098|2025-10-11 16:00:00"
            val parts = qrText.split("|")
            if (parts.size < 2) return false

            val dateTimeStr = parts[1].trim()
            val sdf = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault())
            sdf.timeZone = java.util.TimeZone.getDefault()

            val qrDate = sdf.parse(dateTimeStr)
            val now = java.util.Date()

            android.util.Log.d("QR_CHECK", "QR Date: $qrDate | Current: $now")

            // ✅ Allow only if QR time >= current time (not expired)
            return qrDate != null && !qrDate.before(now)
        } catch (e: Exception) {
            android.util.Log.e("QR_CHECK", "Error parsing date: ${e.message}")
        }
        return false
    }

    // ✅ Custom Red Toast Function
    private fun showRedToast(message: String) {
        val toast = android.widget.Toast.makeText(this, message, android.widget.Toast.LENGTH_LONG)

        // Create a custom red background TextView
        val view = android.widget.TextView(this).apply {
            text = message
            setBackgroundColor(android.graphics.Color.parseColor("#D32F2F")) // red color
            setTextColor(android.graphics.Color.WHITE)
            textSize = 18f
            setPadding(40, 20, 40, 20)
        }

        toast.view = view
        toast.duration = android.widget.Toast.LENGTH_LONG
        toast.show()

        // Extend display duration manually (~3 seconds total)
        android.os.Handler(mainLooper).postDelayed({
            toast.show()
        }, 1500)
    }


    private val barcodeLauncher = registerForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            val scannedText = result.contents
            Log.d("QR_RESULT", "Raw: $scannedText")

            val decrypted = try {
                AESUtil.decrypt(scannedText, "b2df428b9929d3aie7c598bbf4awfis@")
            } catch (e: Exception) {
                Log.e("QR_RESULT", "Decrypt failed: ${e.message}")
                null
            }

//            if (decrypted != null) {
//                decryptedResult = decrypted
//                Log.d("QR_RESULT", "Decrypted: $decrypted")
//                saveScanLog(decrypted)
//                // ✅ Only trigger relay if decryption succeeded
//                CoroutineScope(Dispatchers.IO).launch {
//                    val success = bluetoothHelper.ensureConnectedAndTrigger(1)
//                    withContext(Dispatchers.Main) {
//                        connectionStatus = if (success) "Connected ✅" else "Not Connected ❌"
//                    }
//                }
//            } else {
//                decryptedResult = "Decryption Failed!"
//                Log.e("QR_RESULT", "Relay command not sent because decryption failed")
//                // ❌ Do NOT call ensureConnectedAndTrigger here
//               // saveScanLog("Decryption Failed!")
//            }



            if (decrypted != null) {
                decryptedResult = decrypted
                Log.d("QR_RESULT", "Decrypted: $decrypted")
                saveScanLog(decrypted)

                // ✅ Check QR Expiry
                val isValid = validateQrExpiry(decrypted)

                if (isValid) {
                    // ✅ Only trigger relay if time not expired
                    CoroutineScope(Dispatchers.IO).launch {
                        val success = bluetoothHelper.ensureConnectedAndTrigger(1)
                        withContext(Dispatchers.Main) {
                            connectionStatus = if (success) "Connected ✅" else "Not Connected ❌"
                        }
                    }
                } else {
                    // ❌ Expired QR: Show alert and stop
                    //decryptedResult = "Sorry, QR Expired"
                    Log.w("QR_RESULT", "QR Expired — No relay trigger")
                    saveScanLog(decrypted +" - QR Expired")

                    CoroutineScope(Dispatchers.Main).launch {
                        showRedToast("❌ Sorry, QR Expired!")
                    }
                }
            } else {
                decryptedResult = "Decryption Failed!"
                Log.e("QR_RESULT", "Relay command not sent because decryption failed")
               // saveScanLog("Decryption Failed!")
            }

        }
    }

    private fun saveScanLog(text: String) {
        val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
        dbHelper.insertLog(text, time)
    }

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            Log.d("Permissions", "Granted: $permissions")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dbHelper = DatabaseHelper(this)
        requestPermissionsIfNeeded()
        CoroutineScope(Dispatchers.IO).launch { tryConnect() }

        setContent {
            QRScannerAppTheme {
                QRScannerScreen(
                    onScanClick = { startScanner() },
                    result = decryptedResult,
                    connectionStatus = connectionStatus,
                    onViewLogsClick = {   // ✅ add this block
                        startActivity(Intent(this, LogActivity::class.java))
                    }
                )
            }
        }
    }

    private fun requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val required = arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
            val missing = required.filter {
                checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
            }
            if (missing.isNotEmpty()) requestPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    private suspend fun tryConnect() {
        withContext(Dispatchers.Main) { connectionStatus = "Connecting..." }
        val connected = bluetoothHelper.connect()
        withContext(Dispatchers.Main) {
            connectionStatus = if (connected) "Connected ✅" else "Not Connected ❌"
        }

        if (!connected && reconnectJob?.isActive != true) {
            reconnectJob = CoroutineScope(Dispatchers.IO).launch {
                delay(5000)
                tryConnect()
            }
        }
    }

    private fun startScanner() {
        val options = ScanOptions().apply {
            setPrompt("Scan a QR code")
            setCameraId(1)
            setBeepEnabled(true)
            setOrientationLocked(true)
            setCaptureActivity(CustomCaptureActivity::class.java)
        }
        barcodeLauncher.launch(options)
    }

    override fun onDestroy() {
        super.onDestroy()
        bluetoothHelper.disconnect()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QRScannerScreen(onScanClick: () -> Unit, result: String?, connectionStatus: String, onViewLogsClick: () -> Unit ) {
    Scaffold(
        topBar = { CenterAlignedTopAppBar(title = { Text("QR Scanner") }) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = connectionStatus, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(16.dp))
            Button(onClick = onScanClick, enabled = connectionStatus == "Connected ✅") {
                Text("Scan QR Code")
            }

            // WITHOUT RELAY DEVICE
//            Button(onClick = onScanClick) {
//                Text("Scan QR Code")
//            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(text =  result ?: "No result yet")
            Spacer(modifier = Modifier.height(24.dp))

            Button(onClick = onViewLogsClick) {
                Text("View Logs")
            }
        }
    }
}
