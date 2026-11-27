package com.example

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.LevelProgressEntity
import com.example.data.local.PlayerProfileEntity
import com.example.data.local.ZumaDatabase
import com.example.viewmodel.ShopEvent
import com.example.viewmodel.ZumaAppViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var app: Application
    private lateinit var db: ZumaDatabase
    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        app = ApplicationProvider.getApplicationContext<Context>() as Application
        db = Room.inMemoryDatabaseBuilder(app, ZumaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `app name matches Zuma Jade Temple`() {
        assertEquals("Zuma Jade Temple", app.getString(R.string.app_name))
    }

    @Test
    fun `offline Room database persists player profile and level progress`() = runBlocking {
        val dao = db.zumaDao()
        val profile = PlayerProfileEntity(
            displayName = "Baku Champion",
            friendCode = "AZ2026",
            gold = 500,
            highestLevel = 3,
            bestScore = 18500,
            languageCode = "AZ"
        )
        dao.upsertProfile(profile)
        dao.upsertLevelProgress(LevelProgressEntity(levelId = 1, bestScore = 9000, stars = 3, completed = true))

        val loaded = dao.getProfileOnce()
        assertNotNull(loaded)
        assertEquals("Baku Champion", loaded?.displayName)
        assertEquals(500, loaded?.gold)
        val levels = dao.getLevelProgressOnce()
        assertEquals(1, levels.size)
        assertEquals(3, levels.first().stars)
    }

    @Test
    fun `offline shop purchase deducts gold and unlocks turret skin`() = runBlocking {
        val dao = db.zumaDao()
        dao.upsertProfile(PlayerProfileEntity(gold = 400))
        val vm = ZumaAppViewModel(application = app, db = db, cloudRepoProvider = { null })
        Shadows.shadowOf(Looper.getMainLooper()).idle()

        var buyEvent: ShopEvent? = null
        vm.purchaseOrEquipItem("turret_golden_jaguar") { buyEvent = it }
        repeat(20) {
            if (buyEvent != null) return@repeat
            delay(25)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }

        assertEquals(ShopEvent.PURCHASED, buyEvent)
        val updated = dao.getProfileOnce()!!
        assertEquals(50, updated.gold)
        assertEquals("turret_golden_jaguar", updated.equippedTurretSkin)
        assertTrue("turret_golden_jaguar" in updated.ownedItemSet())

        // Attempt to buy 600g skin with only 50g left -> should fail gracefully
        var failEvent: ShopEvent? = null
        vm.purchaseOrEquipItem("turret_obsidian_dragon") { failEvent = it }
        repeat(20) {
            if (failEvent != null) return@repeat
            delay(25)
            Shadows.shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals(ShopEvent.INSUFFICIENT_GOLD, failEvent)
    }
}
