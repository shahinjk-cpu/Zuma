package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

enum class GamePhase {
    PLAYING,
    PAUSED,
    VICTORY,
    DEFEAT
}

data class ChainMarble(
    val id: Long,
    val color: GemColor,
    var s: Float,
    var insertPop: Float = 0f,
    var bonusPower: PowerUpType? = null
)

data class FiredMarble(
    val id: Long,
    val color: GemColor,
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val isBomb: Boolean = false
)

data class GemParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var color: Color,
    var radius: Float,
    var life: Float,
    var maxLife: Float
)

data class FloatingPopup(
    val x: Float,
    val y: Float,
    val text: String,
    val color: Color,
    var life: Float,
    val maxLife: Float = 0.95f
)

data class EngineCallbacks(
    val onShoot: () -> Unit = {},
    val onInsert: () -> Unit = {},
    val onMatch: (combo: Int, count: Int) -> Unit = { _, _ -> },
    val onPowerUp: (PowerUpType) -> Unit = {},
    val onGoldGain: (Int) -> Unit = {},
    val onVictory: (score: Int, stars: Int, gold: Int) -> Unit = { _, _, _ -> },
    val onDefeat: (score: Int) -> Unit = {},
    val onSendDuelAttack: () -> Unit = {}
)

/**
 * Deterministic 60fps Zuma arcade physics & match-3 chain engine.
 * Operates in normalized [0..1] x [0..1] arena space with clamped dt (<= 0.05s).
 */
class ZumaEngine(
    val level: TempleLevelConfig,
    seed: Int = Random.nextInt(1, Int.MAX_VALUE),
    val duelMode: Boolean = false,
    private val effectStyle: ExplosionEffect = ExplosionEffect.EMERALD_SPARK,
    private val callbacks: EngineCallbacks = EngineCallbacks()
) {
    val path: TemplePath = level.buildPath()
    val marbleRadius: Float = 0.0295f
    val marbleSpacing: Float = marbleRadius * 2.02f

    private val rng = Random(seed)
    private val activeColors: List<GemColor> = GemColor.entries.take(level.colorCount.coerceIn(3, 6))
    private var nextId: Long = 1L

    // Mutable simulation lists (mutated in-place inside fixed-step loop for zero frame jank)
    val chain: MutableList<ChainMarble> = ArrayList(level.totalMarbles + 16)
    val projectiles: MutableList<FiredMarble> = ArrayList(8)
    val particles: MutableList<GemParticle> = ArrayList(160)
    val popups: MutableList<FloatingPopup> = ArrayList(16)

    // Shooter state
    var turretAngle: Float = -1.57f
    var currentOrb: GemColor = activeColors.first()
    var nextOrb: GemColor = activeColors.last()
    var bombArmed: Boolean = false
    var recoilProgress: Float = 0f

    // Timers & active modifiers
    var slowTimer: Float = 0f
    var laserTimer: Float = 0f
    var reverseTimer: Float = 0f
    var opponentSurgeTimer: Float = 0f
    var hitstopTimer: Float = 0f
    var shakeIntensity: Float = 0f
    var elapsedSeconds: Float = 0f
    var duelTimeRemaining: Float = 90f

    // Gameplay metrics
    var phase: GamePhase = GamePhase.PLAYING
    var score: Int = 0
    var earnedGold: Int = 0
    var maxCombo: Int = 0
    var currentCombo: Int = 0
    var spawnedCount: Int = 0
    var totalMatched: Int = 0
    var frameCounter: Long = 0L

    private var pullBackGapIndex: Int = -1
    private var introRushRemaining: Float = 0.78f

    init {
        spawnInitialBatch()
        currentOrb = pickSmartOrbColor()
        nextOrb = pickSmartOrbColor()
    }

    val dangerPercent: Int
        get() {
            val lead = chain.lastOrNull()?.s ?: return 0
            return ((lead / path.totalLength) * 100f).toInt().coerceIn(0, 100)
        }

    val progressFraction: Float
        get() {
            val remaining = (level.totalMarbles - spawnedCount) + chain.size
            val cleared = (level.totalMarbles - remaining).coerceAtLeast(0)
            return (cleared.toFloat() / level.totalMarbles.coerceAtLeast(1)).coerceIn(0f, 1f)
        }

    private fun spawnInitialBatch() {
        val initialCount = min(14, level.totalMarbles)
        var lastColor: GemColor? = null
        var runLength = 0
        for (i in 0 until initialCount) {
            val color = pickSpawnColor(lastColor, runLength)
            if (color == lastColor) runLength++ else {
                lastColor = color
                runLength = 1
            }
            val s = i * marbleSpacing
            chain.add(ChainMarble(id = nextId++, color = color, s = s))
            spawnedCount++
        }
    }

    private fun pickSpawnColor(prevColor: GemColor?, runLength: Int): GemColor {
        if (prevColor != null && runLength == 1 && rng.nextFloat() < 0.36f) {
            return prevColor
        }
        val candidates = if (prevColor != null && runLength >= 2) {
            activeColors.filter { it != prevColor }
        } else {
            activeColors
        }
        return candidates[rng.nextInt(candidates.size)]
    }

    private fun pickSmartOrbColor(): GemColor {
        val present = chain.map { it.color }.distinct()
        val pool = if (present.isNotEmpty()) present else activeColors
        return pool[rng.nextInt(pool.size)]
    }

    fun aimAt(normX: Float, normY: Float) {
        val dx = normX - level.turretPos.x
        val dy = normY - level.turretPos.y
        if (dx * dx + dy * dy > 0.0001f) {
            turretAngle = atan2(dy, dx)
        }
    }

    fun swapOrbs() {
        if (phase != GamePhase.PLAYING) return
        val tmp = currentOrb
        currentOrb = nextOrb
        nextOrb = tmp
    }

    fun fireShot(): Boolean {
        if (phase != GamePhase.PLAYING) return false
        if (projectiles.size >= 3) return false
        val speed = 1.92f
        val muzzleDist = 0.048f
        val startX = level.turretPos.x + cos(turretAngle) * muzzleDist
        val startY = level.turretPos.y + sin(turretAngle) * muzzleDist
        val isBomb = bombArmed
        bombArmed = false

        projectiles.add(
            FiredMarble(
                id = nextId++,
                color = currentOrb,
                x = startX,
                y = startY,
                vx = cos(turretAngle) * speed,
                vy = sin(turretAngle) * speed,
                isBomb = isBomb
            )
        )
        recoilProgress = 1f
        if (!isBomb) {
            currentOrb = nextOrb
            nextOrb = pickSmartOrbColor()
        }
        callbacks.onShoot()
        return true
    }

    fun activatePowerUp(type: PowerUpType) {
        if (phase != GamePhase.PLAYING) return
        when (type) {
            PowerUpType.BOMB -> bombArmed = true
            PowerUpType.SLOW -> slowTimer = max(slowTimer, 7.0f)
            PowerUpType.LASER -> laserTimer = max(laserTimer, 12.0f)
            PowerUpType.REVERSE -> reverseTimer = max(reverseTimer, 3.0f)
        }
        callbacks.onPowerUp(type)
    }

    fun applyOpponentAttack() {
        if (phase != GamePhase.PLAYING) return
        opponentSurgeTimer = max(opponentSurgeTimer, 2.6f)
        shakeIntensity = max(shakeIntensity, 0.014f)
    }

    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (phase != GamePhase.PLAYING || dt <= 0f) return

        frameCounter++
        elapsedSeconds += dt

        if (duelMode) {
            duelTimeRemaining = (duelTimeRemaining - dt).coerceAtLeast(0f)
            if (duelTimeRemaining <= 0f) {
                phase = GamePhase.VICTORY
                val stars = calculateStars()
                callbacks.onVictory(score, stars, earnedGold)
                return
            }
        }

        // Decay visual timers even during hitstop
        updateParticles(dt)
        updatePopups(dt)
        recoilProgress = (recoilProgress - dt * 6.5f).coerceAtLeast(0f)
        shakeIntensity = (shakeIntensity - dt * 0.06f).coerceAtLeast(0f)

        if (hitstopTimer > 0f) {
            hitstopTimer = (hitstopTimer - dt).coerceAtLeast(0f)
            return
        }

        // Decay active power-ups
        if (slowTimer > 0f) slowTimer = (slowTimer - dt).coerceAtLeast(0f)
        if (laserTimer > 0f) laserTimer = (laserTimer - dt).coerceAtLeast(0f)
        if (reverseTimer > 0f) reverseTimer = (reverseTimer - dt).coerceAtLeast(0f)
        if (opponentSurgeTimer > 0f) opponentSurgeTimer = (opponentSurgeTimer - dt).coerceAtLeast(0f)
        if (introRushRemaining > 0f) introRushRemaining = (introRushRemaining - dt).coerceAtLeast(0f)

        for (m in chain) {
            if (m.insertPop > 0f) m.insertPop = (m.insertPop - dt * 5f).coerceAtLeast(0f)
        }

        advanceChain(dt)
        updateProjectiles(dt)
        checkEndConditions()
    }

    private fun advanceChain(dt: Float) {
        // Spawn new marbles at entry portal s = 0 when there is room
        val maxToSpawn = if (duelMode) Int.MAX_VALUE else level.totalMarbles
        if (spawnedCount < maxToSpawn) {
            val tailS = chain.firstOrNull()?.s ?: marbleSpacing * 2f
            if (tailS >= marbleSpacing - 0.001f) {
                val prevColor = chain.firstOrNull()?.color
                val runLen = if (chain.size >= 2 && chain[0].color == chain[1].color) 2 else 1
                val newColor = pickSpawnColor(prevColor, runLen)
                val bonus = if (spawnedCount > 12 && rng.nextFloat() < 0.055f) {
                    PowerUpType.entries[rng.nextInt(PowerUpType.entries.size)]
                } else null
                chain.add(
                    0,
                    ChainMarble(
                        id = nextId++,
                        color = newColor,
                        s = (tailS - marbleSpacing).coerceAtLeast(0f),
                        bonusPower = bonus
                    )
                )
                spawnedCount++
                if (pullBackGapIndex >= 0) pullBackGapIndex++
            }
        }

        if (chain.isEmpty()) return

        var speed = level.baseSpeed
        if (introRushRemaining > 0f) speed *= 3.0f
        if (slowTimer > 0f) speed *= 0.25f
        if (opponentSurgeTimer > 0f) speed *= 1.85f
        if (duelMode) {
            // Smooth difficulty ramp during 90s duel
            speed *= (1f + (elapsedSeconds / 90f) * 0.45f)
        }

        if (reverseTimer > 0f) {
            val backDelta = level.baseSpeed * 2.1f * dt
            for (m in chain) {
                m.s = (m.s - backDelta).coerceAtLeast(0f)
            }
            enforceMinimumSpacingFromFront()
            return
        }

        // Push tail forward; contiguous marbles push each other forward cleanly
        val tail = chain[0]
        tail.s += speed * dt

        for (i in 1 until chain.size) {
            val prev = chain[i - 1]
            val curr = chain[i]
            val minS = prev.s + marbleSpacing
            if (curr.s < minS) {
                curr.s = minS
            }
        }

        // Handle magnetic pullback across gaps when bordering colors match
        resolveMagneticPullback(dt)
    }

    private fun enforceMinimumSpacingFromFront() {
        for (i in chain.size - 2 downTo 0) {
            val ahead = chain[i + 1]
            val curr = chain[i]
            if (ahead.s - curr.s < marbleSpacing) {
                curr.s = (ahead.s - marbleSpacing).coerceAtLeast(0f)
            }
        }
    }

    private fun resolveMagneticPullback(dt: Float) {
        if (chain.size < 2) return
        val pullSpeed = 0.56f
        for (i in 0 until chain.size - 1) {
            val back = chain[i]
            val front = chain[i + 1]
            val gap = front.s - back.s
            if (gap > marbleSpacing + 0.002f && back.color == front.color) {
                // Pull the front segment backward toward the matching back segment
                val pullStep = min(gap - marbleSpacing, pullSpeed * dt)
                var j = i + 1
                while (j < chain.size) {
                    val prevSeg = if (j > i + 1) chain[j - 1] else null
                    if (prevSeg != null && chain[j].s - prevSeg.s > marbleSpacing + 0.005f) break
                    chain[j].s -= pullStep
                    j++
                }
                if (front.s - back.s <= marbleSpacing + 0.003f) {
                    front.s = back.s + marbleSpacing
                    currentCombo++
                    evaluateMatchAt(i, isChainReaction = true)
                    break
                }
            }
        }
    }

    private fun updateProjectiles(dt: Float) {
        val hitDist = marbleRadius * 1.92f
        val iter = projectiles.iterator()
        while (iter.hasNext()) {
            val proj = iter.next()
            // Sub-step twice for tunnel-proof collision at high speed
            var collided = false
            for (sub in 0 until 2) {
                proj.x += proj.vx * (dt * 0.5f)
                proj.y += proj.vy * (dt * 0.5f)

                if (proj.x < -0.08f || proj.x > 1.08f || proj.y < -0.08f || proj.y > 1.08f) {
                    iter.remove()
                    collided = true
                    break
                }

                var bestIdx = -1
                var bestDist = Float.MAX_VALUE
                for (i in chain.indices) {
                    val pos = path.sampleAt(chain[i].s)
                    val d = hypot(proj.x - pos.x, proj.y - pos.y)
                    if (d < hitDist && d < bestDist) {
                        bestDist = d
                        bestIdx = i
                    }
                }

                if (bestIdx >= 0) {
                    iter.remove()
                    collided = true
                    if (proj.isBomb) {
                        detonateBombAt(proj.x, proj.y)
                    } else {
                        insertProjectileIntoChain(proj, bestIdx)
                    }
                    break
                }
            }
            if (collided) continue
        }
    }

    private fun detonateBombAt(bx: Float, by: Float) {
        val blastRadius = 0.165f
        val toRemove = ArrayList<Int>()
        for (i in chain.indices) {
            val pos = path.sampleAt(chain[i].s)
            if (hypot(pos.x - bx, pos.y - by) <= blastRadius) {
                toRemove.add(i)
            }
        }
        var removedCount = 0
        for (idx in toRemove.asReversed()) {
            val m = chain.removeAt(idx)
            val pos = path.sampleAt(m.s)
            spawnBurst(pos.x, pos.y, m.color.base, count = 14)
            removedCount++
        }
        spawnBurst(bx, by, Color(0xFFFF7A00), count = 24)
        val pts = max(150, removedCount * 90)
        score += pts
        val gold = max(2, removedCount)
        earnedGold += gold
        callbacks.onGoldGain(gold)
        popups.add(FloatingPopup(bx, by, "+$pts", Color(0xFFFFDA6B), 0.95f))
        hitstopTimer = 0.055f
        shakeIntensity = 0.022f
        callbacks.onMatch(3, removedCount)
        refreshOrbColorsIfNeeded()
    }

    private fun insertProjectileIntoChain(proj: FiredMarble, hitIndex: Int) {
        val hitMarble = chain[hitIndex]
        val sample = path.sampleAt(hitMarble.s)
        val relX = proj.x - sample.x
        val relY = proj.y - sample.y
        val dot = relX * sample.tx + relY * sample.ty

        val insertIndex = if (dot >= 0f) hitIndex + 1 else hitIndex
        val insertS = if (dot >= 0f) {
            hitMarble.s + marbleSpacing
        } else {
            max(0f, hitMarble.s)
        }

        val inserted = ChainMarble(
            id = proj.id,
            color = proj.color,
            s = insertS,
            insertPop = 1f
        )
        chain.add(insertIndex, inserted)

        // Smoothly push marbles ahead of insertIndex forward to prevent overlaps
        for (i in insertIndex + 1 until chain.size) {
            val prev = chain[i - 1]
            if (chain[i].s < prev.s + marbleSpacing) {
                chain[i].s = prev.s + marbleSpacing
            }
        }
        callbacks.onInsert()
        currentCombo = 1
        evaluateMatchAt(insertIndex, isChainReaction = false)
        refreshOrbColorsIfNeeded()
    }

    internal fun evaluateMatchAt(index: Int, isChainReaction: Boolean): Int {
        if (index !in chain.indices) return 0
        val targetColor = chain[index].color
        var left = index
        while (left > 0 && chain[left - 1].color == targetColor &&
            (chain[left].s - chain[left - 1].s) <= marbleSpacing * 1.35f
        ) {
            left--
        }
        var right = index
        while (right < chain.size - 1 && chain[right + 1].color == targetColor &&
            (chain[right + 1].s - chain[right].s) <= marbleSpacing * 1.35f
        ) {
            right++
        }

        val runCount = right - left + 1
        if (runCount < 3) return 0

        val centerSample = path.sampleAt(chain[(left + right) / 2].s)
        var collectedPowerUp: PowerUpType? = null
        for (i in right downTo left) {
            val removed = chain.removeAt(i)
            val pos = path.sampleAt(removed.s)
            spawnBurst(pos.x, pos.y, removed.color.base, count = 11)
            if (removed.bonusPower != null) {
                collectedPowerUp = removed.bonusPower
            }
        }

        val comboMult = currentCombo.coerceAtLeast(1)
        if (comboMult > maxCombo) maxCombo = comboMult
        totalMatched += runCount

        val points = runCount * 60 * comboMult + if (isChainReaction) 120 * comboMult else 0
        score += points

        val goldDrop = (runCount - 2) * comboMult
        if (goldDrop > 0) {
            earnedGold += goldDrop
            callbacks.onGoldGain(goldDrop)
        }

        val label = if (comboMult > 1) "+$points x$comboMult!" else "+$points"
        popups.add(
            FloatingPopup(
                x = centerSample.x,
                y = centerSample.y,
                text = label,
                color = if (comboMult >= 2) Color(0xFFFFDA6B) else targetColor.highlight,
                life = 0.95f
            )
        )

        hitstopTimer = if (comboMult >= 2 || runCount >= 4) 0.048f else 0.025f
        shakeIntensity = min(0.024f, 0.006f + comboMult * 0.0045f)
        callbacks.onMatch(comboMult, runCount)

        if (duelMode && (comboMult >= 2 || runCount >= 5)) {
            callbacks.onSendDuelAttack()
        }

        if (collectedPowerUp != null) {
            activatePowerUp(collectedPowerUp)
        }

        // Check if neighboring ends across the gap match so magnetic pullback triggers next frame
        if (left > 0 && left < chain.size && chain[left - 1].color == chain[left].color) {
            pullBackGapIndex = left - 1
        } else {
            pullBackGapIndex = -1
        }
        return runCount
    }

    private fun refreshOrbColorsIfNeeded() {
        if (chain.isEmpty()) return
        val present = chain.map { it.color }.toSet()
        if (currentOrb !in present) currentOrb = pickSmartOrbColor()
        if (nextOrb !in present) nextOrb = pickSmartOrbColor()
    }

    private fun checkEndConditions() {
        val lead = chain.lastOrNull()
        if (lead != null && lead.s >= path.totalLength - marbleRadius * 0.35f) {
            phase = GamePhase.DEFEAT
            callbacks.onDefeat(score)
            return
        }

        if (!duelMode && spawnedCount >= level.totalMarbles && chain.isEmpty()) {
            phase = GamePhase.VICTORY
            val stars = calculateStars()
            val totalGold = earnedGold + level.goldReward + (stars * 15)
            earnedGold = totalGold
            callbacks.onVictory(score, stars, totalGold)
        }
    }

    fun calculateStars(): Int = when {
        score >= level.star3Score -> 3
        score >= level.star2Score -> 2
        else -> 1
    }

    private fun spawnBurst(x: Float, y: Float, gemBase: Color, count: Int) {
        val accent = when (effectStyle) {
            ExplosionEffect.EMERALD_SPARK -> Color(0xFF18C77C)
            ExplosionEffect.GOLDEN_LIGHTNING -> Color(0xFFFFDA6B)
            ExplosionEffect.SOLAR_FLARE -> Color(0xFFFF6B35)
            ExplosionEffect.COSMIC_DUST -> Color(0xFF00D2D3)
        }
        val toAdd = min(count, (160 - particles.size).coerceAtLeast(0))
        for (i in 0 until toAdd) {
            val angle = rng.nextFloat() * (2f * Math.PI.toFloat())
            val speed = 0.14f + rng.nextFloat() * 0.42f
            val color = if (i % 3 == 0) accent else gemBase
            val maxLife = 0.32f + rng.nextFloat() * 0.38f
            particles.add(
                GemParticle(
                    x = x,
                    y = y,
                    vx = cos(angle) * speed,
                    vy = sin(angle) * speed,
                    color = color,
                    radius = 0.005f + rng.nextFloat() * 0.010f,
                    life = maxLife,
                    maxLife = maxLife
                )
            )
        }
    }

    private fun updateParticles(dt: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.life -= dt
            if (p.life <= 0f) {
                particles.removeAt(i)
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.vx *= 0.94f
                p.vy *= 0.94f
            }
            i--
        }
    }

    private fun updatePopups(dt: Float) {
        var i = popups.size - 1
        while (i >= 0) {
            val pop = popups[i]
            pop.life -= dt
            if (pop.life <= 0f) {
                popups.removeAt(i)
            }
            i--
        }
    }

    /** Computes laser sightline end point (either first hit marble or arena boundary). */
    fun computeAimRayEnd(): Vec2 {
        val ox = level.turretPos.x
        val oy = level.turretPos.y
        val dx = cos(turretAngle)
        val dy = sin(turretAngle)
        val maxT = if (laserTimer > 0f) 0.95f else 0.34f
        var bestT = maxT

        val hitR = marbleRadius * 1.75f
        for (m in chain) {
            val pos = path.sampleAt(m.s)
            val fx = pos.x - ox
            val fy = pos.y - oy
            val proj = fx * dx + fy * dy
            if (proj <= 0.04f || proj >= bestT) continue
            val perpSq = (fx * fx + fy * fy) - proj * proj
            if (perpSq <= hitR * hitR) {
                bestT = proj - hitR * 0.35f
            }
        }
        return Vec2(ox + dx * bestT, oy + dy * bestT)
    }
}
