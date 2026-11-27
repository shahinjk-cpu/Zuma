package com.example

import com.example.data.shop.ShopCatalog
import com.example.game.TempleLevels
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test

class LocalizationAndShopTest {

    @Test
    fun `all 4 languages provide complete arena names and shop translations`() {
        assertEquals(4, AppLanguage.entries.size)
        for (lang in AppLanguage.entries) {
            val s = stringsFor(lang)
            assertEquals("Arena names count mismatch for $lang", TempleLevels.all.size, s.arenaNames.size)
            assertFalse(s.playCampaign.isBlank())
            assertFalse(s.liveDuel.isBlank())
            assertFalse(s.shop.isBlank())
            assertFalse(s.leaderboard.isBlank())

            for (item in ShopCatalog.allItems) {
                val name = s.shopNames[item.id]
                val desc = s.shopDescs[item.id]
                assertNotNull("Missing shop name for ${item.id} in $lang", name)
                assertNotNull("Missing shop desc for ${item.id} in $lang", desc)
                assertFalse("Blank shop name for ${item.id} in $lang", name!!.isBlank())
                assertFalse("Blank shop desc for ${item.id} in $lang", desc!!.isBlank())
            }
        }
    }

    @Test
    fun `language code parser handles case insensitivity and unknown fallback`() {
        assertEquals(AppLanguage.AZ, AppLanguage.fromCode("az"))
        assertEquals(AppLanguage.RU, AppLanguage.fromCode("RU"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en"))
        assertEquals(AppLanguage.TR, AppLanguage.fromCode("Tr"))
        assertEquals(AppLanguage.AZ, AppLanguage.fromCode("unknown"))
    }
}
