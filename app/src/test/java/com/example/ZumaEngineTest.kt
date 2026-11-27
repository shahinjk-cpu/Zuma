package com.example

import com.example.game.ChainMarble
import com.example.game.GamePhase
import com.example.game.GemColor
import com.example.game.PowerUpType
import com.example.game.TempleLevels
import com.example.game.ZumaEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ZumaEngineTest {

    @Test
    fun `all 8 temple arenas build valid uniform spline paths`() {
        assertEquals(8, TempleLevels.all.size)
        for (lvl in TempleLevels.all) {
            val path = lvl.buildPath()
            assertTrue("Path ${lvl.id} must have positive length", path.totalLength > 1.0f)
            val start = path.sampleAt(0f)
            val mid = path.sampleAt(path.totalLength * 0.5f)
            val end = path.sampleAt(path.totalLength)
            assertTrue(start.x in 0f..1f && start.y in 0f..1f)
            assertTrue(mid.x in 0f..1f && mid.y in 0f..1f)
            assertTrue(end.x in 0f..1f && end.y in 0f..1f)
        }
    }

    @Test
    fun `deterministic seed creates identical chains for fair 1v1 duels`() {
        val lvl = TempleLevels.byId(1)
        val e1 = ZumaEngine(lvl, seed = 424242, duelMode = true)
        val e2 = ZumaEngine(lvl, seed = 424242, duelMode = true)
        assertEquals(e1.chain.map { it.color }, e2.chain.map { it.color })
        assertEquals(e1.currentOrb, e2.currentOrb)
        assertEquals(e1.nextOrb, e2.nextOrb)
    }

    @Test
    fun `swapping orbs exchanges current and next marble`() {
        val engine = ZumaEngine(TempleLevels.byId(1), seed = 101)
        val first = engine.currentOrb
        val second = engine.nextOrb
        engine.swapOrbs()
        assertEquals(second, engine.currentOrb)
        assertEquals(first, engine.nextOrb)
    }

    @Test
    fun `match-3 evaluation removes contiguous matching marbles and awards score and gold`() {
        val engine = ZumaEngine(TempleLevels.byId(1), seed = 77)
        engine.chain.clear()
        val sp = engine.marbleSpacing
        engine.chain.add(ChainMarble(1, GemColor.SAPPHIRE, sp * 1))
        engine.chain.add(ChainMarble(2, GemColor.RUBY, sp * 2))
        engine.chain.add(ChainMarble(3, GemColor.RUBY, sp * 3))
        engine.chain.add(ChainMarble(4, GemColor.RUBY, sp * 4))
        engine.chain.add(ChainMarble(5, GemColor.EMERALD, sp * 5))

        val removed = engine.evaluateMatchAt(2, isChainReaction = false)
        assertEquals(3, removed)
        assertEquals(2, engine.chain.size)
        assertTrue(engine.score >= 180)
        assertTrue(engine.earnedGold >= 1)
    }

    @Test
    fun `magnetic pullback snaps matching ends together and triggers chain reaction combo`() {
        val engine = ZumaEngine(TempleLevels.byId(1), seed = 55)
        engine.chain.clear()
        val sp = engine.marbleSpacing
        // Two sapphires behind a gap, two sapphires ahead of the gap -> should pull together and clear all 4
        engine.chain.add(ChainMarble(1, GemColor.SAPPHIRE, sp * 2))
        engine.chain.add(ChainMarble(2, GemColor.SAPPHIRE, sp * 3))
        engine.chain.add(ChainMarble(3, GemColor.SAPPHIRE, sp * 5.2f))
        engine.chain.add(ChainMarble(4, GemColor.SAPPHIRE, sp * 6.2f))
        engine.spawnedCount = engine.level.totalMarbles

        repeat(60) {
            engine.step(0.03f)
        }
        assertEquals(0, engine.chain.size)
        assertEquals(GamePhase.VICTORY, engine.phase)
        assertTrue(engine.maxCombo >= 2)
    }

    @Test
    fun `power-ups activate expected timers and reverse pushes chain backward`() {
        val engine = ZumaEngine(TempleLevels.byId(1), seed = 99)
        engine.activatePowerUp(PowerUpType.SLOW)
        assertTrue(engine.slowTimer > 6f)

        engine.activatePowerUp(PowerUpType.LASER)
        assertTrue(engine.laserTimer > 11f)

        engine.activatePowerUp(PowerUpType.BOMB)
        assertTrue(engine.bombArmed)

        // Advance chain first, then activate reverse and verify lead moves backward
        repeat(40) { engine.step(0.03f) }
        val leadBeforeReverse = engine.chain.last().s
        engine.activatePowerUp(PowerUpType.REVERSE)
        repeat(15) { engine.step(0.03f) }
        val leadAfterReverse = engine.chain.last().s
        assertTrue("Reverse power-up should push chain backward", leadAfterReverse < leadBeforeReverse)
    }

    @Test
    fun `reaching skull pit triggers defeat phase`() {
        val engine = ZumaEngine(TempleLevels.byId(1), seed = 123)
        engine.chain.clear()
        engine.chain.add(ChainMarble(1, GemColor.AMBER, engine.path.totalLength - 0.001f))
        engine.step(0.03f)
        assertEquals(GamePhase.DEFEAT, engine.phase)
        assertFalse(engine.fireShot())
    }
}
