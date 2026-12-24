package dev.gemdoctor.b

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchRulesTest {
    private fun file(name: String = "a.opus", size: Long = 100, modified: Long = 10_000) =
        MediaFile("id/$name", name, "WhatsApp Audio", size, modified)

    @Test
    fun entersOnlyRelevantFolders() {
        assertTrue(WatchRules.shouldEnter("Media", false))
        assertTrue(WatchRules.shouldEnter("WhatsApp Voice Notes", false))
        assertTrue(WatchRules.shouldEnter("WhatsApp Business Audio", false))
        assertTrue(WatchRules.shouldEnter("202652", true))
        assertFalse(WatchRules.shouldEnter("Sent", true))
        assertFalse(WatchRules.shouldEnter(".Statuses", false))
        assertFalse(WatchRules.shouldEnter("Backups", false))
        assertFalse(WatchRules.shouldEnter("WhatsApp Images", false))
    }

    @Test
    fun filtersFiles() {
        assertTrue(WatchRules.isCandidate(file(), 9_000))
        assertFalse(WatchRules.isCandidate(file(modified = 1_000), 9_000))
        assertFalse(WatchRules.isCandidate(file(name = "a.jpg"), 9_000))
        assertFalse(WatchRules.isCandidate(file(size = WatchRules.MAX_BYTES + 1), 9_000))
    }

    @Test
    fun waitsForTheFileToSettle() {
        val arrivals = Arrivals(0)
        arrivals.offer(file(size = 100), 0)
        arrivals.offer(file(size = 200), 500)
        assertTrue(arrivals.due(Arrivals.SETTLE_MS).isEmpty())
        assertEquals(200L, arrivals.due(500 + Arrivals.SETTLE_MS).single().size)
    }

    @Test
    fun analysesEachVersionOnce() {
        val arrivals = Arrivals(0)
        arrivals.offer(file(), 0)
        arrivals.complete(file())
        arrivals.offer(file(), 1_000)
        assertFalse(arrivals.isWaiting)
        arrivals.offer(file(size = 300), 2_000)
        assertTrue(arrivals.isWaiting)
    }

    @Test
    fun givesUpAfterRepeatedFailures() {
        val arrivals = Arrivals(0)
        arrivals.offer(file(), 0)
        repeat(4) { arrivals.fail(file(), 0) }
        assertFalse(arrivals.isWaiting)
    }
}
