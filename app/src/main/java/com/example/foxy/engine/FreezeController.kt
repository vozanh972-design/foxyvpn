package com.example.foxy.engine

/**
 * FreezeController — Điều khiển đóng băng tọa độ (Freeze / Auto Freeze / Aim Lag / Scope Freeze).
 * Port 100% logic từ PIG_BOY_PROXY (com.fakelag.sunnymod.engine.FreezeController).
 */
object FreezeController {

    private const val FIRE_HOLD_MS = 700L
    private const val SCOPE_HOLD_MS = 1800L

    @Volatile var tunnelActive: Boolean = true
    @Volatile var manualAvailable: Boolean = false
        private set
    @Volatile var manualFreeze: Boolean = false
        private set
    @Volatile var autoFreeze: Boolean = false
        private set
    @Volatile var aimLag: Boolean = false
        private set
    @Volatile var scopeFreeze: Boolean = false
        private set

    @Volatile private var firing: Boolean = false
    @Volatile private var scoping: Boolean = false
    @Volatile private var firePulseUntil: Long = 0L
    @Volatile private var scopePulseUntil: Long = 0L

    @Synchronized
    fun configure(
        manualAvailable: Boolean,
        manualFreeze: Boolean,
        autoFreeze: Boolean,
        aimLag: Boolean,
        scopeFreeze: Boolean,
    ) {
        this.manualAvailable = manualAvailable
        this.manualFreeze = manualAvailable && manualFreeze
        this.autoFreeze = autoFreeze
        this.aimLag = aimLag
        this.scopeFreeze = scopeFreeze
    }

    @Synchronized
    fun setManualAvailable(available: Boolean) {
        manualAvailable = available
        if (!available) manualFreeze = false
    }

    @Synchronized
    fun applyManualFreeze(on: Boolean) {
        manualFreeze = manualAvailable && on
    }

    @Synchronized
    fun setManualFreeze(on: Boolean) {
        manualFreeze = on
    }

    @Synchronized
    fun setAutoFreeze(on: Boolean) {
        autoFreeze = on
    }

    @Synchronized
    fun setAimLag(on: Boolean) {
        aimLag = on
    }

    @Synchronized
    fun setScopeFreeze(on: Boolean) {
        scopeFreeze = on
    }

    fun isAutoRequested(): Boolean = autoFreeze

    fun isAutoFreeze(): Boolean =
        autoFreeze || manualAvailable || manualFreeze || aimLag || scopeFreeze

    @Synchronized
    fun isFreezeActive(): Boolean {
        val now = System.currentTimeMillis()
        if (!tunnelActive) return false
        if (manualFreeze) return true
        if (aimLag && (firing || now < firePulseUntil)) return true
        if (scopeFreeze && (scoping || now < scopePulseUntil)) return true
        return false
    }

    @Synchronized
    fun observeCommand(command: Int, outbound: Boolean, data: ByteArray? = null) {
        if (!outbound) return
        val now = System.currentTimeMillis()
        when (command) {
            103 -> {
                firing = false
                scoping = false
                firePulseUntil = 0L
                scopePulseUntil = 0L
            }
            104 -> {
                firing = true
                firePulseUntil = now + FIRE_HOLD_MS
            }
            105 -> {
                firing = false
                firePulseUntil = 0L
            }
            137 -> {
                scoping = true
                scopePulseUntil = now + SCOPE_HOLD_MS
            }
            138 -> {
                scoping = false
                scopePulseUntil = 0L
            }
        }
    }

    fun isFiring(): Boolean = synchronized(this) {
        firing || System.currentTimeMillis() < firePulseUntil
    }

    @Synchronized
    fun resetRuntime() {
        firing = false
        scoping = false
        firePulseUntil = 0L
        scopePulseUntil = 0L
    }
}

/**
 * NetworkFeatures — Điều khiển Magnetic, Ghost Hacker, Under Player, Wall Pass, Teleport.
 * Port 100% logic từ PIG_BOY_PROXY (com.fakelag.sunnymod.engine.NetworkFeatures).
 */
object NetworkFeatures {

    data class Options(
        val magnet: Boolean = false,
        val ghost: Boolean = false,
        val under: Boolean = false,
        val wall: Boolean = false,
        val teleport: Boolean = false,
        val speed: Int = 3,
    )

    @Volatile private var options = Options()
    private val ignored = BooleanArray(256)

    private var firing = false
    private var scoping = false
    private var fireAt = 0L
    private var fireUntil = 0L
    private var scopeAt = 0L
    private var scopeUntil = 0L

    private var tpState = 0
    private var tpGeneration = 0L
    private var ghostGeneration = 0L
    private var underGeneration = 0L
    private var wallGeneration = 0L
    private var wallChangedAt = 0L

    fun options(): Options = options

    @Synchronized
    fun configure(
        magnet: Boolean,
        ghost: Boolean,
        under: Boolean,
        wall: Boolean,
        teleport: Boolean,
        speed: Int = 3,
    ) {
        if (options.ghost != ghost) ghostGeneration++
        if (options.under != under) underGeneration++
        if (options.wall != wall) {
            wallGeneration++
            wallChangedAt = System.currentTimeMillis()
        }
        if (options.teleport && !teleport) {
            tpState = 0
            tpGeneration++
        }
        options = Options(magnet, ghost, under, wall, teleport, speed.coerceIn(1, 10))
    }

    @Synchronized
    fun observe(command: Int, outbound: Boolean) {
        if (!outbound) return
        val now = System.currentTimeMillis()
        when (command) {
            103 -> {
                scoping = false
                firing = false
                scopeUntil = 0L
                fireUntil = 0L
            }
            104 -> {
                firing = true
                fireAt = now
                fireUntil = now + 700L
            }
            105 -> {
                firing = false
                fireUntil = 0L
            }
            137 -> {
                scoping = true
                scopeAt = now
                scopeUntil = now + 1800L
            }
            138 -> {
                scoping = false
                scopeUntil = 0L
            }
        }
    }

    @Synchronized
    fun magnetActive(): Boolean {
        val now = System.currentTimeMillis()
        if (!options.magnet) return false
        if (firing && now - fireAt <= 5000L) return true
        if (scoping && now - scopeAt <= 5000L) return true
        return false
    }

    @Synchronized
    fun underActive(): Boolean {
        val now = System.currentTimeMillis()
        if (firing && now - fireAt >= 2000L) firing = false
        if (scoping && now - scopeAt >= 2000L) scoping = false
        return options.under &&
            !firing &&
            !scoping &&
            now >= fireUntil &&
            now >= scopeUntil
    }

    @Synchronized
    fun nextTeleport() {
        if (!options.teleport) return
        when (tpState) {
            0 -> {
                tpGeneration++
                tpState = 1
            }
            1 -> tpState = 2
            else -> {
                tpState = 0
                tpGeneration++
            }
        }
    }

    @Synchronized
    fun finishTeleport(gen: Long) {
        if (gen == tpGeneration) {
            tpState = 0
            tpGeneration++
        }
    }

    @Synchronized
    fun teleportState(): Int = if (options.teleport) tpState else 0

    @Synchronized
    fun teleportGeneration(): Long = tpGeneration

    @Synchronized
    fun ghostGeneration(): Long = ghostGeneration

    @Synchronized
    fun underGeneration(): Long = underGeneration

    @Synchronized
    fun wallGeneration(): Long = wallGeneration

    @Synchronized
    fun wallChangedAt(): Long = wallChangedAt

    @Synchronized
    fun ignore(id: Int, v: Boolean) {
        if (id in 1 until ignored.size) ignored[id] = v
    }

    @Synchronized
    fun isIgnored(id: Int): Boolean =
        id >= 0 && id < ignored.size && ignored[id]

    @Synchronized
    fun disable() {
        configure(
            magnet = false,
            ghost = false,
            under = false,
            wall = false,
            teleport = false,
            speed = 3,
        )
        resetRuntime()
    }

    @Synchronized
    fun resetRuntime() {
        scoping = false
        firing = false
        scopeUntil = 0L
        fireUntil = 0L
        tpState = 0
        tpGeneration++
        ghostGeneration++
        underGeneration++
        wallGeneration++
        wallChangedAt = System.currentTimeMillis()
        ignored.fill(false)
    }
}
