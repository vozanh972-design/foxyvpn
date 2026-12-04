package com.example.foxy.engine

import android.util.Log
import com.example.foxy.ui.overlay.SkinCategory
import com.example.foxy.ui.overlay.SkinItem
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * SkinPacketModifier — Thay thế ItemID trang phục trong các gói UDP Server→Client.
 * Hoạt động hoàn toàn độc lập với ESP/Aim/Freeze; mặc định tắt cho đến khi bấm APPLY SKIN.
 */
object SkinPacketModifier {

    private const val TAG = "FoxySkin"

    @Volatile
    private var activeSkins: Map<SkinCategory, Int> = emptyMap()

    fun isActive(): Boolean = activeSkins.isNotEmpty()

    fun apply(selected: Map<SkinCategory, SkinItem>) {
        if (selected.isEmpty()) {
            activeSkins = emptyMap()
            return
        }
        val mapped = HashMap<SkinCategory, Int>(selected.size)
        selected.forEach { (cat, item) -> mapped[cat] = item.id }
        activeSkins = mapped
        Log.i(TAG, "Applied skins: $mapped")
    }

    fun clear() {
        activeSkins = emptyMap()
        Log.i(TAG, "Cleared active skins")
    }

    /**
     * Xử lý gói UDP Server -> Client.
     * Trả về ByteArray mới nếu có thay đổi ItemID trang phục, hoặc null để giữ nguyên gói gốc.
     */
    fun processUdpServerToClient(flowKey: String, data: ByteArray): ByteArray? {
        val skins = activeSkins
        if (skins.isEmpty()) return null
        if (data.size < 10) return null

        val parser = GameProtocolEngine.getParser(flowKey) ?: return null
        val header = parser.parse(data, 0, data.size) ?: return null
        if (header.bodyLen <= 0 || header.headerSize + header.bodyLen > data.size) return null

        val rawBody = data.copyOfRange(header.headerSize, header.headerSize + header.bodyLen)
        val encrypted = (header.flags and 1) != 0

        var matchedKey: ByteArray? = null
        val decrypted: ByteArray = if (!encrypted) {
            rawBody
        } else {
            val keys = GameProtocolEngine.getGlobalKeysSnapshot()
            var dec: ByteArray? = null
            for (i in keys.indices.reversed()) {
                val candidate = TeaCipher.decryptCbc(rawBody, keys[i])
                if (candidate != null) {
                    dec = candidate
                    matchedKey = keys[i]
                    break
                }
            }
            dec ?: return null
        }

        val wasGzip = isGzip(decrypted)
        val plain = if (wasGzip) (gunzip(decrypted) ?: return null) else decrypted
        if (plain.size < 8) return null

        // Kiểm tra nhanh xem bản rõ có chứa bất kỳ ItemID trang phục (203..215 triệu) nào không
        val replacedCount = patchProtobufClothesInPlace(plain, skins, depth = 0)
        if (replacedCount <= 0) return null

        Log.d(TAG, "Patched $replacedCount clothes ItemIDs in UDP cmd=${header.command} len=${plain.size}")

        val outPlain = if (wasGzip) (gzip(plain) ?: return null) else plain
        val outBody = if (encrypted) {
            TeaCipher.encryptCbc(outPlain, matchedKey ?: return null) ?: return null
        } else {
            outPlain
        }

        val outPkt = ByteArray(header.headerSize + outBody.size)
        System.arraycopy(data, 0, outPkt, 0, header.headerSize)
        System.arraycopy(outBody, 0, outPkt, header.headerSize, outBody.size)

        // Cập nhật lại bodyLen trong header (fieldIdx == 4) theo đúng order và xorKey
        val order = parser.order ?: return null
        var pos = 2
        for (fieldIdx in order) {
            when (fieldIdx) {
                0, 3 -> pos += 1
                1, 2 -> pos += 2
                4 -> {
                    writeXorShort(outPkt, pos, outBody.size, header.xorKey)
                    pos += 2
                }
            }
        }
        outPkt[1] = TeaCipher.headerChecksum(outPkt, 0, outPkt.size)
        return outPkt
    }

    /**
     * Duyệt Protobuf wire format an toàn (hỗ trợ nested wireType == 2),
     * chỉ thay thế tại chỗ các varint 4-byte nằm trong dải ItemID trang phục (203M..215M).
     * Mọi số trong [134,217,728 .. 268,435,455] đều có đúng 4 byte varint nên không lệch offset.
     */
    private fun patchProtobufClothesInPlace(
        buf: ByteArray,
        skins: Map<SkinCategory, Int>,
        start: Int = 0,
        end: Int = buf.size,
        depth: Int = 0,
    ): Int {
        if (depth > 4 || start >= end) return 0
        var pos = start
        var changes = 0
        while (pos < end) {
            val tag = readVarint32(buf, pos, end) ?: break
            val tagVal = tag.first
            val nextPos = tag.second
            if (tagVal <= 0) break
            val fieldNum = tagVal ushr 3
            val wireType = tagVal and 0x07
            if (fieldNum == 0) break
            pos = nextPos

            when (wireType) {
                0 -> { // Varint
                    val vStart = pos
                    val v = readVarint64(buf, pos, end) ?: break
                    val vEnd = v.second
                    val id = v.first
                    if (vEnd - vStart == 4 && id in 203_000_000L..215_999_999L) {
                        val replacement = pickReplacementForItemId(id.toInt(), skins)
                        if (replacement != null && replacement != id.toInt() && replacement in 134_217_728..268_435_455) {
                            writeVarint4InPlace(buf, vStart, replacement)
                            changes++
                        }
                    }
                    pos = vEnd
                }
                1 -> { pos += 8 } // 64-bit
                2 -> { // Length-delimited (submessage / packed repeated / bytes)
                    val lenRes = readVarint32(buf, pos, end) ?: break
                    val subLen = lenRes.first
                    val subStart = lenRes.second
                    if (subLen < 0 || subStart + subLen > end) break
                    if (subLen >= 4) {
                        // Thử duyệt như submessage hoặc packed varint nếu hợp lệ
                        changes += patchProtobufClothesInPlace(buf, skins, subStart, subStart + subLen, depth + 1)
                    }
                    pos = subStart + subLen
                }
                5 -> { pos += 4 } // 32-bit
                else -> break
            }
        }
        return changes
    }

    private fun pickReplacementForItemId(oldId: Int, skins: Map<SkinCategory, Int>): Int? {
        val prefix = oldId / 1_000_000
        return when (prefix) {
            203 -> skins[SkinCategory.SHIRT]
            204 -> skins[SkinCategory.PANTS]
            205 -> skins[SkinCategory.SHOES]
            211 -> skins[SkinCategory.HEAD]
            212 -> skins[SkinCategory.FACE]
            213 -> skins[SkinCategory.GLASS]
            214 -> skins[SkinCategory.MASK]
            else -> null
        }
    }

    private fun writeVarint4InPlace(buf: ByteArray, offset: Int, value: Int) {
        var v = value
        buf[offset]     = ((v and 0x7F) or 0x80).toByte(); v = v ushr 7
        buf[offset + 1] = ((v and 0x7F) or 0x80).toByte(); v = v ushr 7
        buf[offset + 2] = ((v and 0x7F) or 0x80).toByte(); v = v ushr 7
        buf[offset + 3] = (v and 0x7F).toByte()
    }

    private fun readVarint32(buf: ByteArray, start: Int, end: Int): Pair<Int, Int>? {
        var result = 0
        var shift = 0
        var p = start
        while (p < end && shift < 32) {
            val b = buf[p++].toInt() and 0xFF
            result = result or ((b and 0x7F) shl shift)
            if ((b and 0x80) == 0) return result to p
            shift += 7
        }
        return null
    }

    private fun readVarint64(buf: ByteArray, start: Int, end: Int): Pair<Long, Int>? {
        var result = 0L
        var shift = 0
        var p = start
        while (p < end && shift < 64) {
            val b = (buf[p++].toInt() and 0xFF).toLong()
            result = result or ((b and 0x7FL) shl shift)
            if ((b and 0x80L) == 0L) return result to p
            shift += 7
        }
        return null
    }

    private fun writeXorShort(buf: ByteArray, offset: Int, value: Int, xorKey: Int) {
        buf[offset]     = (((value ushr 8) and 0xFF) xor xorKey).toByte()
        buf[offset + 1] = ((value and 0xFF) xor xorKey).toByte()
    }

    private fun isGzip(data: ByteArray): Boolean =
        data.size >= 2 && (data[0].toInt() and 0xFF) == 31 && (data[1].toInt() and 0xFF) == 139

    private fun gunzip(data: ByteArray): ByteArray? = try {
        val bos = ByteArrayOutputStream(maxOf(4096, data.size * 2))
        GZIPInputStream(ByteArrayInputStream(data)).use { gz ->
            val tmp = ByteArray(2048)
            while (true) {
                val n = gz.read(tmp)
                if (n <= 0) break
                bos.write(tmp, 0, n)
                if (bos.size() > 1_048_576) return null
            }
        }
        bos.toByteArray()
    } catch (_: Exception) { null }

    private fun gzip(data: ByteArray): ByteArray? = try {
        val bos = ByteArrayOutputStream(data.size)
        GZIPOutputStream(bos).use { it.write(data) }
        bos.toByteArray()
    } catch (_: Exception) { null }
}
