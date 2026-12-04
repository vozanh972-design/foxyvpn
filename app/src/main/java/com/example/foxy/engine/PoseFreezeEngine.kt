package com.example.foxy.engine

import java.io.ByteArrayOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.math.sqrt

/**
 * PoseFreezeEngine — Port 100% logic từ PIG_BOY_PROXY (PoseFreezeEngine + P0):
 * - Freeze / Auto Freeze / Aim Lag / Scope Freeze (khóa pose player trên downlink)
 * - Ghost Hacker (pin tọa độ localPlayer trên uplink & downlink)
 * - Under Player (hạ Y xuống 1000 đơn vị khi không bắn/scope, neo anchor)
 * - Wall Pass (dịch chuyển X/Z theo hướng nhìn camera khi bật)
 * - Magnetic (kéo hướng vị trí địch theo aimX/aimZ khi bắn/scope)
 */
object PoseFreezeEngine {

    private val REWRITTEN = AtomicLong()
    private val FLOWS = ConcurrentHashMap<String, FlowState>()

    private class Varint(val value: Long, val next: Int)

    private data class Pose(val x: Long, val y: Long, val z: Long)

    private class RecordSpan(
        val id: Int,
        val start: Int,
        val poseEnd: Int,
        var end: Int,
        val pose: Pose,
    )

    private class RewriteResult(
        val payload: ByteArray,
        val changed: Boolean,
        val rewritten: Int,
        val total: Int,
    )

    private class FlowState {
        val held: MutableMap<Int, Pose> = HashMap()
        val live: MutableMap<Int, Pose> = HashMap()
        var freezeActive: Boolean = false
        var localPlayerId: Long = -1L
        var localShortId: Int = -1
        var localPose: Pose? = null
        var pinnedLocal: Pose? = null
        var heldUplink: Pose? = null
        var ghostVersion: Long = 0L
        var underVersion: Long = 0L
        var wallVersion: Long = 0L
        var wallAt: Long = 0L
        var wallFrom: Int = 0
        var wallOffset: Int = 0
        var wallX: Float = 0f
        var wallZ: Float = 0f
        var anchor: Boolean = false
        var lastY: Long = 0L
        var aimX: Float = 0f
        var aimZ: Float = 0f
    }

    private fun flow(flowKey: String): FlowState =
        FLOWS[flowKey] ?: FlowState().also { created ->
            FLOWS.putIfAbsent(flowKey, created)?.let { return it }
        }

    fun forget(flowKey: String) {
        FLOWS.remove(flowKey)
    }

    fun reset() {
        FLOWS.clear()
        REWRITTEN.set(0L)
    }

    fun rewrittenCount(): Long = REWRITTEN.get()

    /**
     * Backward-compatible wrapper cho caller cũ nếu cần.
     */
    fun process(flowKey: String, data: ByteArray, outbound: Boolean): ByteArray? {
        val result = if (outbound) {
            observeUplink(flowKey, data, true)
        } else {
            transformDownlink(flowKey, data)
        }
        return if (result !== data) result else null
    }

    fun observeUplink(flowKey: String, data: ByteArray, outbound: Boolean): ByteArray {
        if (!outbound || data.size < 8) return data
        val decoded = GameProtocolEngine.decode(flowKey, data) ?: return data
        if (decoded.header.command != 2001) return data

        val payload = decoded.payload
        val vId = readVarint(payload, 0) ?: return data
        val vX = readVarint(payload, vId.next) ?: return data
        val vY = readVarint(payload, vX.next) ?: return data
        val vZ = readVarint(payload, vY.next) ?: return data

        val shortId = (vId.value and 0xFFL).toInt()
        if (shortId < 1 || shortId > 128) return data
        if (!validPose(vX.value, vY.value, vZ.value)) return data

        val state = flow(flowKey)
        var newPayload: ByteArray? = null

        synchronized(state) {
            syncOptions(state)
            state.localPlayerId = vId.value
            state.localPose = Pose(vX.value, vY.value, vZ.value)
            if (shortId in 1..128) {
                state.localShortId = shortId
            }

            val opts = NetworkFeatures.options()
            var outX = vX.value
            var outY = vY.value
            var outZ = vZ.value

            if (opts.ghost) {
                if (state.heldUplink == null) {
                    state.heldUplink = state.localPose
                }
                val held = state.heldUplink!!
                outX = held.x
                outY = held.y
                outZ = held.z
            } else {
                outY = lowerY(state, vY.value)
                val wallMoved = wall(state, vX.value, vZ.value, opts.wall)
                if (wallMoved != null) {
                    outX = wallMoved[0]
                    outZ = wallMoved[1]
                }
            }

            if (outX != vX.value || outY != vY.value || outZ != vZ.value) {
                newPayload = replacePoseBytes(
                    payload,
                    vId.next,
                    vZ.next,
                    outX,
                    outY,
                    outZ,
                )
            }
        }

        val np = newPayload ?: return data
        return rebuild(decoded, data, np, 1)
    }

    fun transformDownlink(flowKey: String, data: ByteArray): ByteArray {
        if (data.size < 8) return data
        val decoded = GameProtocolEngine.decode(flowKey, data) ?: return data
        val cmd = decoded.header.command
        if (cmd != 2001 && cmd != 2002 && cmd != 2012) return data

        val state = flow(flowKey)
        val freezeNow = FreezeController.isFreezeActive()
        val rewriteResult: RewriteResult?

        synchronized(state) {
            syncOptions(state)
            if (!state.freezeActive && freezeNow) {
                state.freezeActive = true
                state.held.clear()
                if (state.live.isNotEmpty()) {
                    state.held.putAll(state.live)
                }
            } else if (state.freezeActive && !freezeNow) {
                state.freezeActive = false
                state.held.clear()
            } else if (freezeNow && state.held.isEmpty() && state.live.isNotEmpty()) {
                state.held.putAll(state.live)
            }

            val payload = decoded.payload
            rewriteResult = if (payload.size >= 3 && (payload[0].toInt() and 0xFF) == 0 && (payload[1].toInt() and 0xFF) == 2) {
                rewriteSingle(payload, state, freezeNow)
            } else {
                rewriteBatch(payload, state, freezeNow)
            }
        }

        if (rewriteResult != null && rewriteResult.changed) {
            return rebuild(decoded, data, rewriteResult.payload, rewriteResult.rewritten)
        }
        return data
    }

    private fun syncOptions(state: FlowState) {
        val dir = EspEntityStore.getDirection()
        state.aimX = dir[0]
        state.aimZ = dir[2]

        val ghostGen = NetworkFeatures.ghostGeneration()
        val underGen = NetworkFeatures.underGeneration()
        val wallGen = NetworkFeatures.wallGeneration()
        val opts = NetworkFeatures.options()

        if (state.ghostVersion != ghostGen) {
            state.ghostVersion = ghostGen
            state.pinnedLocal = if (opts.ghost) state.live[state.localShortId] else null
            state.heldUplink = if (opts.ghost) state.localPose else null
        }

        if (state.underVersion != underGen) {
            state.underVersion = underGen
            state.anchor = false
        }

        if (state.wallVersion != wallGen) {
            state.wallVersion = wallGen
            state.wallAt = System.currentTimeMillis()
            state.wallFrom = state.wallOffset
            if (opts.wall) {
                state.wallFrom = 0
                state.wallOffset = 0
            }
        }
    }

    private fun rewriteSingle(payload: ByteArray, state: FlowState, freezeNow: Boolean): RewriteResult? {
        if (payload.size < 4 || (payload[0].toInt() and 0xFF) != 0 || (payload[1].toInt() and 0xFF) != 2) {
            return null
        }
        val id = payload[2].toInt() and 0xFF
        val span = parseRecord(payload, 3, id) ?: return null

        learnLocalShortId(state, id, span.pose)
        state.live[id] = span.pose

        val target = selectPose(state, id, span.pose, freezeNow)
        if (target != null && target != span.pose) {
            return RewriteResult(replacePose(payload, span, target), true, 1, 1)
        }
        return RewriteResult(payload, false, 0, 1)
    }

    private fun rewriteBatch(payload: ByteArray, state: FlowState, freezeNow: Boolean): RewriteResult? {
        val vHeader = readVarint(payload, 0) ?: return null
        val vCount = readVarint(payload, vHeader.next) ?: return null
        val count = zigZagDecode(vCount.value)
        if (count < 0L || count > 128L) return null
        val n = count.toInt()
        val firstStart = vCount.next

        val spans = arrayOfNulls<RecordSpan>(n)
        var pos = firstStart
        for (i in 0 until n) {
            if (pos >= payload.size) return null
            val id = payload[pos].toInt() and 0xFF
            val span = parseRecord(payload, pos + 1, id) ?: return null
            if (span.end + 5 > payload.size) return null
            val vTail = readVarint(payload, span.end + 5) ?: return null
            if (vTail.next >= payload.size) return null
            span.end = vTail.next + 1
            spans[i] = span
            pos = span.end
        }

        val bos = ByteArrayOutputStream(payload.size + 64)
        bos.write(payload, 0, firstStart)

        var changedCount = 0
        var cur = firstStart
        for (i in 0 until n) {
            val id = payload[cur].toInt() and 0xFF
            val span = spans[i]!!
            learnLocalShortId(state, id, span.pose)
            state.live[id] = span.pose

            val target = selectPose(state, id, span.pose, freezeNow)
            if (target != null && target != span.pose) {
                bos.write(id)
                writeVarint(bos, target.x)
                writeVarint(bos, target.y)
                writeVarint(bos, target.z)
                bos.write(payload, span.poseEnd, span.end - span.poseEnd)
                changedCount++
            } else {
                bos.write(payload, cur, span.end - cur)
            }
            cur = span.end
        }

        val endVar = readVarint(payload, cur) ?: return null
        if (endVar.next != payload.size) {
            bos.write(payload, cur, payload.size - cur)
            return RewriteResult(bos.toByteArray(), changedCount > 0, changedCount, n)
        }
        return null
    }

    private fun parseRecord(payload: ByteArray, start: Int, id: Int): RecordSpan? {
        val vars = arrayOfNulls<Varint>(6)
        var pos = start
        for (i in 0 until 6) {
            val v = readVarint(payload, pos) ?: return null
            vars[i] = v
            pos = v.next
        }
        val vx = vars[0]!!
        val vy = vars[1]!!
        val vz = vars[2]!!
        if (!validPose(vx.value, vy.value, vz.value)) return null
        return RecordSpan(
            id = id,
            start = start,
            poseEnd = vz.next,
            end = pos,
            pose = Pose(vx.value, vy.value, vz.value),
        )
    }

    private fun heldPose(state: FlowState, id: Int, freezeNow: Boolean): Pose? {
        if (!freezeNow) return null
        if (state.localShortId > 0 && id == state.localShortId) return null
        return state.held[id]
    }

    private fun selectPose(state: FlowState, id: Int, livePose: Pose, freezeNow: Boolean): Pose? {
        val opts = NetworkFeatures.options()
        if (id == state.localShortId) {
            if (opts.ghost) {
                if (state.pinnedLocal == null) {
                    state.pinnedLocal = livePose
                }
                return state.pinnedLocal
            }
            if (opts.under) {
                return Pose(livePose.x, lowerY(state, livePose.y), livePose.z)
            }
            return livePose
        }

        val held = heldPose(state, id, freezeNow) ?: livePose
        val lp = state.localPose
        if (lp != null && NetworkFeatures.magnetActive() && !NetworkFeatures.isIgnored(id)) {
            val mag = magnetMath(
                livePose.x,
                livePose.y,
                livePose.z,
                zigZagDecode(lp.x),
                zigZagDecode(lp.z),
                state.aimX,
                state.aimZ,
            )
            if (mag != null) {
                return Pose(mag[0], mag[1], mag[2])
            }
        }
        return held
    }

    private fun learnLocalShortId(state: FlowState, id: Int, pose: Pose) {
        if (state.localShortId > 0) return
        val lp = state.localPose ?: return
        if (id <= 0 || id >= 129) return
        val dx = abs(zigZagDecode(lp.x) - zigZagDecode(pose.x))
        val dy = abs(zigZagDecode(lp.y) - zigZagDecode(pose.y))
        val dz = abs(zigZagDecode(lp.z) - zigZagDecode(pose.z))
        if (dx <= 999L && dy <= 999L && dz <= 999L) {
            state.localShortId = id
        }
    }

    private fun lowerY(state: FlowState, encodedY: Long): Long {
        if (!NetworkFeatures.underActive()) {
            state.anchor = false
            return encodedY
        }
        val res = lowerMath(encodedY, 1000, state.anchor, state.lastY)
        state.lastY = zigZagDecode(res)
        state.anchor = true
        return res
    }

    private fun wall(state: FlowState, encodedX: Long, encodedZ: Long, wallEnabled: Boolean): LongArray? {
        if (!wallEnabled && state.wallOffset == 0) return null
        val elapsed = maxOf(0L, System.currentTimeMillis() - state.wallAt)
        val step = minOf(1000L, elapsed * 3L).toInt()
        if (wallEnabled) {
            if (state.wallOffset < 1000 && (state.aimX * state.aimX + state.aimZ * state.aimZ) >= 0.01f) {
                state.wallX = state.aimX
                state.wallZ = state.aimZ
            }
            state.wallOffset = step
        } else {
            state.wallOffset = maxOf(0, state.wallFrom - step)
        }
        return wallMath(encodedX, encodedZ, state.wallX, state.wallZ, state.wallOffset)
    }

    private fun replacePose(payload: ByteArray, span: RecordSpan, pose: Pose): ByteArray {
        val bos = ByteArrayOutputStream(payload.size + 16)
        bos.write(payload, 0, span.start)
        writeVarint(bos, pose.x)
        writeVarint(bos, pose.y)
        writeVarint(bos, pose.z)
        bos.write(payload, span.poseEnd, payload.size - span.poseEnd)
        return bos.toByteArray()
    }

    private fun replacePoseBytes(
        payload: ByteArray,
        start: Int,
        end: Int,
        x: Long,
        y: Long,
        z: Long,
    ): ByteArray? {
        if (start < 0 || end < start || end > payload.size) return null
        val bos = ByteArrayOutputStream(payload.size + 16)
        bos.write(payload, 0, start)
        writeVarint(bos, x)
        writeVarint(bos, y)
        writeVarint(bos, z)
        bos.write(payload, end, payload.size - end)
        return bos.toByteArray()
    }

    private fun rebuild(
        decoded: GameProtocolEngine.Decoded,
        original: ByteArray,
        newPayload: ByteArray,
        count: Int,
    ): ByteArray {
        val encodedBody = GameProtocolEngine.encode(decoded, newPayload) ?: return original
        val rebuilt = rebuildPacket(decoded.parser, original, decoded.header, encodedBody) ?: return original
        REWRITTEN.addAndGet(count.toLong())
        return rebuilt
    }

    private fun rebuildPacket(
        parser: UdpSessionParser,
        original: ByteArray,
        header: ParsedHeader,
        encodedBody: ByteArray,
    ): ByteArray? {
        if (encodedBody.size > 65507 - header.headerSize) return null
        val order = parser.order ?: return null
        val expectedLen = if (header.headerSize == 8) 4 else 5
        if (order.size != expectedLen) return null

        val out = ByteArray(header.headerSize + encodedBody.size)
        System.arraycopy(original, 0, out, 0, header.headerSize)

        var pos = 2
        var wroteLen = false
        for (fieldIdx in order) {
            when (fieldIdx) {
                0, 3 -> pos += 1
                1, 2 -> pos += 2
                4 -> {
                    out[pos] = (((encodedBody.size ushr 8) and 0xFF) xor header.xorKey).toByte()
                    out[pos + 1] = ((encodedBody.size and 0xFF) xor header.xorKey).toByte()
                    pos += 2
                    wroteLen = true
                }
                else -> return null
            }
        }
        if (!wroteLen || pos != header.headerSize) return null
        System.arraycopy(encodedBody, 0, out, header.headerSize, encodedBody.size)
        out[1] = TeaCipher.headerChecksum(out, 0, out.size)
        return out
    }

    // ─── P0 Math Helpers (100% từ PigBoy) ───────────────────────

    private fun lowerMath(encodedY: Long, amount: Int, anchor: Boolean, lastY: Long): Long {
        val y = zigZagDecode(encodedY)
        if (anchor) {
            if (abs(y - lastY) < 450L || abs(y - (lastY + amount)) < 450L) {
                return zigZagEncode(lastY)
            }
        }
        return zigZagEncode(y - amount)
    }

    private fun magnetMath(
        encodedX: Long,
        encodedY: Long,
        encodedZ: Long,
        localX: Long,
        localZ: Long,
        aimX: Float,
        aimZ: Float,
    ): LongArray? {
        val d2 = aimX.toDouble() * aimX.toDouble() + aimZ.toDouble() * aimZ.toDouble()
        if (d2.isNaN() || d2.isInfinite() || d2 < 0.001) return null

        val x = zigZagDecode(encodedX).toDouble()
        val z = zigZagDecode(encodedZ).toDouble()
        val lx = localX.toDouble()
        val lz = localZ.toDouble()

        val dx = x - lx
        val dz = z - lz
        val dist = sqrt(dx * dx + dz * dz)
        if (dist < 500.0) return null

        val len = sqrt(d2)
        var tx = lx + (aimX.toDouble() / len) * dist
        var tz = lz + (aimZ.toDouble() / len) * dist

        val ox = tx - x
        val oz = tz - z
        val step = sqrt(ox * ox + oz * oz)
        if (step > 8000.0) {
            tx = x + (ox / step) * 8000.0
            tz = z + (oz / step) * 8000.0
        }

        return longArrayOf(
            zigZagEncode(tx.roundToLong()),
            zigZagEncode(zigZagDecode(encodedY) + 660L),
            zigZagEncode(tz.roundToLong()),
        )
    }

    private fun wallMath(
        encodedX: Long,
        encodedZ: Long,
        wallX: Float,
        wallZ: Float,
        offset: Int,
    ): LongArray? {
        val len = sqrt(wallX.toDouble() * wallX.toDouble() + wallZ.toDouble() * wallZ.toDouble())
        if (len.isNaN() || len.isInfinite() || len < 0.1) return null
        val x = zigZagDecode(encodedX) + ((wallX.toDouble() / len) * offset).roundToLong()
        val z = zigZagDecode(encodedZ) + ((wallZ.toDouble() / len) * offset).roundToLong()
        return longArrayOf(zigZagEncode(x), zigZagEncode(z))
    }

    private fun validPose(ex: Long, ey: Long, ez: Long): Boolean {
        return abs(zigZagDecode(ex).toDouble()) < 100_000_000.0 &&
            abs(zigZagDecode(ey).toDouble()) < 100_000_000.0 &&
            abs(zigZagDecode(ez).toDouble()) < 100_000_000.0
    }

    private fun readVarint(data: ByteArray, offset: Int): Varint? {
        if (offset < 0 || offset >= data.size) return null
        var value = 0L
        var pos = offset
        var shift = 0
        for (i in 0 until 10) {
            if (pos >= data.size) return null
            val b = data[pos].toInt() and 0xFF
            if (i == 9 && (b and 0xFE) != 0) return null
            value = value or ((b and 0x7F).toLong() shl shift)
            pos++
            if ((b and 0x80) == 0) {
                return Varint(value, pos)
            }
            shift += 7
        }
        return null
    }

    private fun writeVarint(bos: ByteArrayOutputStream, value: Long) {
        var v = value
        while ((v and -128L) != 0L) {
            bos.write(((v and 127L) or 128L).toInt())
            v = v ushr 7
        }
        bos.write(v.toInt())
    }

    private fun zigZagEncode(v: Long): Long = (v shl 1) xor (v shr 63)

    private fun zigZagDecode(v: Long): Long = (v ushr 1) xor -(v and 1L)
}
