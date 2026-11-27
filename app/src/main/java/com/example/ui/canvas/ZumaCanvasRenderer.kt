package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import com.example.game.ExplosionEffect
import com.example.game.GemColor
import com.example.game.MarbleSkin
import com.example.game.PowerUpType
import com.example.game.TemplePath
import com.example.game.TurretSkin
import com.example.game.ZumaEngine
import com.example.ui.theme.BrightTurquoise
import com.example.ui.theme.JungleDeep
import com.example.ui.theme.JungleNight
import com.example.ui.theme.MysticAmethyst
import com.example.ui.theme.RadiantRuby
import com.example.ui.theme.TempleGold
import com.example.ui.theme.TempleGoldBright
import com.example.ui.theme.TempleGoldDark
import com.example.ui.theme.TempleMossBorder
import com.example.ui.theme.TempleStone
import com.example.ui.theme.VividEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

fun DrawScope.drawZumaArena(
    engine: ZumaEngine,
    turretSkin: TurretSkin,
    marbleSkin: MarbleSkin,
    effectStyle: ExplosionEffect,
    timeSec: Float
) {
    val arenaSize = min(size.width, size.height)
    val ox = (size.width - arenaSize) * 0.5f
    val oy = (size.height - arenaSize) * 0.5f

    // Decaying camera shake offset
    val shakePx = engine.shakeIntensity * arenaSize
    val shakeX = if (shakePx > 0.2f) sin(timeSec * 67f) * shakePx else 0f
    val shakeY = if (shakePx > 0.2f) cos(timeSec * 53f) * shakePx else 0f
    val baseX = ox + shakeX
    val baseY = oy + shakeY

    fun toPx(nx: Float, ny: Float) = Offset(baseX + nx * arenaSize, baseY + ny * arenaSize)

    // 1. Lush carved jungle temple stone backdrop
    drawRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF17352D), JungleDeep, JungleNight),
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            radius = maxOf(size.width, size.height) * 0.78f
        )
    )

    // Subtle sacred Mayan concentric circles etched in stone
    val arenaCenter = toPx(0.5f, 0.5f)
    for (ring in 1..4) {
        drawCircle(
            color = TempleMossBorder.copy(alpha = 0.22f),
            radius = arenaSize * (0.12f * ring),
            center = arenaCenter,
            style = Stroke(width = 1.5f)
        )
    }

    // Warm flickering corner brazier glows
    val flicker = 0.85f + 0.15f * sin(timeSec * 5.2f)
    val corners = listOf(
        Offset(baseX + arenaSize * 0.06f, baseY + arenaSize * 0.06f),
        Offset(baseX + arenaSize * 0.94f, baseY + arenaSize * 0.06f),
        Offset(baseX + arenaSize * 0.06f, baseY + arenaSize * 0.94f),
        Offset(baseX + arenaSize * 0.94f, baseY + arenaSize * 0.94f)
    )
    for (c in corners) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(TempleGold.copy(alpha = 0.18f * flicker), Color.Transparent),
                center = c,
                radius = arenaSize * 0.16f
            ),
            radius = arenaSize * 0.16f,
            center = c
        )
    }

    // 2. Recessed carved temple stone groove for the spline path
    drawTempleTrack(engine.path, baseX, baseY, arenaSize, engine.marbleRadius * arenaSize)

    // 3. Entry portal & Golden Skull Danger Pit
    val startSample = engine.path.samples.first()
    val startPx = toPx(startSample.x, startSample.y)
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(VividEmerald.copy(alpha = 0.55f), JungleNight),
            center = startPx,
            radius = engine.marbleRadius * arenaSize * 1.65f
        ),
        radius = engine.marbleRadius * arenaSize * 1.65f,
        center = startPx
    )
    drawCircle(
        color = TempleGold.copy(alpha = 0.65f),
        radius = engine.marbleRadius * arenaSize * 1.55f,
        center = startPx,
        style = Stroke(width = 3f)
    )

    val endSample = engine.path.samples.last()
    val endPx = toPx(endSample.x, endSample.y)
    drawGoldenSkullPit(endPx, engine.marbleRadius * arenaSize * 1.85f, engine.dangerPercent, timeSec)

    // 4. Aiming Sightline / Golden Laser
    val turretPx = toPx(engine.level.turretPos.x, engine.level.turretPos.y)
    val aimEnd = engine.computeAimRayEnd()
    val aimEndPx = toPx(aimEnd.x, aimEnd.y)
    val isLaser = engine.laserTimer > 0f
    drawLine(
        color = if (isLaser) TempleGoldBright.copy(alpha = 0.85f) else engine.currentOrb.highlight.copy(alpha = 0.42f),
        start = turretPx,
        end = aimEndPx,
        strokeWidth = if (isLaser) 5f else 3f,
        cap = StrokeCap.Round,
        pathEffect = if (isLaser) null else PathEffect.dashPathEffect(floatArrayOf(12f, 12f), -timeSec * 45f)
    )
    if (isLaser) {
        drawCircle(
            color = TempleGoldBright.copy(alpha = 0.7f),
            radius = engine.marbleRadius * arenaSize * 0.75f,
            center = aimEndPx,
            style = Stroke(width = 2.5f)
        )
    }

    // 5. Chain Marbles (with specular highlights, skin details, and power-up badges)
    val marblePxRadius = engine.marbleRadius * arenaSize
    for (marble in engine.chain) {
        val sample = engine.path.sampleAt(marble.s)
        val center = toPx(sample.x, sample.y)
        val popScale = 1f + marble.insertPop * 0.22f
        drawGemMarble(
            center = center,
            radius = marblePxRadius * popScale,
            gem = marble.color,
            skin = marbleSkin,
            isBomb = false,
            bonusPower = marble.bonusPower,
            timeSec = timeSec
        )
    }

    // 6. Active Fired Projectiles
    for (proj in engine.projectiles) {
        val center = toPx(proj.x, proj.y)
        drawGemMarble(
            center = center,
            radius = marblePxRadius * (if (proj.isBomb) 1.15f else 1.0f),
            gem = proj.color,
            skin = marbleSkin,
            isBomb = proj.isBomb,
            bonusPower = null,
            timeSec = timeSec
        )
    }

    // 7. Central Rotating Temple Totem Turret
    drawTotemTurret(
        center = turretPx,
        radius = marblePxRadius * 2.55f,
        angleRad = engine.turretAngle,
        skin = turretSkin,
        currentOrb = engine.currentOrb,
        nextOrb = engine.nextOrb,
        bombArmed = engine.bombArmed,
        recoil = engine.recoilProgress,
        marbleSkin = marbleSkin,
        timeSec = timeSec
    )

    // 8. Pooled Explosion Particles
    for (p in engine.particles) {
        val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
        val pos = toPx(p.x, p.y)
        val r = p.radius * arenaSize * (0.4f + 0.6f * alpha)
        when (effectStyle) {
            ExplosionEffect.GOLDEN_LIGHTNING -> {
                drawLine(
                    color = p.color.copy(alpha = alpha),
                    start = Offset(pos.x - r * 1.4f, pos.y - r * 0.6f),
                    end = Offset(pos.x + r * 1.4f, pos.y + r * 0.6f),
                    strokeWidth = (r * 0.65f).coerceAtLeast(2f),
                    cap = StrokeCap.Round
                )
            }
            ExplosionEffect.SOLAR_FLARE -> {
                drawCircle(color = p.color.copy(alpha = alpha * 0.45f), radius = r * 1.7f, center = pos)
                drawCircle(color = Color.White.copy(alpha = alpha * 0.85f), radius = r * 0.7f, center = pos)
            }
            else -> {
                drawCircle(color = p.color.copy(alpha = alpha), radius = r, center = pos)
                drawCircle(color = Color.White.copy(alpha = alpha * 0.6f), radius = r * 0.42f, center = pos)
            }
        }
    }

    // 9. Atmospheric status auras (Freeze / Reverse / Opponent Surge)
    if (engine.slowTimer > 0f) {
        drawRect(
            color = BrightTurquoise.copy(alpha = 0.14f),
            style = Stroke(width = 18f)
        )
    }
    if (engine.reverseTimer > 0f) {
        drawRect(
            color = TempleGoldBright.copy(alpha = 0.18f),
            style = Stroke(width = 18f)
        )
    }
    if (engine.opponentSurgeTimer > 0f) {
        drawRect(
            color = RadiantRuby.copy(alpha = 0.28f),
            style = Stroke(width = 24f)
        )
    }
}

private fun DrawScope.drawTempleTrack(
    templePath: TemplePath,
    baseX: Float,
    baseY: Float,
    arenaSize: Float,
    marblePxRadius: Float
) {
    val path = Path()
    val samples = templePath.samples
    if (samples.isEmpty()) return
    path.moveTo(baseX + samples[0].x * arenaSize, baseY + samples[0].y * arenaSize)
    for (i in 2 until samples.size step 2) {
        path.lineTo(baseX + samples[i].x * arenaSize, baseY + samples[i].y * arenaSize)
    }
    val last = samples.last()
    path.lineTo(baseX + last.x * arenaSize, baseY + last.y * arenaSize)

    // Outer carved gold-stone rim
    drawPath(
        path = path,
        color = Color(0xFF284F42),
        style = Stroke(width = marblePxRadius * 2.45f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Inner recessed dark stone channel
    drawPath(
        path = path,
        color = Color(0xFF091512),
        style = Stroke(width = marblePxRadius * 1.98f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    // Subtle inlaid golden center guide thread
    drawPath(
        path = path,
        color = TempleGold.copy(alpha = 0.22f),
        style = Stroke(
            width = 3f,
            cap = StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 16f), 0f)
        )
    )
}

private fun DrawScope.drawGoldenSkullPit(
    center: Offset,
    radius: Float,
    dangerPercent: Int,
    timeSec: Float
) {
    val dangerPulse = if (dangerPercent >= 65) {
        0.55f + 0.45f * sin(timeSec * 10f)
    } else 0f

    if (dangerPulse > 0f) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(RadiantRuby.copy(alpha = 0.55f * dangerPulse), Color.Transparent),
                center = center,
                radius = radius * 1.9f
            ),
            radius = radius * 1.9f,
            center = center
        )
    }

    // Pit shadow
    drawCircle(color = Color(0xFF040A08), radius = radius, center = center)
    // Carved golden ring
    drawCircle(
        brush = Brush.linearGradient(listOf(TempleGoldBright, TempleGoldDark)),
        radius = radius,
        center = center,
        style = Stroke(width = radius * 0.18f)
    )

    // Stylized Mayan Skull mask
    val skullColor = if (dangerPercent >= 65) TempleGoldBright else TempleGold
    drawCircle(color = skullColor.copy(alpha = 0.9f), radius = radius * 0.52f, center = Offset(center.x, center.y - radius * 0.08f))
    // Glowing eyes
    val eyeColor = if (dangerPercent >= 65) RadiantRuby else JungleNight
    drawCircle(color = eyeColor, radius = radius * 0.14f, center = Offset(center.x - radius * 0.2f, center.y - radius * 0.12f))
    drawCircle(color = eyeColor, radius = radius * 0.14f, center = Offset(center.x + radius * 0.2f, center.y - radius * 0.12f))
    // Jaw / opening
    val jawOpen = (dangerPercent / 100f).coerceIn(0.15f, 1f)
    drawCircle(
        color = JungleNight,
        radius = radius * 0.22f * jawOpen,
        center = Offset(center.x, center.y + radius * 0.24f)
    )
}

fun DrawScope.drawGemMarble(
    center: Offset,
    radius: Float,
    gem: GemColor,
    skin: MarbleSkin,
    isBomb: Boolean,
    bonusPower: PowerUpType?,
    timeSec: Float
) {
    // Contact shadow
    drawCircle(
        color = Color.Black.copy(alpha = 0.42f),
        radius = radius * 1.05f,
        center = Offset(center.x + radius * 0.14f, center.y + radius * 0.20f)
    )

    if (isBomb) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFFFFF0A6), Color(0xFFFF6A00), Color(0xFF2B0A0A)),
                center = Offset(center.x - radius * 0.25f, center.y - radius * 0.25f),
                radius = radius * 1.25f
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = TempleGoldBright,
            radius = radius * 0.92f,
            center = center,
            style = Stroke(width = radius * 0.18f)
        )
        return
    }

    // 3D Spherical Gemstone Gradient
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(gem.highlight, gem.base, gem.shadow),
            center = Offset(center.x - radius * 0.30f, center.y - radius * 0.30f),
            radius = radius * 1.32f
        ),
        radius = radius,
        center = center
    )

    // Skin ornamental overlays
    when (skin) {
        MarbleSkin.CLASSIC -> {
            // Faceted inner ring
            drawCircle(
                color = gem.highlight.copy(alpha = 0.32f),
                radius = radius * 0.56f,
                center = center,
                style = Stroke(width = radius * 0.10f)
            )
        }
        MarbleSkin.MAYA_RUNES -> {
            // Engraved golden Maya glyph inside the gem
            drawCircle(
                color = TempleGoldBright.copy(alpha = 0.65f),
                radius = radius * 0.62f,
                center = center,
                style = Stroke(width = radius * 0.11f)
            )
        }
        MarbleSkin.ROYAL_RELICS -> {
            // Royal gold bezel trim
            drawCircle(
                color = TempleGoldBright,
                radius = radius * 0.93f,
                center = center,
                style = Stroke(width = radius * 0.16f)
            )
        }
    }

    // Distinct colorblind-friendly internal geometric emblem per color
    val glyphColor = Color.White.copy(alpha = 0.55f)
    val r = radius * 0.34f
    when (gem.symbolIndex) {
        0 -> { // Diamond (Ruby)
            val p = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r, center.y)
                lineTo(center.x, center.y + r)
                lineTo(center.x - r, center.y)
                close()
            }
            drawPath(p, glyphColor, style = Stroke(width = radius * 0.11f))
        }
        1 -> { // Double arc (Sapphire)
            drawCircle(glyphColor, radius = r * 0.8f, center = center, style = Stroke(width = radius * 0.11f))
        }
        2 -> { // Triangle leaf (Emerald)
            val p = Path().apply {
                moveTo(center.x, center.y - r)
                lineTo(center.x + r * 0.9f, center.y + r * 0.75f)
                lineTo(center.x - r * 0.9f, center.y + r * 0.75f)
                close()
            }
            drawPath(p, glyphColor, style = Stroke(width = radius * 0.11f))
        }
        3 -> { // Cross sun (Amber)
            drawLine(glyphColor, Offset(center.x - r, center.y), Offset(center.x + r, center.y), strokeWidth = radius * 0.11f)
            drawLine(glyphColor, Offset(center.x, center.y - r), Offset(center.x, center.y + r), strokeWidth = radius * 0.11f)
        }
        4 -> { // Square star (Amethyst)
            drawLine(glyphColor, Offset(center.x - r * 0.75f, center.y - r * 0.75f), Offset(center.x + r * 0.75f, center.y + r * 0.75f), strokeWidth = radius * 0.11f)
            drawLine(glyphColor, Offset(center.x + r * 0.75f, center.y - r * 0.75f), Offset(center.x - r * 0.75f, center.y + r * 0.75f), strokeWidth = radius * 0.11f)
        }
        else -> { // Center dot ring (Turquoise)
            drawCircle(glyphColor, radius = r * 0.48f, center = center)
        }
    }

    // Glossy top-left specular gleam
    drawCircle(
        color = Color.White.copy(alpha = 0.72f),
        radius = radius * 0.24f,
        center = Offset(center.x - radius * 0.34f, center.y - radius * 0.34f)
    )

    // Bonus Power-Up glowing pulse halo on special marbles
    if (bonusPower != null) {
        val pulse = 0.7f + 0.3f * sin(timeSec * 8f)
        val haloColor = when (bonusPower) {
            PowerUpType.BOMB -> RadiantRuby
            PowerUpType.SLOW -> BrightTurquoise
            PowerUpType.LASER -> TempleGoldBright
            PowerUpType.REVERSE -> VividEmerald
        }
        drawCircle(
            color = haloColor.copy(alpha = 0.85f * pulse),
            radius = radius * 1.15f,
            center = center,
            style = Stroke(width = radius * 0.18f)
        )
    }
}

fun DrawScope.drawTotemTurret(
    center: Offset,
    radius: Float,
    angleRad: Float,
    skin: TurretSkin,
    currentOrb: GemColor,
    nextOrb: GemColor,
    bombArmed: Boolean,
    recoil: Float,
    marbleSkin: MarbleSkin,
    timeSec: Float
) {
    val (bodyLight, bodyDark, trimColor, eyeColor) = when (skin) {
        TurretSkin.JADE_FROG -> QuadColor(Color(0xFF28B879), Color(0xFF0E4D32), TempleGold, TempleGoldBright)
        TurretSkin.GOLDEN_JAGUAR -> QuadColor(TempleGoldBright, Color(0xFF8C5808), Color(0xFFFFF2B2), RadiantRuby)
        TurretSkin.OBSIDIAN_DRAGON -> QuadColor(Color(0xFF3E3B4F), Color(0xFF13111C), MysticAmethyst, Color(0xFFFF6B35))
        TurretSkin.CRYSTAL_SUN -> QuadColor(Color(0xFF54F2F2), Color(0xFF0E5E6F), TempleGoldBright, Color.White)
    }

    // Carved stone pedestal underneath
    drawCircle(
        color = Color.Black.copy(alpha = 0.45f),
        radius = radius * 1.12f,
        center = Offset(center.x + 4f, center.y + 6f)
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(TempleStone, JungleNight),
            center = center,
            radius = radius * 1.08f
        ),
        radius = radius * 1.08f,
        center = center
    )
    drawCircle(
        color = trimColor.copy(alpha = 0.8f),
        radius = radius * 1.04f,
        center = center,
        style = Stroke(width = radius * 0.08f)
    )

    val angleDeg = (angleRad * 180.0 / PI).toFloat()
    val kick = recoil * radius * 0.16f

    rotate(degrees = angleDeg, pivot = center) {
        val bodyCenter = Offset(center.x - kick, center.y)

        // Totem crest/wings
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(bodyLight, bodyDark),
                center = Offset(bodyCenter.x - radius * 0.2f, bodyCenter.y - radius * 0.2f),
                radius = radius * 0.95f
            ),
            radius = radius * 0.82f,
            center = bodyCenter
        )

        // Ornate carved rim
        drawCircle(
            color = trimColor,
            radius = radius * 0.82f,
            center = bodyCenter,
            style = Stroke(width = radius * 0.10f)
        )

        // Forward aiming snout / jaws pointing along +X
        val snoutPath = Path().apply {
            moveTo(bodyCenter.x + radius * 0.35f, bodyCenter.y - radius * 0.52f)
            lineTo(bodyCenter.x + radius * 0.95f, bodyCenter.y - radius * 0.30f)
            lineTo(bodyCenter.x + radius * 0.95f, bodyCenter.y + radius * 0.30f)
            lineTo(bodyCenter.x + radius * 0.35f, bodyCenter.y + radius * 0.52f)
            close()
        }
        drawPath(snoutPath, bodyDark)
        drawPath(snoutPath, trimColor, style = Stroke(width = radius * 0.07f))

        // Glowing totem eyes
        drawCircle(color = eyeColor, radius = radius * 0.15f, center = Offset(bodyCenter.x + radius * 0.22f, bodyCenter.y - radius * 0.38f))
        drawCircle(color = eyeColor, radius = radius * 0.15f, center = Offset(bodyCenter.x + radius * 0.22f, bodyCenter.y + radius * 0.38f))
        drawCircle(color = JungleNight, radius = radius * 0.06f, center = Offset(bodyCenter.x + radius * 0.26f, bodyCenter.y - radius * 0.38f))
        drawCircle(color = JungleNight, radius = radius * 0.06f, center = Offset(bodyCenter.x + radius * 0.26f, bodyCenter.y + radius * 0.38f))

        // Loaded orb held inside mouth
        drawGemMarble(
            center = Offset(bodyCenter.x + radius * 0.76f, bodyCenter.y),
            radius = radius * 0.36f,
            gem = currentOrb,
            skin = marbleSkin,
            isBomb = bombArmed,
            bonusPower = null,
            timeSec = timeSec
        )

        // Next orb jewel embedded in crown back
        drawGemMarble(
            center = Offset(bodyCenter.x - radius * 0.28f, bodyCenter.y),
            radius = radius * 0.24f,
            gem = nextOrb,
            skin = marbleSkin,
            isBomb = false,
            bonusPower = null,
            timeSec = timeSec
        )
    }
}

private data class QuadColor(
    val light: Color,
    val dark: Color,
    val trim: Color,
    val eye: Color
)

@Composable
fun TurretPreviewCanvas(
    skin: TurretSkin,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = min(size.width, size.height) * 0.38f
        drawTotemTurret(
            center = Offset(size.width * 0.5f, size.height * 0.5f),
            radius = r,
            angleRad = -0.6f,
            skin = skin,
            currentOrb = GemColor.RUBY,
            nextOrb = GemColor.EMERALD,
            bombArmed = false,
            recoil = 0f,
            marbleSkin = MarbleSkin.CLASSIC,
            timeSec = 1f
        )
    }
}

@Composable
fun MarblePreviewCanvas(
    skin: MarbleSkin,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val r = min(size.width, size.height) * 0.28f
        val cy = size.height * 0.5f
        val gems = listOf(GemColor.RUBY, GemColor.SAPPHIRE, GemColor.EMERALD)
        gems.forEachIndexed { idx, gem ->
            val cx = size.width * (0.24f + idx * 0.26f)
            drawGemMarble(
                center = Offset(cx, cy),
                radius = r,
                gem = gem,
                skin = skin,
                isBomb = false,
                bonusPower = null,
                timeSec = 1f
            )
        }
    }
}
