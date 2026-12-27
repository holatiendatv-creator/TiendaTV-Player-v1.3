package com.tiendatv.player.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build

data class DeviceNetworkInfo(
    val transportLabel: String = "Unknown",
    val wifiDetails: String = "",
    val vpnActive: Boolean = false
) {
    fun formattedSummary(): String = buildString {
        append(transportLabel)
        if (wifiDetails.isNotBlank()) {
            append(" (")
            append(wifiDetails)
            append(")")
        }
        append(" | VPN: ")
        append(if (vpnActive) "ON" else "OFF")
    }
}

/**
 * API-safe (minSdk 21+) hardware network inspector:
 * Reports Wi-Fi band (2.4 / 5 GHz), RSSI signal dBm, link speed Mbps, Ethernet vs Wi-Fi, and VPN status.
 */
object NetworkProbe {
    @Suppress("DEPRECATION")
    fun inspect(context: Context): DeviceNetworkInfo = runCatching {
        val appCtx = context.applicationContext
        val cm = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return DeviceNetworkInfo()

        var isWifi = false
        var isEthernet = false
        var isCellular = false
        var vpnActive = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val active = cm.activeNetwork
            val caps = if (active != null) cm.getNetworkCapabilities(active) else null
            if (caps != null) {
                isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
                isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                vpnActive = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            }
            // Also scan all networks in case VPN runs alongside Wi-Fi/Ethernet
            if (!vpnActive) {
                cm.allNetworks.forEach { net ->
                    val nc = cm.getNetworkCapabilities(net)
                    if (nc?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                        vpnActive = true
                    }
                }
            }
        } else {
            val info = cm.activeNetworkInfo
            when (info?.type) {
                ConnectivityManager.TYPE_WIFI -> isWifi = true
                ConnectivityManager.TYPE_ETHERNET -> isEthernet = true
                ConnectivityManager.TYPE_MOBILE -> isCellular = true
                ConnectivityManager.TYPE_VPN -> vpnActive = true
            }
        }

        var transport = when {
            isEthernet -> "Ethernet"
            isWifi -> "Wi-Fi"
            isCellular -> "Cellular"
            else -> "Offline"
        }

        var wifiDetails = ""
        if (isWifi) {
            runCatching {
                val wm = appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val wi = wm?.connectionInfo
                if (wi != null) {
                    val parts = mutableListOf<String>()
                    val freq = wi.frequency
                    if (freq >= 4900) {
                        transport = "Wi-Fi 5GHz"
                    } else if (freq in 2400..2500) {
                        transport = "Wi-Fi 2.4GHz"
                    }
                    val rssi = wi.rssi
                    if (rssi in -120..-1) {
                        parts += "${rssi}dBm"
                    }
                    val link = wi.linkSpeed
                    if (link > 0) {
                        parts += "${link}Mbps"
                    }
                    wifiDetails = parts.joinToString(" · ")
                }
            }
        }

        DeviceNetworkInfo(
            transportLabel = transport,
            wifiDetails = wifiDetails,
            vpnActive = vpnActive
        )
    }.getOrDefault(DeviceNetworkInfo())
}
