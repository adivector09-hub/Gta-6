package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

object ViceRenderer {
    private val popupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    fun DrawScope.renderWorld(engine: ViceEngine) {
        val w = size.width
        val h = size.height
        val zoom = engine.camZoom
        val cx = engine.camX + engine.shakeX
        val cy = engine.camY + engine.shakeY
        val tod = engine.timeOfDay
        val t = engine.worldTime

        val isNight = tod == TimeOfDay.NIGHT
        val isSunset = tod == TimeOfDay.SUNSET
        val lightStrength = when (tod) {
            TimeOfDay.NIGHT -> 1.0f
            TimeOfDay.SUNSET -> 0.65f
            TimeOfDay.NOON -> 0.15f
        }

        // Base background (ocean deep)
        drawRect(
            color = when (tod) {
                TimeOfDay.NOON -> Color(0xFF0A6A8C)
                TimeOfDay.SUNSET -> Color(0xFF143554)
                TimeOfDay.NIGHT -> Color(0xFF071329)
            }
        )

        withTransform({
            translate(w * 0.5f, h * 0.5f)
            scale(zoom, zoom, Offset.Zero)
            translate(-cx, -cy)
        }) {
            val viewHalfW = (w * 0.55f) / zoom
            val viewHalfH = (h * 0.55f) / zoom
            val minX = cx - viewHalfW
            val maxX = cx + viewHalfW
            val minY = cy - viewHalfH
            val maxY = cy + viewHalfH

            // 1. City Concrete Base & Tropical Sand Beach
            val landColor = when (tod) {
                TimeOfDay.NOON -> Color(0xFF424A56)
                TimeOfDay.SUNSET -> Color(0xFF2B273A)
                TimeOfDay.NIGHT -> Color(0xFF181628)
            }
            drawRect(landColor, Offset(0f, 0f), Size(BOARDWALK_X, WORLD_HEIGHT))

            // Palm Plaza Grass Park (central block)
            drawRoundRect(
                color = if (isNight) Color(0xFF163D34) else Color(0xFF266D52),
                topLeft = Offset(860f, 880f),
                size = Size(300f, 300f),
                cornerRadius = CornerRadius(24f, 24f)
            )
            // Park paths & fountain
            drawLine(Color(0xFFCBBBA0).copy(alpha = 0.7f), Offset(1010f, 880f), Offset(1010f, 1180f), 26f)
            drawLine(Color(0xFFCBBBA0).copy(alpha = 0.7f), Offset(860f, 1030f), Offset(1160f, 1030f), 26f)
            drawCircle(Color(0xFFE0D5C8), 38f, Offset(1010f, 1030f))
            drawCircle(Color(0xFF00C2D6), 30f, Offset(1010f, 1030f))
            val ripple = 10f + (sin(t * 3.5f) * 0.5f + 0.5f) * 18f
            drawCircle(Color.White.copy(alpha = 0.45f), ripple, Offset(1010f, 1030f), style = Stroke(2f))

            // Boardwalk wooden promenade
            drawRect(
                color = when (tod) {
                    TimeOfDay.NOON -> Color(0xFFB38659)
                    TimeOfDay.SUNSET -> Color(0xFF7D5045)
                    TimeOfDay.NIGHT -> Color(0xFF3E2A33)
                },
                topLeft = Offset(BOARDWALK_X, 0f),
                size = Size(BEACH_START_X - BOARDWALK_X, WORLD_HEIGHT)
            )

            // Golden Sand Beach
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = when (tod) {
                        TimeOfDay.NOON -> listOf(Color(0xFFF3D8A2), Color(0xFFE8C17F))
                        TimeOfDay.SUNSET -> listOf(Color(0xFFCE9377), Color(0xFFB57268))
                        TimeOfDay.NIGHT -> listOf(Color(0xFF4F3E52), Color(0xFF3A314A))
                    },
                    startX = BEACH_START_X,
                    endX = OCEAN_START_X
                ),
                topLeft = Offset(BEACH_START_X, 0f),
                size = Size(OCEAN_START_X - BEACH_START_X + 20f, WORLD_HEIGHT)
            )

            // Animated Ocean Water & Seafoam waves
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = when (tod) {
                        TimeOfDay.NOON -> listOf(Color(0xFF1AD1C5), Color(0xFF0B93B3), Color(0xFF055B82))
                        TimeOfDay.SUNSET -> listOf(Color(0xFF2896A8), Color(0xFF224F7A), Color(0xFF141E4A))
                        TimeOfDay.NIGHT -> listOf(Color(0xFF0E4561), Color(0xFF092342), Color(0xFF040E26))
                    },
                    startX = OCEAN_START_X,
                    endX = WORLD_WIDTH
                ),
                topLeft = Offset(OCEAN_START_X, 0f),
                size = Size(WORLD_WIDTH - OCEAN_START_X + 400f, WORLD_HEIGHT)
            )
            val foamOffset = sin(t * 2.1f) * 14f
            for (waveIdx in 0..3) {
                val wx = OCEAN_START_X + 12f + waveIdx * 42f + sin(t * 1.9f + waveIdx) * 10f
                val alpha = (0.55f - waveIdx * 0.11f).coerceAtLeast(0.1f)
                drawLine(
                    color = Color.White.copy(alpha = alpha),
                    start = Offset(wx + foamOffset * 0.3f, max(0f, minY - 40f)),
                    end = Offset(wx - foamOffset * 0.3f, min(WORLD_HEIGHT, maxY + 40f)),
                    strokeWidth = if (waveIdx == 0) 9f else 3.5f
                )
            }

            // 2. Roads, Sidewalks, Lane Markings, Crosswalks
            val asphalt = when (tod) {
                TimeOfDay.NOON -> Color(0xFF2C303A)
                TimeOfDay.SUNSET -> Color(0xFF1E1B2B)
                TimeOfDay.NIGHT -> Color(0xFF12101E)
            }
            val curb = when (tod) {
                TimeOfDay.NOON -> Color(0xFF7D8594)
                TimeOfDay.SUNSET -> Color(0xFF4F465E)
                TimeOfDay.NIGHT -> Color(0xFF2E2740)
            }

            for (ry in CityMap.HORIZONTAL_ROADS) {
                drawRect(curb, Offset(120f, ry - CityMap.HALF_ROAD - 12f), Size(BOARDWALK_X - 120f, CityMap.ROAD_WIDTH + 24f))
            }
            for (rx in CityMap.VERTICAL_ROADS) {
                drawRect(curb, Offset(rx - CityMap.HALF_ROAD - 12f, 150f), Size(CityMap.ROAD_WIDTH + 24f, 2290f))
            }
            for (ry in CityMap.HORIZONTAL_ROADS) {
                drawRect(asphalt, Offset(130f, ry - CityMap.HALF_ROAD), Size(BOARDWALK_X - 130f, CityMap.ROAD_WIDTH))
            }
            for (rx in CityMap.VERTICAL_ROADS) {
                drawRect(asphalt, Offset(rx - CityMap.HALF_ROAD, 160f), Size(CityMap.ROAD_WIDTH, 2270f))
            }

            // Double yellow dividers & dashed lane stripes
            val yellowLine = Color(0xFFFFC145).copy(alpha = if (isNight) 0.9f else 0.72f)
            for (ry in CityMap.HORIZONTAL_ROADS) {
                if (ry !in minY - 120f..maxY + 120f) continue
                drawLine(yellowLine, Offset(135f, ry - 3f), Offset(BOARDWALK_X - 10f, ry - 3f), 2.5f)
                drawLine(yellowLine, Offset(135f, ry + 3f), Offset(BOARDWALK_X - 10f, ry + 3f), 2.5f)
            }
            for (rx in CityMap.VERTICAL_ROADS) {
                if (rx !in minX - 120f..maxX + 120f) continue
                drawLine(yellowLine, Offset(rx - 3f, 165f), Offset(rx - 3f, 2420f), 2.5f)
                drawLine(yellowLine, Offset(rx + 3f, 165f), Offset(rx + 3f, 2420f), 2.5f)
            }

            // Crosswalks at intersections
            val stripeColor = Color.White.copy(alpha = 0.5f)
            for (rx in CityMap.VERTICAL_ROADS) {
                if (rx !in minX - 140f..maxX + 140f) continue
                for (ry in CityMap.HORIZONTAL_ROADS) {
                    if (ry !in minY - 140f..maxY + 140f) continue
                    for (s in -2..2) {
                        val off = s * 20f
                        drawRect(stripeColor, Offset(rx + off - 4f, ry - CityMap.HALF_ROAD - 2f), Size(8f, 18f))
                        drawRect(stripeColor, Offset(rx + off - 4f, ry + CityMap.HALF_ROAD - 16f), Size(8f, 18f))
                    }
                }
            }

            // 3. Skidmarks
            for (skid in engine.skidMarks) {
                drawLine(
                    color = if (skid.isSand) Color(0xFF8B6242).copy(alpha = skid.alpha) else Color(0xFF0A0610).copy(alpha = skid.alpha),
                    start = Offset(skid.x1, skid.y1),
                    end = Offset(skid.x2, skid.y2),
                    strokeWidth = skid.width,
                    cap = StrokeCap.Round
                )
            }

            // 4. Stunt Ramps
            for (ramp in engine.city.ramps) {
                drawRoundRect(
                    color = Color(0xFF28203B),
                    topLeft = Offset(ramp.x - ramp.w / 2f, ramp.y - ramp.h / 2f),
                    size = Size(ramp.w, ramp.h),
                    cornerRadius = CornerRadius(6f, 6f)
                )
                drawRoundRect(
                    color = Color(0xFFFFC145),
                    topLeft = Offset(ramp.x - ramp.w / 2f, ramp.y - ramp.h / 2f),
                    size = Size(ramp.w, ramp.h),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(2.5f)
                )
                val pulse = 0.55f + 0.45f * sin(t * 6f)
                drawCircle(Color(0xFFFF2E93).copy(alpha = pulse), 8f, Offset(ramp.x + ramp.dirX * 12f, ramp.y + ramp.dirY * 12f))
            }

            // 5. Beach Umbrellas
            for (umb in engine.city.umbrellas) {
                if (umb.x !in minX - 60f..maxX + 60f || umb.y !in minY - 60f..maxY + 60f) continue
                // Angled shadow
                drawCircle(Color.Black.copy(alpha = 0.25f), umb.radius, Offset(umb.x + 10f, umb.y + 8f))
                rotate(umb.angle * 57.3f, Offset(umb.x, umb.y)) {
                    for (seg in 0 until 8) {
                        drawArc(
                            color = if (seg % 2 == 0) umb.color else umb.stripeColor,
                            startAngle = seg * 45f,
                            sweepAngle = 45f,
                            useCenter = true,
                            topLeft = Offset(umb.x - umb.radius, umb.y - umb.radius),
                            size = Size(umb.radius * 2f, umb.radius * 2f)
                        )
                    }
                }
                drawCircle(Color.White, 3f, Offset(umb.x, umb.y))
            }

            // 6. Active Mission Beacon Ring
            val mission = engine.activeMission
            if (mission != null && mission.kind != MissionKind.CRATE_SMASH && mission.currentIndex < mission.checkpoints.size) {
                val cp = mission.checkpoints[mission.currentIndex]
                val pulseR = cp.radius * (0.7f + 0.3f * sin(t * 6f))
                drawCircle(Color(0xFFFFC145).copy(alpha = 0.24f), pulseR, Offset(cp.x, cp.y))
                drawCircle(Color(0xFFFFC145), cp.radius, Offset(cp.x, cp.y), style = Stroke(4f))
                drawCircle(Color(0xFFFF2E93), 10f + sin(t * 8f) * 3f, Offset(cp.x, cp.y))
            }

            // 7. Destructible Crates & Pickups
            for (c in engine.city.crates) {
                if (!c.alive) continue
                if (c.x !in minX - 40f..maxX + 40f || c.y !in minY - 40f..maxY + 40f) continue
                drawRect(Color.Black.copy(alpha = 0.32f), Offset(c.x - c.size / 2f + 4f, c.y - c.size / 2f + 4f), Size(c.size, c.size))
                drawRoundRect(c.color, Offset(c.x - c.size / 2f, c.y - c.size / 2f), Size(c.size, c.size), CornerRadius(4f, 4f))
                drawRect(Color.White.copy(alpha = 0.3f), Offset(c.x - c.size / 2f + 4f, c.y - c.size / 2f + 4f), Size(c.size - 8f, c.size - 8f), style = Stroke(2f))
            }

            for (p in engine.pickups) {
                if (p.collected) continue
                if (p.x !in minX - 50f..maxX + 50f || p.y !in minY - 50f..maxY + 50f) continue
                val bob = sin(p.bobPhase) * 3f
                val pColor = when (p.kind) {
                    PickupKind.CASH -> Color(0xFF00F0A8)
                    PickupKind.HEALTH -> Color(0xFFFF4D6D)
                    PickupKind.ARMOR -> Color(0xFF00E5FF)
                    PickupKind.NITRO -> Color(0xFFFF2E93)
                    PickupKind.BRIEFCASE -> Color(0xFFFFC145)
                }
                drawCircle(pColor.copy(alpha = 0.25f), 22f + bob, Offset(p.x, p.y))
                drawCircle(pColor, 11f, Offset(p.x, p.y + bob))
                drawCircle(Color.White, 5f, Offset(p.x, p.y + bob))
            }

            // 8. Pedestrians
            for (ped in engine.peds) {
                if (ped.x !in minX - 40f..maxX + 40f || ped.y !in minY - 40f..maxY + 40f) continue
                drawPedestrian(ped.x, ped.y, ped.angle, ped.walkPhase, ped.shirtColor, ped.skinColor, ped.hairColor, ped.knockedTimer > 0f)
            }

            // 9. Vehicles (sorted with airborne player car on top)
            val sortedCars = engine.cars.sortedBy { it.z }
            for (car in sortedCars) {
                if (car.x !in minX - 110f..maxX + 110f || car.y !in minY - 110f..maxY + 110f) continue
                drawVehicle(car, lightStrength, t)
            }

            // 10. Player on foot
            if (engine.playerCar == null) {
                drawCircle(Color(0xFF00E5FF).copy(alpha = 0.28f), 20f + sin(t * 5f) * 3f, Offset(engine.playerX, engine.playerY))
                drawPedestrian(
                    x = engine.playerX,
                    y = engine.playerY,
                    angle = engine.playerAngle,
                    walkPhase = engine.playerWalkPhase,
                    shirtColor = Color(0xFFFF2E93),
                    skinColor = Color(0xFFE0AC69),
                    hairColor = Color(0xFF1A1423),
                    knocked = false
                )
                if (engine.playerMuzzleFlash > 0f) {
                    val mx = engine.playerX + cos(engine.playerAngle) * 20f
                    val my = engine.playerY + sin(engine.playerAngle) * 20f
                    drawCircle(Color(0xFF00E5FF), 11f, Offset(mx, my))
                    drawCircle(Color.White, 5f, Offset(mx, my))
                }
            }

            // 11. Projectiles
            for (proj in engine.projectiles) {
                drawLine(
                    color = proj.color,
                    start = Offset(proj.x - proj.vx * 0.028f, proj.y - proj.vy * 0.028f),
                    end = Offset(proj.x, proj.y),
                    strokeWidth = 4f,
                    cap = StrokeCap.Round
                )
                drawCircle(Color.White, 3f, Offset(proj.x, proj.y))
            }

            // 12. Particles
            for (pt in engine.particles) {
                val frac = (pt.life / pt.maxLife).coerceIn(0f, 1f)
                when (pt.kind) {
                    ParticleKind.RING -> drawCircle(pt.color.copy(alpha = frac * 0.8f), pt.size, Offset(pt.x, pt.y), style = Stroke(3.5f))
                    ParticleKind.SMOKE -> drawCircle(pt.color.copy(alpha = frac * 0.38f), pt.size, Offset(pt.x, pt.y))
                    else -> drawCircle(pt.color.copy(alpha = frac), pt.size, Offset(pt.x, pt.y))
                }
            }

            // 13. Streetlamp glowing pools (night/sunset ambience!)
            if (lightStrength > 0.3f) {
                for (lamp in engine.city.streetLamps) {
                    if (lamp.x !in minX - 100f..maxX + 100f || lamp.y !in minY - 100f..maxY + 100f) continue
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(lamp.tint.copy(alpha = 0.24f * lightStrength), Color.Transparent),
                            center = Offset(lamp.x, lamp.y),
                            radius = 78f
                        ),
                        radius = 78f,
                        center = Offset(lamp.x, lamp.y)
                    )
                    drawCircle(lamp.tint, 3.8f, Offset(lamp.x, lamp.y))
                }
            }

            // 14. TRUE 2.5D PARALLAX EXTRUDED BUILDINGS
            for (b in engine.city.buildings) {
                if (b.x + b.w < minX - 180f || b.x > maxX + 180f || b.y + b.h < minY - 180f || b.y > maxY + 180f) continue
                drawParallaxBuilding(b, cx, cy, lightStrength, isSunset, isNight)
            }

            // 15. Swaying Palm Trees (above streets/sidewalks)
            for (palm in engine.city.palms) {
                if (palm.x !in minX - 80f..maxX + 80f || palm.y !in minY - 80f..maxY + 80f) continue
                drawPalmTree(palm, t, isNight)
            }

            // 16. Police Helicopter overhead + Spotlight!
            if (engine.heli.active) {
                val hx = engine.heli.x
                val hy = engine.heli.y
                // Sweeping spotlight cone on the ground
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFFFFF).copy(alpha = 0.38f), Color(0xFF00E5FF).copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(engine.heli.spotX, engine.heli.spotY),
                        radius = 120f
                    ),
                    radius = 120f,
                    center = Offset(engine.heli.spotX, engine.heli.spotY)
                )
                // Ground shadow
                drawCircle(Color.Black.copy(alpha = 0.26f), 28f, Offset(hx + 34f, hy + 38f))
                rotate(engine.heli.angle * 57.3f, Offset(hx, hy)) {
                    drawOval(Color(0xFF1A2238), Offset(hx - 30f, hy - 14f), Size(60f, 28f))
                    drawRect(Color(0xFF1A2238), Offset(hx - 52f, hy - 4f), Size(26f, 8f))
                    // Spinning rotor blur
                    val rotDeg = engine.heli.rotorPhase * 57.3f
                    rotate(rotDeg, Offset(hx, hy)) {
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(hx - 48f, hy), Offset(hx + 48f, hy), 5f)
                        drawLine(Color.White.copy(alpha = 0.55f), Offset(hx, hy - 48f), Offset(hx, hy + 48f), 5f)
                    }
                    // Flashing strobe
                    drawCircle(if (sin(t * 16f) > 0f) Color(0xFFFF3355) else Color(0xFF2E86FF), 5f, Offset(hx, hy))
                }
            }

            // 17. Mission GPS Pointer Ring around player
            if (mission != null && mission.kind != MissionKind.CRATE_SMASH && mission.currentIndex < mission.checkpoints.size) {
                val target = mission.checkpoints[mission.currentIndex]
                val ang = atan2(target.y - engine.playerY, target.x - engine.playerX)
                val dist = hypot(target.x - engine.playerX, target.y - engine.playerY)
                if (dist > 90f) {
                    val ax = engine.playerX + cos(ang) * 58f
                    val ay = engine.playerY + sin(ang) * 58f
                    rotate(ang * 57.3f, Offset(ax, ay)) {
                        val arrowPath = Path().apply {
                            moveTo(ax + 12f, ay)
                            lineTo(ax - 7f, ay - 7f)
                            lineTo(ax - 3f, ay)
                            lineTo(ax - 7f, ay + 7f)
                            close()
                        }
                        drawPath(arrowPath, Color(0xFFFFC145))
                    }
                }
            }

            // 18. Enter-Car Highlight Ring when standing beside a vehicle
            if (engine.playerCar == null && engine.nearCar != null) {
                val nc = engine.nearCar!!
                drawCircle(
                    color = Color(0xFFFFC145).copy(alpha = 0.55f + 0.35f * sin(t * 8f)),
                    radius = nc.spec.length * 0.65f,
                    center = Offset(nc.x, nc.y),
                    style = Stroke(3f)
                )
            }

            // 19. Floating Score/Cash Popups
            for (pop in engine.popups) {
                val alpha = (pop.life / pop.maxLife).coerceIn(0f, 1f)
                popupPaint.textSize = 22f
                popupPaint.color = android.graphics.Color.argb(
                    (alpha * 255).toInt(),
                    (pop.color.red * 255).toInt(),
                    (pop.color.green * 255).toInt(),
                    (pop.color.blue * 255).toInt()
                )
                drawContext.canvas.nativeCanvas.drawText(pop.text, pop.x, pop.y, popupPaint)
            }
        }

        // 20. Atmospheric Time-of-Day Color Grade Overlay
        when (tod) {
            TimeOfDay.SUNSET -> drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x28FF2E93), Color(0x12FF9F1C), Color(0x22230B3D))
                )
            )
            TimeOfDay.NIGHT -> drawRect(
                color = Color(0x280B0724)
            )
            TimeOfDay.NOON -> Unit
        }

        // 21. Nitro Speed Lines Overlay!
        if (engine.playerCar?.nitroActive == true) {
            val center = Offset(w * 0.5f, h * 0.5f)
            val maxR = hypot(w, h) * 0.6f
            for (i in 0 until 14) {
                val ang = (i * (2f * PI.toFloat() / 14f)) + sin(t * 25f + i) * 0.05f
                val r0 = maxR * (0.48f + ((t * 4f + i * 0.13f) % 0.35f))
                val r1 = maxR
                drawLine(
                    color = (if (i % 2 == 0) Color(0xFF00E5FF) else Color(0xFFFF2E93)).copy(alpha = 0.34f),
                    start = Offset(center.x + cos(ang) * r0, center.y + sin(ang) * r0),
                    end = Offset(center.x + cos(ang) * r1, center.y + sin(ang) * r1),
                    strokeWidth = 3f
                )
            }
        }
    }

    private fun DrawScope.drawParallaxBuilding(
        b: Building,
        camX: Float,
        camY: Float,
        lightStrength: Float,
        isSunset: Boolean,
        isNight: Boolean
    ) {
        val bx = b.x
        val by = b.y
        val bw = b.w
        val bh = b.h
        val midX = bx + bw * 0.5f
        val midY = by + bh * 0.5f

        // Parallax extrusion away from camera center creates authentic 2.5D city depth!
        val parallaxScale = b.height * 0.0024f
        val ox = ((midX - camX) * parallaxScale).coerceIn(-68f, 68f)
        val oy = ((midY - camY) * parallaxScale).coerceIn(-68f, 68f)
        val rx = bx + ox
        val ry = by + oy

        // Sunset/sun ground shadow
        val shX = if (isSunset) 22f else 14f
        val shY = if (isSunset) 16f else 12f
        drawRect(
            color = Color.Black.copy(alpha = if (isNight) 0.48f else 0.34f),
            topLeft = Offset(bx + shX, by + shY),
            size = Size(bw, bh)
        )

        // Side facade walls connecting base footprint to parallax roof
        val wallDark = b.facadeColor.copy(
            red = (b.facadeColor.red * 0.72f),
            green = (b.facadeColor.green * 0.72f),
            blue = (b.facadeColor.blue * 0.72f)
        )
        val wallLight = b.facadeColor

        // Draw 4 quad sides around footprint -> roof
        // Top side
        val topWall = Path().apply {
            moveTo(bx, by); lineTo(bx + bw, by); lineTo(rx + bw, ry); lineTo(rx, ry); close()
        }
        drawPath(topWall, wallLight)
        // Bottom side
        val botWall = Path().apply {
            moveTo(bx, by + bh); lineTo(bx + bw, by + bh); lineTo(rx + bw, ry + bh); lineTo(rx, ry + bh); close()
        }
        drawPath(botWall, wallDark)
        // Left side
        val leftWall = Path().apply {
            moveTo(bx, by); lineTo(bx, by + bh); lineTo(rx, ry + bh); lineTo(rx, ry); close()
        }
        drawPath(leftWall, wallDark)
        // Right side
        val rightWall = Path().apply {
            moveTo(bx + bw, by); lineTo(bx + bw, by + bh); lineTo(rx + bw, ry + bh); lineTo(rx + bw, ry); close()
        }
        drawPath(rightWall, wallLight)

        // Neon base glow strip along ocean drive & clubs at sunset/night
        if (lightStrength > 0.25f && (b.kind == BuildingKind.ART_DECO_HOTEL || b.kind == BuildingKind.CLUB)) {
            drawRect(
                color = b.neonColor.copy(alpha = 0.26f * lightStrength),
                topLeft = Offset(bx - 6f, by - 6f),
                size = Size(bw + 12f, bh + 12f),
                style = Stroke(8f)
            )
        }

        // Roof deck
        drawRect(b.roofColor, Offset(rx, ry), Size(bw, bh))
        drawRect(b.neonColor.copy(alpha = 0.75f * lightStrength.coerceAtLeast(0.45f)), Offset(rx + 2f, ry + 2f), Size(bw - 4f, bh - 4f), style = Stroke(3f))

        // Rooftop details: Pool, Helipad, AC vents, or glass skylights
        when {
            b.hasPool -> {
                drawRoundRect(Color(0xFF00D4E8), Offset(rx + 18f, ry + 18f), Size((bw - 36f) * 0.65f, (bh - 36f) * 0.7f), CornerRadius(8f, 8f))
                drawRoundRect(Color.White.copy(alpha = 0.45f), Offset(rx + 22f, ry + 22f), Size((bw - 44f) * 0.52f, 5f), CornerRadius(3f, 3f))
            }
            b.hasHelipad -> {
                val hcx = rx + bw * 0.5f
                val hcy = ry + bh * 0.5f
                val rad = min(bw, bh) * 0.34f
                drawCircle(Color(0xFF2B3045), rad, Offset(hcx, hcy))
                drawCircle(Color(0xFFFFC145), rad - 3f, Offset(hcx, hcy), style = Stroke(3f))
                drawLine(Color.White, Offset(hcx - rad * 0.35f, hcy - rad * 0.4f), Offset(hcx - rad * 0.35f, hcy + rad * 0.4f), 4f)
                drawLine(Color.White, Offset(hcx + rad * 0.35f, hcy - rad * 0.4f), Offset(hcx + rad * 0.35f, hcy + rad * 0.4f), 4f)
                drawLine(Color.White, Offset(hcx - rad * 0.35f, hcy), Offset(hcx + rad * 0.35f, hcy), 4f)
            }
            b.kind == BuildingKind.SKYSCRAPER -> {
                drawRect(Color.Black.copy(alpha = 0.22f), Offset(rx + 14f, ry + 14f), Size(bw - 28f, bh - 28f))
                drawRect(b.neonColor.copy(alpha = 0.22f + lightStrength * 0.2f), Offset(rx + 22f, ry + 22f), Size(bw - 44f, bh - 44f))
            }
        }
    }

    private fun DrawScope.drawVehicle(car: CarEntity, lightStrength: Float, time: Float) {
        val w = car.spec.width
        val l = car.spec.length
        val liftScale = 1f + car.z * 0.0085f
        val shOff = 6f + car.z * 0.55f

        // Detached ground shadow (sells stunt ramp jumps!)
        rotate(car.angle * 57.3f, Offset(car.x + shOff, car.y + shOff)) {
            drawRoundRect(
                color = Color.Black.copy(alpha = (0.42f - car.z * 0.004f).coerceAtLeast(0.14f)),
                topLeft = Offset(car.x + shOff - l * 0.5f, car.y + shOff - w * 0.5f),
                size = Size(l, w),
                cornerRadius = CornerRadius(9f, 9f)
            )
        }

        withTransform({
            translate(car.x, car.y)
            scale(liftScale, liftScale, Offset.Zero)
            rotate(car.angle * 57.3f, Offset.Zero)
        }) {
            // Neon underglow aura
            if (car.neonColor != Color.Transparent) {
                drawRoundRect(
                    color = car.neonColor.copy(alpha = 0.32f + lightStrength * 0.22f),
                    topLeft = Offset(-l * 0.56f, -w * 0.62f),
                    size = Size(l * 1.12f, w * 1.24f),
                    cornerRadius = CornerRadius(14f, 14f)
                )
            }

            // Headlight projection cones at sunset/night
            if (lightStrength > 0.25f && !car.isParked) {
                val conePath = Path().apply {
                    moveTo(l * 0.45f, -w * 0.36f)
                    lineTo(l * 0.45f + 135f, -w * 1.55f)
                    lineTo(l * 0.45f + 135f, w * 1.55f)
                    lineTo(l * 0.45f, w * 0.36f)
                    close()
                }
                drawPath(
                    conePath,
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFFFFF8DC).copy(alpha = 0.32f * lightStrength), Color.Transparent),
                        startX = l * 0.45f,
                        endX = l * 0.45f + 135f
                    )
                )
            }

            // Body paint
            val bodyColor = if (car.damageFlash > 0f) Color.White else car.primaryColor
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(-l * 0.5f, -w * 0.5f),
                size = Size(l, w),
                cornerRadius = CornerRadius(8f, 8f)
            )
            // Police two-tone stripes
            if (car.isPolice) {
                drawRect(Color(0xFF10182B), Offset(-l * 0.22f, -w * 0.5f), Size(l * 0.44f, w))
            }
            // Glossy metallic center racing highlight
            drawRoundRect(
                color = Color.White.copy(alpha = 0.24f),
                topLeft = Offset(-l * 0.44f, -w * 0.2f),
                size = Size(l * 0.88f, w * 0.4f),
                cornerRadius = CornerRadius(5f, 5f)
            )
            // Tinted windshield & rear glass
            if (!car.spec.isConvertible) {
                drawRoundRect(
                    color = Color(0xFF161326),
                    topLeft = Offset(-l * 0.26f, -w * 0.38f),
                    size = Size(l * 0.52f, w * 0.76f),
                    cornerRadius = CornerRadius(5f, 5f)
                )
                drawRoundRect(
                    color = Color(0xFF282240),
                    topLeft = Offset(-l * 0.16f, -w * 0.32f),
                    size = Size(l * 0.3f, w * 0.64f),
                    cornerRadius = CornerRadius(3f, 3f)
                )
            } else {
                // Open convertible cockpit
                drawRoundRect(Color(0xFF2C1E2E), Offset(-l * 0.24f, -w * 0.36f), Size(l * 0.36f, w * 0.72f), CornerRadius(4f, 4f))
                drawRoundRect(Color(0xFF00E5FF).copy(alpha = 0.5f), Offset(l * 0.08f, -w * 0.37f), Size(6f, w * 0.74f), CornerRadius(2f, 2f))
            }

            // Supercar rear wing spoiler
            if (car.spec.hasSpoiler) {
                drawRoundRect(Color(0xFF181426), Offset(-l * 0.50f, -w * 0.48f), Size(7f, w * 0.96f), CornerRadius(2f, 2f))
            }

            // Headlights
            drawCircle(Color(0xFFFFF8DC), 3.4f, Offset(l * 0.46f, -w * 0.32f))
            drawCircle(Color(0xFFFFF8DC), 3.4f, Offset(l * 0.46f, w * 0.32f))

            // Tail / Brake lights
            val tailAlpha = if (car.braking) 1f else 0.6f
            val tailRad = if (car.braking) 4.6f else 3f
            drawCircle(Color(0xFFFF2A44).copy(alpha = tailAlpha), tailRad, Offset(-l * 0.48f, -w * 0.32f))
            drawCircle(Color(0xFFFF2A44).copy(alpha = tailAlpha), tailRad, Offset(-l * 0.48f, w * 0.32f))

            // Flashing police red/blue lightbar!
            if (car.isPolice) {
                val redOn = sin(car.sirenPhase) > 0f
                val rColor = if (redOn) Color(0xFFFF2A44) else Color(0xFF2E86FF)
                val bColor = if (redOn) Color(0xFF2E86FF) else Color(0xFFFF2A44)
                drawCircle(rColor.copy(alpha = 0.48f), 26f, Offset(-2f, -w * 0.3f))
                drawCircle(bColor.copy(alpha = 0.48f), 26f, Offset(-2f, w * 0.3f))
                drawRect(rColor, Offset(-3f, -w * 0.32f), Size(6f, w * 0.3f))
                drawRect(bColor, Offset(-3f, 2f), Size(6f, w * 0.3f))
            }

            // Subtle outline definition
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.35f),
                topLeft = Offset(-l * 0.5f, -w * 0.5f),
                size = Size(l, w),
                cornerRadius = CornerRadius(8f, 8f),
                style = Stroke(1.6f)
            )
        }
    }

    private fun DrawScope.drawPedestrian(
        x: Float,
        y: Float,
        angle: Float,
        walkPhase: Float,
        shirtColor: Color,
        skinColor: Color,
        hairColor: Color,
        knocked: Boolean
    ) {
        val swing = if (knocked) 0f else sin(walkPhase) * 4.5f
        drawCircle(Color.Black.copy(alpha = 0.32f), 11f, Offset(x + 3f, y + 4f))
        rotate(angle * 57.3f, Offset(x, y)) {
            if (knocked) {
                drawRoundRect(shirtColor, Offset(x - 10f, y - 6f), Size(20f, 12f), CornerRadius(4f, 4f))
                drawCircle(skinColor, 5f, Offset(x + 10f, y))
            } else {
                // Arms swinging
                drawCircle(skinColor, 3.6f, Offset(x + swing, y - 9f))
                drawCircle(skinColor, 3.6f, Offset(x - swing, y + 9f))
                // Shoulders / torso
                drawOval(shirtColor, Offset(x - 6f, y - 10f), Size(12f, 20f))
                // Head & hair
                drawCircle(skinColor, 6.2f, Offset(x + 1f, y))
                drawCircle(hairColor, 5.4f, Offset(x - 1f, y))
            }
        }
    }

    private fun DrawScope.drawPalmTree(palm: PalmTree, time: Float, isNight: Boolean) {
        val swayX = sin(time * 1.4f + palm.phase) * 3.5f
        val swayY = cos(time * 1.1f + palm.phase) * 2.5f
        val cx = palm.x + swayX
        val cy = palm.y + swayY
        // Shadow
        drawCircle(Color.Black.copy(alpha = 0.22f), palm.radius * 0.9f, Offset(palm.x + 16f, palm.y + 12f))
        // Fronds
        val frondColor = if (isNight) Color(0xFF1A5A46) else Color(0xFF288C5E)
        val frondTip = if (isNight) Color(0xFF237D61) else Color(0xFF42B872)
        for (i in 0 until 7) {
            val ang = (i * (360f / 7f)) + sin(time * 1.5f + palm.phase + i) * 5f
            rotate(ang, Offset(cx, cy)) {
                drawOval(
                    color = if (i % 2 == 0) frondColor else frondTip,
                    topLeft = Offset(cx, cy - 5.5f),
                    size = Size(palm.radius, 11f)
                )
            }
        }
        drawCircle(Color(0xFF5E412F), 4.5f, Offset(cx, cy))
    }

    fun DrawScope.renderMiniMap(engine: ViceEngine) {
        val w = size.width
        val h = size.height
        val radius = min(w, h) * 0.5f
        val scale = radius / 540f

        // Background
        drawCircle(Color(0xFF0E0B1E), radius, Offset(w * 0.5f, h * 0.5f))

        withTransform({
            clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(0f, 0f, w, h)) })
            translate(w * 0.5f, h * 0.5f)
            scale(scale, scale, Offset.Zero)
            translate(-engine.playerX, -engine.playerY)
        }) {
            // Ocean
            drawRect(Color(0xFF0D4E73), Offset(OCEAN_START_X, 0f), Size(WORLD_WIDTH - OCEAN_START_X + 600f, WORLD_HEIGHT))
            // Beach
            drawRect(Color(0xFF9C7258), Offset(BEACH_START_X, 0f), Size(OCEAN_START_X - BEACH_START_X, WORLD_HEIGHT))
            // Roads
            for (ry in CityMap.HORIZONTAL_ROADS) {
                drawRect(Color(0xFF4A4261), Offset(130f, ry - CityMap.HALF_ROAD), Size(BOARDWALK_X - 130f, CityMap.ROAD_WIDTH))
            }
            for (rx in CityMap.VERTICAL_ROADS) {
                drawRect(Color(0xFF4A4261), Offset(rx - CityMap.HALF_ROAD, 160f), Size(CityMap.ROAD_WIDTH, 2270f))
            }
            // Buildings
            for (b in engine.city.buildings) {
                drawRect(Color(0xFF282140), Offset(b.x, b.y), Size(b.w, b.h))
            }
            // Active mission GPS route line + target marker
            val mission = engine.activeMission
            if (mission != null && mission.kind != MissionKind.CRATE_SMASH && mission.currentIndex < mission.checkpoints.size) {
                val target = mission.checkpoints[mission.currentIndex]
                drawLine(Color(0xFFFFC145), Offset(engine.playerX, engine.playerY), Offset(target.x, target.y), 14f)
                drawCircle(Color(0xFFFFC145), 42f, Offset(target.x, target.y))
                drawCircle(Color(0xFFFF2E93), 22f, Offset(target.x, target.y))
            }
            // Police blips flashing red/blue
            val flashRed = sin(engine.worldTime * 14f) > 0f
            for (car in engine.cars) {
                if (car.isPolice) {
                    drawCircle(if (flashRed) Color(0xFFFF2A44) else Color(0xFF2E86FF), 26f, Offset(car.x, car.y))
                } else if (car.isParked && car.spec.carClass == CarClass.SUPER) {
                    drawCircle(Color(0xFF00E5FF), 18f, Offset(car.x, car.y))
                }
            }
        }

        // Center player arrow
        rotate(engine.playerAngle * 57.3f, Offset(w * 0.5f, h * 0.5f)) {
            val path = Path().apply {
                moveTo(w * 0.5f + 9f, h * 0.5f)
                lineTo(w * 0.5f - 6f, h * 0.5f - 6f)
                lineTo(w * 0.5f - 3f, h * 0.5f)
                lineTo(w * 0.5f - 6f, h * 0.5f + 6f)
                close()
            }
            drawPath(path, Color.White)
        }
    }

    private fun min(a: Float, b: Float) = if (a < b) a else b
    private fun max(a: Float, b: Float) = if (a > b) a else b
}
