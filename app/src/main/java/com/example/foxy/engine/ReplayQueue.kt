package com.example.foxy.engine

/**
 * Hàng đợi giữ & phát lại gói tin UDP (Teleport) — port từ PigBoy ReplayQueue & P0.replayDelay.
 */
class ReplayQueue {

    interface Sink {
        fun send(data: ByteArray)
    }

    data class Packet(
        val data: ByteArray,
        val sink: Sink,
        val timeMs: Long,
    )

    private val packets = ArrayList<Packet>()
    private var bytes = 0
    private var generation = -1L
    private var started = -1L

    @Synchronized
    private fun sync(gen: Long) {
        if (generation != gen) {
            packets.clear()
            bytes = 0
            generation = gen
            started = -1L
        }
    }

    @Synchronized
    fun hold(data: ByteArray, sink: Sink, timeMs: Long, state: Int, gen: Long): Boolean {
        sync(gen)
        if (state == 0) return false
        if (state == 1 && packets.size < MAX_PACKETS && data.size <= MAX_BYTES - bytes) {
            packets.add(Packet(data, sink, timeMs))
            bytes += data.size
            return true
        }
        return state == 1
    }

    @Synchronized
    fun start(state: Int, gen: Long): ArrayList<Packet>? {
        sync(gen)
        if (state != 2 || started == gen) return null
        started = gen
        val copy = ArrayList(packets)
        packets.clear()
        bytes = 0
        return copy
    }

    @Synchronized
    fun count(): Int = packets.size

    @Synchronized
    fun clear() {
        packets.clear()
        bytes = 0
        generation = -1L
        started = -1L
    }

    companion object {
        private const val MAX_PACKETS = 5000
        private const val MAX_BYTES = 0x400000 // 4 MB

        fun replayDelay(
            pktTime: Long,
            baseTime: Long,
            now: Long,
            startWallTime: Long,
            speed: Int,
        ): Long {
            val s = speed.coerceIn(1, 10).toLong()
            val targetTime = startWallTime + (pktTime - baseTime) / s
            return maxOf(0L, targetTime - now)
        }
    }
}
