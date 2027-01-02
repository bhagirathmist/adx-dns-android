package com.shielddns.adblock.core

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import javax.net.SocketFactory

data class ResolveResult(
    val response: ByteArray?,
    val fromCache: Boolean,
    val fromStaleCache: Boolean = false,
)

/**
 * High-speed DNS resolver designed specifically for zero-lag OTT streaming:
 * - Static DoH bootstrap IPs (prevents recursive DNS stalls)
 * - DoH circuit breaker (falls straight back to fast UDP if DoH is blocked/slow)
 * - Hedged dual-upstream UDP racing (primary + secondary after 180ms, first reply wins)
 * - CDN-aware ISP/router DNS integration for Auto Fastest mode
 * - 2,048-entry cache with Stale-While-Revalidate (instant <1ms repeat lookups)
 * - In-flight query coalescing (deduplicates concurrent identical requests)
 */
class UpstreamResolver(
    private val protectSocket: (Socket) -> Boolean,
    private val protectDatagram: (DatagramSocket) -> Boolean,
) {
    private class CacheEntry(
        val response: ByteArray,
        val expiresAtMs: Long,
        val staleUntilMs: Long,
    )

    private val bgScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheLock = Any()
    private val dnsCache = object : LinkedHashMap<String, CacheEntry>(512, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
            return size > MAX_CACHE_ENTRIES
        }
    }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ByteArray?>>()
    private val networkDnsServers = AtomicReference<List<String>>(emptyList())

    // DoH circuit breaker: avoids stalling every query on networks that throttle/block DoH
    private val dohConsecutiveFailures = AtomicInteger(0)
    private val dohCooldownUntilMs = AtomicLong(0L)

    private val dohMediaType = "application/dns-message".toMediaType()

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(1800, TimeUnit.MILLISECONDS)
        .readTimeout(2200, TimeUnit.MILLISECONDS)
        .writeTimeout(1800, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .dns(BootstrapDohDns())
        .socketFactory(ProtectedSocketFactory(protectSocket))
        .build()

    fun updateUnderlyingDnsServers(servers: List<String>) {
        // Put IPv4 servers first to avoid broken-IPv6 router delays
        val cleaned = servers
            .map { it.trim() }
            .filter {
                it.isNotEmpty() &&
                    !it.startsWith("192.0.2.") &&
                    !it.startsWith("198.51.100.") &&
                    !it.startsWith("203.0.113.") &&
                    !it.startsWith("10.111.222.") &&
                    !it.startsWith("2001:db8:") &&
                    !it.startsWith("fd12:3456:789a:") &&
                    it != "127.0.0.1" &&
                    it != "::1"
            }
            .sortedBy { if (it.contains(':')) 1 else 0 }
            .distinct()
        networkDnsServers.set(cleaned)
    }

    fun clearCache() {
        synchronized(cacheLock) {
            dnsCache.clear()
        }
        dohConsecutiveFailures.set(0)
        dohCooldownUntilMs.set(0L)
    }

    suspend fun resolve(
        question: DnsQuestion,
        rawQuery: ByteArray,
        preset: UpstreamPreset,
        customValue: String,
        enableCache: Boolean,
    ): ResolveResult {
        val cacheKey = "${question.domain}|${question.qType}|${question.qClass}"
        val now = System.currentTimeMillis()

        if (enableCache) {
            val cached = synchronized(cacheLock) { dnsCache[cacheKey] }
            if (cached != null) {
                if (cached.expiresAtMs > now) {
                    return ResolveResult(
                        response = DnsPacket.patchTransactionId(cached.response, question.transactionId),
                        fromCache = true,
                    )
                }
                if (cached.staleUntilMs > now) {
                    // Stale-While-Revalidate: return instantly and refresh quietly in background
                    bgScope.launch {
                        fetchAndStore(cacheKey, rawQuery, preset, customValue, enableCache = true)
                    }
                    return ResolveResult(
                        response = DnsPacket.patchTransactionId(cached.response, question.transactionId),
                        fromCache = true,
                        fromStaleCache = true,
                    )
                }
            }
        }

        // In-flight coalescing so concurrent duplicate queries only hit upstream once
        val newDeferred = CompletableDeferred<ByteArray?>()
        val existing = inFlight.putIfAbsent(cacheKey, newDeferred)
        if (existing != null) {
            val shared = existing.await()
            return ResolveResult(
                response = shared?.let { DnsPacket.patchTransactionId(it, question.transactionId) },
                fromCache = false,
            )
        }

        var fresh: ByteArray? = null
        try {
            fresh = fetchAndStore(cacheKey, rawQuery, preset, customValue, enableCache)
        } finally {
            inFlight.remove(cacheKey, newDeferred)
            newDeferred.complete(fresh)
        }

        return ResolveResult(
            response = fresh?.let { DnsPacket.patchTransactionId(it, question.transactionId) },
            fromCache = false,
        )
    }

    private suspend fun fetchAndStore(
        cacheKey: String,
        rawQuery: ByteArray,
        preset: UpstreamPreset,
        customValue: String,
        enableCache: Boolean,
    ): ByteArray? {
        val targetDohUrl = resolveDohUrl(preset, customValue)
        val udpTargets = resolveUdpTargets(preset, customValue)

        var response: ByteArray? = null
        val now = System.currentTimeMillis()
        if (targetDohUrl != null && now >= dohCooldownUntilMs.get()) {
            val start = System.currentTimeMillis()
            response = queryDoh(targetDohUrl, rawQuery)
            val took = System.currentTimeMillis() - start
            if (response != null) {
                dohConsecutiveFailures.set(0)
            } else if (dohConsecutiveFailures.incrementAndGet() >= 2 || took >= 1700L) {
                // Temporarily bypass broken/slow DoH so OTT apps never stall
                dohCooldownUntilMs.set(System.currentTimeMillis() + DOH_COOLDOWN_MS)
            }
        }

        if (response == null) {
            response = queryUdpHedged(udpTargets, rawQuery)
        }

        if (response != null && enableCache) {
            val ttlSec = DnsPacket.extractCacheTtlSeconds(response)
            if (ttlSec > 0) {
                val ts = System.currentTimeMillis()
                synchronized(cacheLock) {
                    dnsCache[cacheKey] = CacheEntry(
                        response = response.copyOf(),
                        expiresAtMs = ts + (ttlSec * 1000L),
                        staleUntilMs = ts + (ttlSec * 1000L) + STALE_GRACE_MS,
                    )
                }
            }
        }
        return response
    }

    private fun resolveDohUrl(preset: UpstreamPreset, customValue: String): String? {
        if (preset == UpstreamPreset.CUSTOM) {
            val trimmed = customValue.trim()
            return if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else null
        }
        return if (preset.isDoh && preset.dohUrl.isNotBlank()) preset.dohUrl else null
    }

    private fun resolveUdpTargets(preset: UpstreamPreset, customValue: String): List<String> {
        if (preset == UpstreamPreset.AUTO_FASTEST) {
            val list = mutableListOf<String>()
            // Prefer ISP/router DNS first so OTT CDNs pick the nearest local edge!
            list.addAll(networkDnsServers.get().take(2))
            list.add("8.8.8.8")
            list.add("1.1.1.1")
            return list.distinct().take(3)
        }
        if (preset == UpstreamPreset.CUSTOM) {
            val trimmed = customValue.trim()
            if (trimmed.isNotEmpty() && !trimmed.startsWith("http", ignoreCase = true)) {
                return listOf(trimmed, "8.8.8.8", "1.1.1.1").distinct()
            }
        }
        return listOf(preset.udpIp, preset.secondaryUdpIp).distinct()
    }

    private fun queryDoh(url: String, rawQuery: ByteArray): ByteArray? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-message")
                .post(rawQuery.toRequestBody(dohMediaType))
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size >= DnsPacket.HEADER_SIZE) bytes else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Hedged UDP query racing: starts with the fastest/primary target; if no reply
     * arrives within 180ms, races the backup target in parallel and returns whichever
     * answers first.
     */
    private suspend fun queryUdpHedged(targets: List<String>, rawQuery: ByteArray): ByteArray? {
        if (targets.isEmpty()) return null
        if (targets.size == 1) return queryUdpSingle(targets[0], rawQuery, timeoutMs = 1500)

        val winner = CompletableDeferred<ByteArray?>()
        val remaining = AtomicInteger(targets.size)

        targets.forEachIndexed { index, ip ->
            bgScope.launch {
                if (index > 0) {
                    kotlinx.coroutines.delay(index * 180L)
                    if (winner.isCompleted) {
                        if (remaining.decrementAndGet() == 0 && !winner.isCompleted) winner.complete(null)
                        return@launch
                    }
                }
                val res = queryUdpSingle(ip, rawQuery, timeoutMs = 1500)
                if (res != null && !winner.isCompleted) {
                    winner.complete(res)
                }
                if (remaining.decrementAndGet() == 0 && !winner.isCompleted) {
                    winner.complete(null)
                }
            }
        }

        return winner.await()
    }

    private fun queryUdpSingle(serverIp: String, rawQuery: ByteArray, timeoutMs: Int): ByteArray? {
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket()
            socket.soTimeout = timeoutMs
            protectDatagram(socket)

            val address = InetAddress.getByName(serverIp)
            socket.send(DatagramPacket(rawQuery, rawQuery.size, address, 53))

            val buffer = ByteArray(4096)
            val recvPacket = DatagramPacket(buffer, buffer.size)
            socket.receive(recvPacket)
            if (recvPacket.length >= DnsPacket.HEADER_SIZE) {
                buffer.copyOf(recvPacket.length)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }

    fun shutdown() {
        clearCache()
        bgScope.cancel()
        try {
            httpClient.dispatcher.executorService.shutdown()
            httpClient.connectionPool.evictAll()
        } catch (_: Exception) {
        }
    }

    /**
     * Static IPv4 bootstrap addresses for popular DoH providers so OkHttp never
     * stalls waiting on a system DNS resolution during cold start.
     */
    private class BootstrapDohDns : Dns {
        private val staticMap = mapOf(
            "cloudflare-dns.com" to listOf("1.1.1.1", "1.0.0.1"),
            "one.one.one.one" to listOf("1.1.1.1", "1.0.0.1"),
            "dns.google" to listOf("8.8.8.8", "8.8.4.4"),
            "dns.quad9.net" to listOf("9.9.9.9", "149.112.112.112"),
            "dns.adguard-dns.com" to listOf("94.140.14.14", "94.140.15.15"),
        )

        override fun lookup(hostname: String): List<InetAddress> {
            val ips = staticMap[hostname.lowercase()]
            if (ips != null) {
                return ips.mapNotNull { ip ->
                    try {
                        Inet4Address.getByName(ip)
                    } catch (_: Exception) {
                        null
                    }
                }.ifEmpty { Dns.SYSTEM.lookup(hostname) }
            }
            return Dns.SYSTEM.lookup(hostname)
        }
    }

    private class ProtectedSocketFactory(
        private val protector: (Socket) -> Boolean,
    ) : SocketFactory() {
        private val delegate = getDefault()

        override fun createSocket(): Socket = delegate.createSocket().also { protector(it) }
        override fun createSocket(host: String?, port: Int): Socket =
            delegate.createSocket(host, port).also { protector(it) }
        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            delegate.createSocket(host, port, localHost, localPort).also { protector(it) }
        override fun createSocket(host: InetAddress?, port: Int): Socket =
            delegate.createSocket(host, port).also { protector(it) }
        override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
            delegate.createSocket(address, port, localAddress, localPort).also { protector(it) }
    }

    companion object {
        private const val MAX_CACHE_ENTRIES = 2048
        private const val STALE_GRACE_MS = 10 * 60 * 1000L
        private const val DOH_COOLDOWN_MS = 60 * 1000L
    }
}
