package com.example.data.shop

import com.example.game.ExplosionEffect
import com.example.game.MarbleSkin
import com.example.game.PowerUpType
import com.example.game.TurretSkin

enum class ShopCategory {
    POWERUP,
    TURRET_SKIN,
    MARBLE_SKIN,
    EFFECT
}

data class ShopItem(
    val id: String,
    val category: ShopCategory,
    val price: Int,
    val packCount: Int = 1,
    val powerUpType: PowerUpType? = null
)

object ShopCatalog {
    val allItems: List<ShopItem> = listOf(
        // Power-Up Consumable Packs
        ShopItem("pack_bomb", ShopCategory.POWERUP, price = 120, packCount = 3, powerUpType = PowerUpType.BOMB),
        ShopItem("pack_slow", ShopCategory.POWERUP, price = 100, packCount = 3, powerUpType = PowerUpType.SLOW),
        ShopItem("pack_laser", ShopCategory.POWERUP, price = 90, packCount = 3, powerUpType = PowerUpType.LASER),
        ShopItem("pack_reverse", ShopCategory.POWERUP, price = 130, packCount = 3, powerUpType = PowerUpType.REVERSE),

        // Turret Skins
        ShopItem(TurretSkin.JADE_FROG.id, ShopCategory.TURRET_SKIN, price = 0),
        ShopItem(TurretSkin.GOLDEN_JAGUAR.id, ShopCategory.TURRET_SKIN, price = 350),
        ShopItem(TurretSkin.OBSIDIAN_DRAGON.id, ShopCategory.TURRET_SKIN, price = 600),
        ShopItem(TurretSkin.CRYSTAL_SUN.id, ShopCategory.TURRET_SKIN, price = 900),

        // Marble Skins
        ShopItem(MarbleSkin.CLASSIC.id, ShopCategory.MARBLE_SKIN, price = 0),
        ShopItem(MarbleSkin.MAYA_RUNES.id, ShopCategory.MARBLE_SKIN, price = 300),
        ShopItem(MarbleSkin.ROYAL_RELICS.id, ShopCategory.MARBLE_SKIN, price = 550),

        // Explosion Particle Effects
        ShopItem(ExplosionEffect.EMERALD_SPARK.id, ShopCategory.EFFECT, price = 0),
        ShopItem(ExplosionEffect.GOLDEN_LIGHTNING.id, ShopCategory.EFFECT, price = 250),
        ShopItem(ExplosionEffect.SOLAR_FLARE.id, ShopCategory.EFFECT, price = 450),
        ShopItem(ExplosionEffect.COSMIC_DUST.id, ShopCategory.EFFECT, price = 700)
    )

    fun byCategory(category: ShopCategory): List<ShopItem> =
        allItems.filter { it.category == category }

    fun byId(id: String): ShopItem? = allItems.firstOrNull { it.id == id }
}
