package com.shielddns.adblock.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsEngineTest {

    private fun buildDnsQueryBytes(
        txId: Int,
        domain: String,
        qType: Int = DnsPacket.TYPE_A,
        qClass: Int = 1,
    ): ByteArray {
        val parts = domain.split('.')
        val qNameBytes = mutableListOf<Byte>()
        for (part in parts) {
            qNameBytes.add(part.length.toByte())
            part.forEach { qNameBytes.add(it.code.toByte()) }
        }
        qNameBytes.add(0)

        val total = 12 + qNameBytes.size + 4
        val out = ByteArray(total)
        out[0] = ((txId ushr 8) and 0xFF).toByte()
        out[1] = (txId and 0xFF).toByte()
        out[2] = 0x01
        out[3] = 0x00
        out[4] = 0x00
        out[5] = 0x01
        qNameBytes.toByteArray().copyInto(out, 12)
        val typePos = 12 + qNameBytes.size
        out[typePos] = ((qType ushr 8) and 0xFF).toByte()
        out[typePos + 1] = (qType and 0xFF).toByte()
        out[typePos + 2] = ((qClass ushr 8) and 0xFF).toByte()
        out[typePos + 3] = (qClass and 0xFF).toByte()
        return out
    }

    @Test
    fun parseQuery_readsDomainAndTypeCorrectly() {
        val query = buildDnsQueryBytes(0x1234, "ads.DoubleClick.NET", DnsPacket.TYPE_A)
        val parsed = DnsPacket.parseQuery(query)
        assertNotNull(parsed)
        assertEquals(0x1234, parsed!!.transactionId)
        assertEquals("ads.doubleclick.net", parsed.domain)
        assertEquals(DnsPacket.TYPE_A, parsed.qType)
        assertEquals("A", parsed.qTypeName)
    }

    @Test
    fun parseQuery_rejectsMalformedOrResponsePacket() {
        assertNull(DnsPacket.parseQuery(ByteArray(4)))
        val resp = buildDnsQueryBytes(0x0001, "example.com")
        resp[2] = 0x81.toByte()
        assertNull(DnsPacket.parseQuery(resp))
    }

    @Test
    fun buildBlockedResponse_zeroIpIpv4AndIpv6() {
        val qA = DnsPacket.parseQuery(buildDnsQueryBytes(0xABCD, "ad.example.com", DnsPacket.TYPE_A))!!
        val respA = DnsPacket.buildBlockedResponse(qA, BlockResponseMode.ZERO_IP)
        assertEquals(0x81, respA[2].toInt() and 0xFF)
        assertEquals(0x00, respA[3].toInt() and 0x0F)
        assertEquals(1, ((respA[6].toInt() and 0xFF) shl 8) or (respA[7].toInt() and 0xFF))
        assertArrayEquals(ByteArray(4), respA.copyOfRange(respA.size - 4, respA.size))

        val qAAAA = DnsPacket.parseQuery(buildDnsQueryBytes(0xABCE, "ad.example.com", DnsPacket.TYPE_AAAA))!!
        val respAAAA = DnsPacket.buildBlockedResponse(qAAAA, BlockResponseMode.ZERO_IP)
        assertEquals(1, ((respAAAA[6].toInt() and 0xFF) shl 8) or (respAAAA[7].toInt() and 0xFF))
        assertArrayEquals(ByteArray(16), respAAAA.copyOfRange(respAAAA.size - 16, respAAAA.size))
    }

    @Test
    fun buildBlockedResponse_smartFastFailNxdomainNodataRefused() {
        val q = DnsPacket.parseQuery(buildDnsQueryBytes(0x2222, "tracker.example.com", DnsPacket.TYPE_A))!!

        val smart = DnsPacket.buildBlockedResponse(q, BlockResponseMode.SMART_FAST_FAIL)
        assertEquals(5, smart[3].toInt() and 0x0F) // Fast REFUSED default

        val nx = DnsPacket.buildBlockedResponse(q, BlockResponseMode.NXDOMAIN)
        assertEquals(3, nx[3].toInt() and 0x0F)

        val nodata = DnsPacket.buildBlockedResponse(q, BlockResponseMode.NODATA)
        assertEquals(0, nodata[3].toInt() and 0x0F)

        val refused = DnsPacket.buildBlockedResponse(q, BlockResponseMode.REFUSED)
        assertEquals(5, refused[3].toInt() and 0x0F)
    }

    @Test
    fun stallLoopDetector_adaptsResponseOnRapidRetries() {
        val detector = StallLoopDetector()
        val t0 = 1_000_000L

        val h1 = detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0, DnsPacket.TYPE_A)
        assertFalse(h1.isStallLoop)
        assertFalse(h1.shouldEmitAlert)
        assertEquals(BlockResponseMode.REFUSED, h1.effectiveMode)

        detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0 + 500, DnsPacket.TYPE_A)
        detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0 + 1000, DnsPacket.TYPE_A)

        val h4 = detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0 + 1500, DnsPacket.TYPE_A)
        assertFalse(h4.isStallLoop)
        assertEquals(BlockResponseMode.NXDOMAIN, h4.effectiveMode)

        detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0 + 2000, DnsPacket.TYPE_A)
        val h6 = detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0 + 2500, DnsPacket.TYPE_A)
        assertTrue(h6.isStallLoop)
        assertTrue(h6.shouldEmitAlert)
        assertEquals(BlockResponseMode.NODATA, h6.effectiveMode)

        val h7 = detector.recordBlockedHit("loop.ad.test", BlockResponseMode.SMART_FAST_FAIL, t0 + 3000, DnsPacket.TYPE_A)
        assertEquals(BlockResponseMode.NODATA, h7.effectiveMode)
        assertFalse(h7.shouldEmitAlert) // cooldown active
    }

    @Test
    fun stallLoopDetector_deduplicatesDualStackAndIgnoresHttpsProbes() {
        val detector = StallLoopDetector()
        val t0 = 2_000_000L

        // Two real attempts firing A + AAAA + HTTPS simultaneously should only count as 2 retries
        repeat(2) { i ->
            val ts = t0 + i * 500L
            detector.recordBlockedHit("sdk.out.usbla.net", BlockResponseMode.SMART_FAST_FAIL, ts, DnsPacket.TYPE_A)
            detector.recordBlockedHit("sdk.out.usbla.net", BlockResponseMode.SMART_FAST_FAIL, ts, DnsPacket.TYPE_AAAA)
            val probe = detector.recordBlockedHit("sdk.out.usbla.net", BlockResponseMode.SMART_FAST_FAIL, ts, DnsPacket.TYPE_HTTPS)
            assertFalse(probe.isStallLoop)
            assertFalse(probe.shouldEmitAlert)
        }

        val next = detector.recordBlockedHit("sdk.out.usbla.net", BlockResponseMode.SMART_FAST_FAIL, t0 + 1500L, DnsPacket.TYPE_A)
        assertEquals(3, next.retryCount)
        assertFalse(next.isStallLoop)
        assertFalse(next.shouldEmitAlert)
    }

    @Test
    fun stallLoopDetector_suppressesDismissedDomain() {
        val detector = StallLoopDetector()
        val t0 = 3_000_000L
        detector.dismissDomain("sdk.out.usbla.net")

        var lastEval: StallLoopDetector.BurstEvaluation? = null
        repeat(7) { i ->
            lastEval = detector.recordBlockedHit(
                "sdk.out.usbla.net",
                BlockResponseMode.SMART_FAST_FAIL,
                t0 + i * 200L,
                DnsPacket.TYPE_A,
            )
            assertFalse(lastEval.shouldEmitAlert)
        }
        val result = lastEval!!
        assertTrue(result.isStallLoop)
        assertEquals(BlockResponseMode.NODATA, result.effectiveMode)
    }

    @Test
    fun ottAppPresets_computesEffectiveBypassWithOptOut() {
        val auto = OttAppPresets.effectiveBypassedPackages(
            bypassedPackages = setOf("com.example.bank"),
            autoBypassOttApps = true,
            unbypassedOttPackages = setOf("com.onemainstream.sonyliv.android"),
        )
        assertTrue("com.sonyliv" in auto)
        assertFalse("in.startv.hotstar" in auto)
        assertTrue("com.example.bank" in auto)
        assertFalse("com.onemainstream.sonyliv.android" in auto)

        val disabled = OttAppPresets.effectiveBypassedPackages(
            bypassedPackages = setOf("com.example.bank"),
            autoBypassOttApps = false,
            unbypassedOttPackages = emptySet(),
        )
        assertEquals(setOf("com.example.bank"), disabled)
    }

    @Test
    fun extractCacheTtl_readsClampedAnswerTtl() {
        val q = DnsPacket.parseQuery(buildDnsQueryBytes(0x5555, "cdn.example.com", DnsPacket.TYPE_A))!!
        val synthResp = DnsPacket.buildBlockedResponse(q, BlockResponseMode.ZERO_IP)
        assertEquals(30, DnsPacket.extractCacheTtlSeconds(synthResp))
    }

    @Test
    fun ipPacket_ipv4AndIpv6UdpRoundTripAndChecksums() {
        val payload = buildDnsQueryBytes(0x7777, "video.example.com", DnsPacket.TYPE_A)

        val req4 = ParsedUdpPacket(
            isIpv6 = false,
            srcIp = byteArrayOf(10, 111.toByte(), 222.toByte(), 1),
            dstIp = byteArrayOf(10, 111.toByte(), 222.toByte(), 2),
            srcPort = 53,
            dstPort = 54321,
            payload = payload,
        )
        val raw4 = IpPacket.buildUdpResponse(req4, payload)
        assertEquals(0, IpPacket.onesComplementChecksum(raw4, 0, 20))
        val parsed4 = IpPacket.parseUdpPacket(raw4)
        assertNotNull(parsed4)
        assertFalse(parsed4!!.isIpv6)
        assertEquals(54321, parsed4.srcPort)
        assertEquals(53, parsed4.dstPort)
        assertArrayEquals(payload, parsed4.payload)

        val ipv6Client = ByteArray(16).apply { this[0] = 0xfd.toByte(); this[15] = 2 }
        val ipv6Dns = ByteArray(16).apply { this[0] = 0xfd.toByte(); this[15] = 1 }
        val req6 = ParsedUdpPacket(
            isIpv6 = true,
            srcIp = ipv6Dns,
            dstIp = ipv6Client,
            srcPort = 53,
            dstPort = 40001,
            payload = payload,
        )
        val raw6 = IpPacket.buildUdpResponse(req6, payload)
        val parsed6 = IpPacket.parseUdpPacket(raw6)
        assertNotNull(parsed6)
        assertTrue(parsed6!!.isIpv6)
        assertEquals(40001, parsed6.srcPort)
        assertEquals(53, parsed6.dstPort)
        assertArrayEquals(payload, parsed6.payload)
    }

    @Test
    fun filterEngine_respectsOttSafeGuardStrictProfileAndOverrides() {
        val engine = DnsFilterEngine()
        engine.updateRules(
            allowlist = setOf("safe.doubleclick.net"),
            customBlocklist = setOf("customad.test"),
            blocklist = setOf("doubleclick.net", "api.hotstar.com"),
            strictBlocklist = setOf("imasdk.googleapis.com"),
            strictEnabled = false,
            protectOttCore = true,
        )

        // OTT Core guard prevents accidental blocking of Hotstar/Netflix/Prime/SonyLIV/YouTube
        val hotstar = engine.evaluate("api.hotstar.com")
        assertFalse(hotstar.blocked)
        assertEquals(FilterRuleSource.OTT_SAFE_GUARD, hotstar.source)

        // Priority OTT ad subdomain layer blocks known ad hosts BEFORE parent guards
        engine.updateRules(
            allowlist = setOf("safe.doubleclick.net"),
            customBlocklist = setOf("customad.test"),
            blocklist = setOf("doubleclick.net", "api.hotstar.com", "some-ad.akamaized.net"),
            strictBlocklist = setOf("imasdk.googleapis.com"),
            ottAdBlocklist = setOf("hesads.akamaized.net", "jioads.akamaized.net", "videoads.hotstar.com"),
            strictEnabled = false,
            protectOttCore = true,
        )
        assertTrue(engine.evaluate("hesads.akamaized.net").blocked)
        assertTrue(engine.evaluate("jioads.akamaized.net").blocked)
        assertTrue(engine.evaluate("videoads.hotstar.com").blocked)
        // Non-guarded akamaized ad subdomain is no longer blanket-whitelisted
        assertTrue(engine.evaluate("some-ad.akamaized.net").blocked)
        // Core Hotstar playback/API remains safe
        assertFalse(engine.evaluate("api.hotstar.com").blocked)
        assertFalse(engine.evaluate("hses.akamaized.net").blocked)

        // Strict list inactive under Streaming-Safe profile
        assertFalse(engine.evaluate("imasdk.googleapis.com").blocked)

        // Enable Strict profile
        engine.updateCustomAndProfile(
            allowlist = setOf("safe.doubleclick.net"),
            customBlocklist = setOf("customad.test"),
            strictEnabled = true,
            protectOttCore = true,
        )
        val ima = engine.evaluate("imasdk.googleapis.com")
        assertTrue(ima.blocked)
        assertEquals(FilterRuleSource.STRICT_LIST, ima.source)

        // User allowlist override wins
        assertFalse(engine.evaluate("sub.safe.doubleclick.net").blocked)

        // User custom blocklist wins
        assertTrue(engine.evaluate("x.customad.test").blocked)
    }

    @Test
    fun parseRuleLine_supportsHostsAdguardWildcardAndPlainFormats() {
        assertEquals("ad.example.com", DnsFilterEngine.parseRuleLine("0.0.0.0 ad.example.com"))
        assertEquals("tracker.io", DnsFilterEngine.parseRuleLine("127.0.0.1 tracker.io # comment"))
        assertEquals("popup.net", DnsFilterEngine.parseRuleLine("||popup.net^"))
        assertEquals("metrics.app", DnsFilterEngine.parseRuleLine("||metrics.app^\$important"))
        assertEquals("ads.site.com", DnsFilterEngine.parseRuleLine("*.ads.site.com"))
        assertEquals("plain.org", DnsFilterEngine.parseRuleLine("plain.org"))
        assertNull(DnsFilterEngine.parseRuleLine("# comment"))
        assertNull(DnsFilterEngine.parseRuleLine("@@||allow.example.com^"))
        assertNull(DnsFilterEngine.parseRuleLine("0.0.0.0 localhost"))
        assertNull(DnsFilterEngine.parseRuleLine("example.com/ad/banner.js"))
    }
}
