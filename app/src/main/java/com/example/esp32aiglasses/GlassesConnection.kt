package com.example.esp32aiglasses

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.HttpURLConnection
import java.net.URL

internal fun verifyGlasses(captureUrl: String, address: String) {
    require(address.matches(Regex("(?i)[0-9a-f]{2}(:[0-9a-f]{2}){5}"))) { "Select your glasses first" }
    val capture = URL(captureUrl)
    require(capture.protocol == "http" && capture.path == "/capture" && capture.userInfo == null)
    val connection = URL(capture.protocol, capture.host, 82, "/awake").openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.setRequestProperty("X-Monologue-Device", address)
        connection.instanceFollowRedirects = false
        connection.connectTimeout = 4000
        connection.readTimeout = 4000
        check(connection.responseCode == 200 && connection.getHeaderField("X-Monologue-Device").equals(address, ignoreCase = true)) { "Glasses identity not verified. Update firmware and reconnect." }
    } finally { connection.disconnect() }
}

internal suspend fun awaitCameraUrl(ble: BleManager, address: String): String {
    repeat(30) {
        val reply = withTimeoutOrNull(1000L) { ble.waitForStatusMessage() } ?: ble.readStatusValue()
        if (reply.startsWith("WIFI_CONNECTED:") || reply.startsWith("WIFI_IP:")) {
            val url = if (reply.startsWith("WIFI_IP:")) "http://${reply.substringAfter(':').trim()}/capture"
                else reply.substringAfter(':').trim()
            withContext(Dispatchers.IO) { verifyGlasses(url, address) }
            return url
        }
        if (reply == "WIFI_FAILED") return ""
    }
    return ""
}
