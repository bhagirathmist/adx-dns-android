package com.shielddns.adblock.core

data class ParsedUdpPacket(
    val isIpv6: Boolean,
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val payload: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedUdpPacket) return false
        return isIpv6 == other.isIpv6 &&
            srcIp.contentEquals(other.srcIp) &&
            dstIp.contentEquals(other.dstIp) &&
            srcPort == other.srcPort &&
            dstPort == other.dstPort &&
            payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int {
        var result = isIpv6.hashCode()
        result = 31 * result + srcIp.contentHashCode()
        result = 31 * result + dstIp.contentHashCode()
        result = 31 * result + srcPort
        result = 31 * result + dstPort
        result = 31 * result + payload.contentHashCode()
        return result
    }
}

object IpPacket {
    private const val PROTO_UDP = 17
    private const val IPV4_HEADER_LEN = 20
    private const val IPV6_HEADER_LEN = 40
    private const val UDP_HEADER_LEN = 8

    fun parseUdpPacket(raw: ByteArray, length: Int = raw.size): ParsedUdpPacket? {
        if (length < IPV4_HEADER_LEN) return null
        return when ((raw[0].toInt() ushr 4) and 0x0F) {
            4 -> parseIpv4Udp(raw, length)
            6 -> parseIpv6Udp(raw, length)
            else -> null
        }
    }

    fun buildUdpResponse(request: ParsedUdpPacket, responsePayload: ByteArray): ByteArray {
        return if (request.isIpv6) {
            buildIpv6Udp(
                srcIp = request.dstIp,
                dstIp = request.srcIp,
                srcPort = request.dstPort,
                dstPort = request.srcPort,
                payload = responsePayload,
            )
        } else {
            buildIpv4Udp(
                srcIp = request.dstIp,
                dstIp = request.srcIp,
                srcPort = request.dstPort,
                dstPort = request.srcPort,
                payload = responsePayload,
            )
        }
    }

    private fun parseIpv4Udp(raw: ByteArray, length: Int): ParsedUdpPacket? {
        val ihlBytes = (raw[0].toInt() and 0x0F) * 4
        if (ihlBytes < IPV4_HEADER_LEN || length < ihlBytes + UDP_HEADER_LEN) return null
        val totalLen = readU16(raw, 2)
        val packetEnd = if (totalLen in (ihlBytes + UDP_HEADER_LEN)..length) totalLen else length
        val protocol = raw[9].toInt() and 0xFF
        if (protocol != PROTO_UDP) return null

        val srcIp = raw.copyOfRange(12, 16)
        val dstIp = raw.copyOfRange(16, 20)
        val srcPort = readU16(raw, ihlBytes)
        val dstPort = readU16(raw, ihlBytes + 2)
        val udpLen = readU16(raw, ihlBytes + 4)
        if (udpLen < UDP_HEADER_LEN) return null
        val payloadStart = ihlBytes + UDP_HEADER_LEN
        val payloadEnd = minOf(ihlBytes + udpLen, packetEnd)
        if (payloadEnd < payloadStart) return null

        return ParsedUdpPacket(
            isIpv6 = false,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            payload = raw.copyOfRange(payloadStart, payloadEnd),
        )
    }

    private fun parseIpv6Udp(raw: ByteArray, length: Int): ParsedUdpPacket? {
        if (length < IPV6_HEADER_LEN + UDP_HEADER_LEN) return null
        val payloadLength = readU16(raw, 4)
        val packetEnd = minOf(IPV6_HEADER_LEN + payloadLength, length)
        var nextHeader = raw[6].toInt() and 0xFF
        var offset = IPV6_HEADER_LEN

        // Skip common IPv6 extension headers if present
        var extCount = 0
        while (nextHeader != PROTO_UDP && extCount < 4) {
            when (nextHeader) {
                0, 43, 60 -> { // Hop-by-Hop, Routing, Destination Options
                    if (offset + 2 > packetEnd) return null
                    nextHeader = raw[offset].toInt() and 0xFF
                    val hdrExtLen = ((raw[offset + 1].toInt() and 0xFF) + 1) * 8
                    offset += hdrExtLen
                }
                44 -> { // Fragment
                    if (offset + 8 > packetEnd) return null
                    nextHeader = raw[offset].toInt() and 0xFF
                    offset += 8
                }
                else -> return null
            }
            extCount++
        }
        if (nextHeader != PROTO_UDP || offset + UDP_HEADER_LEN > packetEnd) return null

        val srcIp = raw.copyOfRange(8, 24)
        val dstIp = raw.copyOfRange(24, 40)
        val srcPort = readU16(raw, offset)
        val dstPort = readU16(raw, offset + 2)
        val udpLen = readU16(raw, offset + 4)
        if (udpLen < UDP_HEADER_LEN) return null
        val payloadStart = offset + UDP_HEADER_LEN
        val payloadEnd = minOf(offset + udpLen, packetEnd)
        if (payloadEnd < payloadStart) return null

        return ParsedUdpPacket(
            isIpv6 = true,
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            payload = raw.copyOfRange(payloadStart, payloadEnd),
        )
    }

    private fun buildIpv4Udp(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLen = UDP_HEADER_LEN + payload.size
        val totalLen = IPV4_HEADER_LEN + udpLen
        val packet = ByteArray(totalLen)

        // IPv4 header
        packet[0] = 0x45.toByte()
        packet[1] = 0x00
        writeU16(packet, 2, totalLen)
        writeU16(packet, 4, 0) // identification
        writeU16(packet, 6, 0x4000) // don't fragment
        packet[8] = 64 // TTL
        packet[9] = PROTO_UDP.toByte()
        writeU16(packet, 10, 0) // checksum placeholder
        srcIp.copyInto(packet, 12, 0, 4)
        dstIp.copyInto(packet, 16, 0, 4)
        val ipChecksum = onesComplementChecksum(packet, 0, IPV4_HEADER_LEN)
        writeU16(packet, 10, ipChecksum)

        // UDP header
        writeU16(packet, IPV4_HEADER_LEN, srcPort)
        writeU16(packet, IPV4_HEADER_LEN + 2, dstPort)
        writeU16(packet, IPV4_HEADER_LEN + 4, udpLen)
        writeU16(packet, IPV4_HEADER_LEN + 6, 0)
        payload.copyInto(packet, IPV4_HEADER_LEN + UDP_HEADER_LEN)

        val udpChecksum = computeUdpChecksumIpv4(srcIp, dstIp, packet, IPV4_HEADER_LEN, udpLen)
        writeU16(packet, IPV4_HEADER_LEN + 6, if (udpChecksum == 0) 0xFFFF else udpChecksum)
        return packet
    }

    private fun buildIpv6Udp(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray,
    ): ByteArray {
        val udpLen = UDP_HEADER_LEN + payload.size
        val totalLen = IPV6_HEADER_LEN + udpLen
        val packet = ByteArray(totalLen)

        // IPv6 header
        packet[0] = 0x60.toByte()
        writeU16(packet, 4, udpLen)
        packet[6] = PROTO_UDP.toByte()
        packet[7] = 64 // Hop limit
        srcIp.copyInto(packet, 8, 0, 16)
        dstIp.copyInto(packet, 24, 0, 16)

        // UDP header
        writeU16(packet, IPV6_HEADER_LEN, srcPort)
        writeU16(packet, IPV6_HEADER_LEN + 2, dstPort)
        writeU16(packet, IPV6_HEADER_LEN + 4, udpLen)
        writeU16(packet, IPV6_HEADER_LEN + 6, 0)
        payload.copyInto(packet, IPV6_HEADER_LEN + UDP_HEADER_LEN)

        val udpChecksum = computeUdpChecksumIpv6(srcIp, dstIp, packet, IPV6_HEADER_LEN, udpLen)
        writeU16(packet, IPV6_HEADER_LEN + 6, if (udpChecksum == 0) 0xFFFF else udpChecksum)
        return packet
    }

    fun onesComplementChecksum(buf: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) {
            sum += (buf[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun computeUdpChecksumIpv4(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int,
    ): Int {
        var sum = 0
        sum = addBytes(sum, srcIp, 0, 4)
        sum = addBytes(sum, dstIp, 0, 4)
        sum += PROTO_UDP
        sum += udpLen
        sum = addBytes(sum, packet, udpOffset, udpLen)
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun computeUdpChecksumIpv6(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int,
    ): Int {
        var sum = 0
        sum = addBytes(sum, srcIp, 0, 16)
        sum = addBytes(sum, dstIp, 0, 16)
        sum += (udpLen ushr 16) and 0xFFFF
        sum += udpLen and 0xFFFF
        sum += PROTO_UDP
        sum = addBytes(sum, packet, udpOffset, udpLen)
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }

    private fun addBytes(initialSum: Int, buf: ByteArray, offset: Int, length: Int): Int {
        var sum = initialSum
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) {
            sum += (buf[i].toInt() and 0xFF) shl 8
        }
        return sum
    }

    private fun readU16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun writeU16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }
}
