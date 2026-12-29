package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

/**
 * Handcrafted 2600 x 2600 coastal Vice City map layout.
 * Road centerlines define both visuals and AI traffic lane graphs.
 */
object CityMap {
    val VERTICAL_ROADS = floatArrayOf(260f, 760f, 1260f, 1740f)
    val HORIZONTAL_ROADS = floatArrayOf(280f, 780f, 1280f, 1780f, 2260f)
    const val ROAD_WIDTH = 128f
    const val HALF_ROAD = ROAD_WIDTH / 2f
    const val LANE_OFFSET = 32f
    const val SIDEWALK_PAD = 28f

    fun isOnRoad(x: Float, y: Float): Boolean {
        for (rx in VERTICAL_ROADS) {
            if (x in (rx - HALF_ROAD)..(rx + HALF_ROAD) && y in 160f..2420f) return true
        }
        for (ry in HORIZONTAL_ROADS) {
            if (y in (ry - HALF_ROAD)..(ry + HALF_ROAD) && x in 140f..1855f) return true
        }
        return false
    }

    fun districtName(x: Float, y: Float): String {
        return when {
            x >= OCEAN_START_X -> "VICE BAY"
            x >= BEACH_START_X -> "OCEAN BEACH"
            x >= 1480f && y < 1950f -> "OCEAN DRIVE"
            y >= 1980f -> "HARBOR DOCKS"
            x < 1000f && y < 1050f -> "STARLIGHT CORE"
            x in 980f..1500f && y in 980f..1500f -> "PALM PLAZA"
            else -> "DOWNTOWN VICE"
        }
    }
}

class CityWorldData(
    val buildings: List<Building>,
    val palms: List<PalmTree>,
    val streetLamps: List<StreetLamp>,
    val umbrellas: List<BeachUmbrella>,
    val ramps: List<StuntRamp>,
    val crates: MutableList<DestructibleCrate>,
    val initialPickups: List<PickupEntity>
)

object CityBuilder {
    fun build(): CityWorldData {
        val rng = Random(612026)
        val buildings = mutableListOf<Building>()
        val palms = mutableListOf<PalmTree>()
        val lamps = mutableListOf<StreetLamp>()
        val umbrellas = mutableListOf<BeachUmbrella>()
        val ramps = mutableListOf<StuntRamp>()
        val crates = mutableListOf<DestructibleCrate>()
        val pickups = mutableListOf<PickupEntity>()

        val artDecoPastels = listOf(
            Color(0xFFDF8CA8) to Color(0xFFFF2E93),
            Color(0xFF72C9C5) to Color(0xFF00E5FF),
            Color(0xFFEFA17A) to Color(0xFFFFC145),
            Color(0xFFB39DDB) to Color(0xFFFF2E93),
            Color(0xFFF3C6A5) to Color(0xFF00F0A8)
        )

        val towerColors = listOf(
            Color(0xFF2B3556) to Color(0xFF00E5FF),
            Color(0xFF332A52) to Color(0xFFFF2E93),
            Color(0xFF23394D) to Color(0xFF00F0A8),
            Color(0xFF3E315E) to Color(0xFFFFC145)
        )

        val blockCols = listOf(
            360f to 660f,
            860f to 1160f,
            1360f to 1640f
        )
        val blockRows = listOf(
            380f to 680f,
            880f to 1180f,
            1380f to 1680f,
            1880f to 2160f
        )

        blockRows.forEachIndexed { rIdx, (y0, y1) ->
            blockCols.forEachIndexed { cIdx, (x0, x1) ->
                val blockW = x1 - x0
                val blockH = y1 - y0
                when {
                    // Central Palm Plaza (open park + fountain courtyard + pickups)
                    rIdx == 1 && cIdx == 1 -> {
                        palms.add(PalmTree(x0 + 44f, y0 + 44f, 38f, 0.4f))
                        palms.add(PalmTree(x1 - 44f, y0 + 44f, 40f, 1.3f))
                        palms.add(PalmTree(x0 + 44f, y1 - 44f, 36f, 2.2f))
                        palms.add(PalmTree(x1 - 44f, y1 - 44f, 42f, 3.0f))
                        pickups.add(PickupEntity(101, (x0 + x1) / 2f, (y0 + y1) / 2f - 54f, PickupKind.HEALTH, 50))
                        pickups.add(PickupEntity(102, (x0 + x1) / 2f, (y0 + y1) / 2f + 54f, PickupKind.ARMOR, 50))
                        pickups.add(PickupEntity(103, x0 + 68f, (y0 + y1) / 2f, PickupKind.CASH, 250))
                    }

                    // Harbor Warehouse Docks (South row)
                    rIdx == 3 -> {
                        val containerColors = listOf(
                            Color(0xFFC94A4A),
                            Color(0xFF2F8886),
                            Color(0xFFD99536),
                            Color(0xFF495C83)
                        )
                        if (cIdx == 0 || cIdx == 1) {
                            buildings.add(
                                Building(
                                    x = x0 + 20f,
                                    y = y0 + 16f,
                                    w = blockW - 40f,
                                    h = 110f,
                                    height = 46f,
                                    facadeColor = Color(0xFF454C61),
                                    roofColor = Color(0xFF5A6178),
                                    neonColor = Color(0xFFFFC145),
                                    kind = BuildingKind.WAREHOUSE
                                )
                            )
                            // Shipping containers below warehouse
                            for (i in 0 until 2) {
                                buildings.add(
                                    Building(
                                        x = x0 + 28f + i * 124f,
                                        y = y0 + 165f,
                                        w = 96f,
                                        h = 44f,
                                        height = 28f,
                                        facadeColor = containerColors[(cIdx * 2 + i) % containerColors.size],
                                        roofColor = containerColors[(cIdx * 2 + i) % containerColors.size].copy(alpha = 0.85f),
                                        neonColor = Color(0xFF00E5FF),
                                        kind = BuildingKind.WAREHOUSE
                                    )
                                )
                            }
                        } else {
                            // Open dockyard with stunt ramp + cash crates
                            buildings.add(
                                Building(
                                    x = x0 + 24f,
                                    y = y0 + 24f,
                                    w = 100f,
                                    h = 120f,
                                    height = 48f,
                                    facadeColor = Color(0xFF3E4559),
                                    roofColor = Color(0xFF4E566E),
                                    neonColor = Color(0xFFFF2E93),
                                    kind = BuildingKind.CLUB,
                                    hasHelipad = true
                                )
                            )
                            pickups.add(PickupEntity(120 + cIdx, x1 - 60f, y1 - 60f, PickupKind.NITRO, 100))
                        }
                    }

                    // Ocean Drive Art Deco Strip (East column facing the beach)
                    cIdx == 2 -> {
                        val p1 = artDecoPastels[(rIdx * 2) % artDecoPastels.size]
                        val p2 = artDecoPastels[(rIdx * 2 + 1) % artDecoPastels.size]
                        buildings.add(
                            Building(
                                x = x0 + 14f,
                                y = y0 + 14f,
                                w = blockW - 28f,
                                h = (blockH - 46f) * 0.52f,
                                height = 74f + (rIdx % 2) * 26f,
                                facadeColor = p1.first,
                                roofColor = Color(0xFFF3E6EE),
                                neonColor = p1.second,
                                kind = BuildingKind.ART_DECO_HOTEL,
                                hasPool = rIdx != 1
                            )
                        )
                        buildings.add(
                            Building(
                                x = x0 + 14f,
                                y = y0 + 30f + (blockH - 46f) * 0.52f,
                                w = blockW - 28f,
                                h = (blockH - 46f) * 0.48f,
                                height = 58f + ((rIdx + 1) % 2) * 24f,
                                facadeColor = p2.first,
                                roofColor = Color(0xFFE7F4F5),
                                neonColor = p2.second,
                                kind = BuildingKind.ART_DECO_HOTEL,
                                hasHelipad = rIdx == 0
                            )
                        )
                    }

                    // Downtown Skyscrapers (West & Central-North/South)
                    else -> {
                        val t1 = towerColors[(rIdx + cIdx) % towerColors.size]
                        val t2 = towerColors[(rIdx + cIdx + 2) % towerColors.size]
                        buildings.add(
                            Building(
                                x = x0 + 16f,
                                y = y0 + 16f,
                                w = (blockW - 48f) * 0.54f,
                                h = blockH - 32f,
                                height = 108f + ((rIdx + cIdx) % 3) * 32f,
                                facadeColor = t1.first,
                                roofColor = Color(0xFF1F233D),
                                neonColor = t1.second,
                                kind = BuildingKind.SKYSCRAPER,
                                hasHelipad = (rIdx == 0 && cIdx == 0)
                            )
                        )
                        buildings.add(
                            Building(
                                x = x0 + 32f + (blockW - 48f) * 0.54f,
                                y = y0 + 18f,
                                w = (blockW - 48f) * 0.46f,
                                h = (blockH - 48f) * 0.52f,
                                height = 78f + (rIdx % 2) * 28f,
                                facadeColor = t2.first,
                                roofColor = Color(0xFF282040),
                                neonColor = t2.second,
                                kind = BuildingKind.SKYSCRAPER
                            )
                        )
                        if (rIdx == 2 && cIdx == 0) {
                            pickups.add(PickupEntity(130, x0 + blockW - 56f, y1 - 48f, PickupKind.CASH, 400))
                        }
                    }
                }
            }
        }

        // Lifeguard tower on Ocean Beach
        buildings.add(
            Building(
                x = 2045f,
                y = 1140f,
                w = 48f,
                h = 48f,
                height = 28f,
                facadeColor = Color(0xFFF6F2F8),
                roofColor = Color(0xFFFF5E8E),
                neonColor = Color(0xFF00E5FF),
                kind = BuildingKind.BEACH_TOWER
            )
        )

        // Ocean Drive & Beach Swaying Palm Trees
        for (y in 200..2360 step 135) {
            palms.add(PalmTree(1838f, y.toFloat(), 30f + rng.nextFloat() * 9f, rng.nextFloat() * 6.28f))
            if (y % 270 == 0 && y !in 1060..1240) {
                palms.add(PalmTree(1955f, y.toFloat() + 30f, 34f + rng.nextFloat() * 8f, rng.nextFloat() * 6.28f))
            }
        }
        // Scatter a few palms along west avenues
        for (y in 420..2100 step 340) {
            palms.add(PalmTree(160f, y.toFloat(), 30f + rng.nextFloat() * 8f, rng.nextFloat() * 6.28f))
        }

        // Beach umbrellas & vibrant coastal accents
        val umbrellaColors = listOf(
            Color(0xFFFF2E93) to Color(0xFFFFFFFF),
            Color(0xFF00E5FF) to Color(0xFFFFFFFF),
            Color(0xFFFFC145) to Color(0xFFFF6B4A),
            Color(0xFF00F0A8) to Color(0xFFFFFFFF)
        )
        for (i in 0 until 14) {
            val uy = 300f + i * 145f
            if (uy in 1080f..1240f) continue
            val pair = umbrellaColors[i % umbrellaColors.size]
            umbrellas.add(
                BeachUmbrella(
                    x = 2005f + (i % 2) * 58f,
                    y = uy,
                    radius = 22f + (i % 3) * 3f,
                    color = pair.first,
                    stripeColor = pair.second,
                    angle = i * 0.7f
                )
            )
        }

        // Streetlamps lining Ocean Drive & main boulevards
        for (ry in CityMap.HORIZONTAL_ROADS) {
            for (x in 220..1760 step 220) {
                lamps.add(StreetLamp(x.toFloat(), ry - CityMap.HALF_ROAD - 16f, if (x > 1300) Color(0xFFFF2E93) else Color(0xFFFFC145)))
            }
        }
        for (rx in CityMap.VERTICAL_ROADS) {
            for (y in 380..2160 step 260) {
                lamps.add(StreetLamp(rx + CityMap.HALF_ROAD + 16f, y.toFloat(), if (rx >= 1700f) Color(0xFF00E5FF) else Color(0xFFFFB74D)))
            }
        }

        // Stunt Ramps for crazy air!
        ramps.add(StuntRamp(x = 1740f, y = 1040f, w = 52f, h = 76f, dirX = 0f, dirY = -1f))
        ramps.add(StuntRamp(x = 1260f, y = 1780f, w = 78f, h = 52f, dirX = 1f, dirY = 0f))
        ramps.add(StuntRamp(x = 1520f, y = 2060f, w = 80f, h = 56f, dirX = 1f, dirY = 0f))
        ramps.add(StuntRamp(x = 1980f, y = 1480f, w = 54f, h = 72f, dirX = 0f, dirY = -1f))

        // Destructible Cash Crates scattered in Docks & Beach
        val crateCoords = listOf(
            1420f to 2120f, 1470f to 2120f, 1520f to 2150f,
            920f to 2060f, 970f to 2060f,
            520f to 2080f, 1985f to 760f, 1985f to 1660f,
            1160f to 1240f, 1180f to 1280f
        )
        crateCoords.forEachIndexed { idx, (cx, cy) ->
            crates.add(
                DestructibleCrate(
                    id = idx + 1,
                    x = cx,
                    y = cy,
                    size = 24f,
                    color = if (idx % 2 == 0) Color(0xFFFF9F1C) else Color(0xFFFF2E93)
                )
            )
        }

        // Extra ambient pickups
        pickups.add(PickupEntity(201, 1890f, 980f, PickupKind.CASH, 300))
        pickups.add(PickupEntity(202, 1890f, 1580f, PickupKind.NITRO, 100))
        pickups.add(PickupEntity(203, 760f, 520f, PickupKind.ARMOR, 50))
        pickups.add(PickupEntity(204, 1740f, 1480f, PickupKind.CASH, 350))
        pickups.add(PickupEntity(205, 1990f, 1280f, PickupKind.HEALTH, 60))

        return CityWorldData(buildings, palms, lamps, umbrellas, ramps, crates, pickups)
    }
}
