package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Garage
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.game.HudSnapshot
import com.example.game.ScreenMode
import com.example.game.TimeOfDay
import com.example.game.VehicleCatalog
import com.example.game.VehicleSpec
import com.example.game.ViceEngine
import com.example.game.ViceRenderer.renderMiniMap
import com.example.game.ViceRenderer.renderWorld
import com.example.ui.theme.BebasNeueFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceBlueAlert
import com.example.ui.theme.ViceCardGlass
import com.example.ui.theme.ViceCoral
import com.example.ui.theme.ViceCyan
import com.example.ui.theme.ViceMagenta
import com.example.ui.theme.ViceMint
import com.example.ui.theme.ViceRedAlert
import com.example.ui.theme.ViceSunsetGold
import com.example.ui.theme.ViceSurface
import com.example.ui.theme.ViceVoid
import kotlin.math.sin

@Composable
fun ViceHorizonApp(engine: ViceEngine) {
    val hud by engine.hudState.collectAsState()
    var frameTick by remember { mutableLongStateOf(0L) }

    // Dedicated 60 FPS frame ticker driving simulation + direct Canvas redraw
    LaunchedEffect(engine) {
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastNanos = now
                engine.step(dt)
                frameTick = now
            }
        }
    }

    // Back button behavior for overlays
    BackHandler(enabled = hud.screenMode != ScreenMode.MENU) {
        when (hud.screenMode) {
            ScreenMode.GARAGE -> engine.closeGarage()
            ScreenMode.PAUSED -> engine.togglePause()
            ScreenMode.PLAYING -> engine.togglePause()
            ScreenMode.BUSTED, ScreenMode.WASTED -> engine.returnToMenu()
            ScreenMode.MENU -> Unit
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ViceVoid)
    ) {
        if (hud.screenMode == ScreenMode.MENU) {
            MainMenuScreen(
                hud = hud,
                onPlayFreeRoam = { engine.startPlay(launchMission = false) },
                onStartMission = { engine.startPlay(launchMission = true) },
                onCycleTime = { engine.cycleTimeOfDay() },
                onToggleMute = { engine.toggleMute() }
            )
        } else {
            // Live 60 FPS Open-World Canvas
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("game_world_canvas")
            ) {
                // Reading frameTick inside DrawScope guarantees smooth Canvas-only redraws at 60 FPS
                @Suppress("UNUSED_EXPRESSION")
                frameTick
                renderWorld(engine)
            }

            // Gameplay HUD & Multi-Touch Controls
            if (hud.screenMode == ScreenMode.PLAYING) {
                GameplayHudOverlay(engine = engine, hud = hud, frameTick = frameTick)
            }

            // Mission / District Banner Toast
            AnimatedVisibility(
                visible = hud.bannerText != null && hud.screenMode == ScreenMode.PLAYING,
                enter = fadeIn() + scaleIn(initialScale = 0.88f),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 140.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = hud.bannerText.orEmpty(),
                        fontFamily = BebasNeueFamily,
                        fontSize = 44.sp,
                        letterSpacing = 3.sp,
                        color = hud.bannerColor
                    )
                    if (!hud.bannerSubtext.isNullOrBlank()) {
                        Text(
                            text = hud.bannerSubtext.orEmpty(),
                            fontFamily = ChakraPetchFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier
                                .background(Color(0xAA0A0618), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Garage Modal Overlay
            AnimatedVisibility(
                visible = hud.screenMode == ScreenMode.GARAGE,
                enter = fadeIn() + scaleIn(initialScale = 0.94f),
                exit = fadeOut()
            ) {
                GarageOverlay(
                    hud = hud,
                    onSelectNeon = { engine.selectNeon(it) },
                    onBuyOrSpawn = { engine.buyOrSpawnCar(it) },
                    onClose = { engine.closeGarage() }
                )
            }

            // Pause Overlay
            if (hud.screenMode == ScreenMode.PAUSED) {
                PauseOverlay(
                    hud = hud,
                    onResume = { engine.togglePause() },
                    onOpenGarage = { engine.openGarage() },
                    onStartMission = {
                        engine.togglePause()
                        engine.startNextMission()
                    },
                    onCycleTime = { engine.cycleTimeOfDay() },
                    onToggleMusic = { engine.toggleMusic() },
                    onToggleMute = { engine.toggleMute() },
                    onMainMenu = { engine.returnToMenu() }
                )
            }

            // Busted / Wasted End Screen
            if (hud.screenMode == ScreenMode.BUSTED || hud.screenMode == ScreenMode.WASTED) {
                StatusEndOverlay(
                    isBusted = hud.screenMode == ScreenMode.BUSTED,
                    cash = hud.cash,
                    onRespawn = { engine.respawnPlayer() },
                    onMenu = { engine.returnToMenu() }
                )
            }
        }
    }
}

@Composable
private fun MainMenuScreen(
    hud: HudSnapshot,
    onPlayFreeRoam: () -> Unit,
    onStartMission: () -> Unit,
    onCycleTime: () -> Unit,
    onToggleMute: () -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_vice_hero_1798529022383)
    } else null

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed generated coastal sunset supercar key art
        AsyncImage(
            model = R.drawable.img_vice_hero_1798529022383,
            contentDescription = stringResource(R.string.cd_hero_art),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .scale(1.03f)
        )

        // Dramatic Vice sunset vignette scrim for razor-sharp title legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xCC0A0618),
                        0.34f to Color(0x55120A24),
                        0.68f to Color(0x88120826),
                        1f to Color(0xEE0A0618)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar: Cash badge + Audio / Time pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = ViceCardGlass,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(1.dp, ViceMint.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$${hud.cash}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = ViceMint
                        )
                        if (hud.missionsCompleted > 0) {
                            Text(
                                text = "  •  ${hud.missionsCompleted} JOBS",
                                fontFamily = ChakraPetchFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = ViceSunsetGold
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onCycleTime,
                        modifier = Modifier
                            .testTag("menu_time_toggle")
                            .background(ViceCardGlass, CircleShape)
                    ) {
                        Icon(
                            imageVector = when (hud.timeOfDay) {
                                TimeOfDay.SUNSET -> Icons.Rounded.WbTwilight
                                TimeOfDay.NIGHT -> Icons.Rounded.NightsStay
                                TimeOfDay.NOON -> Icons.Rounded.WbSunny
                            },
                            contentDescription = stringResource(R.string.cd_time_toggle),
                            tint = ViceSunsetGold,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .testTag("menu_audio_toggle")
                            .background(ViceCardGlass, CircleShape)
                    ) {
                        Icon(
                            imageVector = if (hud.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = stringResource(R.string.cd_audio_toggle),
                            tint = if (hud.muted) TextMuted else ViceCyan,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Iconic Condensed Vice Horizon Title Lockup
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.tagline),
                    fontFamily = ChakraPetchFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    letterSpacing = 3.5.sp,
                    color = ViceCyan
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "VICE HORIZON",
                    fontFamily = BebasNeueFamily,
                    fontSize = 72.sp,
                    lineHeight = 66.sp,
                    letterSpacing = 5.sp,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(ViceCyan, ViceMagenta, ViceSunsetGold)))
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Primary Launch Actions
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = onPlayFreeRoam,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ViceMagenta,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("play_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(26.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.play_now),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        letterSpacing = 2.5.sp
                    )
                }

                OutlinedButton(
                    onClick = onStartMission,
                    shape = RoundedCornerShape(18.dp),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, ViceSunsetGold),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xAA160E2E),
                        contentColor = ViceSunsetGold
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_mission_button")
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.start_mission),
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 2.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "OCEAN DRIVE  •  ${hud.timeOfDay.label}",
                fontFamily = ChakraPetchFamily,
                fontSize = 11.sp,
                letterSpacing = 1.8.sp,
                color = TextSecondary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun GameplayHudOverlay(
    engine: ViceEngine,
    hud: HudSnapshot,
    frameTick: Long
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        val isCompactPortrait = maxWidth < 520.dp
        val mapSize = if (isCompactPortrait) 104.dp else 120.dp

        // TOP-LEFT: Iconic Circular Vice Mini-Map with curved Health & Armor bezel arcs
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(mapSize + 14.dp)
                .testTag("minimap_radar")
                .semantics { contentDescription = "City radar minimap" },
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(mapSize)
                    .clip(CircleShape)
            ) {
                @Suppress("UNUSED_EXPRESSION")
                frameTick
                renderMiniMap(engine)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 4.dp.toPx()
                // Health arc (left-bottom emerald)
                drawArc(
                    color = Color(0x66000000),
                    startAngle = 100f,
                    sweepAngle = 115f,
                    useCenter = false,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ViceMint,
                    startAngle = 100f,
                    sweepAngle = 115f * (hud.health / 100f).coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
                // Armor arc (right-bottom cyan)
                drawArc(
                    color = Color(0x66000000),
                    startAngle = -35f,
                    sweepAngle = 115f,
                    useCenter = false,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ViceCyan,
                    startAngle = -35f,
                    sweepAngle = 115f * (hud.armor / 100f).coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(strokeW, cap = StrokeCap.Round)
                )
            }
            // District badge tucked under minimap
            Text(
                text = hud.district,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                letterSpacing = 1.sp,
                color = ViceSunsetGold,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .background(Color(0xCC0A0618), RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp)
            )
        }

        // TOP-CENTER: Mission Timer Pill OR Speedometer Badge
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (hud.missionTitle != null) {
                Surface(
                    color = Color(0xCC120A28),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.border(1.dp, ViceSunsetGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "${hud.missionTitle}  ${hud.missionTimeLeft.toInt()}s",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = ViceSunsetGold
                        )
                        Text(
                            text = hud.missionObjective.orEmpty(),
                            fontFamily = PlusJakartaFamily,
                            fontSize = 10.sp,
                            color = TextPrimary
                        )
                    }
                }
            }

            if (hud.inCar) {
                Surface(
                    color = Color(0xB80A0618),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, ViceCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${hud.speedKmh}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = if (hud.speedKmh > 170) ViceMagenta else TextPrimary
                        )
                        Text(
                            text = "KM/H",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 9.sp,
                            color = ViceCyan,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                        Text(
                            text = hud.gear,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = ViceSunsetGold,
                            modifier = Modifier.padding(bottom = 1.dp)
                        )
                    }
                }
            }
        }

        // TOP-RIGHT: Cash, 5-Star Wanted Meter, and Compact Action Icons
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "$${hud.cash}",
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = 1.sp,
                color = ViceMint,
                modifier = Modifier
                    .background(Color(0xAA0A0618), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            )

            // 5-Star Wanted Row
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier
                    .background(Color(0x880A0618), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                for (s in 1..5) {
                    val active = s <= hud.wantedStars
                    val tint = when {
                        !active -> Color(0x44FFFFFF)
                        hud.wantedFlashing -> ViceRedAlert
                        else -> ViceBlueAlert
                    }
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Quick utility icon cluster (48dp touch targets)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = { engine.startNextMission() },
                    modifier = Modifier
                        .testTag("hud_mission_button")
                        .background(ViceCardGlass, CircleShape)
                        .border(1.dp, ViceSunsetGold.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Flag,
                        contentDescription = stringResource(R.string.cd_mission),
                        tint = ViceSunsetGold,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { engine.openGarage() },
                    modifier = Modifier
                        .testTag("hud_garage_button")
                        .background(ViceCardGlass, CircleShape)
                        .border(1.dp, ViceCyan.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Garage,
                        contentDescription = stringResource(R.string.cd_garage),
                        tint = ViceCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = { engine.togglePause() },
                    modifier = Modifier
                        .testTag("hud_pause_button")
                        .background(ViceCardGlass, CircleShape)
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                ) {
                    Icon(
                        Icons.Rounded.Pause,
                        contentDescription = stringResource(R.string.cd_pause),
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // BOTTOM-LEFT: Multi-touch Floating Steering Thumbstick
        VirtualThumbstick(
            size = if (isCompactPortrait) 132.dp else 148.dp,
            onMove = { sx, sy ->
                engine.input.stickX = sx
                engine.input.stickY = sy
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 10.dp)
        )

        // BOTTOM-CENTER: Contextual Enter Car Prompt (pulses gold when standing beside a ride!)
        AnimatedVisibility(
            visible = hud.canEnterCar,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (isCompactPortrait) 152.dp else 22.dp)
        ) {
            Surface(
                color = ViceSunsetGold,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .testTag("enter_car_button")
                    .clickable { engine.input.enterExitRequested = true }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.DirectionsCar, contentDescription = null, tint = ViceVoid, modifier = Modifier.size(20.dp))
                    Text(
                        text = "${stringResource(R.string.btn_enter)} ${hud.nearCarName.uppercase()}",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = ViceVoid
                    )
                }
            }
        }

        // BOTTOM-RIGHT: Context-Aware Multi-Touch Action Buttons (Driving vs On-Foot)
        if (hud.inCar) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 10.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Upper row: Exit Car + Nitro + Drive-by Fire
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    HoldActionButton(
                        label = stringResource(R.string.btn_exit),
                        accent = ViceSunsetGold,
                        tag = "exit_car_button",
                        size = 52.dp,
                        onPressChange = { if (it) engine.input.enterExitRequested = true }
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_nitro),
                        accent = ViceMagenta,
                        tag = "nitro_button",
                        size = 60.dp,
                        fillFrac = hud.nitro,
                        onPressChange = { engine.input.nitro = it }
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_fire),
                        accent = ViceCoral,
                        tag = "fire_button",
                        size = 54.dp,
                        onPressChange = { engine.input.fire = it }
                    )
                }
                // Lower row: Brake + Drift + big GAS pedal
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                    HoldActionButton(
                        label = stringResource(R.string.btn_brake),
                        accent = ViceRedAlert,
                        tag = "brake_button",
                        size = 58.dp,
                        isCircle = false,
                        onPressChange = { engine.input.brake = it }
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_drift),
                        accent = ViceSunsetGold,
                        tag = "drift_button",
                        size = 58.dp,
                        onPressChange = { engine.input.drift = it }
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_gas),
                        accent = ViceMint,
                        tag = "gas_button",
                        size = 76.dp,
                        isCircle = false,
                        onPressChange = { engine.input.gas = it }
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    HoldActionButton(
                        label = stringResource(R.string.btn_dash),
                        accent = ViceCyan,
                        tag = "dash_button",
                        size = 56.dp,
                        onPressChange = { if (it) engine.input.dashRequested = true }
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_sprint),
                        accent = ViceMint,
                        tag = "sprint_button",
                        size = 62.dp,
                        onPressChange = { engine.input.sprint = it }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${hud.ammo}/${hud.maxAmmo}",
                        fontFamily = ChakraPetchFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = ViceCyan,
                        modifier = Modifier
                            .background(Color(0xAA0A0618), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    HoldActionButton(
                        label = stringResource(R.string.btn_fire),
                        accent = ViceCoral,
                        tag = "fire_button",
                        size = 74.dp,
                        fillFrac = hud.ammo.toFloat() / hud.maxAmmo,
                        onPressChange = { engine.input.fire = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun GarageOverlay(
    hud: HudSnapshot,
    onSelectNeon: (Int) -> Unit,
    onBuyOrSpawn: (VehicleSpec) -> Unit,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB070412))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ViceSurface,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .border(1.5.dp, ViceCyan.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.garage_title),
                            fontFamily = BebasNeueFamily,
                            fontSize = 34.sp,
                            letterSpacing = 2.sp,
                            color = TextPrimary
                        )
                        Text(
                            text = "BALANCE: $${hud.cash}",
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = ViceMint
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("garage_close_button")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close garage", tint = TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "NEON UNDERGLOW",
                    fontFamily = ChakraPetchFamily,
                    fontSize = 11.sp,
                    color = TextSecondary,
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    VehicleCatalog.NEON_SWATCHES.forEachIndexed { idx, color ->
                        val selected = idx == hud.activeNeonIndex
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectNeon(idx) },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .border(if (selected) 3.dp else 1.dp, if (selected) Color.White else Color.Black, CircleShape)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(VehicleCatalog.GARAGE_RIDES) { spec ->
                        val unlocked = hud.unlockedCars.contains(spec.id)
                        val isActive = hud.activeCarId == spec.id
                        Surface(
                            color = Color(0xFF130C29),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    if (isActive) ViceMagenta else Color(0x33FFFFFF),
                                    RoundedCornerShape(16.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(spec.defaultColor),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.DirectionsCar,
                                            contentDescription = null,
                                            tint = ViceVoid,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = spec.name,
                                            fontFamily = ChakraPetchFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                            color = TextPrimary
                                        )
                                        Text(
                                            text = "SPD ${(spec.topSpeed * 0.34f).toInt()}  •  ACC ${(spec.accel / 6).toInt()}  •  HP ${spec.maxHealth.toInt()}",
                                            fontFamily = PlusJakartaFamily,
                                            fontSize = 11.sp,
                                            color = TextSecondary
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onBuyOrSpawn(spec) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (unlocked) ViceCyan else ViceSunsetGold,
                                        contentColor = ViceVoid
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("garage_car_${spec.id}")
                                ) {
                                    Text(
                                        text = if (unlocked) "DRIVE" else "$${spec.price}",
                                        fontFamily = ChakraPetchFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PauseOverlay(
    hud: HudSnapshot,
    onResume: () -> Unit,
    onOpenGarage: () -> Unit,
    onStartMission: () -> Unit,
    onCycleTime: () -> Unit,
    onToggleMusic: () -> Unit,
    onToggleMute: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xC2090517))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = ViceSurface,
            shape = RoundedCornerShape(26.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .border(1.5.dp, ViceMagenta.copy(alpha = 0.6f), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.pause_title),
                    fontFamily = BebasNeueFamily,
                    fontSize = 46.sp,
                    letterSpacing = 3.sp,
                    color = TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(onClick = onCycleTime, modifier = Modifier.background(Color(0xFF130C29), CircleShape)) {
                        Icon(
                            if (hud.timeOfDay == TimeOfDay.NIGHT) Icons.Rounded.NightsStay else if (hud.timeOfDay == TimeOfDay.NOON) Icons.Rounded.WbSunny else Icons.Rounded.WbTwilight,
                            contentDescription = "Cycle lighting",
                            tint = ViceSunsetGold
                        )
                    }
                    IconButton(onClick = onToggleMusic, modifier = Modifier.background(Color(0xFF130C29), CircleShape)) {
                        Icon(
                            if (hud.musicOn) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                            contentDescription = "Toggle synthwave music",
                            tint = if (hud.musicOn) ViceMagenta else TextMuted
                        )
                    }
                    IconButton(onClick = onToggleMute, modifier = Modifier.background(Color(0xFF130C29), CircleShape)) {
                        Icon(
                            if (hud.muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                            contentDescription = "Toggle sound",
                            tint = if (hud.muted) TextMuted else ViceCyan
                        )
                    }
                }
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = ViceMagenta),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("resume_button")
                ) {
                    Text(stringResource(R.string.continue_game), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
                OutlinedButton(
                    onClick = onOpenGarage,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.garage_title), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = ViceCyan)
                }
                OutlinedButton(
                    onClick = onStartMission,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text("NEW MISSION", fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = ViceSunsetGold)
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(stringResource(R.string.exit_to_menu), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun StatusEndOverlay(
    isBusted: Boolean,
    cash: Int,
    onRespawn: () -> Unit,
    onMenu: () -> Unit
) {
    val accent = if (isBusted) ViceBlueAlert else ViceRedAlert
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xD2080412))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.widthIn(max = 340.dp)
        ) {
            Text(
                text = if (isBusted) stringResource(R.string.busted_title) else stringResource(R.string.wasted_title),
                fontFamily = BebasNeueFamily,
                fontSize = 72.sp,
                letterSpacing = 5.sp,
                color = accent
            )
            Text(
                text = "CASH: $$cash",
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = ViceMint
            )
            Button(
                onClick = onRespawn,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("respawn_button")
            ) {
                Text(stringResource(R.string.respawn_button), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            OutlinedButton(
                onClick = onMenu,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(stringResource(R.string.exit_to_menu), fontFamily = ChakraPetchFamily, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }
    }
}
