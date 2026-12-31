package org.nexus.app

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.nexus.app.core.Attachment
import org.nexus.app.core.Delivery
import org.nexus.app.core.DeviceProfile
import org.nexus.app.core.DeviceTier
import org.nexus.app.core.MockCore
import org.nexus.app.core.PowerMode
import org.nexus.app.core.searchChats

class CoreTest {
    private fun phone(ramMb: Int = 8_000, battery: Int = 80) = DeviceProfile(ramMb, 1_000, 8, false, false, battery)

    @Test
    fun tierMatchesTheRustCutoffs() {
        val tiers = listOf(3_700, 5_119, 5_120, 7_400, 10_239, 10_240).map { phone(ramMb = it).tier }
        assertEquals(listOf(DeviceTier.Low, DeviceTier.Low, DeviceTier.Mid, DeviceTier.Mid, DeviceTier.Mid, DeviceTier.High), tiers)
    }

    @Test
    fun conservationStartsBelowFifteenPercent() = runBlocking {
        assertEquals(PowerMode.Balanced, phone(battery = 15).powerMode)
        assertEquals(PowerMode.Conservation, phone(battery = 14).powerMode)

        val core = MockCore()
        core.setDevice(phone())
        core.simulateLowBattery.value = true
        assertTrue(core.device.first().paused)
    }

    @Test
    fun offlineMessagesStayQueuedAndAreCounted() = runBlocking {
        val core = MockCore()
        val before = core.mesh.first().queuedMessages
        core.send("meera", "hi")
        assertEquals(Delivery.Queued, core.chats.value.first { it.id == "meera" }.messages.last().delivery)
        assertEquals(before + 1, core.mesh.first().queuedMessages)
    }

    @Test
    fun directMessagesAndFilesAreDelivered() = runBlocking {
        val core = MockCore()
        core.send("asha", "", Attachment("a.pdf", "1 MB", 0))
        val sent = core.chats.value.first { it.id == "asha" }.messages.last()
        assertEquals(Delivery.Delivered to 6, sent.delivery to sent.attachment?.shards)
    }

    @Test
    fun searchCoversNamesAndMessagesNewestFirst() {
        val chats = MockCore().chats.value
        assertEquals(listOf("ravi"), searchChats(chats, " RAVI ").map { it.id })
        assertEquals(listOf("meera"), searchChats(chats, "clinic").map { it.id })
        assertTrue(searchChats(chats, "zzz").isEmpty())
        assertEquals("asha", searchChats(chats, "").first().id)
    }
}
