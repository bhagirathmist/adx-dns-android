package com.shielddns.adblock.vpn

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.system.OsConstants
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.shielddns.adblock.MainActivity
import com.shielddns.adblock.R
import com.shielddns.adblock.ShieldDnsApp
import com.shielddns.adblock.core.AppLanguage
import com.shielddns.adblock.core.BlockResponseMode
import com.shielddns.adblock.core.DnsDecision
import com.shielddns.adblock.core.DnsFilterEngine
import com.shielddns.adblock.core.DnsPacket
import com.shielddns.adblock.core.FilterRuleSource
import com.shielddns.adblock.core.IpPacket
import com.shielddns.adblock.core.StallAlert
import com.shielddns.adblock.core.StallLoopDetector
import com.shielddns.adblock.core.UpstreamResolver
import com.shielddns.adblock.core.VpnStatus
import com.shielddns.adblock.data.AppPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.Inet6Address
import java.net.NetworkInterface
import java.util.concurrent.Semaphore
import java.util.concurrent.atomic.AtomicBoolean

class ShieldVpnService : VpnService() {

    private val app by lazy { ShieldDnsApp.from(this) }
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Any()
    private val tunnelLock = Any()
    private val running = AtomicBoolean(false)
    private val starting = AtomicBoolean(false)
    private val querySemaphore = Semaphore(128)
    private val stallDetector = StallLoopDetector()

    private var vpnInterface: ParcelFileDescriptor? = null
    private var readerThread: Thread? = null
    private var resolver: UpstreamResolver? = null
    private var pauseWatcherJob: Job? = null
    private var notifJob: Job? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var activePhysicalNetwork: Network? = null
    private var hasUnderlyingIpv6Dns: Boolean = false
    private var watchdogJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        resolver = UpstreamResolver(
            protectSocket = { socket -> protect(socket) },
            protectDatagram = { datagram -> protect(datagram) },
        )
        syncPhysicalNetworkInfo()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Wait smoothly if started during Direct Boot before user storage unlocks
        if (!app.ensureInitialized()) {
            startForegroundCompat(buildDirectBootNotification())
            serviceScope.launch {
                repeat(30) {
                    delay(1000L)
                    if (app.ensureInitialized()) {
                        startVpnInternal()
                        return@launch
                    }
                }
            }
            return START_STICKY
        }

        when (intent?.action) {
            ACTION_STOP -> {
                app.prefs.setVpnEnabledDesired(false)
                app.stateHolder.updateSettings { it.copy(pauseUntilMs = 0L) }
                stopVpnInternal()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                val durationMs = intent.getLongExtra(EXTRA_PAUSE_MS, 0L)
                val pauseUntil = if (durationMs > 0L) {
                    System.currentTimeMillis() + durationMs
                } else {
                    0L
                }
                app.stateHolder.updateSettings { it.copy(pauseUntilMs = pauseUntil) }
                // Actually drop the local TUN interface while paused so even ultra-strict
                // OTT / banking apps that scan global tun0 or TRANSPORT_VPN can open cleanly.
                closeTunnelForPause()
                app.stateHolder.setVpnStatus(VpnStatus.PAUSED)
                startForegroundCompat(buildNotification())
                if (durationMs > 0L) schedulePauseAutoResume(durationMs)
                return START_STICKY
            }
            ACTION_RESUME -> {
                pauseWatcherJob?.cancel()
                app.stateHolder.updateSettings { it.copy(pauseUntilMs = 0L) }
                if (running.get()) {
                    app.stateHolder.setVpnStatus(VpnStatus.ACTIVE)
                    updateNotification()
                } else {
                    startVpnInternal(resetStats = false)
                }
                return START_STICKY
            }
            ACTION_RELOAD_VPN -> {
                if (running.get()) {
                    serviceScope.launch { restartTunnelOnly() }
                }
                return START_STICKY
            }
            ACTION_DISMISS_STALL -> {
                intent.getStringExtra(EXTRA_DOMAIN)?.let { domain ->
                    stallDetector.dismissDomain(domain)
                }
                return if (running.get() || app.stateHolder.vpnStatus.value == VpnStatus.PAUSED) {
                    START_STICKY
                } else {
                    START_NOT_STICKY
                }
            }
            else -> {
                app.prefs.setVpnEnabledDesired(true)
                app.stateHolder.updateSettings { it.copy(pauseUntilMs = 0L) }
                startVpnInternal(resetStats = true)
                return START_STICKY
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep DNS protection alive if user swipes ADX away from Recents
        val isPaused = app.ensureInitialized() && app.stateHolder.vpnStatus.value == VpnStatus.PAUSED
        if (!isPaused && AppPreferences.shouldAutoStartFromBoot(this)) {
            scheduleQuickRestart()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onRevoke() {
        if (app.ensureInitialized()) {
            app.prefs.setVpnEnabledDesired(false)
        }
        stopVpnInternal()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpnInternal()
        resolver?.shutdown()
        resolver = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startVpnInternal(resetStats: Boolean = true) {
        startForegroundCompat(buildNotification())
        if (running.get()) {
            app.stateHolder.setVpnStatus(VpnStatus.ACTIVE)
            updateNotification()
            return
        }
        if (!starting.compareAndSet(false, true)) {
            return
        }

        app.stateHolder.setVpnStatus(VpnStatus.STARTING)
        if (resetStats) {
            app.stateHolder.resetSessionStats()
            stallDetector.clear()
        }

        serviceScope.launch {
            try {
                if (app.filterEngine.totalBlockedDomains == 0) {
                    val count = app.blocklistManager.reloadActiveRules()
                    app.stateHolder.setActiveRuleCount(count)
                }

                // Cold boot retry loop in case Wi-Fi/Ethernet isn't up yet on Smart TV boot
                var established: ParcelFileDescriptor? = null
                for (attempt in 1..6) {
                    if (!app.prefs.isVpnEnabledDesired() ||
                        app.stateHolder.vpnStatus.value == VpnStatus.PAUSED
                    ) {
                        return@launch
                    }
                    established = establishTunnel()
                    if (established != null) break
                    delay(attempt * 800L)
                }

                if (!app.prefs.isVpnEnabledDesired() ||
                    app.stateHolder.vpnStatus.value == VpnStatus.PAUSED
                ) {
                    try { established?.close() } catch (_: Exception) {}
                    return@launch
                }

                if (established == null) {
                    app.stateHolder.setVpnStatus(
                        VpnStatus.ERROR,
                        "Could not establish local DNS VPN. Check VPN permission or other VPN apps."
                    )
                    stopSelf()
                    return@launch
                }

                synchronized(tunnelLock) {
                    vpnInterface = established
                    running.set(true)
                }
                app.stateHolder.setVpnStatus(VpnStatus.ACTIVE)
                registerNetworkCallback()
                startReaderLoop(established)
                startNotificationUpdater()
                startTunnelWatchdog()
                updateNotification()
                // Auto-sync missing community blocklists (AdAway, StevenBlack, Pete Lowe, OISD, HaGeZi)
                if (app.blocklistManager.hasMissingEnabledLists()) {
                    serviceScope.launch {
                        if (app.blocklistManager.maybeAutoUpdateLists()) {
                            app.stateHolder.setActiveRuleCount(app.filterEngine.totalBlockedDomains)
                            app.stateHolder.refreshFilterListsFromPrefs()
                        }
                    }
                }
            } finally {
                starting.set(false)
            }
        }
    }

    private fun closeTunnelForPause() {
        notifJob?.cancel()
        watchdogJob?.cancel()
        unregisterNetworkCallback()
        if (app.ensureInitialized()) {
            app.stateHolder.persistCurrentStats()
            app.stateHolder.clearStallAlert()
        }
        synchronized(tunnelLock) {
            running.set(false)
            try {
                vpnInterface?.close()
            } catch (_: Exception) {
            }
            vpnInterface = null
            readerThread = null
        }
    }

    private fun restartTunnelOnly() {
        synchronized(tunnelLock) {
            if (!running.get()) return
            val oldPfd = vpnInterface
            val newPfd = establishTunnel() ?: return
            vpnInterface = newPfd
            running.set(true)
            try {
                oldPfd?.close()
            } catch (_: Exception) {
            }
            startReaderLoop(newPfd)
        }
        val status = if (app.stateHolder.isCurrentlyPaused()) VpnStatus.PAUSED else VpnStatus.ACTIVE
        app.stateHolder.setVpnStatus(status)
        updateNotification()
    }

    private fun establishTunnel(): ParcelFileDescriptor? {
        syncPhysicalNetworkInfo()
        val bypassed = app.stateHolder.effectiveBypassedPackages()

        // Try RFC 5735 TEST-NET /24 subnets (matching AdAway's DnsServerMapper) so virtual
        // DNS addresses never collide with home/carrier/office 10.x.x.x LAN ranges and
        // always stay cleanly inside the TUN interface subnet on every Android TV kernel.
        for ((clientIp, dnsIp) in VIRTUAL_IPV4_SUBNETS) {
            try {
                val builder = Builder()
                    .setSession(getString(R.string.vpn_session_name))
                    .setMtu(1500)
                    // Explicitly allow both IP families (critical fix matching AdAway VpnBuilder)
                    .allowFamily(OsConstants.AF_INET)
                    .allowFamily(OsConstants.AF_INET6)
                    // DNS-only local VPN: video/OTT streams stay 100% direct on Wi-Fi/Ethernet
                    .addAddress(clientIp, 24)
                    .addDnsServer(dnsIp)
                    .addRoute(dnsIp, 32)
                    .setBlocking(true)

                // Only add IPv6 DNS alias when the underlying network actually has IPv6 DNS,
                // avoiding broken-IPv6 leaks/stalls on IPv4-only routers and TV boxes.
                if (hasUnderlyingIpv6Dns) {
                    builder
                        .addAddress(VIRTUAL_IPV6_CLIENT, 120)
                        .addDnsServer(VIRTUAL_IPV6_DNS)
                        .addRoute(VIRTUAL_IPV6_DNS, 128)
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    builder.setMetered(false)
                }

                activePhysicalNetwork?.let { net ->
                    builder.setUnderlyingNetworks(arrayOf(net))
                }

                try {
                    builder.addDisallowedApplication(packageName)
                } catch (_: PackageManager.NameNotFoundException) {
                }

                for (pkg in bypassed) {
                    if (pkg == packageName) continue
                    try {
                        builder.addDisallowedApplication(pkg)
                    } catch (_: PackageManager.NameNotFoundException) {
                    }
                }

                val pfd = builder.establish()
                if (pfd != null) return pfd
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun startReaderLoop(pfd: ParcelFileDescriptor) {
        readerThread = Thread(
            {
                val input = FileInputStream(pfd.fileDescriptor)
                val output = FileOutputStream(pfd.fileDescriptor)
                val packetBuffer = ByteArray(32767)

                while (running.get() && vpnInterface === pfd) {
                    val length = try {
                        input.read(packetBuffer)
                    } catch (_: Exception) {
                        break
                    }
                    if (length <= 0) continue

                    val udpPacket = IpPacket.parseUdpPacket(packetBuffer, length) ?: continue
                    if (udpPacket.dstPort != 53) continue

                    val dnsQuery = DnsPacket.parseQuery(udpPacket.payload) ?: continue
                    val rawDnsPayload = udpPacket.payload

                    val settings = app.stateHolder.settings.value
                    val isPaused = app.stateHolder.vpnStatus.value == VpnStatus.PAUSED ||
                        (settings.pauseUntilMs > System.currentTimeMillis())

                    if (!isPaused) {
                        val match = app.filterEngine.evaluate(dnsQuery.domain)
                        if (match.blocked) {
                            val isDohCanary = dnsQuery.domain in DnsFilterEngine.DOH_BYPASS_CANARIES
                            val blockedDns: ByteArray
                            val responseLabel: String
                            val isStallLoop: Boolean

                            if (isDohCanary && dnsQuery.domain == "use-application-dns.net") {
                                // Per Mozilla RFC: NXDOMAIN disables Firefox internal DoH cleanly
                                blockedDns = DnsPacket.buildNxdomainResponse(dnsQuery)
                                responseLabel = "DoH-Off"
                                isStallLoop = false
                            } else {
                                // Anti-stall RFC 2308 negative-cache response (NOERROR+SOA -> NXDOMAIN+SOA -> 0.0.0.0)
                                val burst = stallDetector.recordBlockedHit(
                                    domain = dnsQuery.domain,
                                    configuredMode = settings.responseMode,
                                    qType = dnsQuery.qType,
                                )
                                blockedDns = DnsPacket.buildBlockedResponse(dnsQuery, burst.effectiveMode)
                                responseLabel = burst.effectiveMode.shortLabel
                                isStallLoop = burst.isStallLoop

                                if (burst.shouldEmitAlert) {
                                    app.stateHolder.reportStallAlert(
                                        StallAlert(
                                            domain = dnsQuery.domain,
                                            retryCount = burst.retryCount,
                                            detectedAtMs = System.currentTimeMillis(),
                                            adaptedMode = burst.effectiveMode,
                                        )
                                    )
                                }
                            }

                            val responseIp = IpPacket.buildUdpResponse(udpPacket, blockedDns)
                            writePacket(output, responseIp)

                            app.stateHolder.recordQuery(
                                domain = dnsQuery.domain,
                                qTypeName = dnsQuery.qTypeName,
                                decision = DnsDecision.BLOCKED,
                                source = match.source,
                                matchedRule = match.matchedRule,
                                latencyMs = 0L,
                                responseUsed = responseLabel,
                                isStallLoop = isStallLoop,
                            )
                            continue
                        }

                        // Never silently drop a DNS query — respond SERVFAIL immediately if saturated
                        if (!querySemaphore.tryAcquire()) {
                            val servFail = DnsPacket.buildServFailResponse(dnsQuery)
                            writePacket(output, IpPacket.buildUdpResponse(udpPacket, servFail))
                            continue
                        }

                        serviceScope.launch {
                            try {
                                val startMs = SystemClock.elapsedRealtime()
                                val res = resolver?.resolve(
                                    question = dnsQuery,
                                    rawQuery = rawDnsPayload,
                                    preset = settings.upstreamPreset,
                                    customValue = settings.customUpstreamValue,
                                    enableCache = settings.enableCache,
                                )
                                val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                                val upstreamBytes = res?.response

                                // CNAME cloaking inspection (beats standard hosts blockers like AdAway!)
                                // Skip if the original queried domain was explicitly allowlisted or core-guarded.
                                val isExplicitlySafe = match.source == FilterRuleSource.ALLOWLIST ||
                                    match.source == FilterRuleSource.OTT_SAFE_GUARD
                                if (upstreamBytes != null && !isExplicitlySafe) {
                                    val cnames = DnsPacket.extractCnameTargets(upstreamBytes)
                                    var blockedCname: String? = null
                                    var blockedCnameSource = FilterRuleSource.BLOCKLIST
                                    for (target in cnames) {
                                        val cm = app.filterEngine.evaluate(target)
                                        if (cm.blocked) {
                                            blockedCname = cm.matchedRule ?: target
                                            blockedCnameSource = cm.source
                                            break
                                        }
                                    }
                                    if (blockedCname != null) {
                                        val burst = stallDetector.recordBlockedHit(
                                            domain = dnsQuery.domain,
                                            configuredMode = settings.responseMode,
                                            qType = dnsQuery.qType,
                                        )
                                        val blockedDns = DnsPacket.buildBlockedResponse(dnsQuery, burst.effectiveMode)
                                        writePacket(output, IpPacket.buildUdpResponse(udpPacket, blockedDns))
                                        app.stateHolder.recordQuery(
                                            domain = dnsQuery.domain,
                                            qTypeName = dnsQuery.qTypeName,
                                            decision = DnsDecision.BLOCKED,
                                            source = blockedCnameSource,
                                            matchedRule = "CNAME→$blockedCname",
                                            latencyMs = elapsed,
                                            responseUsed = "CNAME",
                                            isStallLoop = burst.isStallLoop,
                                        )
                                        return@launch
                                    }
                                }

                                val replyBytes = upstreamBytes ?: DnsPacket.buildServFailResponse(dnsQuery)
                                val responseIp = IpPacket.buildUdpResponse(udpPacket, replyBytes)
                                writePacket(output, responseIp)

                                val decision = when {
                                    upstreamBytes == null -> DnsDecision.ERROR
                                    res.fromCache -> DnsDecision.CACHED
                                    isExplicitlySafe -> DnsDecision.ALLOWLISTED
                                    else -> DnsDecision.ALLOWED
                                }
                                app.stateHolder.recordQuery(
                                    domain = dnsQuery.domain,
                                    qTypeName = dnsQuery.qTypeName,
                                    decision = decision,
                                    source = match.source,
                                    matchedRule = match.matchedRule,
                                    latencyMs = elapsed,
                                    responseUsed = if (res?.fromStaleCache == true) "SWR" else null,
                                )
                            } finally {
                                querySemaphore.release()
                            }
                        }
                    } else {
                        if (!querySemaphore.tryAcquire()) {
                            val servFail = DnsPacket.buildServFailResponse(dnsQuery)
                            writePacket(output, IpPacket.buildUdpResponse(udpPacket, servFail))
                            continue
                        }

                        serviceScope.launch {
                            try {
                                val startMs = SystemClock.elapsedRealtime()
                                val res = resolver?.resolve(
                                    question = dnsQuery,
                                    rawQuery = rawDnsPayload,
                                    preset = settings.upstreamPreset,
                                    customValue = settings.customUpstreamValue,
                                    enableCache = settings.enableCache,
                                )
                                val elapsed = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                                val replyBytes = res?.response ?: DnsPacket.buildServFailResponse(dnsQuery)
                                writePacket(output, IpPacket.buildUdpResponse(udpPacket, replyBytes))
                                app.stateHolder.recordQuery(
                                    domain = dnsQuery.domain,
                                    qTypeName = dnsQuery.qTypeName,
                                    decision = if (res?.response == null) DnsDecision.ERROR else DnsDecision.ALLOWED,
                                    source = FilterRuleSource.DEFAULT,
                                    matchedRule = null,
                                    latencyMs = elapsed,
                                )
                            } finally {
                                querySemaphore.release()
                            }
                        }
                    }
                }
            },
            "ADX-TunReader",
        ).apply {
            isDaemon = true
            start()
        }
    }

    private fun writePacket(output: FileOutputStream, packet: ByteArray) {
        synchronized(writeLock) {
            try {
                output.write(packet)
            } catch (_: Exception) {
            }
        }
    }

    private fun syncPhysicalNetworkInfo() {
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val active = cm.activeNetwork
            val targetNet = if (active != null && isNonVpnNetwork(cm, active)) {
                active
            } else {
                cm.allNetworks.firstOrNull { isNonVpnNetwork(cm, it) }
            }
            activePhysicalNetwork = targetNet
            if (targetNet != null) {
                val lp = cm.getLinkProperties(targetNet)
                updateResolverDnsFromLink(lp)
                try {
                    setUnderlyingNetworks(arrayOf(targetNet))
                } catch (_: Exception) {
                }
            }
        } catch (_: Exception) {
        }
    }

    private fun isNonVpnNetwork(cm: ConnectivityManager, net: Network): Boolean {
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
    }

    private fun updateResolverDnsFromLink(linkProps: LinkProperties?) {
        val servers = linkProps?.dnsServers.orEmpty()
        hasUnderlyingIpv6Dns = servers.any { it is Inet6Address }
        val dnsIps = servers.mapNotNull { it.hostAddress }
        resolver?.updateUnderlyingDnsServers(dnsIps)
    }

    /**
     * Lightweight tunnel watchdog inspired by AdAway's VpnConnectionMonitor:
     * detects if Android TV sleep/wake drops the `tunX` interface and rebuilds it cleanly.
     */
    private fun startTunnelWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = serviceScope.launch {
            while (running.get()) {
                delay(15_000L)
                if (!running.get() || app.stateHolder.vpnStatus.value != VpnStatus.ACTIVE) continue
                val hasUpTun = try {
                    val ifaces = NetworkInterface.getNetworkInterfaces()
                    var found = false
                    while (ifaces != null && ifaces.hasMoreElements()) {
                        val iface = ifaces.nextElement()
                        if (iface.name.startsWith("tun") && iface.isUp) {
                            found = true
                            break
                        }
                    }
                    found
                } catch (_: Exception) {
                    true
                }
                if (!hasUpTun && running.get()) {
                    restartTunnelOnly()
                }
            }
        }
    }

    private fun schedulePauseAutoResume(durationMs: Long) {
        pauseWatcherJob?.cancel()
        pauseWatcherJob = serviceScope.launch {
            delay(durationMs)
            if (app.ensureInitialized() &&
                app.stateHolder.vpnStatus.value == VpnStatus.PAUSED &&
                app.prefs.isVpnEnabledDesired()
            ) {
                app.stateHolder.updateSettings { it.copy(pauseUntilMs = 0L) }
                startVpnInternal(resetStats = false)
            }
        }
    }

    private fun scheduleQuickRestart() {
        try {
            val restartIntent = Intent(applicationContext, ShieldVpnService::class.java).apply {
                action = ACTION_START
            }
            val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    applicationContext,
                    99,
                    restartIntent,
                    PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
                )
            } else {
                PendingIntent.getService(
                    applicationContext,
                    99,
                    restartIntent,
                    PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE,
                )
            }
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            am.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 1500L, pi)
        } catch (_: Exception) {
        }
    }

    private fun startNotificationUpdater() {
        notifJob?.cancel()
        notifJob = serviceScope.launch {
            while (running.get()) {
                delay(4000L)
                if (running.get()) {
                    app.stateHolder.expireStallAlertIfOld()
                    updateNotification()
                }
            }
        }
    }

    private fun registerNetworkCallback() {
        unregisterNetworkCallback()
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val req = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val prevIpv6 = hasUnderlyingIpv6Dns
                    activePhysicalNetwork = network
                    try {
                        setUnderlyingNetworks(arrayOf(network))
                        updateResolverDnsFromLink(cm.getLinkProperties(network))
                    } catch (_: Exception) {
                    }
                    resolver?.clearCache()
                    // Rebuild tunnel if IPv6 DNS availability changed (e.g. cellular <-> IPv4-only Wi-Fi)
                    if (running.get() &&
                        app.stateHolder.vpnStatus.value == VpnStatus.ACTIVE &&
                        prevIpv6 != hasUnderlyingIpv6Dns
                    ) {
                        serviceScope.launch { restartTunnelOnly() }
                    }
                    // Retry missing community blocklists immediately when network comes back on TV boot
                    if (app.blocklistManager.hasMissingEnabledLists()) {
                        serviceScope.launch {
                            if (app.blocklistManager.maybeAutoUpdateLists()) {
                                app.stateHolder.setActiveRuleCount(app.filterEngine.totalBlockedDomains)
                                app.stateHolder.refreshFilterListsFromPrefs()
                            }
                        }
                    }
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    if (network == activePhysicalNetwork) {
                        val prevIpv6 = hasUnderlyingIpv6Dns
                        updateResolverDnsFromLink(linkProperties)
                        if (running.get() &&
                            app.stateHolder.vpnStatus.value == VpnStatus.ACTIVE &&
                            prevIpv6 != hasUnderlyingIpv6Dns
                        ) {
                            serviceScope.launch { restartTunnelOnly() }
                        }
                    }
                }

                override fun onLost(network: Network) {
                    if (network == activePhysicalNetwork) {
                        syncPhysicalNetworkInfo()
                    }
                }
            }
            cm.registerNetworkCallback(req, cb)
            networkCallback = cb
        } catch (_: Exception) {
        }
    }

    private fun unregisterNetworkCallback() {
        val cb = networkCallback ?: return
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        }
        networkCallback = null
    }

    private fun stopVpnInternal() {
        running.set(false)
        pauseWatcherJob?.cancel()
        notifJob?.cancel()
        watchdogJob?.cancel()
        unregisterNetworkCallback()
        if (app.ensureInitialized()) {
            app.stateHolder.persistCurrentStats()
        }

        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        readerThread = null

        if (app.ensureInitialized()) {
            app.stateHolder.setVpnStatus(VpnStatus.STOPPED)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, buildNotification())
        } catch (_: Exception) {
        }
    }

    private fun buildDirectBootNotification(): Notification {
        val loc = AppLanguage.wrapContext(this)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_tile)
            .setContentTitle(loc.getString(R.string.notif_direct_boot_title))
            .setContentText(loc.getString(R.string.notif_direct_boot_text))
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun buildNotification(): Notification {
        val loc = AppLanguage.wrapContext(this)
        val status = app.stateHolder.vpnStatus.value
        val stats = app.stateHolder.stats.value
        val showCount = app.stateHolder.settings.value.showNotificationCount
        val isPaused = status == VpnStatus.PAUSED

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, ShieldVpnService::class.java).apply {
                action = if (isPaused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, ShieldVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = if (isPaused) loc.getString(R.string.notif_paused_title) else loc.getString(R.string.notif_active_title)
        val text = when {
            isPaused -> loc.getString(R.string.notif_paused_text)
            showCount -> {
                val base = loc.getString(R.string.notif_stats_fmt, stats.blockedQueries, stats.blockPercent)
                if (stats.avgUpstreamMs > 0) "$base • ${stats.avgUpstreamMs}ms" else base
            }
            else -> loc.getString(R.string.notif_active_text)
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_shield_tile)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .addAction(
                R.drawable.ic_shield_tile,
                if (isPaused) loc.getString(R.string.notif_action_resume) else loc.getString(R.string.notif_action_pause),
                toggleActionIntent,
            )
            .addAction(R.drawable.ic_shield_tile, loc.getString(R.string.notif_action_stop), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.vpn_notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }

    companion object {
        const val ACTION_START = "com.shielddns.adblock.action.START"
        const val ACTION_STOP = "com.shielddns.adblock.action.STOP"
        const val ACTION_PAUSE = "com.shielddns.adblock.action.PAUSE"
        const val ACTION_RESUME = "com.shielddns.adblock.action.RESUME"
        const val ACTION_RELOAD_VPN = "com.shielddns.adblock.action.RELOAD_VPN"
        const val ACTION_DISMISS_STALL = "com.shielddns.adblock.action.DISMISS_STALL"
        const val EXTRA_PAUSE_MS = "extra_pause_ms"
        const val EXTRA_DOMAIN = "extra_domain"

        private const val CHANNEL_ID = "shielddns_vpn_channel"
        private const val NOTIFICATION_ID = 4201

        // RFC 5735 TEST-NET /24 blocks (guaranteed never to conflict with LAN 10.x/192.168.x)
        private val VIRTUAL_IPV4_SUBNETS = listOf(
            "192.0.2.1" to "192.0.2.2",
            "198.51.100.1" to "198.51.100.2",
            "203.0.113.1" to "203.0.113.2",
        )
        // RFC 3849 documentation IPv6 prefix (added only when underlying network has IPv6 DNS)
        private const val VIRTUAL_IPV6_CLIENT = "2001:db8::1"
        private const val VIRTUAL_IPV6_DNS = "2001:db8::2"

        fun start(context: Context) {
            val intent = Intent(context, ShieldVpnService::class.java).apply { action = ACTION_START }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, ShieldVpnService::class.java).apply { action = ACTION_STOP }
            context.startService(intent)
        }

        fun pause(context: Context, durationMs: Long = 0L) {
            val intent = Intent(context, ShieldVpnService::class.java).apply {
                action = ACTION_PAUSE
                putExtra(EXTRA_PAUSE_MS, durationMs)
            }
            context.startService(intent)
        }

        fun resume(context: Context) {
            val intent = Intent(context, ShieldVpnService::class.java).apply { action = ACTION_RESUME }
            ContextCompat.startForegroundService(context, intent)
        }

        fun reloadTunnel(context: Context) {
            try {
                val intent = Intent(context, ShieldVpnService::class.java).apply { action = ACTION_RELOAD_VPN }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }

        fun dismissStallDomain(context: Context, domain: String) {
            try {
                val intent = Intent(context, ShieldVpnService::class.java).apply {
                    action = ACTION_DISMISS_STALL
                    putExtra(EXTRA_DOMAIN, domain)
                }
                context.startService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
