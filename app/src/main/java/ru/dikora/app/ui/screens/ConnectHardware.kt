package ru.dikora.app.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import java.util.Locale

data class ConnectHardwareReport(val usbHost: Boolean, val ble: Boolean, val devices: List<String>)
/** Read-only Android diagnostics. No scanning, pairing, USB claims or permissions requested. */
fun inspectConnectHardware(context: Context): ConnectHardwareReport {
    val pm=context.packageManager
    val host=pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    val ble=pm.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
    val usb=context.getSystemService(Context.USB_SERVICE) as? UsbManager
    val devices=usb?.deviceList?.values.orEmpty().map { d ->
        String.format(Locale.ROOT,"VID %04X · PID %04X", d.vendorId,d.productId)
    }.sorted().take(32)
    return ConnectHardwareReport(host,ble,devices)
}

/** Only already bonded devices; no scan, pairing or GATT session. */
@Suppress("MissingPermission")
fun pairedConnectDevices(context: Context): List<String> {
    if (android.os.Build.VERSION.SDK_INT >= 31 && context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return emptyList()
    val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
    return manager?.adapter?.bondedDevices.orEmpty().map { it.name?.take(80)?.ifBlank { "Без имени" } ?: "Без имени" }.sorted().take(50)
}
