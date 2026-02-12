//package com.example.qrscannerapp
//
//import android.bluetooth.BluetoothAdapter
//import android.bluetooth.BluetoothDevice
//import android.bluetooth.BluetoothSocket
//import android.os.Handler
//import android.os.Looper
//import android.util.Log
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.withContext
//import java.io.IOException
//import java.io.OutputStream
//import java.util.*
//
//class BluetoothHelper {
//
//    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
//    private var socket: BluetoothSocket? = null
//    private var outputStream: OutputStream? = null
//
//    private val deviceName = "JDY-31-SPP"
//    private val uuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
//
//    suspend fun connect(): Boolean {
//        return withContext(Dispatchers.IO) {
//            disconnect()
//            if (adapter == null || !adapter.isEnabled) return@withContext false
//
//            val device: BluetoothDevice? = adapter.bondedDevices.find { it.name == deviceName }
//            if (device == null) return@withContext false
//
//            adapter.cancelDiscovery()
//            repeat(3) { attempt ->
//                try {
//                    socket = device.createRfcommSocketToServiceRecord(uuid)
//                    socket?.connect()
//                    outputStream = socket?.outputStream
//                    Log.d("Bluetooth", "✅ Connected (attempt ${attempt + 1})")
//                    return@withContext true
//                } catch (e: IOException) {
//                    Log.e("Bluetooth", "Attempt ${attempt + 1} failed: ${e.message}")
//                    disconnect()
//                    Thread.sleep(500)
//                }
//            }
//            false
//        }
//    }
//
//    suspend fun ensureConnectedAndTrigger(relayNumber: Int): Boolean {
//        return withContext(Dispatchers.IO) {
//            if (!isConnected()) if (!connect()) return@withContext false
//            if (!testConnection()) if (!connect()) return@withContext false
//            controlRelayWithAutoOff(relayNumber)
//            true
//        }
//    }
//
//    private fun testConnection(): Boolean = try {
//        outputStream?.write(0x00)
//        true
//    } catch (e: IOException) { false }
//
//    fun controlRelayWithAutoOff(relayNumber: Int) {
//        controlRelay(relayNumber, true)
//        Handler(Looper.getMainLooper()).postDelayed({ controlRelay(relayNumber, false) }, 500)
//    }
//
//    fun controlRelay(relayNumber: Int, isOn: Boolean) {
//        val checksum: Byte = when (relayNumber) {
//            1 -> if (isOn) 0xA2.toByte() else 0xA1.toByte()
//            2 -> if (isOn) 0xA4.toByte() else 0xA3.toByte()
//            else -> return
//        }
//        val onOffByte: Byte = if (isOn) 0x01.toByte() else 0x00.toByte()
//        val command = byteArrayOf(0xA0.toByte(), relayNumber.toByte(), onOffByte, checksum)
//        try {
//            socket?.outputStream?.write(command)
//            socket?.outputStream?.flush()
//            Log.d("Bluetooth", "Sent relay command: ${command.joinToString()}")
//        } catch (e: IOException) {
//            Log.e("Bluetooth", "Send failed: ${e.message}")
//            disconnect()
//        }
//    }
//
//    fun disconnect() {
//        try { outputStream?.close(); socket?.close() } catch (e: IOException) { }
//        outputStream = null; socket = null
//    }
//
//    fun isConnected(): Boolean = socket?.isConnected == true && outputStream != null
//}


package com.example.qrscannerapp

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.RequiresApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.OutputStream
import java.util.*

class BluetoothHelper {

    private val adapter: BluetoothAdapter? = BluetoothAdapter.getDefaultAdapter()
    private var socket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null

    private val deviceName = "JDY-31-SPP"
    private val uuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun connect(): Boolean {
        disconnect()
        try {
            if (adapter == null) {
                Log.e("Bluetooth", "Device doesn't support Bluetooth")
                return false
            }
            if (!adapter.isEnabled) {
                Log.e("Bluetooth", "Bluetooth is disabled")
                return false
            }

            val device: BluetoothDevice? = adapter.bondedDevices.firstOrNull { it.name == deviceName }
            if (device == null) {
                Log.e("Bluetooth", "Device not paired: $deviceName")
                return false
            }

            if (adapter.isDiscovering) adapter.cancelDiscovery()
            Log.d("Bluetooth", "🔗 Connecting to $deviceName ...")

            repeat(3) { attempt ->
                try {
                    socket = device.createRfcommSocketToServiceRecord(uuid)
                    socket?.connect()
                    outputStream = socket?.outputStream
                    Log.d("Bluetooth", "✅ Connected (attempt ${attempt + 1})")
                    return true
                } catch (e: IOException) {
                    Log.e("Bluetooth", "Attempt ${attempt + 1} failed: ${e.message}")
                    disconnect()
                    Thread.sleep(500)
                }
            }

        } catch (e: Exception) {
            Log.e("Bluetooth", "Connection error: ${e.message}")
        }
        return false
    }

    suspend fun ensureConnectedAndTrigger(relayNumber: Int): Boolean {
        return withContext(Dispatchers.IO) {
            if (!isConnected()) {
                Log.d("Bluetooth", "Socket not connected → reconnecting...")
                if (!connect()) return@withContext false
            }

            if (!testConnection()) {
                Log.w("Bluetooth", "Socket stale → reconnecting...")
                if (!connect()) return@withContext false
            }

            controlRelayWithAutoOff(relayNumber)
            true
        }
    }

    private fun testConnection(): Boolean {
        return try {
            outputStream?.write(0x00)
            true
        } catch (e: IOException) {
            false
        }
    }

    fun controlRelayWithAutoOff(relayNumber: Int) {
        controlRelay(relayNumber, true)
        Handler(Looper.getMainLooper()).postDelayed({
            controlRelay(relayNumber, false)
        }, 500)
    }

    fun controlRelay(relayNumber: Int, isOn: Boolean) {
        val checksum: Byte = when (relayNumber) {
            1 -> if (isOn) 0xA2.toByte() else 0xA1.toByte()
            2 -> if (isOn) 0xA4.toByte() else 0xA3.toByte()
            else -> return
        }
        val onOffByte: Byte = if (isOn) 0x01 else 0x00
        val command = byteArrayOf(0xA0.toByte(), relayNumber.toByte(), onOffByte, checksum)

        try {
            socket?.outputStream?.write(command)
            socket?.outputStream?.flush()
            Log.d("Bluetooth", "Sent relay command: ${command.joinToString()}")
        } catch (e: IOException) {
            Log.e("Bluetooth", "Send failed: ${e.message}")
            disconnect()
        }
    }

    fun disconnect() {
        try {
            outputStream?.close()
            socket?.close()
        } catch (e: IOException) {
            Log.e("Bluetooth", "Disconnect error: ${e.message}")
        } finally {
            outputStream = null
            socket = null
        }
    }

    fun isConnected(): Boolean {
        return socket?.isConnected == true && outputStream != null
    }
}
