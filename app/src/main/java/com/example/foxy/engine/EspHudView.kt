package com.example.foxy.engine

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

/**
 * EspHudView — Rewrite từ EspHudView.java gốc (Pigboy).
 *
 * Thay đổi duy nhất so với bản gốc:
 *   - Line color: trắng thay vì xanh lá (0,255,0)
 *   - Box color:  trắng thay vì xanh lá
 *   - Label: bỏ "PIG BOY ~ Main Account Safe", chỉ hiện khoảng cách "Xm"
 *
 * Logic drawing 100% từ code gốc:
 *   - Line từ (W/2, dp(44)) → đầu entity   [gốc: 0.5f*width, dp(44)]
 *   - Box: RoundRect, 0.46*height x height, corner dp(5)
 *   - Health bar: bên phải box, dọc, xanh/đỏ
 *   - invalidate() chỉ gọi khi espEnabled = true
 */
class EspHudView(context: Context) : View(context) {

    // Các field giống bản gốc
    @Volatile var espEnabled      = false
    @Volatile var distanceEnabled = false
    @Volatile var boxEnabled      = false
    @Volatile var fovEnabled      = false
    @Volatile var lineEnabled     = false
    @Volatile var playerCountEnabled = false
        private set
    @Volatile var vpnConnected = false
        private set
    @Volatile var fovRadiusDp  = 60f
    @Volatile var smoothEnabled = true
    // Alpha = 255 (fully opaque) — gốc dùng opacity(100) = min(255, round(100*2.55)) = 255
    @Volatile var boxAlpha   = 255
    @Volatile var lineAlpha  = 255
    @Volatile var radarEnabled  = false
    @Volatile var radarV2Enabled = false
        private set
    @Volatile var mocoEnabled = false
        private set

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text  = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tmpRect = RectF()
    private val tmpPath = Path()
    private val poseFrames:   HashMap<Int, EspPoseInterpolator> = HashMap()
    private val prevHpMap:    HashMap<Int, Float> = HashMap()
    private val mocoMarkedUntilMs: HashMap<Int, Long> = HashMap()
    private val localSmoother = LocalCameraSmoother()
    private var lastFrame = 0L

    // Cache localPlayer cuối cùng biết — giúp ESP không tắt lúc chết/hồi sinh
    @Volatile private var lastKnownLocalPlayer: EspEntityStore.Entity? = null

    private val isRenderActive: Boolean
        get() = espEnabled && (distanceEnabled || boxEnabled || radarEnabled || radarV2Enabled || fovEnabled || lineEnabled || playerCountEnabled || mocoEnabled)

    // ─── Tốc độ render: target 60fps = 16ms, dùng Choreographer ──
    // postInvalidateOnAnimation() sync với vsync của màn hình thay vì invalidate() loop thô
    private val frameCallback: android.view.Choreographer.FrameCallback =
        android.view.Choreographer.FrameCallback { _ ->
            if (isRenderActive) {
                invalidate()
                android.view.Choreographer.getInstance().postFrameCallback(frameCallback)
            }
        }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val snap = EspEntityStore.snapshot()

        val effectiveSnap = if (snap.localPlayer != null) {
            lastKnownLocalPlayer = snap.localPlayer
            snap
        } else if (lastKnownLocalPlayer != null) {
            snap.copy(localPlayer = lastKnownLocalPlayer)
        } else {
            null
        }

        if (espEnabled) {
            val smoothSnap = if (effectiveSnap != null) localSmoother.smooth(effectiveSnap) else null
            if (smoothSnap != null) {
                if (distanceEnabled || boxEnabled || radarEnabled || lineEnabled || mocoEnabled) drawEsp(canvas, smoothSnap)
            } else {
                poseFrames.clear()
                prevHpMap.clear()
                mocoMarkedUntilMs.clear()
                lastFrame = 0L
            }

            // Vòng tâm luôn căn giữa màn hình (hiển thị ngay cả khi chưa có snapshot để dễ căn chỉnh)
            if (fovEnabled) {
                drawFovCircle(canvas)
                if (radarV2Enabled && smoothSnap != null) {
                    drawRadarV2(canvas, smoothSnap)
                }
            }

            // Báo số lượng Player căn giữa trên cùng
            if (playerCountEnabled) {
                val playerCount = effectiveSnap?.entities?.size ?: snap.entities.size
                drawPlayerCountBanner(canvas, playerCount)
            }
        } else if (effectiveSnap == null) {
            poseFrames.clear()
            lastFrame = 0L
        }

        // Dòng Telegram dời xuống căn giữa phía dưới màn hình
        if (vpnConnected) {
            drawInfoBanner(canvas)
        }
    }

    /** Bật/tắt công tắc tổng Mắt thần */
    fun setEsp(on: Boolean) {
        espEnabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Khoảng cách ([ID] Xm + HP) độc lập */
    fun setDistance(on: Boolean) {
        distanceEnabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Khung 4 cạnh (Box) độc lập */
    fun setBox(on: Boolean) {
        boxEnabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Radar độc lập */
    fun setRadar(on: Boolean) {
        radarEnabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Radar V2 (mũi tên + khoảng cách 360° quanh vòng tâm FOV) */
    fun setRadarV2(on: Boolean) {
        radarV2Enabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Vòng tâm (FOV) độc lập */
    fun setFov(on: Boolean) {
        fovEnabled = on
        syncRenderLoop()
    }

    /** Cập nhật bán kính Vòng tâm (dp) */
    fun setFovRadius(radiusDp: Float) {
        fovRadiusDp = radiusDp.coerceIn(20f, 180f)
        if (fovEnabled) invalidate()
    }

    /** Bật/tắt Đường chỉ (Line) độc lập */
    fun setLine(on: Boolean) {
        lineEnabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Báo Player căn giữa phía trên */
    fun setPlayerCount(on: Boolean) {
        playerCountEnabled = on
        syncRenderLoop()
    }

    /** Bật/tắt Moco Đánh Dấu trên đầu địch */
    fun setMoco(on: Boolean) {
        mocoEnabled = on
        syncRenderLoop()
    }

    /** Cập nhật trạng thái VPN để hiện/ẩn dòng thông tin trên cùng */
    fun setVpnConnected(connected: Boolean) {
        vpnConnected = connected
        postInvalidate()
    }

    fun syncRenderLoop() {
        val ch = android.view.Choreographer.getInstance()
        ch.removeFrameCallback(frameCallback)
        if (isRenderActive) {
            ch.postFrameCallback(frameCallback)
        } else {
            invalidate()
        }
    }

    /** Bật ESP — giữ tương thích */
    fun enable() = setEsp(true)

    /** Tắt ESP — giữ tương thích */
    fun disable() = setEsp(false)

    // ─── drawEsp: Skeleton ESP posture-aware — xuyên tường, xa=xanh, gần=đỏ ──

    private fun drawEsp(canvas: Canvas, smoothSnap: EspEntityStore.Snapshot) {
        val W = width.toFloat()
        val H = height.toFloat()
        if (W <= 0f || H <= 0f) return

        val now = System.currentTimeMillis()
        lastFrame = now

        val seen = HashSet<Int>()
        val localTeam = smoothSnap.localPlayer?.team ?: -1

        for (entity in smoothSnap.entities) {
            val dx   = entity.x - (smoothSnap.localPlayer?.x ?: 0f)
            val dy   = entity.y - (smoothSnap.localPlayer?.y ?: 0f)
            val dz   = entity.z - (smoothSnap.localPlayer?.z ?: 0f)
            val dist = kotlin.math.sqrt(dx * dx + dy * dy + dz * dz)
            if (dist < 0.15f) continue

            // Smooth interpolation vị trí
            val interp = poseFrames.getOrPut(entity.id) { EspPoseInterpolator() }
            val pos = interp.sample(entity.x, entity.y, entity.z, entity.updatedAt, now, smoothEnabled)
            val ex = pos[0]; val ey = pos[1]; val ez = pos[2]

            // ── Màu theo team + khoảng cách ───────────────────────
            val isTeammate = localTeam >= 0 && entity.team == localTeam && entity.team != 0
            val isKnocked  = entity.knocked
            val alpha = boxAlpha

            // Xa = trắng, gần = đỏ | knocked = cam | teammate = xanh
            val skelColor = when {
                isKnocked  -> Color.argb(alpha, 255, 165,   0)   // cam
                isTeammate -> Color.argb(alpha,  80, 200, 255)   // xanh
                dist < 30f -> Color.argb(alpha, 255,  40,  40)   // đỏ đậm
                dist < 60f -> Color.argb(alpha, 255, 100,  60)   // đỏ cam
                dist < 100f-> Color.argb(alpha, 255, 200, 120)   // vàng nhạt
                dist < 150f-> Color.argb(alpha, 200, 220, 200)   // trắng xanh
                else       -> Color.argb(alpha, 255, 255, 255)   // trắng
            }

            // ── Posture — đọc từ action_flag thật ─────────────────
            // poseHeightMult: 1.0=đứng, 0.65=ngồi, 0.3=nằm
            val ph  = entity.poseHeightMult
            // Shoulder/hand width thu hẹp khi prone
            val shW = if (entity.isProne) 0.15f else 0.3f
            val hdW = if (entity.isProne) 0.3f  else 0.5f

            // Helper project (chiếu thẳng 3D -> 2D tức thì theo camera đã làm mượt)
            fun proj(wx: Float, wy: Float, wz: Float): FloatArray? =
                PacketProjection.project(W, H, smoothSnap, wx, wy, wz)?.let {
                    floatArrayOf(it[0], it[1])
                }

            // ── Project skeleton 11 điểm: thử bone thực → fallback ước tính ──
            // Đọc bone thực từ memory nếu có boneBaseAddr
            val bone: BoneSkeleton? = if (entity.boneBaseAddr > 0L)
                BoneMemReader.readSkeleton(entity.boneBaseAddr)
            else null

            val sHEAD:    FloatArray?
            val sNECK:    FloatArray?
            val sCHEST:   FloatArray?
            val sBELLY:   FloatArray?
            val sPELVIS:  FloatArray?
            val sLSHOULD: FloatArray?
            val sRSHOULD: FloatArray?
            val sLHAND:   FloatArray?
            val sRHAND:   FloatArray?
            val sLFOOT:   FloatArray?
            val sRFOOT:   FloatArray?

            if (bone != null) {
                // ── Dùng bone positions thực từ memory (world XYZ) ──
                fun bProj(b: FloatArray?) = b?.let { proj(it[0], it[1], it[2]) }
                sHEAD    = bProj(bone.head)
                sNECK    = bProj(bone.neck)
                sCHEST   = bProj(bone.spine1)      // bone_Spine1 = ngực
                sBELLY   = bProj(bone.spine)        // bone_Spine  = bụng
                sPELVIS  = bProj(bone.hips)         // bone_Hips   = hông/pelvis
                sLSHOULD = bProj(bone.leftClav)     // bone_LeftClav  = vai trái
                sRSHOULD = bProj(bone.rightClav)    // bone_RightClav = vai phải
                sLHAND   = bProj(bone.leftHand)     // bone_LeftHand
                sRHAND   = bProj(bone.rightHand)    // bone_RightHand
                sLFOOT   = bProj(bone.leftAnkle)    // bone_LeftAnkle
                sRFOOT   = bProj(bone.rightAnkle)   // bone_RightAnkle
            } else {
                // ── Fallback: ước tính tương đối (logic gốc) ──
                sHEAD    = proj(ex,       ey + 1.75f * ph, ez)
                sNECK    = proj(ex,       ey + 1.55f * ph, ez)
                sCHEST   = proj(ex,       ey + 1.35f * ph, ez)
                sBELLY   = proj(ex,       ey + 1.00f * ph, ez)
                sPELVIS  = proj(ex,       ey + 0.75f * ph, ez)
                sLSHOULD = proj(ex - shW, ey + 1.40f * ph, ez)
                sRSHOULD = proj(ex + shW, ey + 1.40f * ph, ez)
                sLHAND   = proj(ex - hdW, ey + 0.90f * ph, ez)
                sRHAND   = proj(ex + hdW, ey + 0.90f * ph, ez)
                sLFOOT   = proj(ex - 0.2f, ey + 0.0f,     ez)
                sRFOOT   = proj(ex + 0.2f, ey + 0.0f,     ez)
            }

            if (sHEAD == null) {
                continue
            }
            val headScrX = sHEAD[0]
            val headScrY = sHEAD[1]
            seen += entity.id

            val footScrY = sLFOOT?.get(1) ?: (sRFOOT?.get(1) ?: headScrY + 80f)
            val rawH = kotlin.math.abs(footScrY - headScrY).coerceAtLeast(dp(18f))
            val isWide = isKnocked || entity.isProne
            val boxH = if (isWide) (rawH * 0.85f).coerceAtLeast(dp(22f)) else rawH
            val boxBottomY = (headScrY - dp(4f)) + boxH + dp(6f)

            // ══ ĐƯỜNG CHỈ (từ cạnh dưới lên, dừng đúng mép dưới chân/khung, không lố vào thân) ═
            if (lineEnabled) {
                drawSnapLine(canvas, W, H, headScrX, boxBottomY, skelColor)
            }

            // ══ KHUNG NỔI BẬT (chỉ vẽ khi boxEnabled = true) ══════════
            if (boxEnabled) {
                drawHighlightBox(
                    canvas = canvas,
                    hx = headScrX,
                    hy = headScrY,
                    fy = footScrY,
                    dist = dist,
                    isKnocked = isKnocked,
                    isProne = entity.isProne,
                    isTeammate = isTeammate,
                    alpha = alpha,
                )
            }

            // ══ KHOẢNG CÁCH: [ID] Xm + HP bar (chỉ vẽ khi distanceEnabled = true) ═
            if (distanceEnabled) {
                val footRef2 = sLFOOT ?: sRFOOT
                drawNameplate(canvas, entity, headScrX, headScrY - dp(22f), dist, skelColor, isTeammate, footRef2)
            }

            // ══ MOCO ĐÁNH DẤU: mắt Moco trên đầu địch + đếm giờ khi mất máu ══
            val curHp = entity.hpRatio
            val prevHp = prevHpMap[entity.id]
            if (prevHp != null && curHp < prevHp - 0.005f && !isTeammate) {
                mocoMarkedUntilMs[entity.id] = now + 6000L
            }
            prevHpMap[entity.id] = curHp

            if (mocoEnabled && !isTeammate) {
                val remainMs = ((mocoMarkedUntilMs[entity.id] ?: 0L) - now).coerceAtLeast(0L)
                val mocoAnchorY = if (distanceEnabled) headScrY - dp(38f) else headScrY - dp(10f)
                drawMocoMarker(canvas, headScrX, mocoAnchorY, dist, remainMs, alpha)
            }
        }

        poseFrames.keys.retainAll(seen)
        prevHpMap.keys.retainAll(seen)
        mocoMarkedUntilMs.keys.retainAll(seen)

        // ══ RADAR: chỉ hiện chấm tròn khi radarEnabled = true ════════
        if (radarEnabled) {
            drawRadar(canvas, smoothSnap, W, H)
        }
    }

    // ─── drawFovCircle: vòng tròn luôn căn giữa màn hình ──────────

    private fun drawFovCircle(canvas: Canvas) {
        val cx = width * 0.5f
        val cy = height * 0.5f
        if (cx <= 0f || cy <= 0f) return
        val r = dp(fovRadiusDp)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = if (radarV2Enabled) dp(1.4f) else dp(1.2f)
        paint.color = if (radarV2Enabled) Color.argb(215, 225, 35, 35) else Color.argb(175, 255, 255, 255)
        canvas.drawCircle(cx, cy, r, paint)
    }

    // ─── drawRadarV2: mũi tên vàng + badge mét quanh vòng tâm FOV 360° ──

    private fun drawRadarV2(canvas: Canvas, snapshot: EspEntityStore.Snapshot) {
        val lp = snapshot.localPlayer ?: return
        val cx = width * 0.5f
        val cy = height * 0.5f
        if (cx <= 0f || cy <= 0f) return

        val r = dp(fovRadiusDp)
        val arrowLen = dp(9.5f)
        val arrowHalfW = dp(5.2f)
        val pillOffset = dp(17f)
        val pillH = dp(15f)

        text.typeface = android.graphics.Typeface.DEFAULT_BOLD
        text.textSize = dp(8.8f)
        text.textAlign = Paint.Align.CENTER

        for (entity in snapshot.entities) {
            val relX = entity.x - lp.x
            val relY = entity.y - lp.y
            val relZ = entity.z - lp.z
            val dist = sqrt(relX * relX + relY * relY + relZ * relZ)
            if (dist < 0.5f || dist > 350f) continue

            val rot = PacketProjection.radar(relX, relZ, snapshot.yawRadians)
            // rot[0] = right, rot[1] = forward -> trên màn hình: top = -PI/2, right = 0, bottom = +PI/2, left = PI
            val angle = atan2(-rot[1], rot[0])
            val cosA = cos(angle)
            val sinA = sin(angle)

            // 1. Mũi tên tam giác vàng viền đen nằm ngay trên vành vòng tâm, chĩa ra hướng địch
            val tipX = cx + cosA * (r + dp(2f))
            val tipY = cy + sinA * (r + dp(2f))
            val baseCx = cx + cosA * (r + dp(2f) - arrowLen)
            val baseCy = cy + sinA * (r + dp(2f) - arrowLen)
            val perpX = -sinA * arrowHalfW
            val perpY = cosA * arrowHalfW

            tmpPath.reset()
            tmpPath.moveTo(tipX, tipY)
            tmpPath.lineTo(baseCx + perpX, baseCy + perpY)
            tmpPath.lineTo(baseCx - perpX, baseCy - perpY)
            tmpPath.close()

            paint.style = Paint.Style.FILL
            paint.color = if (entity.knocked) Color.rgb(255, 85, 45) else Color.rgb(255, 225, 0)
            canvas.drawPath(tmpPath, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1.1f)
            paint.color = Color.BLACK
            canvas.drawPath(tmpPath, paint)

            // 2. Nhãn khoảng cách "Xm" nền tối nằm ngay phía trong vành tròn
            val labelR = (r - pillOffset).coerceAtLeast(dp(16f))
            val px = cx + cosA * labelR
            val py = cy + sinA * labelR
            val distTxt = "${dist.toInt()} m"
            val tw = text.measureText(distTxt)
            val pillW = tw + dp(8f)

            tmpRect.set(px - pillW * 0.5f, py - pillH * 0.5f, px + pillW * 0.5f, py + pillH * 0.5f)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(205, 16, 18, 22)
            canvas.drawRoundRect(tmpRect, dp(3.5f), dp(3.5f), paint)

            val fm = text.fontMetrics
            val ty = py - (fm.ascent + fm.descent) * 0.5f
            text.color = Color.WHITE
            canvas.drawText(distTxt, px, ty, text)
        }
    }

    // ─── drawSnapLine: đường chỉ từ cạnh dưới màn hình lên tới mép dưới mục tiêu ──

    private fun drawSnapLine(canvas: Canvas, W: Float, H: Float, targetX: Float, targetBottomY: Float, skelColor: Int) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        paint.color = Color.argb(
            (lineAlpha * 0.85f).toInt(),
            Color.red(skelColor), Color.green(skelColor), Color.blue(skelColor)
        )
        canvas.drawLine(W * 0.5f, H, targetX, targetBottomY, paint)
    }

    // ─── drawMocoMarker: tam giác ngược + con mắt Moco trên đầu địch ──

    private fun drawMocoMarker(
        canvas: Canvas,
        cx: Float,
        tipY: Float,
        dist: Float,
        remainMs: Long,
        alpha: Int,
    ) {
        val scale = (1.15f - dist * 0.002f).coerceIn(0.75f, 1.15f)
        val halfW = dp(9.5f * scale)
        val h = dp(13f * scale)
        val topY = tipY - h
        val isHitMarked = remainMs > 0L

        val accentColor = if (isHitMarked) {
            Color.argb(alpha, 255, 70, 95)   // Đỏ/hồng rực khi vừa bắn trúng (Moco kích hoạt)
        } else {
            Color.argb(alpha, 0, 229, 255)   // Xanh cyan đặc trưng của Moco
        }

        // Tam giác ngược đỉnh nhọn chỉ xuống đầu địch
        tmpPath.reset()
        tmpPath.moveTo(cx - halfW, topY)
        tmpPath.lineTo(cx + halfW, topY)
        tmpPath.lineTo(cx, tipY)
        tmpPath.close()

        paint.style = Paint.Style.FILL
        paint.color = Color.argb((alpha * 0.55f).toInt().coerceIn(0, 255), 8, 16, 24)
        canvas.drawPath(tmpPath, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.5f)
        paint.color = accentColor
        canvas.drawPath(tmpPath, paint)

        // Con mắt Moco nằm giữa tam giác
        val eyeCy = topY + h * 0.40f
        val eyeRx = halfW * 0.48f
        val eyeRy = h * 0.20f
        tmpRect.set(cx - eyeRx, eyeCy - eyeRy, cx + eyeRx, eyeCy + eyeRy)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.1f)
        paint.color = Color.argb(alpha, 255, 255, 255)
        canvas.drawOval(tmpRect, paint)

        paint.style = Paint.Style.FILL
        paint.color = accentColor
        canvas.drawCircle(cx, eyeCy, dp(1.9f * scale), paint)

        // Thanh đếm ngược 6s ngay phía trên tam giác khi địch vừa bị bắn trúng
        if (isHitMarked) {
            val barW = halfW * 1.9f
            val barL = cx - barW * 0.5f
            val barT = topY - dp(4.5f)
            val barB = barT + dp(2.2f)
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(160, 12, 12, 18)
            tmpRect.set(barL, barT, barL + barW, barB)
            canvas.drawRoundRect(tmpRect, dp(1f), dp(1f), paint)

            val ratio = (remainMs / 6000f).coerceIn(0f, 1f)
            paint.color = accentColor
            tmpRect.set(barL, barT, barL + barW * ratio, barB)
            canvas.drawRoundRect(tmpRect, dp(1f), dp(1f), paint)
        }
    }

    // ─── drawPlayerCountBanner: báo số lượng địch căn giữa trên cùng ──

    private fun drawPlayerCountBanner(canvas: Canvas, count: Int) {
        val cx = width * 0.5f
        if (cx <= 0f) return

        val label = "PLAYER : $count"
        text.typeface = android.graphics.Typeface.DEFAULT_BOLD
        text.textSize = dp(11.5f)
        text.textAlign = Paint.Align.CENTER

        val textW = text.measureText(label)
        val pillW = (textW + dp(20f)).coerceAtLeast(dp(86f))
        val pillH = dp(22f)
        val top = dp(10f)
        tmpRect.set(cx - pillW * 0.5f, top, cx + pillW * 0.5f, top + pillH)

        // Nền tối nổi bật + viền đỏ khi có địch, xanh lá khi 0 địch
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(175, 16, 20, 24)
        canvas.drawRoundRect(tmpRect, dp(11f), dp(11f), paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.4f)
        paint.color = if (count > 0) Color.rgb(255, 65, 65) else Color.rgb(70, 220, 130)
        canvas.drawRoundRect(tmpRect, dp(11f), dp(11f), paint)

        val fm = text.fontMetrics
        val textY = top + pillH * 0.5f - (fm.ascent + fm.descent) * 0.5f
        text.color = Color.argb(190, 0, 0, 0)
        canvas.drawText(label, cx + dp(0.7f), textY + dp(0.7f), text)
        text.color = if (count > 0) Color.rgb(255, 95, 95) else Color.WHITE
        canvas.drawText(label, cx, textY, text)
    }

    // ─── drawInfoBanner: dòng chữ Telegram nằm ngay dưới Báo Player (hoặc trên cùng nếu tắt Báo Player) ──

    private fun drawInfoBanner(canvas: Canvas) {
        val cx = width * 0.5f
        if (cx <= 0f) return
        val y = if (espEnabled && playerCountEnabled) dp(44f) else dp(18f)
        text.typeface = android.graphics.Typeface.DEFAULT_BOLD
        text.textSize = dp(10f)
        text.textAlign = Paint.Align.CENTER
        text.color = Color.argb(190, 0, 0, 0)
        canvas.drawText("[ TELEGRAM : t.me/lunexchitgamee ]", cx + dp(0.8f), y + dp(0.8f), text)
        text.color = Color.WHITE
        canvas.drawText("[ TELEGRAM : t.me/lunexchitgamee ]", cx, y, text)
    }

    // ─── drawHighlightBox: khung hộp 4 cạnh khép kín có nền phát sáng + viền đậm ──

    private fun drawHighlightBox(
        canvas: Canvas,
        hx: Float,
        hy: Float,
        fy: Float,
        dist: Float,
        isKnocked: Boolean,
        isProne: Boolean,
        isTeammate: Boolean,
        alpha: Int,
    ) {
        val rawH = kotlin.math.abs(fy - hy).coerceAtLeast(dp(18f))
        val isWide = isKnocked || isProne
        val boxH = if (isWide) (rawH * 0.85f).coerceAtLeast(dp(22f)) else rawH
        val boxW = if (isWide) (boxH * 1.18f).coerceAtLeast(dp(34f)) else (boxH * 0.50f).coerceAtLeast(dp(14f))

        val left  = hx - boxW * 0.5f
        val right = hx + boxW * 0.5f
        val top   = hy - dp(4f)
        val bot   = top + boxH + dp(6f)
        tmpRect.set(left, top, right, bot)
        val r     = dp(2f)

        // Màu nổi bật giống mẫu: gục/gần = đỏ rực, địch xa/trung bình = xanh lá neon, đồng đội = xanh dương
        val (rCol, gCol, bCol) = when {
            isTeammate -> Triple(60, 190, 255)
            isKnocked || dist < 25f -> Triple(255, 42, 42)
            else -> Triple(40, 245, 95)
        }

        // 1. Nền bán trong suốt nổi bật bên trong khung
        val fillAlpha = ((alpha / 255f) * (if (isKnocked) 72f else 52f)).toInt().coerceIn(0, 255)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(fillAlpha, rCol, gCol, bCol)
        canvas.drawRoundRect(tmpRect, r, r, paint)

        // 2. Viền tối mỏng phía ngoài để tách nền sáng
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2.8f)
        paint.color = Color.argb(((alpha / 255f) * 110f).toInt(), 0, 0, 0)
        canvas.drawRoundRect(tmpRect, r, r, paint)

        // 3. Viền màu chính đậm, sắc nét 4 cạnh khép kín
        paint.strokeWidth = dp(1.7f)
        paint.color = Color.argb(((alpha / 255f) * 240f).toInt(), rCol, gCol, bCol)
        canvas.drawRoundRect(tmpRect, r, r, paint)
    }

    // ─── Nameplate gọn nhẹ: [ID] Xm + HP bar mảnh bên dưới ─────────────────

    private fun drawNameplate(
        canvas: Canvas,
        entity: EspEntityStore.Entity,
        cx: Float,
        headTop: Float,
        dist: Float,
        skelColor: Int,
        isTeammate: Boolean,
        footRef: FloatArray?,
    ) {
        val badgeText = entity.id.toString()
        val distTxt = "${dist.toInt()}m"

        val badgeColor = when {
            entity.knocked -> Color.rgb(255, 165, 0)
            isTeammate     -> Color.rgb(50, 150, 255)
            else           -> Color.rgb(220, 55, 55)
        }

        val badgeSize = dp(13f)
        val gap = dp(4f)

        text.typeface = android.graphics.Typeface.DEFAULT_BOLD
        text.textSize = dp(10f)
        val distW = text.measureText(distTxt)

        val totalW = badgeSize + gap + distW
        val startX = cx - totalW * 0.5f
        val tagBottom = headTop - dp(5f)
        val tagTop = tagBottom - badgeSize

        // Badge vuông nhỏ chứa số ID
        paint.style = Paint.Style.FILL
        paint.color = badgeColor
        tmpRect.set(startX, tagTop, startX + badgeSize, tagBottom)
        canvas.drawRoundRect(tmpRect, dp(2.5f), dp(2.5f), paint)

        text.textSize = dp(8f)
        text.color = Color.WHITE
        text.textAlign = Paint.Align.CENTER
        val fmBadge = text.fontMetrics
        val badgeTextY = tagTop + badgeSize * 0.5f - (fmBadge.ascent + fmBadge.descent) * 0.5f
        canvas.drawText(badgeText, startX + badgeSize * 0.5f, badgeTextY, text)

        // Khoảng cách Xm kế bên badge (vẽ bóng 1px nhanh thay vì Blur shadowLayer)
        text.textSize = dp(10f)
        text.textAlign = Paint.Align.LEFT
        val fmDist = text.fontMetrics
        val distTextY = tagTop + badgeSize * 0.5f - (fmDist.ascent + fmDist.descent) * 0.5f
        text.color = Color.argb(190, 0, 0, 0)
        canvas.drawText(distTxt, startX + badgeSize + gap + dp(0.8f), distTextY + dp(0.8f), text)
        text.color = Color.WHITE
        canvas.drawText(distTxt, startX + badgeSize + gap, distTextY, text)

        // Thanh HP mảnh gọn đúng bằng bề rộng tag (tối thiểu 26dp)
        val hpW = totalW.coerceAtLeast(dp(26f))
        val hpL = cx - hpW * 0.5f
        val hpR = hpL + hpW
        val hpT = tagBottom + dp(2f)
        val hpB = hpT + dp(2.2f)
        val hpRatio = entity.hpRatio

        paint.style = Paint.Style.FILL
        paint.color = Color.argb(150, 15, 15, 15)
        tmpRect.set(hpL, hpT, hpR, hpB)
        canvas.drawRoundRect(tmpRect, dp(1f), dp(1f), paint)

        paint.color = when {
            hpRatio > 0.6f -> Color.rgb(60, 220, 100)
            hpRatio > 0.3f -> Color.rgb(255, 190, 40)
            else           -> Color.rgb(255, 60, 60)
        }
        tmpRect.set(hpL, hpT, hpL + hpW * hpRatio, hpB)
        canvas.drawRoundRect(tmpRect, dp(1f), dp(1f), paint)
    }

    // ─── drawRadar: gom các chấm tròn vào Radar (chỉ hiện khi radarEnabled) ───

    private fun drawRadar(canvas: Canvas, snapshot: EspEntityStore.Snapshot, W: Float, H: Float) {
        val lp = snapshot.localPlayer ?: return
        val localTeam = lp.team

        val radius = dp(46f)
        val cx = dp(62f)
        val cy = dp(186f).coerceAtMost(H - radius - dp(16f))
        val maxRange = 160f  // mét tối đa hiển thị trong vòng radar

        // Nền tròn tối bán trong suốt
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(145, 14, 20, 24)
        canvas.drawCircle(cx, cy, radius, paint)

        // Viền ngoài + vòng trong
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(1.2f)
        paint.color = Color.argb(130, 255, 255, 255)
        canvas.drawCircle(cx, cy, radius, paint)

        paint.strokeWidth = dp(0.7f)
        paint.color = Color.argb(45, 255, 255, 255)
        canvas.drawCircle(cx, cy, radius * 0.5f, paint)
        canvas.drawLine(cx - radius, cy, cx + radius, cy, paint)
        canvas.drawLine(cx, cy - radius, cx, cy + radius, paint)

        // Chấm bản thân ở tâm
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(cx, cy, dp(2.6f), paint)

        // Chấm tròn các entity trên radar (chỉ hiện chấm tròn, không chữ)
        val maxDotOffset = radius - dp(3.5f)
        for (entity in snapshot.entities) {
            val relX = entity.x - lp.x
            val relZ = entity.z - lp.z
            val rot = PacketProjection.radar(relX, relZ, snapshot.yawRadians)
            // rot[0] = right, rot[1] = forward
            var dx = (rot[0] / maxRange) * radius
            var dy = -(rot[1] / maxRange) * radius
            val len = sqrt(dx * dx + dy * dy)
            if (len > maxDotOffset && len > 0.001f) {
                val scale = maxDotOffset / len
                dx *= scale
                dy *= scale
            }

            val isTeammate = localTeam >= 0 && entity.team == localTeam && entity.team != 0
            paint.style = Paint.Style.FILL
            paint.color = when {
                entity.knocked -> Color.rgb(255, 165, 0)
                isTeammate     -> Color.rgb(80, 180, 255)
                else           -> Color.rgb(255, 55, 55)
            }
            canvas.drawCircle(cx + dx, cy + dy, dp(3f), paint)
        }
    }

    // ─── Helpers ─────────────────────────────────────────────────

    private fun dp(v: Float) = resources.displayMetrics.density * v
    private fun clamp(v: Float, min: Float, max: Float) = v.coerceIn(min, max)
}

// ─────────────────────────────────────────────────────────────────
// EspPoseInterpolator — Nội suy vị trí giữa 2 keyframe (giống gốc)
// EspPoseInterpolator — Copy y chang tu FULL_LOGIC/04_ESP_RENDER.java
class EspPoseInterpolator {
    private var x = 0f; private var y = 0f; private var z = 0f
    private var px = 0f; private var py = 0f; private var pz = 0f
    private var time = 0L; private var previousTime = 0L
    private var ready = false

    fun sample(newX: Float, newY: Float, newZ: Float,
               entityTime: Long, now: Long, smooth: Boolean): FloatArray {

        // === RESET CONDITIONS (copy tu FULL_LOGIC) ===
        val shouldReset = !ready
            || entityTime < this.time
            || (now - this.time) > 1000L           // Gap > 1 giay (entity mat tich)
            || dist2(newX-x, newY-y, newZ-z) > 625f // Gốc line 181: sqrt(dist2) > 25 = dist > 25m (25²=625)

        if (shouldReset) {
            px = newX; x = newX
            py = newY; y = newY
            pz = newZ; z = newZ
            previousTime = entityTime; time = entityTime
            ready = true
            return floatArrayOf(newX, newY, newZ)
        }

        // === UPDATE KEYFRAME ===
        if (entityTime > this.time) {
            px = x; py = y; pz = z; previousTime = this.time
            x = newX; y = newY; z = newZ; this.time = entityTime
        }

        // === INTERPOLATE ===
        val dt = this.time - this.previousTime
        if (dt <= 0 || dt > 600L) {
            return floatArrayOf(this.x, this.y, this.z)
        }

        // Giảm độ trễ nội suy xuống 5ms/4ms + ngoại suy mượt tối đa 85ms để bám sát mục tiêu hơn
        val offset = if (smooth) 5L else 4L
        val elapsed = now - offset - this.previousTime
        if (elapsed <= dt) {
            val t = (elapsed.toFloat() / dt.toFloat()).coerceIn(0f, 1f)
            val f = if (smooth) (3f - 2f * t) * t * t else t
            return floatArrayOf(
                px + (x - px) * f,
                py + (y - py) * f,
                pz + (z - pz) * f
            )
        }

        val leadFrac = ((elapsed - dt).coerceIn(0L, 85L).toFloat() / dt.toFloat()).coerceAtMost(0.65f)
        return floatArrayOf(
            x + (x - px) * leadFrac,
            y + (y - py) * leadFrac,
            z + (z - pz) * leadFrac
        )
    }

    private fun dist2(dx: Float, dy: Float, dz: Float) = dx*dx + dy*dy + dz*dz
}

// ─────────────────────────────────────────────────────────────────
// LocalCameraSmoother — Làm mượt vị trí & hướng camera localPlayer ở 60-120Hz
// Loại bỏ hiện tượng giật cục theo nhịp ~15-20Hz của packet outbound
// ─────────────────────────────────────────────────────────────────
private class LocalCameraSmoother {
    private var ready = false
    private var lx = 0f; private var ly = 0f; private var lz = 0f
    private var dx = 0f; private var dy = 0f; private var dz = 1f
    private var lastNs = 0L

    fun smooth(snap: EspEntityStore.Snapshot): EspEntityStore.Snapshot {
        val lp = snap.localPlayer ?: run {
            ready = false
            return snap
        }
        val nowNs = android.os.SystemClock.elapsedRealtimeNanos()
        if (!ready || lastNs == 0L) {
            lx = lp.x; ly = lp.y; lz = lp.z
            dx = snap.dirX; dy = snap.dirY; dz = snap.dirZ
            lastNs = nowNs
            ready = true
            return snap
        }

        val dtSec = ((nowNs - lastNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastNs = nowNs

        // Nếu dịch chuyển quá xa (>15m, hồi sinh/nhảy dù) thì snap thẳng
        val distSq = (lp.x - lx) * (lp.x - lx) + (lp.y - ly) * (lp.y - ly) + (lp.z - lz) * (lp.z - lz)
        if (distSq > 225f) {
            lx = lp.x; ly = lp.y; lz = lp.z
        } else {
            val posAlpha = 1f - kotlin.math.exp(-38f * dtSec)
            lx += (lp.x - lx) * posAlpha
            ly += (lp.y - ly) * posAlpha
            lz += (lp.z - lz) * posAlpha
        }

        // Làm mượt hướng nhìn camera (phản hồi nhanh 48f để bám sát lúc lia tâm)
        val dirAlpha = 1f - kotlin.math.exp(-48f * dtSec)
        val ndx = dx + (snap.dirX - dx) * dirAlpha
        val ndy = dy + (snap.dirY - dy) * dirAlpha
        val ndz = dz + (snap.dirZ - dz) * dirAlpha
        val mag = sqrt(ndx * ndx + ndy * ndy + ndz * ndz)
        if (mag > 1e-4f) {
            dx = ndx / mag; dy = ndy / mag; dz = ndz / mag
        }

        val yaw = atan2(dx.toDouble(), dz.toDouble()).toFloat()
        return snap.copy(
            localPlayer = lp.copy(x = lx, y = ly, z = lz),
            yawRadians = yaw,
            dirX = dx,
            dirY = dy,
            dirZ = dz,
        )
    }
}


// ─────────────────────────────────────────────────────────────────
// PacketProjection — Từ PacketProjection.java gốc
// Camera TPP: back=3.0, side=0.35, eye=1.6, hfov=91.49°
// ─────────────────────────────────────────────────────────────────
object PacketProjection {

    @Volatile private var camBack = 3.0f
    @Volatile private var camSide = 0.35f
    @Volatile private var camEye  = 1.6f
    @Volatile private var hFovDeg = 91.49f

    fun setCamera(back: Float, side: Float, eye: Float, fovDeg: Float) {
        camBack = back.coerceIn(0.5f, 8f)
        camSide = side.coerceIn(-2f, 2f)
        camEye  = eye.coerceIn(0.5f, 3f)
        hFovDeg = fovDeg.coerceIn(50f, 120f)
    }

    fun project(W: Float, H: Float, snap: EspEntityStore.Snapshot,
                wx: Float, wy: Float, wz: Float): FloatArray? {
        val lp = snap.localPlayer ?: return null
        if (W <= 0f || H <= 0f) return null

        var dx = snap.dirX; var dy = snap.dirY; var dz = snap.dirZ
        if (dx == 0f && dy == 0f && dz == 0f) {
            dx = sin(snap.yawRadians); dy = 0f; dz = cos(snap.yawRadians)
        }
        val dmag = sqrt(dx*dx + dy*dy + dz*dz)
        if (dmag < 1e-5f) return null
        dx /= dmag; dy /= dmag; dz /= dmag

        val hMag = sqrt(dx*dx + dz*dz)
        if (hMag < 1e-5f) return null
        val rx =  dz / hMag
        val rz = -dx / hMag

        val cx = lp.x - camBack*dx + camSide*rx
        val cy = lp.y + camEye - camBack*dy
        val cz = lp.z - camBack*dz + camSide*rz

        val ex = wx - cx; val ey = wy - cy; val ez = wz - cz
        val depth = dx*ex + dy*ey + dz*ez
        if (depth < 0.15f) return null

        // vFovHalfTan = tan(hFov/2) / 1.7778 (matches original line 76)
        val vFovHalfTan = (tan(Math.toRadians(hFovDeg * 0.5)) / 1.7777777777777778).toFloat()
        val aspect = W / H

        // Right projection (screenX) — denominator = aspect * vFovHalfTan (= hFovHalfTan cho 16:9)
        val screenX = W * 0.5f + W * 0.5f * (rx*ex + rz*ez) / (depth * maxOf(0.05f, aspect * vFovHalfTan))

        // Up vector = look × right (cross product, NOT Gram-Schmidt)
        // upX = dy*rz,  upY = dz*rx - dx*rz,  upZ = -dy*rx
        val upX = dy * rz
        val upY = dz * rx - dx * rz
        val upZ = -dy * rx
        val upDot = upX*ex + upY*ey + upZ*ez

        // screenY denominator = vFovHalfTan (vertical FOV)
        val screenY = H * 0.5f - H * 0.5f * upDot / (depth * maxOf(0.05f, vFovHalfTan))

        if (!screenX.isFinite() || !screenY.isFinite()) return null
        return floatArrayOf(screenX, screenY, depth)
    }

    fun radar(relX: Float, relZ: Float, yawRad: Float): FloatArray {
        val s = sin(yawRad); val c = cos(yawRad)
        return floatArrayOf(relX*c - relZ*s, relX*s + relZ*c)
    }
}
