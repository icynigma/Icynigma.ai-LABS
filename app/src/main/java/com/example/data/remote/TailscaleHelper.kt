package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.util.Locale

data class TailscaleProbeResult(
    val normalizedUrl: String,
    val isReachable: Boolean,
    val latencyMs: Long,
    val message: String
)

/**
 * Tailscale mesh networking helper for connecting Icynigma.ai directly to remote
 * Ollama, llama-server, or headless Termux nodes over MagicDNS (*.ts.net) or
 * RFC 6598 CGNAT Tailscale IPs (100.64.0.0/10).
 */
object TailscaleHelper {
    const val DEFAULT_OLLAMA_PORT = 11434
    const val DEFAULT_LLAMA_SERVER_PORT = 8080

    /**
     * Returns true if [rawHostOrUrl] targets a Tailscale MagicDNS hostname (`*.ts.net`)
     * or an IPv4 address within the Tailscale CGNAT range (`100.64.0.0/10`).
     */
    fun isTailscaleHost(rawHostOrUrl: String?): Boolean {
        val raw = rawHostOrUrl?.trim().orEmpty()
        if (raw.isEmpty()) return false
        val host = extractHost(raw).lowercase(Locale.US)
        if (host.isEmpty()) return false
        if (host == "ts.net" || host.endsWith(".ts.net")) return true
        return isTailscaleCgnatIpv4(host)
    }

    /**
     * Checks whether [ip] lies in `100.64.0.0/10` (second octet 64..127 inclusive).
     */
    fun isTailscaleCgnatIpv4(ip: String): Boolean {
        val parts = ip.trim().split('.')
        if (parts.size != 4) return false
        val octets = parts.map { part ->
            if (part.isEmpty() || part.length > 3) return false
            part.toIntOrNull()?.takeIf { it in 0..255 } ?: return false
        }
        return octets[0] == 100 && octets[1] in 64..127
    }

    /**
     * Normalizes a Tailscale MagicDNS name, Tailscale IP, or full URL into a ready-to-call base URL.
     * - Bare `*.ts.net` hostnames default to `https://` (recommended via `tailscale serve https`).
     * - Bare `100.x.y.z` IPs default to `http://<ip>:<defaultPort>` (or keep explicit port).
     */
    fun normalizeTailscaleOllamaUrl(
        rawHostOrIp: String,
        defaultPort: Int = DEFAULT_OLLAMA_PORT
    ): String {
        val trimmed = rawHostOrIp.trim().trimEnd('/')
        if (trimmed.isEmpty()) return ""
        val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        if (hasScheme) {
            return trimmed
        }
        val safePort = defaultPort.coerceIn(1, 65535)
        val hasExplicitPort = Regex(":\\d{1,5}(/.*)?$").containsMatchIn(trimmed)
        val hostLower = extractHost(trimmed).lowercase(Locale.US)
        return when {
            hostLower.endsWith(".ts.net") || hostLower == "ts.net" -> "https://$trimmed"
            isTailscaleCgnatIpv4(hostLower) -> {
                if (hasExplicitPort) "http://$trimmed" else "http://$trimmed:$safePort"
            }
            else -> {
                if (hasExplicitPort) "https://$trimmed" else "https://$trimmed:$safePort"
            }
        }
    }

    /**
     * Returns true if Android currently reports an active VPN transport (e.g. Tailscale app tunnel).
     */
    fun isVpnTransportActive(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return@runCatching false
            @Suppress("DEPRECATION")
            val activeCap = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) }
            if (activeCap?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) {
                return@runCatching true
            }
            cm.allNetworks.any { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            }
        }.getOrDefault(false)
    }

    /**
     * Probes TCP reachability against a Tailscale endpoint URL honestly with latency measurement.
     */
    suspend fun probeTailscaleEndpoint(
        rawHostOrUrl: String,
        defaultPort: Int = DEFAULT_OLLAMA_PORT,
        timeoutMs: Int = 1200
    ): TailscaleProbeResult = withContext(Dispatchers.IO) {
        val normalized = normalizeTailscaleOllamaUrl(rawHostOrUrl, defaultPort)
        if (normalized.isBlank()) {
            return@withContext TailscaleProbeResult(
                normalizedUrl = "",
                isReachable = false,
                latencyMs = 0L,
                message = "Enter a Tailscale IP (100.x.y.z) or MagicDNS host (*.ts.net)."
            )
        }
        val uri = runCatching { URI(normalized) }.getOrNull()
        val host = uri?.host
        if (host.isNullOrBlank()) {
            return@withContext TailscaleProbeResult(
                normalizedUrl = normalized,
                isReachable = false,
                latencyMs = 0L,
                message = "Invalid Tailscale host format: $rawHostOrUrl"
            )
        }
        val port = when {
            uri.port > 0 -> uri.port
            uri.scheme.equals("https", ignoreCase = true) -> 443
            else -> defaultPort
        }
        val start = System.currentTimeMillis()
        try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            TailscaleProbeResult(
                normalizedUrl = normalized,
                isReachable = true,
                latencyMs = elapsed,
                message = "Tailscale node reachable at $host:$port (${elapsed}ms)"
            )
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - start).coerceAtLeast(0L)
            val reason = e.message?.takeIf { it.isNotBlank() } ?: e::class.java.simpleName
            TailscaleProbeResult(
                normalizedUrl = normalized,
                isReachable = false,
                latencyMs = elapsed,
                message = "Tailscale node unreachable ($host:$port): $reason"
            )
        }
    }

    private fun extractHost(raw: String): String {
        val withScheme = if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
            raw
        } else {
            "http://$raw"
        }
        val parsed = runCatching { URI(withScheme).host }.getOrNull()
        if (!parsed.isNullOrBlank()) return parsed
        return raw.substringBefore('/').substringBefore(':').trim()
    }
}
