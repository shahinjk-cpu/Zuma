package com.example.game

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Vec2(val x: Float, val y: Float)

data class PathSample(
    val x: Float,
    val y: Float,
    val tx: Float,
    val ty: Float,
    val s: Float
)

/**
 * Uniform arc-length spline path in normalized [0..1] x [0..1] arena coordinates.
 * Guarantees constant physical speed of marbles regardless of local curve sharpness.
 */
class TemplePath(controlPoints: List<Vec2>, sampleCount: Int = 480) {
    val samples: List<PathSample>
    val totalLength: Float

    init {
        require(controlPoints.size >= 4) { "Path requires at least 4 control points" }
        val denseRaw = ArrayList<Vec2>(sampleCount * 3)
        val n = controlPoints.size
        val segSamples = maxOf(8, (sampleCount * 3) / (n - 1))

        for (i in 0 until n - 1) {
            val p0 = controlPoints[maxOf(0, i - 1)]
            val p1 = controlPoints[i]
            val p2 = controlPoints[i + 1]
            val p3 = controlPoints[minOf(n - 1, i + 2)]
            for (step in 0 until segSamples) {
                val t = step.toFloat() / segSamples
                denseRaw.add(catmullRom(p0, p1, p2, p3, t))
            }
        }
        denseRaw.add(controlPoints.last())

        val cumDist = FloatArray(denseRaw.size)
        var acc = 0f
        for (i in 1 until denseRaw.size) {
            acc += hypot(denseRaw[i].x - denseRaw[i - 1].x, denseRaw[i].y - denseRaw[i - 1].y)
            cumDist[i] = acc
        }
        totalLength = acc.coerceAtLeast(0.001f)

        val baked = ArrayList<PathSample>(sampleCount + 1)
        var cursor = 0
        for (k in 0..sampleCount) {
            val targetS = (k.toFloat() / sampleCount) * totalLength
            while (cursor < cumDist.size - 2 && cumDist[cursor + 1] < targetS) {
                cursor++
            }
            val segLen = (cumDist[cursor + 1] - cumDist[cursor]).coerceAtLeast(1e-6f)
            val frac = ((targetS - cumDist[cursor]) / segLen).coerceIn(0f, 1f)
            val a = denseRaw[cursor]
            val b = denseRaw[cursor + 1]
            val px = a.x + (b.x - a.x) * frac
            val py = a.y + (b.y - a.y) * frac
            val dx = b.x - a.x
            val dy = b.y - a.y
            val dLen = hypot(dx, dy).coerceAtLeast(1e-6f)
            baked.add(PathSample(px, py, dx / dLen, dy / dLen, targetS))
        }
        samples = baked
    }

    fun sampleAt(s: Float): PathSample {
        if (s <= 0f) return samples.first()
        if (s >= totalLength) return samples.last()
        val exactIdx = (s / totalLength) * (samples.size - 1)
        val idx = exactIdx.toInt().coerceIn(0, samples.size - 2)
        val frac = exactIdx - idx
        val a = samples[idx]
        val b = samples[idx + 1]
        val tx = a.tx + (b.tx - a.tx) * frac
        val ty = a.ty + (b.ty - a.ty) * frac
        val tLen = hypot(tx, ty).coerceAtLeast(1e-6f)
        return PathSample(
            x = a.x + (b.x - a.x) * frac,
            y = a.y + (b.y - a.y) * frac,
            tx = tx / tLen,
            ty = ty / tLen,
            s = s
        )
    }

    private fun catmullRom(p0: Vec2, p1: Vec2, p2: Vec2, p3: Vec2, t: Float): Vec2 {
        val t2 = t * t
        val t3 = t2 * t
        val x = 0.5f * (
            (2f * p1.x) +
                (-p0.x + p2.x) * t +
                (2f * p0.x - 5f * p1.x + 4f * p2.x - p3.x) * t2 +
                (-p0.x + 3f * p1.x - 3f * p2.x + p3.x) * t3
            )
        val y = 0.5f * (
            (2f * p1.y) +
                (-p0.y + p2.y) * t +
                (2f * p0.y - 5f * p1.y + 4f * p2.y - p3.y) * t2 +
                (-p0.y + 3f * p1.y - 3f * p2.y + p3.y) * t3
            )
        return Vec2(x, y)
    }
}

data class TempleLevelConfig(
    val id: Int,
    val totalMarbles: Int,
    val colorCount: Int,
    val baseSpeed: Float,
    val turretPos: Vec2,
    val controlPoints: List<Vec2>,
    val goldReward: Int,
    val star2Score: Int,
    val star3Score: Int
) {
    fun buildPath(): TemplePath = TemplePath(controlPoints)
}

object TempleLevels {
    private fun spiralPoints(
        turns: Float,
        startRadius: Float,
        endRadius: Float,
        centerX: Float = 0.5f,
        centerY: Float = 0.5f,
        startAngleDeg: Float = -140f,
        count: Int = 34
    ): List<Vec2> {
        val pts = ArrayList<Vec2>(count)
        val startRad = startAngleDeg * (PI / 180.0)
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val angle = startRad + t * turns * 2.0 * PI
            val r = startRadius + (endRadius - startRadius) * t
            val x = (centerX + r * cos(angle).toFloat()).coerceIn(0.06f, 0.94f)
            val y = (centerY + r * sin(angle).toFloat()).coerceIn(0.06f, 0.94f)
            pts.add(Vec2(x, y))
        }
        return pts
    }

    val all: List<TempleLevelConfig> = listOf(
        // 1: Jade Spiral — Classic iconic Zuma inward spiral
        TempleLevelConfig(
            id = 1,
            totalMarbles = 36,
            colorCount = 4,
            baseSpeed = 0.088f,
            turretPos = Vec2(0.50f, 0.50f),
            controlPoints = spiralPoints(turns = 1.65f, startRadius = 0.43f, endRadius = 0.19f),
            goldReward = 65,
            star2Score = 4500,
            star3Score = 7200
        ),
        // 2: Twin Serpent — Sweeping S-curve aqueduct
        TempleLevelConfig(
            id = 2,
            totalMarbles = 44,
            colorCount = 4,
            baseSpeed = 0.095f,
            turretPos = Vec2(0.50f, 0.52f),
            controlPoints = listOf(
                Vec2(0.07f, 0.14f), Vec2(0.32f, 0.10f), Vec2(0.68f, 0.11f), Vec2(0.90f, 0.19f),
                Vec2(0.91f, 0.34f), Vec2(0.72f, 0.36f), Vec2(0.28f, 0.32f), Vec2(0.11f, 0.42f),
                Vec2(0.10f, 0.66f), Vec2(0.26f, 0.84f), Vec2(0.68f, 0.88f), Vec2(0.90f, 0.78f),
                Vec2(0.89f, 0.60f), Vec2(0.76f, 0.56f), Vec2(0.72f, 0.71f), Vec2(0.45f, 0.75f)
            ),
            goldReward = 80,
            star2Score = 5800,
            star3Score = 9200
        ),
        // 3: Sun Altar — Diamond-rounded perimeter wrapping into inner shrine
        TempleLevelConfig(
            id = 3,
            totalMarbles = 50,
            colorCount = 5,
            baseSpeed = 0.098f,
            turretPos = Vec2(0.50f, 0.50f),
            controlPoints = listOf(
                Vec2(0.50f, 0.07f), Vec2(0.82f, 0.15f), Vec2(0.92f, 0.48f), Vec2(0.82f, 0.82f),
                Vec2(0.50f, 0.92f), Vec2(0.18f, 0.82f), Vec2(0.08f, 0.48f), Vec2(0.19f, 0.19f),
                Vec2(0.50f, 0.18f), Vec2(0.74f, 0.28f), Vec2(0.79f, 0.52f), Vec2(0.69f, 0.74f),
                Vec2(0.44f, 0.78f), Vec2(0.24f, 0.67f), Vec2(0.23f, 0.42f), Vec2(0.35f, 0.30f)
            ),
            goldReward = 95,
            star2Score = 7200,
            star3Score = 11500
        ),
        // 4: Ruby Vortex — Tight 2-turn swirl
        TempleLevelConfig(
            id = 4,
            totalMarbles = 56,
            colorCount = 5,
            baseSpeed = 0.104f,
            turretPos = Vec2(0.50f, 0.50f),
            controlPoints = spiralPoints(turns = 1.95f, startRadius = 0.44f, endRadius = 0.18f, startAngleDeg = 35f, count = 40),
            goldReward = 110,
            star2Score = 8400,
            star3Score = 13200
        ),
        // 5: Obsidian Labyrinth — Terraced carved temple corridors
        TempleLevelConfig(
            id = 5,
            totalMarbles = 62,
            colorCount = 5,
            baseSpeed = 0.108f,
            turretPos = Vec2(0.50f, 0.54f),
            controlPoints = listOf(
                Vec2(0.10f, 0.88f), Vec2(0.10f, 0.50f), Vec2(0.10f, 0.14f), Vec2(0.36f, 0.10f),
                Vec2(0.72f, 0.10f), Vec2(0.90f, 0.18f), Vec2(0.90f, 0.55f), Vec2(0.88f, 0.86f),
                Vec2(0.56f, 0.90f), Vec2(0.28f, 0.86f), Vec2(0.24f, 0.62f), Vec2(0.25f, 0.30f),
                Vec2(0.52f, 0.24f), Vec2(0.75f, 0.31f), Vec2(0.76f, 0.66f), Vec2(0.58f, 0.75f)
            ),
            goldReward = 125,
            star2Score = 9500,
            star3Score = 14800
        ),
        // 6: Sacred Lotus — Four-petal ceremonial flower track
        TempleLevelConfig(
            id = 6,
            totalMarbles = 68,
            colorCount = 5,
            baseSpeed = 0.112f,
            turretPos = Vec2(0.50f, 0.50f),
            controlPoints = (0..38).map { i ->
                val t = i.toFloat() / 38f
                val angle = -PI / 2.0 + t * 3.15 * PI
                val baseR = 0.41f - t * 0.19f
                val petal = 0.045f * sin(angle * 4.0).toFloat()
                val r = (baseR + petal).coerceIn(0.17f, 0.45f)
                Vec2(
                    (0.50f + r * cos(angle).toFloat()).coerceIn(0.06f, 0.94f),
                    (0.50f + r * sin(angle).toFloat()).coerceIn(0.06f, 0.94f)
                )
            },
            goldReward = 140,
            star2Score = 10800,
            star3Score = 16500
        ),
        // 7: Jaguar Fang — Wide double-coil high-speed arena
        TempleLevelConfig(
            id = 7,
            totalMarbles = 74,
            colorCount = 6,
            baseSpeed = 0.115f,
            turretPos = Vec2(0.50f, 0.48f),
            controlPoints = listOf(
                Vec2(0.92f, 0.14f), Vec2(0.62f, 0.08f), Vec2(0.24f, 0.11f), Vec2(0.08f, 0.28f),
                Vec2(0.12f, 0.56f), Vec2(0.26f, 0.84f), Vec2(0.58f, 0.91f), Vec2(0.88f, 0.82f),
                Vec2(0.91f, 0.52f), Vec2(0.79f, 0.25f), Vec2(0.50f, 0.20f), Vec2(0.24f, 0.29f),
                Vec2(0.22f, 0.58f), Vec2(0.39f, 0.77f), Vec2(0.68f, 0.73f), Vec2(0.75f, 0.52f),
                Vec2(0.66f, 0.35f)
            ),
            goldReward = 160,
            star2Score = 12200,
            star3Score = 18500
        ),
        // 8: Temple of Eternity — Grand master 6-color deep spiral
        TempleLevelConfig(
            id = 8,
            totalMarbles = 84,
            colorCount = 6,
            baseSpeed = 0.122f,
            turretPos = Vec2(0.50f, 0.50f),
            controlPoints = spiralPoints(turns = 2.15f, startRadius = 0.45f, endRadius = 0.175f, startAngleDeg = -90f, count = 44),
            goldReward = 200,
            star2Score = 14500,
            star3Score = 22000
        )
    )

    fun byId(id: Int): TempleLevelConfig = all.firstOrNull { it.id == id } ?: all.first()
}
