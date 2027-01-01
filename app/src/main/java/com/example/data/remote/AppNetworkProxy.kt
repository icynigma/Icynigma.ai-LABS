package com.example.data.remote

import okhttp3.OkHttpClient
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Shared dynamic proxy configuration allowing any HTTP/AI/MCP/Web call across Icynigma.ai
 * to route seamlessly through a local Tor SOCKS5 daemon (`127.0.0.1:9050` by default)
 * while bypassing Tor for local loopback/LAN servers like Ollama and llama-server.
 */
object AppNetworkProxy {
    @Volatile
    var isTorEnabled: Boolean = false

    @Volatile
    var torSocksPort: Int = 9050

    fun configure(enabled: Boolean, port: Int = 9050) {
        isTorEnabled = enabled
        torSocksPort = port.coerceIn(1024, 65535)
    }

    fun isLocalHost(host: String?): Boolean {
        val h = host?.lowercase().orEmpty()
        return h.isBlank() ||
            h == "localhost" ||
            h == "127.0.0.1" ||
            h == "10.0.2.2" ||
            h.startsWith("192.168.") ||
            h.startsWith("10.") ||
            h.endsWith(".local") ||
            TailscaleHelper.isTailscaleHost(h)
    }

    private val dynamicProxySelector = object : ProxySelector() {
        override fun select(uri: URI?): MutableList<Proxy> {
            val host = uri?.host
            if (!isTorEnabled || isLocalHost(host)) {
                return mutableListOf(Proxy.NO_PROXY)
            }
            return mutableListOf(
                Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", torSocksPort))
            )
        }

        override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) {
            // Leave fallback handling to callers so offline errors trigger clean response
        }
    }

    fun buildClient(
        connectTimeoutMs: Long = 10_000L,
        readTimeoutMs: Long = 35_000L,
        writeTimeoutMs: Long = 15_000L
    ): OkHttpClient = OkHttpClient.Builder()
        .proxySelector(dynamicProxySelector)
        .connectTimeout(connectTimeoutMs, TimeUnit.MILLISECONDS)
        .readTimeout(readTimeoutMs, TimeUnit.MILLISECONDS)
        .writeTimeout(writeTimeoutMs, TimeUnit.MILLISECONDS)
        .build()
}
