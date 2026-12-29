package com.example.game

import androidx.compose.ui.graphics.Color

const val WORLD_WIDTH = 2600f
const val WORLD_HEIGHT = 2600f
const val BEACH_START_X = 1930f
const val OCEAN_START_X = 2170f
const val BOARDWALK_X = 1855f

enum class TimeOfDay(val label: String) {
    SUNSET("SUNSET"),
    NIGHT("NIGHT"),
    NOON("NOON")
}

enum class ScreenMode {
    MENU,
    PLAYING,
    PAUSED,
    GARAGE,
    BUSTED,
    WASTED
}

enum class BuildingKind {
    ART_DECO_HOTEL,
    SKYSCRAPER,
    CLUB,
    WAREHOUSE,
    VILLA,
    BEACH_TOWER
}

enum class PickupKind {
    CASH,
    HEALTH,
    ARMOR,
    NITRO,
    BRIEFCASE
}

enum class ParticleKind {
    SMOKE,
    SPARK,
    FIRE,
    CASH,
    DEBRIS,
    RING,
    FOAM
}

enum class MissionKind {
    CHECKPOINT_RUN,
    HOTWIRE_ESCAPE,
    CRATE_SMASH,
    HEIST_DROP
}

enum class CarClass {
    SUPER,
    MUSCLE,
    CONVERTIBLE,
    SUV,
    TAXI,
    BUGGY,
    POLICE,
    ENFORCER,
    VAN
}

data class VehicleSpec(
    val id: String,
    val name: String,
    val carClass: CarClass,
    val topSpeed: Float,
    val accel: Float,
    val reverseSpeed: Float,
    val grip: Float,
    val driftGrip: Float,
    val turnRate: Float,
    val width: Float,
    val length: Float,
    val maxHealth: Float,
    val mass: Float,
    val price: Int,
    val defaultColor: Color,
    val defaultNeon: Color,
    val unlockable: Boolean = true,
    val hasSpoiler: Boolean = false,
    val isConvertible: Boolean = false
)

object VehicleCatalog {
    val SUNSET_GT = VehicleSpec(
        id = "sunset_gt",
        name = "Sunset GT",
        carClass = CarClass.SUPER,
        topSpeed = 590f,
        accel = 470f,
        reverseSpeed = 190f,
        grip = 6.2f,
        driftGrip = 1.9f,
        turnRate = 3.1f,
        width = 30f,
        length = 58f,
        maxHealth = 120f,
        mass = 1.15f,
        price = 0,
        defaultColor = Color(0xFFF4F1FA),
        defaultNeon = Color(0xFFFF2E93),
        hasSpoiler = true
    )

    val FLAMINGO_CLASSIC = VehicleSpec(
        id = "flamingo_classic",
        name = "Flamingo V8",
        carClass = CarClass.CONVERTIBLE,
        topSpeed = 520f,
        accel = 410f,
        reverseSpeed = 175f,
        grip = 5.4f,
        driftGrip = 1.6f,
        turnRate = 2.95f,
        width = 29f,
        length = 57f,
        maxHealth = 115f,
        mass = 1.2f,
        price = 2500,
        defaultColor = Color(0xFFFF5E8E),
        defaultNeon = Color(0xFF00E5FF),
        isConvertible = true
    )

    val CYBER_VIPER = VehicleSpec(
        id = "cyber_viper",
        name = "Cyber Viper",
        carClass = CarClass.MUSCLE,
        topSpeed = 625f,
        accel = 530f,
        reverseSpeed = 200f,
        grip = 6.6f,
        driftGrip = 1.85f,
        turnRate = 3.25f,
        width = 31f,
        length = 59f,
        maxHealth = 135f,
        mass = 1.3f,
        price = 5500,
        defaultColor = Color(0xFF1CE6D2),
        defaultNeon = Color(0xFF00E5FF),
        hasSpoiler = true
    )

    val GOLIATH_SUV = VehicleSpec(
        id = "goliath_suv",
        name = "Goliath RS",
        carClass = CarClass.SUV,
        topSpeed = 485f,
        accel = 390f,
        reverseSpeed = 170f,
        grip = 5.8f,
        driftGrip = 2.2f,
        turnRate = 2.6f,
        width = 34f,
        length = 64f,
        maxHealth = 220f,
        mass = 2.1f,
        price = 8000,
        defaultColor = Color(0xFF28203B),
        defaultNeon = Color(0xFFFFC145)
    )

    val APEX_HYPER = VehicleSpec(
        id = "apex_hyper",
        name = "Apex Hyper",
        carClass = CarClass.SUPER,
        topSpeed = 700f,
        accel = 610f,
        reverseSpeed = 220f,
        grip = 7.4f,
        driftGrip = 2.1f,
        turnRate = 3.45f,
        width = 31f,
        length = 60f,
        maxHealth = 150f,
        mass = 1.25f,
        price = 14000,
        defaultColor = Color(0xFFFF9F1C),
        defaultNeon = Color(0xFFFF2E93),
        hasSpoiler = true
    )

    val COASTAL_BUGGY = VehicleSpec(
        id = "coastal_buggy",
        name = "Dune Runner",
        carClass = CarClass.BUGGY,
        topSpeed = 460f,
        accel = 440f,
        reverseSpeed = 160f,
        grip = 6.0f,
        driftGrip = 2.3f,
        turnRate = 3.5f,
        width = 28f,
        length = 48f,
        maxHealth = 100f,
        mass = 0.85f,
        price = 0,
        defaultColor = Color(0xFFFFE04A),
        defaultNeon = Color(0xFF00F0A8),
        unlockable = false,
        isConvertible = true
    )

    val VICE_TAXI = VehicleSpec(
        id = "vice_taxi",
        name = "Vice Cab",
        carClass = CarClass.TAXI,
        topSpeed = 440f,
        accel = 320f,
        reverseSpeed = 150f,
        grip = 5.4f,
        driftGrip = 2.0f,
        turnRate = 2.8f,
        width = 29f,
        length = 56f,
        maxHealth = 120f,
        mass = 1.2f,
        price = 0,
        defaultColor = Color(0xFFFFCA28),
        defaultNeon = Color.Transparent,
        unlockable = false
    )

    val HARBOR_VAN = VehicleSpec(
        id = "harbor_van",
        name = "Harbor Van",
        carClass = CarClass.VAN,
        topSpeed = 385f,
        accel = 250f,
        reverseSpeed = 135f,
        grip = 5.0f,
        driftGrip = 2.4f,
        turnRate = 2.35f,
        width = 33f,
        length = 64f,
        maxHealth = 185f,
        mass = 1.85f,
        price = 0,
        defaultColor = Color(0xFF81C7C4),
        defaultNeon = Color.Transparent,
        unlockable = false
    )

    val POLICE_CRUISER = VehicleSpec(
        id = "police_cruiser",
        name = "VPD Interceptor",
        carClass = CarClass.POLICE,
        topSpeed = 545f,
        accel = 445f,
        reverseSpeed = 180f,
        grip = 6.2f,
        driftGrip = 2.0f,
        turnRate = 3.05f,
        width = 30f,
        length = 58f,
        maxHealth = 140f,
        mass = 1.35f,
        price = 0,
        defaultColor = Color(0xFFF3F6FC),
        defaultNeon = Color.Transparent,
        unlockable = false
    )

    val ENFORCER_SUV = VehicleSpec(
        id = "enforcer_suv",
        name = "VPD Enforcer",
        carClass = CarClass.ENFORCER,
        topSpeed = 510f,
        accel = 415f,
        reverseSpeed = 165f,
        grip = 5.9f,
        driftGrip = 2.1f,
        turnRate = 2.7f,
        width = 35f,
        length = 66f,
        maxHealth = 240f,
        mass = 2.3f,
        price = 0,
        defaultColor = Color(0xFF17223B),
        defaultNeon = Color.Transparent,
        unlockable = false
    )

    val GARAGE_RIDES = listOf(SUNSET_GT, FLAMINGO_CLASSIC, CYBER_VIPER, GOLIATH_SUV, APEX_HYPER)
    val TRAFFIC_POOL = listOf(VICE_TAXI, HARBOR_VAN, FLAMINGO_CLASSIC, SUNSET_GT, COASTAL_BUGGY)

    val NEON_SWATCHES = listOf(
        Color(0xFFFF2E93),
        Color(0xFF00E5FF),
        Color(0xFF00F0A8),
        Color(0xFFFFC145),
        Color(0xFF9D4EDD),
        Color(0xFFFF5E3A)
    )
}

data class Building(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val height: Float,
    val facadeColor: Color,
    val roofColor: Color,
    val neonColor: Color,
    val kind: BuildingKind,
    val hasPool: Boolean = false,
    val hasHelipad: Boolean = false
)

data class PalmTree(
    val x: Float,
    val y: Float,
    val radius: Float,
    val phase: Float
)

data class StreetLamp(
    val x: Float,
    val y: Float,
    val tint: Color
)

data class BeachUmbrella(
    val x: Float,
    val y: Float,
    val radius: Float,
    val color: Color,
    val stripeColor: Color,
    val angle: Float
)

data class StuntRamp(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val dirX: Float,
    val dirY: Float
)

data class DestructibleCrate(
    val id: Int,
    var x: Float,
    var y: Float,
    val size: Float,
    val color: Color,
    var alive: Boolean = true
)

class CarEntity(
    val id: Int,
    var spec: VehicleSpec,
    var x: Float,
    var y: Float,
    var angle: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var health: Float = spec.maxHealth,
    var primaryColor: Color = spec.defaultColor,
    var neonColor: Color = spec.defaultNeon,
    var isPlayer: Boolean = false,
    var isPolice: Boolean = false,
    var isTraffic: Boolean = false,
    var isParked: Boolean = false,
    var aiAxisHorizontal: Boolean = true,
    var aiDir: Float = 1f,
    var aiTurnCooldown: Float = 0f,
    var sirenPhase: Float = 0f,
    var braking: Boolean = false,
    var drifting: Boolean = false,
    var nitroActive: Boolean = false,
    var damageFlash: Float = 0f,
    var z: Float = 0f,
    var vz: Float = 0f,
    var steerVisual: Float = 0f
) {
    val speed: Float get() = kotlin.math.hypot(vx, vy)
}

class PedEntity(
    val id: Int,
    var x: Float,
    var y: Float,
    var angle: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    val shirtColor: Color,
    val skinColor: Color,
    val hairColor: Color,
    var walkPhase: Float = 0f,
    var dirHorizontal: Boolean = true,
    var dirSign: Float = 1f,
    var panicTimer: Float = 0f,
    var knockedTimer: Float = 0f,
    var turnTimer: Float = 2f
)

class Projectile(
    var x: Float,
    var y: Float,
    val prevXStart: Float,
    val prevYStart: Float,
    val vx: Float,
    val vy: Float,
    var life: Float,
    val color: Color
)

class Particle(
    var x: Float,
    var y: Float,
    var z: Float = 0f,
    var vx: Float,
    var vy: Float,
    var vz: Float = 0f,
    var life: Float,
    val maxLife: Float,
    var size: Float,
    val color: Color,
    val kind: ParticleKind
)

data class SkidMark(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val alpha: Float,
    val width: Float,
    val isSand: Boolean
)

class PickupEntity(
    val id: Int,
    val x: Float,
    val y: Float,
    val kind: PickupKind,
    val value: Int,
    var bobPhase: Float = 0f,
    var collected: Boolean = false
)

class FloatingPopup(
    var x: Float,
    var y: Float,
    val text: String,
    val color: Color,
    var life: Float,
    val maxLife: Float
)

data class Checkpoint(val x: Float, val y: Float, val radius: Float = 66f)

class ActiveMission(
    val kind: MissionKind,
    val title: String,
    var objective: String,
    val checkpoints: MutableList<Checkpoint>,
    var currentIndex: Int = 0,
    var timeLeft: Float,
    val maxTime: Float,
    val reward: Int,
    var progress: Int = 0,
    var targetCount: Int = 0,
    var hasPickedUp: Boolean = false
)

class PoliceHeli(
    var active: Boolean = false,
    var x: Float = 0f,
    var y: Float = 0f,
    var angle: Float = 0f,
    var rotorPhase: Float = 0f,
    var spotX: Float = 0f,
    var spotY: Float = 0f
)

class InputState {
    @Volatile var stickX: Float = 0f
    @Volatile var stickY: Float = 0f
    @Volatile var gas: Boolean = false
    @Volatile var brake: Boolean = false
    @Volatile var drift: Boolean = false
    @Volatile var nitro: Boolean = false
    @Volatile var fire: Boolean = false
    @Volatile var sprint: Boolean = false
    @Volatile var dashRequested: Boolean = false
    @Volatile var enterExitRequested: Boolean = false
}

data class HudSnapshot(
    val screenMode: ScreenMode = ScreenMode.MENU,
    val cash: Int = 1500,
    val health: Int = 100,
    val armor: Int = 100,
    val nitro: Float = 1f,
    val speedKmh: Int = 0,
    val gear: String = "P",
    val wantedStars: Int = 0,
    val wantedFlashing: Boolean = false,
    val inCar: Boolean = false,
    val carName: String = "",
    val carHealthFrac: Float = 1f,
    val canEnterCar: Boolean = false,
    val nearCarName: String = "",
    val district: String = "OCEAN DRIVE",
    val timeOfDay: TimeOfDay = TimeOfDay.SUNSET,
    val muted: Boolean = false,
    val musicOn: Boolean = true,
    val ammo: Int = 30,
    val maxAmmo: Int = 30,
    val missionTitle: String? = null,
    val missionObjective: String? = null,
    val missionTimeLeft: Float = 0f,
    val missionProgressLabel: String? = null,
    val bannerText: String? = null,
    val bannerSubtext: String? = null,
    val bannerColor: Color = Color(0xFFFFC145),
    val missionsCompleted: Int = 0,
    val unlockedCars: Set<String> = setOf(VehicleCatalog.SUNSET_GT.id),
    val activeCarId: String = VehicleCatalog.SUNSET_GT.id,
    val activeNeonIndex: Int = 0
)
