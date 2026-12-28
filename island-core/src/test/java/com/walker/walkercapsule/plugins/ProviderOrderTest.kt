package com.walker.walkercapsule.plugins

import com.walker.walkercapsule.model.IslandPriorityEntries
import com.walker.walkercapsule.remote.KnownProviders
import com.walker.walkercapsule.remote.PayloadValidator
import com.walker.walkercapsule.sdk.DecodedPayload
import com.walker.walkercapsule.sdk.IslandCellPayload
import com.walker.walkercapsule.sdk.IslandItemPayload
import com.walker.walkercapsule.sdk.IslandPayload
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderOrderTest {
    private val weather = IslandPriorityEntries.providerEntry("com.example.weather", 58)

    @Test
    fun aNewAppJoinsTheSavedOrder() {
        val order = IslandPriorityEntries.normalize(listOf("media", "time"), listOf(weather))
        assertTrue(weather.id in order)
        assertEquals("media", order.first { it == "media" || it == "time" })
    }

    @Test
    fun anAppThatWasTurnedOffLeavesTheOrder() {
        assertFalse(weather.id in IslandPriorityEntries.normalize(listOf(weather.id, "media")))
    }

    @Test
    fun capsuleAppsAreClimateAndMedication() {
        assertEquals(
            listOf("com.walker.walkerclimate", "com.walker.medicationmanager"),
            KnownProviders.suggested.map { it.packageName },
        )
    }

    @Test
    fun appsCannotFloodTheIsland() {
        val items = (1..20).map { IslandItemPayload(key = "item$it", compact = listOf(IslandCellPayload(key = "cell$it", text = "x".repeat(100)))) }
        val clean = PayloadValidator.sanitize(DecodedPayload(IslandPayload(items = items), emptyMap())).payload
        assertEquals(6, clean.items.size)
        assertTrue(clean.items.all { item -> item.compact.all { it.text.orEmpty().length <= 32 } })
    }
}
