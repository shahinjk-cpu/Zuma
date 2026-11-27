package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.GemAmberBase
import com.example.ui.theme.GemAmberHighlight
import com.example.ui.theme.GemAmberShadow
import com.example.ui.theme.GemAmethystBase
import com.example.ui.theme.GemAmethystHighlight
import com.example.ui.theme.GemAmethystShadow
import com.example.ui.theme.GemEmeraldBase
import com.example.ui.theme.GemEmeraldHighlight
import com.example.ui.theme.GemEmeraldShadow
import com.example.ui.theme.GemRubyBase
import com.example.ui.theme.GemRubyHighlight
import com.example.ui.theme.GemRubyShadow
import com.example.ui.theme.GemSapphireBase
import com.example.ui.theme.GemSapphireHighlight
import com.example.ui.theme.GemSapphireShadow
import com.example.ui.theme.GemTurquoiseBase
import com.example.ui.theme.GemTurquoiseHighlight
import com.example.ui.theme.GemTurquoiseShadow

enum class GemColor(
    val base: Color,
    val highlight: Color,
    val shadow: Color,
    val symbolIndex: Int
) {
    RUBY(GemRubyBase, GemRubyHighlight, GemRubyShadow, 0),
    SAPPHIRE(GemSapphireBase, GemSapphireHighlight, GemSapphireShadow, 1),
    EMERALD(GemEmeraldBase, GemEmeraldHighlight, GemEmeraldShadow, 2),
    AMBER(GemAmberBase, GemAmberHighlight, GemAmberShadow, 3),
    AMETHYST(GemAmethystBase, GemAmethystHighlight, GemAmethystShadow, 4),
    TURQUOISE(GemTurquoiseBase, GemTurquoiseHighlight, GemTurquoiseShadow, 5)
}

enum class PowerUpType {
    BOMB,
    SLOW,
    LASER,
    REVERSE
}

enum class TurretSkin(val id: String) {
    JADE_FROG("turret_jade_frog"),
    GOLDEN_JAGUAR("turret_golden_jaguar"),
    OBSIDIAN_DRAGON("turret_obsidian_dragon"),
    CRYSTAL_SUN("turret_crystal_sun");

    companion object {
        fun fromId(id: String): TurretSkin = entries.firstOrNull { it.id == id } ?: JADE_FROG
    }
}

enum class MarbleSkin(val id: String) {
    CLASSIC("marble_classic"),
    MAYA_RUNES("marble_maya_runes"),
    ROYAL_RELICS("marble_royal_relics");

    companion object {
        fun fromId(id: String): MarbleSkin = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class ExplosionEffect(val id: String) {
    EMERALD_SPARK("fx_emerald_spark"),
    GOLDEN_LIGHTNING("fx_golden_lightning"),
    SOLAR_FLARE("fx_solar_flare"),
    COSMIC_DUST("fx_cosmic_dust");

    companion object {
        fun fromId(id: String): ExplosionEffect = entries.firstOrNull { it.id == id } ?: EMERALD_SPARK
    }
}
