package com.example.game

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Core 60 FPS decoupled open-world simulation engine for Vice Horizon.
 * Holds live mutable world entities rendered directly on Canvas without
 * triggering per-frame Jetpack Compose recompositions.
 */
class ViceEngine(
    private val prefs: VicePreferences,
    val audio: ViceAudio
) {
    private val rng = Random(System.currentTimeMillis())

    val city: CityWorldData = CityBuilder.build()
    val cars = mutableListOf<CarEntity>()
    val peds = mutableListOf<PedEntity>()
    val projectiles = mutableListOf<Projectile>()
    val particles = mutableListOf<Particle>()
    val skidMarks = ArrayDeque<SkidMark>(420)
    val pickups = mutableListOf<PickupEntity>()
    val popups = mutableListOf<FloatingPopup>()
    val heli = PoliceHeli()
    val input = InputState()

    // Player state
    var playerX = 1712f
    var playerY = 1280f
    var playerAngle = -1.57f
    var playerVx = 0f
    var playerVy = 0f
    var playerHealth = 100f
    var playerArmor = 100f
    var playerNitro = 1f
    var playerWalkPhase = 0f
    var playerCar: CarEntity? = null
    var nearCar: CarEntity? = null
    var ammo = 30
    val maxAmmo = 30
    private var reloadTimer = 0f
    private var fireCooldown = 0f
    private var dashCooldown = 0f
    private var dashTimer = 0f
    var playerMuzzleFlash = 0f

    // Camera state
    var camX = 1712f
    var camY = 1280f
    var camZoom = 1.0f
    var shakeAmount = 0f
    var shakeX = 0f
    var shakeY = 0f
    var worldTime = 0f

    // Wanted / Heat
    var wantedHeat = 0f
    var wantedStars = 0
    private var policeSightTimer = 0f
    private var policeSpawnTimer = 0f
    private var bustedTimer = 0f

    // Economy & Mission
    var cash = prefs.cash
    var missionsCompleted = prefs.missionsCompleted
    var unlockedCars = prefs.unlockedCars.toMutableSet()
    var activeCarId = prefs.activeCarId
    var activeNeonIndex = prefs.activeNeonIndex
    var timeOfDay = prefs.timeOfDay
    var screenMode = ScreenMode.MENU
    var activeMission: ActiveMission? = null
    private var missionIndexCycle = 0

    // Banner notification
    private var bannerText: String? = null
    private var bannerSubtext: String? = null
    private var bannerColor: Color = Color(0xFFFFC145)
    private var bannerTimer = 0f

    private var nextEntityId = 1000
    private var hudSyncAccum = 0f
    private var pickupRespawnTimer = 0f
    private var wantedPulse = 0f

    private val _hudState = MutableStateFlow(buildHudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    init {
        audio.muted = prefs.muted
        audio.musicOn = prefs.musicOn
        resetWorldEntities()
    }

    fun startPlay(launchMission: Boolean) {
        if (screenMode == ScreenMode.MENU || screenMode == ScreenMode.BUSTED || screenMode == ScreenMode.WASTED) {
            if (screenMode == ScreenMode.BUSTED || screenMode == ScreenMode.WASTED) {
                respawnPlayer()
            } else {
                screenMode = ScreenMode.PLAYING
                audio.inGame = true
                if (launchMission && activeMission == null) {
                    startNextMission()
                } else {
                    showBanner("OCEAN DRIVE", "Explore Vice Horizon or tap Mission", Color(0xFF00E5FF), 3.0f)
                }
            }
        } else {
            screenMode = ScreenMode.PLAYING
            audio.inGame = true
        }
        publishHud()
    }

    fun togglePause() {
        screenMode = if (screenMode == ScreenMode.PAUSED) ScreenMode.PLAYING else ScreenMode.PAUSED
        audio.inGame = (screenMode == ScreenMode.PLAYING)
        publishHud()
    }

    fun openGarage() {
        if (screenMode == ScreenMode.PLAYING || screenMode == ScreenMode.PAUSED) {
            screenMode = ScreenMode.GARAGE
            audio.inGame = false
            publishHud()
        }
    }

    fun closeGarage() {
        screenMode = ScreenMode.PLAYING
        audio.inGame = true
        publishHud()
    }

    fun returnToMenu() {
        screenMode = ScreenMode.MENU
        audio.inGame = false
        publishHud()
    }

    fun cycleTimeOfDay() {
        val entries = TimeOfDay.entries
        timeOfDay = entries[(timeOfDay.ordinal + 1) % entries.size]
        prefs.timeOfDay = timeOfDay
        showBanner(timeOfDay.label, "Lighting updated", Color(0xFFFF2E93), 1.6f)
        publishHud()
    }

    fun toggleMute() {
        audio.muted = !audio.muted
        prefs.muted = audio.muted
        publishHud()
    }

    fun toggleMusic() {
        audio.musicOn = !audio.musicOn
        prefs.musicOn = audio.musicOn
        publishHud()
    }

    fun selectNeon(index: Int) {
        activeNeonIndex = index.coerceIn(0, VehicleCatalog.NEON_SWATCHES.lastIndex)
        prefs.activeNeonIndex = activeNeonIndex
        playerCar?.let { it.neonColor = VehicleCatalog.NEON_SWATCHES[activeNeonIndex] }
        publishHud()
    }

    fun buyOrSpawnCar(spec: VehicleSpec) {
        val neon = VehicleCatalog.NEON_SWATCHES[activeNeonIndex]
        if (!unlockedCars.contains(spec.id)) {
            if (cash < spec.price) {
                showBanner("NEED CASH", "$${spec.price - cash} more required", Color(0xFFFF3355), 1.8f)
                publishHud()
                return
            }
            cash -= spec.price
            prefs.cash = cash
            unlockedCars.add(spec.id)
            prefs.unlockedCars = unlockedCars
            audio.playCashChime()
        }
        activeCarId = spec.id
        prefs.activeCarId = activeCarId

        // Spawn right beneath player and put them directly behind the wheel!
        val spawnX = playerCar?.x ?: playerX.coerceAtMost(BEACH_START_X + 60f)
        val spawnY = playerCar?.y ?: playerY
        val spawnAngle = playerCar?.angle ?: playerAngle
        playerCar?.let { old -> cars.remove(old) }

        val fresh = CarEntity(
            id = nextEntityId++,
            spec = spec,
            x = spawnX,
            y = spawnY,
            angle = spawnAngle,
            primaryColor = spec.defaultColor,
            neonColor = neon,
            isPlayer = true
        )
        cars.add(fresh)
        playerCar = fresh
        playerNitro = 1f
        spawnBurst(spawnX, spawnY, neon, 14, ParticleKind.SPARK)
        showBanner(spec.name.uppercase(), "Custom ride delivered", neon, 2.2f)
        closeGarage()
    }

    fun respawnPlayer() {
        playerHealth = 100f
        playerArmor = 100f
        playerNitro = 1f
        ammo = maxAmmo
        wantedHeat = 0f
        wantedStars = 0
        bustedTimer = 0f
        heli.active = false
        cars.removeAll { it.isPolice }

        playerCar = null
        playerX = 1712f
        playerY = 1280f
        playerAngle = -1.57f
        playerVx = 0f
        playerVy = 0f

        // Ensure player's favorite ride is parked right beside them
        val spec = VehicleCatalog.GARAGE_RIDES.firstOrNull { it.id == activeCarId } ?: VehicleCatalog.SUNSET_GT
        val neon = VehicleCatalog.NEON_SWATCHES[activeNeonIndex]
        val starter = CarEntity(
            id = nextEntityId++,
            spec = spec,
            x = 1766f,
            y = 1280f,
            angle = -1.57f,
            primaryColor = spec.defaultColor,
            neonColor = neon,
            isParked = true
        )
        cars.add(starter)
        camX = playerX
        camY = playerY
        screenMode = ScreenMode.PLAYING
        audio.inGame = true
        showBanner("VICE HOSPITAL", "Back on Ocean Drive", Color(0xFF00F0A8), 2.3f)
        publishHud()
    }

    private fun resetWorldEntities() {
        cars.clear()
        peds.clear()
        projectiles.clear()
        particles.clear()
        skidMarks.clear()
        pickups.clear()
        popups.clear()

        pickups.addAll(city.initialPickups.map {
            PickupEntity(it.id, it.x, it.y, it.kind, it.value, rng.nextFloat() * 6f, false)
        })

        // Signature starter ride parked right beside player on Ocean Drive
        val activeSpec = VehicleCatalog.GARAGE_RIDES.firstOrNull { it.id == activeCarId } ?: VehicleCatalog.SUNSET_GT
        val neon = VehicleCatalog.NEON_SWATCHES[activeNeonIndex]
        cars.add(
            CarEntity(
                id = nextEntityId++,
                spec = activeSpec,
                x = 1772f,
                y = 1230f,
                angle = -1.57f,
                primaryColor = activeSpec.defaultColor,
                neonColor = neon,
                isParked = true
            )
        )

        // Bonus parked dream cars across the city
        cars.add(
            CarEntity(
                id = nextEntityId++,
                spec = VehicleCatalog.APEX_HYPER,
                x = 1260f,
                y = 1020f,
                angle = 0f,
                primaryColor = VehicleCatalog.APEX_HYPER.defaultColor,
                neonColor = Color(0xFFFF2E93),
                isParked = true
            )
        )
        cars.add(
            CarEntity(
                id = nextEntityId++,
                spec = VehicleCatalog.CYBER_VIPER,
                x = 1580f,
                y = 1980f,
                angle = 0f,
                primaryColor = VehicleCatalog.CYBER_VIPER.defaultColor,
                neonColor = Color(0xFF00E5FF),
                isParked = true
            )
        )
        cars.add(
            CarEntity(
                id = nextEntityId++,
                spec = VehicleCatalog.COASTAL_BUGGY,
                x = 2030f,
                y = 1320f,
                angle = -1.57f,
                primaryColor = VehicleCatalog.COASTAL_BUGGY.defaultColor,
                neonColor = Color(0xFF00F0A8),
                isParked = true
            )
        )

        // Spawn lively ambient traffic along lanes
        for (i in 0 until 14) {
            spawnTrafficCar(i % 2 == 0)
        }

        // Spawn 28 strolling pedestrians along sidewalks & boardwalk
        val shirts = listOf(
            Color(0xFFFF2E93), Color(0xFF00E5FF), Color(0xFFFFC145),
            Color(0xFF00F0A8), Color(0xFFFF6B4A), Color(0xFF9D4EDD),
            Color(0xFFF5F5F5), Color(0xFF4CC9F0)
        )
        val skins = listOf(Color(0xFFF1C27D), Color(0xFFD99B66), Color(0xFF8D5524), Color(0xFFFFDBAC))
        val hairs = listOf(Color(0xFF1A1423), Color(0xFF5D3A1A), Color(0xFFD4A34C), Color(0xFF3E2723))
        for (i in 0 until 28) {
            val onBoardwalk = i < 7
            val px: Float
            val py: Float
            val horiz: Boolean
            if (onBoardwalk) {
                px = BOARDWALK_X + 20f + rng.nextFloat() * 44f
                py = 260f + rng.nextFloat() * 1950f
                horiz = false
            } else {
                val road = CityMap.VERTICAL_ROADS[i % CityMap.VERTICAL_ROADS.size]
                px = road + (if (i % 2 == 0) 1f else -1f) * (CityMap.HALF_ROAD + 20f)
                py = 240f + rng.nextFloat() * 2040f
                horiz = false
            }
            peds.add(
                PedEntity(
                    id = nextEntityId++,
                    x = px,
                    y = py,
                    angle = 1.57f,
                    shirtColor = shirts[i % shirts.size],
                    skinColor = skins[i % skins.size],
                    hairColor = hairs[i % hairs.size],
                    walkPhase = rng.nextFloat() * 6.28f,
                    dirHorizontal = horiz,
                    dirSign = if (i % 2 == 0) 1f else -1f
                )
            )
        }
    }

    private fun spawnTrafficCar(horizontal: Boolean) {
        val spec = VehicleCatalog.TRAFFIC_POOL[rng.nextInt(VehicleCatalog.TRAFFIC_POOL.size)]
        val dir = if (rng.nextBoolean()) 1f else -1f
        val x: Float
        val y: Float
        val angle: Float
        if (horizontal) {
            val ry = CityMap.HORIZONTAL_ROADS[rng.nextInt(CityMap.HORIZONTAL_ROADS.size)]
            y = ry + dir * CityMap.LANE_OFFSET
            x = 240f + rng.nextFloat() * 1500f
            angle = if (dir > 0f) 0f else PI_F
        } else {
            val rx = CityMap.VERTICAL_ROADS[rng.nextInt(CityMap.VERTICAL_ROADS.size)]
            x = rx - dir * CityMap.LANE_OFFSET
            y = 260f + rng.nextFloat() * 1950f
            angle = if (dir > 0f) HALF_PI_F else -HALF_PI_F
        }
        val paintPalette = listOf(
            spec.defaultColor, Color(0xFFFF5E8E), Color(0xFF00D4FF),
            Color(0xFFFFB74D), Color(0xFFEEEAF5), Color(0xFF56CFE1), Color(0xFFFF6B4A)
        )
        cars.add(
            CarEntity(
                id = nextEntityId++,
                spec = spec,
                x = x,
                y = y,
                angle = angle,
                primaryColor = if (spec == VehicleCatalog.VICE_TAXI) spec.defaultColor else paintPalette[rng.nextInt(paintPalette.size)],
                neonColor = if (spec.carClass == CarClass.SUPER) Color(0xFFFF2E93) else Color.Transparent,
                isTraffic = true,
                aiAxisHorizontal = horizontal,
                aiDir = dir
            )
        )
    }

    fun startNextMission() {
        val kind = MissionKind.entries[missionIndexCycle % MissionKind.entries.size]
        missionIndexCycle++
        // Reset crates if crate smash
        if (kind == MissionKind.CRATE_SMASH) {
            city.crates.forEach { it.alive = true }
        }
        activeMission = when (kind) {
            MissionKind.CHECKPOINT_RUN -> ActiveMission(
                kind = kind,
                title = "NEON COURIER",
                objective = "Hit all Ocean Drive checkpoints",
                checkpoints = mutableListOf(
                    Checkpoint(1740f, 780f, 72f),
                    Checkpoint(1260f, 780f, 72f),
                    Checkpoint(760f, 1280f, 72f),
                    Checkpoint(1740f, 1780f, 72f)
                ),
                timeLeft = 65f,
                maxTime = 65f,
                reward = 2500,
                targetCount = 4
            )
            MissionKind.HOTWIRE_ESCAPE -> {
                addHeat(2.2f)
                ActiveMission(
                    kind = kind,
                    title = "HOTWIRE ESCAPE",
                    objective = "Shake the cops & reach the Docks",
                    checkpoints = mutableListOf(Checkpoint(1540f, 2260f, 82f)),
                    timeLeft = 75f,
                    maxTime = 75f,
                    reward = 4000,
                    targetCount = 1
                )
            }
            MissionKind.CRATE_SMASH -> ActiveMission(
                kind = kind,
                title = "DOCKS WRECKAGE",
                objective = "Smash 5 cargo crates in the city",
                checkpoints = mutableListOf(Checkpoint(1470f, 2120f, 90f)),
                timeLeft = 80f,
                maxTime = 80f,
                reward = 3500,
                targetCount = 5
            )
            MissionKind.HEIST_DROP -> ActiveMission(
                kind = kind,
                title = "VICE HEIST",
                objective = "Grab the case in Downtown",
                checkpoints = mutableListOf(
                    Checkpoint(760f, 280f, 70f),
                    Checkpoint(1740f, 2260f, 82f)
                ),
                timeLeft = 85f,
                maxTime = 85f,
                reward = 5500,
                targetCount = 2
            )
        }
        showBanner(activeMission!!.title, activeMission!!.objective, Color(0xFFFFC145), 2.8f)
        publishHud()
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt

        // Keep city softly animated even on Menu backdrop!
        if (screenMode == ScreenMode.MENU) {
            updateAmbientTraffic(dt)
            updatePeds(dt)
            camX = 1650f + sin(worldTime * 0.14f) * 180f
            camY = 1220f + cos(worldTime * 0.11f) * 160f
            camZoom = 0.88f
            return
        }

        if (screenMode != ScreenMode.PLAYING) return

        // Timers
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) bannerText = null
        }
        if (fireCooldown > 0f) fireCooldown -= dt
        if (dashCooldown > 0f) dashCooldown -= dt
        if (dashTimer > 0f) dashTimer -= dt
        if (playerMuzzleFlash > 0f) playerMuzzleFlash -= dt
        if (reloadTimer > 0f) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) ammo = maxAmmo
        }

        // Handle Enter / Exit Car button press
        if (input.enterExitRequested) {
            input.enterExitRequested = false
            handleEnterExitCar()
        }

        // Update Player (Driving or On-Foot)
        val pCar = playerCar
        if (pCar != null) {
            updatePlayerCar(pCar, dt)
            playerX = pCar.x
            playerY = pCar.y
            playerAngle = pCar.angle
            nearCar = null
            if (input.fire && fireCooldown <= 0f) {
                fireBlaster(true)
            }
        } else {
            updatePlayerOnFoot(dt)
            findNearestCar()
            if (input.fire && fireCooldown <= 0f) {
                fireBlaster(false)
            }
            if (playerNitro < 1f) {
                playerNitro = (playerNitro + dt * 0.12f).coerceAtMost(1f)
            }
        }

        // Update world AI & physics
        updateAmbientTraffic(dt)
        updatePoliceSystem(dt)
        updatePeds(dt)
        updateProjectiles(dt)
        updateCarToCarCollisions()
        updateCratesAndPickups(dt)
        updateParticles(dt)
        updatePopups(dt)
        updateMission(dt)
        updateCamera(dt)

        // Sync audio engine
        val activeCar = playerCar
        audio.inCar = activeCar != null
        audio.speedNorm = if (activeCar != null) (activeCar.speed / activeCar.spec.topSpeed).coerceIn(0f, 1.3f) else 0f
        audio.drifting = activeCar?.drifting == true
        audio.nitroActive = activeCar?.nitroActive == true
        audio.sirenLevel = computeNearestPoliceSirenLevel()

        // Publish throttled HUD snapshot (~24Hz)
        hudSyncAccum += dt
        if (hudSyncAccum >= 0.042f) {
            hudSyncAccum = 0f
            publishHud()
        }
    }

    private fun handleEnterExitCar() {
        val current = playerCar
        if (current != null) {
            // Exit car slightly to the left door
            val exitAngle = current.angle - HALF_PI_F
            val ex = (current.x + cos(exitAngle) * 34f).coerceIn(140f, OCEAN_START_X - 24f)
            val ey = (current.y + sin(exitAngle) * 34f).coerceIn(140f, WORLD_HEIGHT - 140f)
            current.isPlayer = false
            current.isParked = true
            current.drifting = false
            current.nitroActive = false
            playerCar = null
            playerX = ex
            playerY = ey
            pushOutOfBuildings(false)
            audio.playDoor()
        } else {
            val target = nearCar ?: return
            // Carjacking in sight triggers wanted stars!
            if (target.isPolice) {
                addHeat(2.1f)
                addPopup(target.x, target.y - 30f, "GRAND THEFT VPD!", Color(0xFFFF3355))
            } else if (target.isTraffic) {
                addHeat(0.95f)
                addPopup(target.x, target.y - 30f, target.spec.name.uppercase(), Color(0xFFFFC145))
            }
            target.isTraffic = false
            target.isPolice = false
            target.isParked = false
            target.isPlayer = true
            playerCar = target
            audio.playDoor()
            spawnBurst(target.x, target.y, Color(0xFF00E5FF), 6, ParticleKind.RING)
        }
        publishHud()
    }

    private fun findNearestCar() {
        var best: CarEntity? = null
        var bestDist = 78f
        for (car in cars) {
            val d = hypot(car.x - playerX, car.y - playerY)
            if (d < bestDist) {
                bestDist = d
                best = car
            }
        }
        nearCar = best
    }

    private fun updatePlayerOnFoot(dt: Float) {
        var mx = input.stickX
        var my = input.stickY
        val mag = hypot(mx, my)
        if (mag > 0.1f) {
            mx /= max(1f, mag)
            my /= max(1f, mag)
            val speed = when {
                dashTimer > 0f -> 430f
                input.sprint -> 250f
                else -> 165f
            }
            playerVx = mx * speed
            playerVy = my * speed
            playerAngle = atan2(my, mx)
            playerWalkPhase += dt * (if (input.sprint) 16f else 11f)
        } else {
            playerVx *= 0.72f
            playerVy *= 0.72f
        }

        if (input.dashRequested && dashCooldown <= 0f) {
            input.dashRequested = false
            dashTimer = 0.2f
            dashCooldown = 1.0f
            playerVx = cos(playerAngle) * 440f
            playerVy = sin(playerAngle) * 440f
            spawnBurst(playerX, playerY, Color(0xFF00E5FF), 6, ParticleKind.SMOKE)
        } else {
            input.dashRequested = false
        }

        playerX = (playerX + playerVx * dt).coerceIn(130f, OCEAN_START_X - 18f)
        playerY = (playerY + playerVy * dt).coerceIn(130f, WORLD_HEIGHT - 130f)
        pushOutOfBuildings(false)
    }

    private fun updatePlayerCar(car: CarEntity, dt: Float) {
        val spec = car.spec
        val fx = cos(car.angle)
        val fy = sin(car.angle)
        val rx = -fy
        val ry = fx

        var forwardVel = car.vx * fx + car.vy * fy
        var lateralVel = car.vx * rx + car.vy * ry

        val onSand = car.x > BEACH_START_X
        val maxSpd = spec.topSpeed * (if (onSand && spec.carClass != CarClass.BUGGY) 0.78f else 1f)

        // Allow driving smoothly with BOTH joystick OR gas/brake buttons!
        val stickMag = hypot(input.stickX, input.stickY)
        val gasInput = input.gas || (stickMag > 0.25f && !input.brake)
        val brakeInput = input.brake
        val nitroOn = input.nitro && playerNitro > 0.04f && gasInput
        car.nitroActive = nitroOn
        car.braking = brakeInput

        if (nitroOn) {
            playerNitro = (playerNitro - dt * 0.34f).coerceAtLeast(0f)
            forwardVel += spec.accel * 1.65f * dt
            // Spawn nitro exhaust flames
            val bx = car.x - fx * (spec.length * 0.52f)
            val by = car.y - fy * (spec.length * 0.52f)
            particles.add(
                Particle(
                    x = bx + (rng.nextFloat() - 0.5f) * 8f,
                    y = by + (rng.nextFloat() - 0.5f) * 8f,
                    vx = -fx * 180f + (rng.nextFloat() - 0.5f) * 40f,
                    vy = -fy * 180f + (rng.nextFloat() - 0.5f) * 40f,
                    life = 0.22f,
                    maxLife = 0.22f,
                    size = 9f + rng.nextFloat() * 5f,
                    color = if (rng.nextBoolean()) Color(0xFF00E5FF) else Color(0xFFFF2E93),
                    kind = ParticleKind.FIRE
                )
            )
            shakeAmount = max(shakeAmount, 1.8f)
        } else {
            playerNitro = (playerNitro + dt * 0.09f).coerceAtMost(1f)
        }

        val speedCap = if (nitroOn) maxSpd * 1.32f else maxSpd
        if (gasInput && car.z <= 1f) {
            forwardVel += spec.accel * dt
        } else if (brakeInput && car.z <= 1f) {
            if (forwardVel > 35f) {
                forwardVel -= spec.accel * 1.45f * dt
            } else {
                forwardVel -= spec.accel * 0.65f * dt
            }
        } else {
            // Smooth engine drag
            val drag = if (onSand) 2.2f else 1.25f
            forwardVel *= (1f - drag * dt).coerceAtLeast(0f)
        }
        forwardVel = forwardVel.coerceIn(-spec.reverseSpeed, speedCap)

        // Steering: intuitive blend of stick horizontal (or full 360° steer!)
        var steerInput = 0f
        if (stickMag > 0.14f) {
            // Compute intuitive turning toward stick X or desired angle when moving
            val stickDirAngle = atan2(input.stickY, input.stickX)
            val diff = normalizeAngle(stickDirAngle - car.angle)
            steerInput = if (abs(input.stickX) > 0.15f && abs(input.stickY) < 0.25f) {
                input.stickX.coerceIn(-1f, 1f)
            } else {
                (diff * 1.8f).coerceIn(-1f, 1f)
            }
        }
        car.steerVisual = steerInput

        val steerAuthority = (abs(forwardVel) / 140f).coerceIn(0f, 1f)
        val dirSign = if (forwardVel >= -10f) 1f else -1f
        val driftActive = input.drift || (abs(lateralVel) > 125f && abs(forwardVel) > 180f)
        car.drifting = driftActive && car.z <= 1f

        val turnBoost = if (input.drift) 1.38f else 1.0f
        car.angle = normalizeAngle(car.angle + steerInput * spec.turnRate * steerAuthority * turnBoost * dirSign * dt)

        // Lateral grip vs Drift slip physics!
        val grip = if (input.drift) spec.driftGrip else if (onSand) spec.grip * 0.7f else spec.grip
        lateralVel *= (1f - grip * dt).coerceAtLeast(0f)

        val nfx = cos(car.angle)
        val nfy = sin(car.angle)
        val nrx = -nfy
        val nry = nfx
        val prevX = car.x
        val prevY = car.y

        car.vx = nfx * forwardVel + nrx * lateralVel
        car.vy = nfy * forwardVel + nry * lateralVel
        car.x = (car.x + car.vx * dt).coerceIn(135f, OCEAN_START_X - 18f)
        car.y = (car.y + car.vy * dt).coerceIn(135f, WORLD_HEIGHT - 135f)

        // Stunt ramp airborne launch!
        if (car.z > 0f || car.vz != 0f) {
            car.vz -= 260f * dt
            car.z += car.vz * dt
            if (car.z <= 0f) {
                car.z = 0f
                if (car.vz < -90f) {
                    shakeAmount = max(shakeAmount, 7f)
                    spawnBurst(car.x, car.y, Color(0xFFFFFFFF), 10, ParticleKind.SMOKE)
                    addCash(150, "STUNT LANDING!", Color(0xFF00F0A8))
                }
                car.vz = 0f
            }
        } else {
            for (ramp in city.ramps) {
                if (car.x in (ramp.x - ramp.w / 2f)..(ramp.x + ramp.w / 2f) &&
                    car.y in (ramp.y - ramp.h / 2f)..(ramp.y + ramp.h / 2f) &&
                    car.speed > 260f
                ) {
                    car.vz = 155f + (car.speed * 0.14f)
                    car.z = 2f
                    audio.playJump()
                    addPopup(car.x, car.y - 36f, "BIG AIR!", Color(0xFFFFC145))
                    break
                }
            }
        }

        // Skidmarks & tire drift smoke
        if ((car.drifting || (onSand && car.speed > 120f)) && car.z <= 1f) {
            val rearX1 = prevX - nfx * (spec.length * 0.34f) + nrx * (spec.width * 0.36f)
            val rearY1 = prevY - nfy * (spec.length * 0.34f) + nry * (spec.width * 0.36f)
            val rearX2 = car.x - nfx * (spec.length * 0.34f) + nrx * (spec.width * 0.36f)
            val rearY2 = car.y - nfy * (spec.length * 0.34f) + nry * (spec.width * 0.36f)
            addSkid(rearX1, rearY1, rearX2, rearY2, if (onSand) 0.25f else 0.42f, 5f, onSand)

            val rX1 = prevX - nfx * (spec.length * 0.34f) - nrx * (spec.width * 0.36f)
            val rY1 = prevY - nfy * (spec.length * 0.34f) - nry * (spec.width * 0.36f)
            val rX2 = car.x - nfx * (spec.length * 0.34f) - nrx * (spec.width * 0.36f)
            val rY2 = car.y - nfy * (spec.length * 0.34f) - nry * (spec.width * 0.36f)
            addSkid(rX1, rY1, rX2, rY2, if (onSand) 0.25f else 0.42f, 5f, onSand)

            if (rng.nextFloat() < 0.72f) {
                particles.add(
                    Particle(
                        x = (rearX2 + rX2) * 0.5f + (rng.nextFloat() - 0.5f) * 14f,
                        y = (rearY2 + rY2) * 0.5f + (rng.nextFloat() - 0.5f) * 14f,
                        vx = -car.vx * 0.08f + (rng.nextFloat() - 0.5f) * 28f,
                        vy = -car.vy * 0.08f + (rng.nextFloat() - 0.5f) * 28f,
                        life = 0.55f,
                        maxLife = 0.55f,
                        size = 8f + rng.nextFloat() * 8f,
                        color = if (onSand) Color(0xFFE7CE9B) else Color(0xFFE0DAEE),
                        kind = ParticleKind.SMOKE
                    )
                )
            }
        }

        // Building collision check with bounce + sparks
        if (car.z < 18f) {
            val hit = resolveCarBuildings(car)
            if (hit > 110f) {
                val intensity = (hit / 420f).coerceIn(0.15f, 1f)
                car.damageFlash = 0.2f
                car.health = (car.health - intensity * 8f).coerceAtLeast(15f)
                shakeAmount = max(shakeAmount, intensity * 8.5f)
                spawnBurst(car.x, car.y, Color(0xFFFFC145), 7, ParticleKind.SPARK)
                audio.playCrash(intensity)
            }
        }

        if (car.damageFlash > 0f) car.damageFlash -= dt
    }

    private fun fireBlaster(fromCar: Boolean) {
        if (ammo <= 0) {
            if (reloadTimer <= 0f) {
                reloadTimer = 1.1f
                addPopup(playerX, playerY - 26f, "RELOADING...", Color(0xFF00E5FF))
            }
            return
        }
        ammo--
        fireCooldown = if (fromCar) 0.16f else 0.14f
        playerMuzzleFlash = 0.09f
        val angle = playerAngle + (rng.nextFloat() - 0.5f) * 0.08f
        val sx = playerX + cos(angle) * (if (fromCar) 28f else 18f)
        val sy = playerY + sin(angle) * (if (fromCar) 28f else 18f)
        projectiles.add(
            Projectile(
                x = sx,
                y = sy,
                prevXStart = sx,
                prevYStart = sy,
                vx = cos(angle) * 920f,
                vy = sin(angle) * 920f,
                life = 0.45f,
                color = Color(0xFF00E5FF)
            )
        )
        audio.playBlaster()
        shakeAmount = max(shakeAmount, 2.2f)
        addHeat(0.28f)
        // Alert nearby pedestrians
        for (ped in peds) {
            if (hypot(ped.x - playerX, ped.y - playerY) < 260f) {
                ped.panicTimer = 3.5f
            }
        }
        if (ammo == 0 && reloadTimer <= 0f) reloadTimer = 1.1f
    }

    private fun updateAmbientTraffic(dt: Float) {
        for (car in cars) {
            if (!car.isTraffic) continue
            val fx = cos(car.angle)
            val fy = sin(car.angle)

            // Look ahead for obstacle car to brake smoothly
            var blocked = false
            for (other in cars) {
                if (other === car) continue
                val dx = other.x - car.x
                val dy = other.y - car.y
                val dist = hypot(dx, dy)
                if (dist < 108f && (dx * fx + dy * fy) > dist * 0.65f) {
                    blocked = true
                    break
                }
            }
            car.braking = blocked
            val targetSpeed = if (blocked) 0f else (145f + (car.id % 4) * 20f)
            val curSpd = car.speed
            val newSpd = curSpd + (targetSpeed - curSpd) * (if (blocked) 5f else 1.8f) * dt
            car.vx = fx * newSpd
            car.vy = fy * newSpd
            car.x += car.vx * dt
            car.y += car.vy * dt

            // Wrap seamlessly at world borders
            if (car.x < 170f || car.x > 1830f || car.y < 190f || car.y > 2390f) {
                car.aiDir = -car.aiDir
                car.angle = normalizeAngle(car.angle + PI_F)
                if (car.aiAxisHorizontal) {
                    car.x = car.x.coerceIn(190f, 1810f)
                    car.y += car.aiDir * CityMap.LANE_OFFSET * 2f
                } else {
                    car.y = car.y.coerceIn(210f, 2370f)
                    car.x -= car.aiDir * CityMap.LANE_OFFSET * 2f
                }
            }
            if (car.damageFlash > 0f) car.damageFlash -= dt
        }
    }

    private fun updatePoliceSystem(dt: Float) {
        // Compute wanted stars from heat
        wantedStars = when {
            wantedHeat >= 4.5f -> 5
            wantedHeat >= 3.5f -> 4
            wantedHeat >= 2.5f -> 3
            wantedHeat >= 1.5f -> 2
            wantedHeat >= 0.7f -> 1
            else -> 0
        }
        wantedPulse += dt * 7f

        val desiredUnits = when (wantedStars) {
            0 -> 0
            1 -> 1
            2 -> 2
            3 -> 3
            4 -> 4
            else -> 5
        }
        val currentPolice = cars.filter { it.isPolice }

        if (wantedStars > 0 && currentPolice.size < desiredUnits) {
            policeSpawnTimer -= dt
            if (policeSpawnTimer <= 0f) {
                policeSpawnTimer = 2.8f
                spawnPoliceUnit()
            }
        }

        // Helicopter at 3+ stars!
        if (wantedStars >= 3) {
            heli.active = true
            heli.rotorPhase += dt * 26f
            val targetX = playerX + sin(worldTime * 0.7f) * 90f
            val targetY = playerY + cos(worldTime * 0.55f) * 90f
            val dx = targetX - heli.x
            val dy = targetY - heli.y
            heli.x += dx * dt * 1.45f
            heli.y += dy * dt * 1.45f
            heli.angle = atan2(dy, dx)
            heli.spotX = playerX + sin(worldTime * 1.5f) * 40f
            heli.spotY = playerY + cos(worldTime * 1.2f) * 40f
        } else {
            heli.active = false
        }

        // Update police cars chasing player
        var anySeesPlayer = false
        for (cop in currentPolice) {
            cop.sirenPhase += dt * 10f
            if (cop.damageFlash > 0f) cop.damageFlash -= dt
            val dx = playerX - cop.x
            val dy = playerY - cop.y
            val dist = hypot(dx, dy)
            if (dist < 460f) anySeesPlayer = true

            val desiredAngle = atan2(dy, dx)
            val diff = normalizeAngle(desiredAngle - cop.angle)
            cop.angle = normalizeAngle(cop.angle + diff.coerceIn(-cop.spec.turnRate * dt, cop.spec.turnRate * dt))
            val chaseSpd = (if (dist > 220f) cop.spec.topSpeed * 0.84f else cop.spec.topSpeed * 0.72f)
                .coerceAtMost(cop.spec.topSpeed)
            cop.vx += (cos(cop.angle) * chaseSpd - cop.vx) * dt * 2.8f
            cop.vy += (sin(cop.angle) * chaseSpd - cop.vy) * dt * 2.8f
            cop.x = (cop.x + cop.vx * dt).coerceIn(135f, OCEAN_START_X - 24f)
            cop.y = (cop.y + cop.vy * dt).coerceIn(135f, WORLD_HEIGHT - 135f)
            resolveCarBuildings(cop)

            // If player is on foot & cop hits/corners them -> Busted / damage!
            if (playerCar == null && dist < 44f) {
                damagePlayer(18f * dt * 4f)
                bustedTimer += dt
            }
        }

        // Heat decay if evading out of police sight!
        if (wantedStars > 0) {
            if (anySeesPlayer || heli.active) {
                policeSightTimer = 0f
            } else {
                policeSightTimer += dt
                if (policeSightTimer > 4.5f) {
                    wantedHeat = (wantedHeat - dt * 0.35f).coerceAtLeast(0f)
                }
            }
        }

        // Check if cornered slowly inside police radius while in a car
        val pCar = playerCar
        if (pCar != null && wantedStars > 0 && pCar.speed < 48f && currentPolice.any { hypot(it.x - pCar.x, it.y - pCar.y) < 76f }) {
            bustedTimer += dt
            if (bustedTimer >= 2.6f) {
                screenMode = ScreenMode.BUSTED
                audio.inGame = false
                audio.playBusted()
                publishHud()
            }
        } else if (bustedTimer > 0f && (pCar == null || pCar.speed > 75f)) {
            bustedTimer = (bustedTimer - dt * 1.5f).coerceAtLeast(0f)
        }
    }

    private fun spawnPoliceUnit() {
        val angle = rng.nextFloat() * 6.28f
        val dist = 540f
        val sx = (playerX + cos(angle) * dist).coerceIn(220f, 1820f)
        val sy = (playerY + sin(angle) * dist).coerceIn(240f, 2320f)
        val spec = if (wantedStars >= 4 && rng.nextBoolean()) VehicleCatalog.ENFORCER_SUV else VehicleCatalog.POLICE_CRUISER
        val cop = CarEntity(
            id = nextEntityId++,
            spec = spec,
            x = sx,
            y = sy,
            angle = atan2(playerY - sy, playerX - sx),
            primaryColor = spec.defaultColor,
            isPolice = true
        )
        cars.add(cop)
        if (!heli.active && wantedStars >= 3) {
            heli.x = sx
            heli.y = sy
        }
    }

    private fun computeNearestPoliceSirenLevel(): Float {
        if (wantedStars == 0) return 0f
        var minD = 9999f
        for (car in cars) {
            if (car.isPolice) {
                val d = hypot(car.x - playerX, car.y - playerY)
                if (d < minD) minD = d
            }
        }
        if (minD > 680f) return 0f
        return (1f - minD / 680f).coerceIn(0f, 1f)
    }

    private fun updatePeds(dt: Float) {
        for (ped in peds) {
            if (ped.knockedTimer > 0f) {
                ped.knockedTimer -= dt
                ped.x += ped.vx * dt
                ped.y += ped.vy * dt
                ped.vx *= 0.85f
                ped.vy *= 0.85f
                continue
            }

            if (ped.panicTimer > 0f) {
                ped.panicTimer -= dt
                val away = atan2(ped.y - playerY, ped.x - playerX)
                ped.angle = away
                ped.vx = cos(away) * 140f
                ped.vy = sin(away) * 140f
                ped.walkPhase += dt * 15f
            } else {
                ped.turnTimer -= dt
                if (ped.turnTimer <= 0f) {
                    ped.turnTimer = 2.5f + rng.nextFloat() * 4f
                    ped.dirSign = -ped.dirSign
                }
                val spd = 48f
                if (ped.dirHorizontal) {
                    ped.vx = ped.dirSign * spd
                    ped.vy = 0f
                    ped.angle = if (ped.dirSign > 0f) 0f else PI_F
                } else {
                    ped.vx = 0f
                    ped.vy = ped.dirSign * spd
                    ped.angle = if (ped.dirSign > 0f) HALF_PI_F else -HALF_PI_F
                }
                ped.walkPhase += dt * 6f
            }

            ped.x = (ped.x + ped.vx * dt).coerceIn(150f, OCEAN_START_X - 24f)
            ped.y = (ped.y + ped.vy * dt).coerceIn(220f, WORLD_HEIGHT - 220f)

            // Fast car collision knockback (arcade style, drops cash!)
            val pCar = playerCar
            if (pCar != null && pCar.z < 12f && pCar.speed > 90f) {
                if (hypot(ped.x - pCar.x, ped.y - pCar.y) < 32f) {
                    ped.knockedTimer = 1.6f
                    ped.vx = pCar.vx * 0.7f
                    ped.vy = pCar.vy * 0.7f
                    spawnBurst(ped.x, ped.y, Color(0xFFFFC145), 5, ParticleKind.CASH)
                    addCash(75, null, Color(0xFF00F0A8))
                    addHeat(0.65f)
                    shakeAmount = max(shakeAmount, 3.2f)
                }
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.life -= dt
            var remove = p.life <= 0f

            // Check buildings
            for (b in city.buildings) {
                if (p.x in b.x..(b.x + b.w) && p.y in b.y..(b.y + b.h)) {
                    spawnBurst(p.x, p.y, Color(0xFF00E5FF), 4, ParticleKind.SPARK)
                    remove = true
                    break
                }
            }
            // Check crates
            if (!remove) {
                for (c in city.crates) {
                    if (c.alive && hypot(p.x - c.x, p.y - c.y) < c.size) {
                        smashCrate(c)
                        remove = true
                        break
                    }
                }
            }
            // Check non-player cars
            if (!remove) {
                for (car in cars) {
                    if (car.isPlayer) continue
                    if (hypot(p.x - car.x, p.y - car.y) < car.spec.width * 0.78f) {
                        car.damageFlash = 0.16f
                        car.health -= 22f
                        spawnBurst(p.x, p.y, Color(0xFFFFC145), 5, ParticleKind.SPARK)
                        if (car.isPolice) addHeat(0.5f)
                        if (car.health <= 0f) {
                            spawnBurst(car.x, car.y, Color(0xFFFF6B4A), 14, ParticleKind.FIRE)
                            shakeAmount = max(shakeAmount, 8f)
                            audio.playCrash(0.9f)
                            addCash(if (car.isPolice) 500 else 200, "TAKEDOWN!", Color(0xFFFFC145))
                            car.health = car.spec.maxHealth
                            if (car.isPolice) {
                                cars.remove(car)
                            }
                        }
                        remove = true
                        break
                    }
                }
            }
            if (remove) it.remove()
        }
    }

    private fun updateCarToCarCollisions() {
        val count = cars.size
        for (i in 0 until count) {
            val a = cars[i]
            for (j in i + 1 until count) {
                val b = cars[j]
                if (abs(a.z - b.z) > 22f) continue
                val dx = b.x - a.x
                val dy = b.y - a.y
                val minDist = (a.spec.width + b.spec.width) * 0.56f
                val dist = hypot(dx, dy)
                if (dist in 0.01f..minDist) {
                    val nx = dx / dist
                    val ny = dy / dist
                    val overlap = minDist - dist
                    val totalMass = a.spec.mass + b.spec.mass
                    a.x -= nx * overlap * (b.spec.mass / totalMass)
                    a.y -= ny * overlap * (b.spec.mass / totalMass)
                    b.x += nx * overlap * (a.spec.mass / totalMass)
                    b.y += ny * overlap * (a.spec.mass / totalMass)

                    val rvx = b.vx - a.vx
                    val rvy = b.vy - a.vy
                    val relNormal = rvx * nx + rvy * ny
                    if (relNormal < 0f) {
                        val impulse = -(1.38f) * relNormal / (1f / a.spec.mass + 1f / b.spec.mass)
                        a.vx -= (impulse / a.spec.mass) * nx
                        a.vy -= (impulse / a.spec.mass) * ny
                        b.vx += (impulse / b.spec.mass) * nx
                        b.vy += (impulse / b.spec.mass) * ny

                        if (abs(relNormal) > 95f && (a.isPlayer || b.isPlayer)) {
                            val intensity = (abs(relNormal) / 420f).coerceIn(0.15f, 1f)
                            shakeAmount = max(shakeAmount, intensity * 7.5f)
                            spawnBurst((a.x + b.x) / 2f, (a.y + b.y) / 2f, Color(0xFFFFC145), 7, ParticleKind.SPARK)
                            audio.playCrash(intensity)
                            a.damageFlash = 0.14f
                            b.damageFlash = 0.14f
                            if (a.isPolice || b.isPolice) {
                                addHeat(0.65f)
                                damagePlayer(intensity * 10f)
                            } else if (abs(relNormal) > 165f) {
                                addHeat(0.32f)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun updateCratesAndPickups(dt: Float) {
        for (crate in city.crates) {
            if (!crate.alive) continue
            if (hypot(playerX - crate.x, playerY - crate.y) < (if (playerCar != null) 42f else 28f)) {
                smashCrate(crate)
            }
        }

        pickupRespawnTimer += dt
        if (pickupRespawnTimer > 18f) {
            pickupRespawnTimer = 0f
            pickups.filter { it.collected }.take(2).forEach { it.collected = false }
        }

        for (p in pickups) {
            if (p.collected) continue
            p.bobPhase += dt * 4f
            if (hypot(playerX - p.x, playerY - p.y) < (if (playerCar != null) 44f else 32f)) {
                p.collected = true
                when (p.kind) {
                    PickupKind.CASH -> addCash(p.value, null, Color(0xFF00F0A8))
                    PickupKind.HEALTH -> {
                        playerHealth = (playerHealth + p.value).coerceAtMost(100f)
                        playerCar?.let { it.health = it.spec.maxHealth }
                        addPopup(p.x, p.y - 20f, "+HEALTH", Color(0xFF00F0A8))
                        audio.playCashChime()
                    }
                    PickupKind.ARMOR -> {
                        playerArmor = (playerArmor + p.value).coerceAtMost(100f)
                        addPopup(p.x, p.y - 20f, "+ARMOR", Color(0xFF00E5FF))
                        audio.playCashChime()
                    }
                    PickupKind.NITRO -> {
                        playerNitro = 1f
                        addPopup(p.x, p.y - 20f, "MAX NITRO!", Color(0xFFFF2E93))
                        audio.playCashChime()
                    }
                    PickupKind.BRIEFCASE -> addCash(p.value, "BRIEFCASE!", Color(0xFFFFC145))
                }
                spawnBurst(p.x, p.y, Color(0xFFFFC145), 8, ParticleKind.RING)
            }
        }
    }

    private fun smashCrate(crate: DestructibleCrate) {
        crate.alive = false
        spawnBurst(crate.x, crate.y, crate.color, 9, ParticleKind.DEBRIS)
        audio.playCrash(0.45f)
        shakeAmount = max(shakeAmount, 3.8f)
        addCash(200, "SMASH!", Color(0xFFFFC145))
        val m = activeMission
        if (m != null && m.kind == MissionKind.CRATE_SMASH) {
            m.progress++
            if (m.progress >= m.targetCount) {
                completeMission(m)
            }
        }
    }

    private fun updateMission(dt: Float) {
        val m = activeMission ?: return
        m.timeLeft -= dt
        if (m.timeLeft <= 0f) {
            activeMission = null
            showBanner("MISSION FAILED", "Time expired — tap Mission to retry", Color(0xFFFF3355), 3.0f)
            return
        }

        if (m.kind != MissionKind.CRATE_SMASH && m.currentIndex < m.checkpoints.size) {
            val cp = m.checkpoints[m.currentIndex]
            if (hypot(playerX - cp.x, playerY - cp.y) < cp.radius) {
                audio.playCashChime()
                spawnBurst(cp.x, cp.y, Color(0xFFFFC145), 14, ParticleKind.RING)
                m.currentIndex++
                m.progress = m.currentIndex
                if (m.kind == MissionKind.HEIST_DROP && m.currentIndex == 1) {
                    m.hasPickedUp = true
                    m.objective = "Escape to Harbor Safe Zone!"
                    addHeat(2.8f)
                    showBanner("CASE SECURED!", "Haul it to the Harbor Docks!", Color(0xFFFF2E93), 2.5f)
                }
                if (m.currentIndex >= m.checkpoints.size) {
                    if (m.kind == MissionKind.HOTWIRE_ESCAPE && wantedStars > 0) {
                        wantedHeat = 0f
                        wantedStars = 0
                    }
                    completeMission(m)
                }
            }
        }
    }

    private fun completeMission(m: ActiveMission) {
        activeMission = null
        missionsCompleted++
        prefs.missionsCompleted = missionsCompleted
        cash += m.reward
        prefs.cash = cash
        audio.playMissionPass()
        showBanner("MISSION PASSED", "+$${m.reward}  •  ${m.title}", Color(0xFF00F0A8), 3.6f)
        publishHud()
    }

    private fun addHeat(amount: Float) {
        wantedHeat = (wantedHeat + amount).coerceIn(0f, 5.2f)
        policeSightTimer = 0f
    }

    private fun damagePlayer(amount: Float) {
        if (playerArmor > 0f) {
            val absorbed = min(playerArmor, amount * 0.7f)
            playerArmor -= absorbed
            playerHealth -= (amount - absorbed)
        } else {
            playerHealth -= amount
        }
        shakeAmount = max(shakeAmount, 4f)
        if (playerHealth <= 0f) {
            playerHealth = 0f
            screenMode = ScreenMode.WASTED
            audio.inGame = false
            audio.playBusted()
            publishHud()
        }
    }

    private fun addCash(amount: Int, label: String?, color: Color) {
        cash += amount
        prefs.cash = cash
        audio.playCashChime()
        addPopup(playerX, playerY - 34f, if (label != null) "$label +$$amount" else "+$$amount", color)
    }

    private fun addPopup(x: Float, y: Float, text: String, color: Color) {
        popups.add(FloatingPopup(x, y, text, color, 1.15f, 1.15f))
    }

    private fun showBanner(title: String, sub: String, color: Color, duration: Float) {
        bannerText = title
        bannerSubtext = sub
        bannerColor = color
        bannerTimer = duration
    }

    private fun spawnBurst(x: Float, y: Float, color: Color, count: Int, kind: ParticleKind) {
        repeat(count) {
            val ang = rng.nextFloat() * 6.28f
            val spd = 65f + rng.nextFloat() * 165f
            particles.add(
                Particle(
                    x = x,
                    y = y,
                    vx = cos(ang) * spd,
                    vy = sin(ang) * spd,
                    life = 0.35f + rng.nextFloat() * 0.35f,
                    maxLife = 0.7f,
                    size = if (kind == ParticleKind.RING) 18f else (5f + rng.nextFloat() * 6f),
                    color = color,
                    kind = kind
                )
            )
        }
    }

    private fun addSkid(x1: Float, y1: Float, x2: Float, y2: Float, alpha: Float, width: Float, isSand: Boolean) {
        if (skidMarks.size >= 400) skidMarks.removeFirst()
        skidMarks.addLast(SkidMark(x1, y1, x2, y2, alpha, width, isSand))
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= 0.94f
            p.vy *= 0.94f
            p.life -= dt
            if (p.kind == ParticleKind.SMOKE || p.kind == ParticleKind.RING) {
                p.size += dt * (if (p.kind == ParticleKind.RING) 90f else 18f)
            }
            if (p.life <= 0f) it.remove()
        }
    }

    private fun updatePopups(dt: Float) {
        val it = popups.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.y -= 36f * dt
            f.life -= dt
            if (f.life <= 0f) it.remove()
        }
    }

    private fun updateCamera(dt: Float) {
        val speed = playerCar?.speed ?: 0f
        val lookAhead = if (playerCar != null) 0.24f else 0.1f
        val tx = playerX + (playerCar?.vx ?: playerVx) * lookAhead
        val ty = playerY + (playerCar?.vy ?: playerVy) * lookAhead
        camX += (tx - camX) * (dt * 7.2f).coerceAtMost(1f)
        camY += (ty - camY) * (dt * 7.2f).coerceAtMost(1f)

        val targetZoom = when {
            playerCar == null -> 1.15f
            playerCar!!.z > 2f -> 0.72f
            else -> (1.02f - (speed / 720f) * 0.30f).coerceIn(0.70f, 1.02f)
        }
        camZoom += (targetZoom - camZoom) * (dt * 4.5f).coerceAtMost(1f)

        if (shakeAmount > 0.1f) {
            shakeX = (rng.nextFloat() - 0.5f) * shakeAmount * 2f
            shakeY = (rng.nextFloat() - 0.5f) * shakeAmount * 2f
            shakeAmount *= (1f - dt * 9f).coerceAtLeast(0f)
        } else {
            shakeX = 0f; shakeY = 0f; shakeAmount = 0f
        }
    }

    private fun resolveCarBuildings(car: CarEntity): Float {
        var maxImpact = 0f
        val rad = car.spec.width * 0.62f
        for (b in city.buildings) {
            val cx = car.x.coerceIn(b.x, b.x + b.w)
            val cy = car.y.coerceIn(b.y, b.y + b.h)
            val dx = car.x - cx
            val dy = car.y - cy
            val dist = hypot(dx, dy)
            if (dist < rad) {
                val nx: Float
                val ny: Float
                val pen: Float
                if (dist > 0.01f) {
                    nx = dx / dist; ny = dy / dist; pen = rad - dist
                } else {
                    nx = 0f; ny = -1f; pen = rad
                }
                car.x += nx * pen
                car.y += ny * pen
                val vn = car.vx * nx + car.vy * ny
                if (vn < 0f) {
                    maxImpact = max(maxImpact, abs(vn))
                    car.vx -= nx * vn * 1.38f
                    car.vy -= ny * vn * 1.38f
                }
            }
        }
        return maxImpact
    }

    private fun pushOutOfBuildings(isCar: Boolean) {
        val rad = if (isCar) 20f else 13f
        for (b in city.buildings) {
            val cx = playerX.coerceIn(b.x, b.x + b.w)
            val cy = playerY.coerceIn(b.y, b.y + b.h)
            val dx = playerX - cx
            val dy = playerY - cy
            val dist = hypot(dx, dy)
            if (dist < rad) {
                if (dist > 0.01f) {
                    playerX += (dx / dist) * (rad - dist)
                    playerY += (dy / dist) * (rad - dist)
                } else {
                    playerY = b.y - rad
                }
            }
        }
    }

    private fun normalizeAngle(a: Float): Float {
        var r = a
        while (r > PI_F) r -= TWO_PI_F
        while (r < -PI_F) r += TWO_PI_F
        return r
    }

    private fun buildHudSnapshot(): HudSnapshot {
        val pCar = playerCar
        val spdKmh = if (pCar != null) (pCar.speed * 0.34f).toInt() else 0
        val gear = when {
            pCar == null -> "P"
            pCar.braking && spdKmh < 10 -> "R"
            spdKmh < 2 -> "N"
            spdKmh < 45 -> "1"
            spdKmh < 85 -> "2"
            spdKmh < 130 -> "3"
            spdKmh < 175 -> "4"
            spdKmh < 215 -> "5"
            else -> "6"
        }
        val m = activeMission
        return HudSnapshot(
            screenMode = screenMode,
            cash = cash,
            health = playerHealth.toInt(),
            armor = playerArmor.toInt(),
            nitro = playerNitro,
            speedKmh = spdKmh,
            gear = gear,
            wantedStars = wantedStars,
            wantedFlashing = wantedStars > 0 && sin(wantedPulse) > 0f,
            inCar = pCar != null,
            carName = pCar?.spec?.name ?: "",
            carHealthFrac = pCar?.let { (it.health / it.spec.maxHealth).coerceIn(0f, 1f) } ?: 1f,
            canEnterCar = nearCar != null && pCar == null,
            nearCarName = nearCar?.spec?.name ?: "",
            district = CityMap.districtName(playerX, playerY),
            timeOfDay = timeOfDay,
            muted = audio.muted,
            musicOn = audio.musicOn,
            ammo = ammo,
            maxAmmo = maxAmmo,
            missionTitle = m?.title,
            missionObjective = m?.objective,
            missionTimeLeft = m?.timeLeft ?: 0f,
            missionProgressLabel = m?.let { "${it.progress}/${it.targetCount}" },
            bannerText = bannerText,
            bannerSubtext = bannerSubtext,
            bannerColor = bannerColor,
            missionsCompleted = missionsCompleted,
            unlockedCars = unlockedCars.toSet(),
            activeCarId = activeCarId,
            activeNeonIndex = activeNeonIndex
        )
    }

    private fun publishHud() {
        _hudState.value = buildHudSnapshot()
    }

    companion object {
        private const val PI_F = Math.PI.toFloat()
        private const val HALF_PI_F = (Math.PI / 2.0).toFloat()
        private const val TWO_PI_F = (Math.PI * 2.0).toFloat()
    }
}
