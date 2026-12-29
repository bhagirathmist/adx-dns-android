package com.shielddns.adblock.core

import java.util.Locale

data class DnsQuestion(
    val transactionId: Int,
    val flags: Int,
    val domain: String,
    val qType: Int,
    val qClass: Int,
    val rawQuestion: ByteArray,
) {
    val qTypeName: String
        get() = DnsPacket.qTypeToString(qType)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DnsQuestion) return false
        return transactionId == other.transactionId &&
            flags == other.flags &&
            domain == other.domain &&
            qType == other.qType &&
            qClass == other.qClass &&
            rawQuestion.contentEquals(other.rawQuestion)
    }

    override fun hashCode(): Int {
        var result = transactionId
        result = 31 * result + flags
        result = 31 * result + domain.hashCode()
        result = 31 * result + qType
        result = 31 * result + qClass
        result = 31 * result + rawQuestion.contentHashCode()
        return result
    }
}

object DnsPacket {
    const val HEADER_SIZE = 12
    const val TYPE_A = 1
    const val TYPE_AAAA = 28
    const val TYPE_HTTPS = 65
    const val TYPE_SVCB = 64

    private const val BLOCKED_TTL_SECONDS = 30

    fun qTypeToString(qType: Int): String = when (qType) {
        1 -> "A"
        2 -> "NS"
        5 -> "CNAME"
        6 -> "SOA"
        12 -> "PTR"
        15 -> "MX"
        16 -> "TXT"
        28 -> "AAAA"
        33 -> "SRV"
        64 -> "SVCB"
        65 -> "HTTPS"
        255 -> "ANY"
        else -> "TYPE$qType"
    }

    fun parseQuery(data: ByteArray, offset: Int = 0, length: Int = data.size - offset): DnsQuestion? {
        if (length < HEADER_SIZE) return null
        val end = offset + length
        val txId = readU16(data, offset)
        val flags = readU16(data, offset + 2)
        val isResponse = (flags and 0x8000) != 0
        if (isResponse) return null

        val qdCount = readU16(data, offset + 4)
        if (qdCount < 1) return null

        val parsed = readDomainName(data, offset, end, offset + HEADER_SIZE) ?: return null
        val questionEnd = parsed.nextOffset + 4
        if (questionEnd > end) return null

        val qType = readU16(data, parsed.nextOffset)
        val qClass = readU16(data, parsed.nextOffset + 2)
        val rawQuestion = data.copyOfRange(offset + HEADER_SIZE, questionEnd)

        val normalizedDomain = parsed.name
            .trimEnd('.')
            .lowercase(Locale.ROOT)
        if (normalizedDomain.isEmpty()) return null

        return DnsQuestion(
            transactionId = txId,
            flags = flags,
            domain = normalizedDomain,
            qType = qType,
            qClass = qClass,
            rawQuestion = rawQuestion,
        )
    }

    fun buildBlockedResponse(question: DnsQuestion, mode: BlockResponseMode): ByteArray {
        val resolvedMode = if (mode == BlockResponseMode.SMART_FAST_FAIL) {
            BlockResponseMode.REFUSED
        } else {
            mode
        }
        return when (resolvedMode) {
            BlockResponseMode.NXDOMAIN -> buildHeaderOnlyResponse(question, rCode = 3)
            BlockResponseMode.REFUSED -> buildHeaderOnlyResponse(question, rCode = 5)
            BlockResponseMode.NODATA -> buildHeaderOnlyResponse(question, rCode = 0)
            BlockResponseMode.ZERO_IP -> when (question.qType) {
                TYPE_A -> buildAddressResponse(question, ByteArray(4))
                TYPE_AAAA -> buildAddressResponse(question, ByteArray(16))
                else -> buildHeaderOnlyResponse(question, rCode = 0)
            }
            BlockResponseMode.SMART_FAST_FAIL -> buildHeaderOnlyResponse(question, rCode = 5)
        }
    }

    fun buildServFailResponse(question: DnsQuestion): ByteArray =
        buildHeaderOnlyResponse(question, rCode = 2)

    fun patchTransactionId(response: ByteArray, newTxId: Int): ByteArray {
        if (response.size < 2) return response
        val copy = response.copyOf()
        writeU16(copy, 0, newTxId)
        return copy
    }

    fun extractCacheTtlSeconds(response: ByteArray): Int {
        if (response.size < HEADER_SIZE) return 0
        val flags = readU16(response, 2)
        val isResponse = (flags and 0x8000) != 0
        val rCode = flags and 0x000F
        if (!isResponse || rCode != 0) return 0

        val qdCount = readU16(response, 4)
        val anCount = readU16(response, 6)
        if (anCount <= 0) return 0

        var cursor = HEADER_SIZE
        repeat(qdCount) {
            val qName = readDomainName(response, 0, response.size, cursor) ?: return 0
            cursor = qName.nextOffset + 4
            if (cursor > response.size) return 0
        }

        var minTtl = Int.MAX_VALUE
        repeat(anCount) {
            val rrName = readDomainName(response, 0, response.size, cursor) ?: return 0
            val fixedStart = rrName.nextOffset
            if (fixedStart + 10 > response.size) return 0
            val ttl = readI32(response, fixedStart + 4)
            val rdLength = readU16(response, fixedStart + 8)
            val next = fixedStart + 10 + rdLength
            if (next > response.size) return 0
            if (ttl > 0 && ttl < minTtl) {
                minTtl = ttl
            }
            cursor = next
        }

        return if (minTtl == Int.MAX_VALUE) 0 else minTtl.coerceIn(15, 600)
    }

    private fun buildHeaderOnlyResponse(question: DnsQuestion, rCode: Int): ByteArray {
        val out = ByteArray(HEADER_SIZE + question.rawQuestion.size)
        val rdBit = question.flags and 0x0100
        val flags = 0x8000 or rdBit or 0x0080 or (rCode and 0x0F)
        writeU16(out, 0, question.transactionId)
        writeU16(out, 2, flags)
        writeU16(out, 4, 1)
        writeU16(out, 6, 0)
        writeU16(out, 8, 0)
        writeU16(out, 10, 0)
        question.rawQuestion.copyInto(out, HEADER_SIZE)
        return out
    }

    private fun buildAddressResponse(question: DnsQuestion, addressBytes: ByteArray): ByteArray {
        val answerSize = 2 + 2 + 2 + 4 + 2 + addressBytes.size
        val out = ByteArray(HEADER_SIZE + question.rawQuestion.size + answerSize)
        val rdBit = question.flags and 0x0100
        val flags = 0x8000 or rdBit or 0x0080
        writeU16(out, 0, question.transactionId)
        writeU16(out, 2, flags)
        writeU16(out, 4, 1)
        writeU16(out, 6, 1)
        writeU16(out, 8, 0)
        writeU16(out, 10, 0)
        question.rawQuestion.copyInto(out, HEADER_SIZE)

        var pos = HEADER_SIZE + question.rawQuestion.size
        writeU16(out, pos, 0xC00C); pos += 2
        writeU16(out, pos, question.qType); pos += 2
        writeU16(out, pos, question.qClass); pos += 2
        writeI32(out, pos, BLOCKED_TTL_SECONDS); pos += 4
        writeU16(out, pos, addressBytes.size); pos += 2
        addressBytes.copyInto(out, pos)
        return out
    }

    private data class NameResult(val name: String, val nextOffset: Int)

    private fun readDomainName(
        data: ByteArray,
        msgStart: Int,
        msgEnd: Int,
        startOffset: Int,
    ): NameResult? {
        val sb = StringBuilder(64)
        var pos = startOffset
        var endOffset = -1
        var jumped = false
        var jumps = 0

        while (pos < msgEnd) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) {
                if (!jumped) endOffset = pos + 1
                break
            }
            if ((len and 0xC0) == 0xC0) {
                if (pos + 1 >= msgEnd) return null
                val pointer = ((len and 0x3F) shl 8) or (data[pos + 1].toInt() and 0xFF)
                val target = msgStart + pointer
                if (target < msgStart || target >= msgEnd) return null
                if (!jumped) endOffset = pos + 2
                jumped = true
                pos = target
                jumps++
                if (jumps > 16) return null
                continue
            }
            if ((len and 0xC0) != 0) return null
            pos++
            if (pos + len > msgEnd) return null
            if (sb.length + len + 1 > 255) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 0 until len) {
                val c = data[pos + i].toInt() and 0xFF
                sb.append(c.toChar())
            }
            pos += len
        }

        if (endOffset == -1) return null
        return NameResult(sb.toString(), endOffset)
    }

    private fun readU16(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 8) or (buf[offset + 1].toInt() and 0xFF)

    private fun readI32(buf: ByteArray, offset: Int): Int =
        ((buf[offset].toInt() and 0xFF) shl 24) or
            ((buf[offset + 1].toInt() and 0xFF) shl 16) or
            ((buf[offset + 2].toInt() and 0xFF) shl 8) or
            (buf[offset + 3].toInt() and 0xFF)

    private fun writeU16(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 1] = (value and 0xFF).toByte()
    }

    private fun writeI32(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = ((value ushr 24) and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 3] = (value and 0xFF).toByte()
    }
}
