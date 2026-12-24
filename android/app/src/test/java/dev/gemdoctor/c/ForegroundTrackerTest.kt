package dev.gemdoctor.c

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundTrackerTest {
    private val tracker = ForegroundTracker(setOf("chat"))

    @Test
    fun followsResumeAndPause() {
        tracker.resume("chat", "Home")
        assertTrue(tracker.watchedInFront)
        tracker.pause("chat", "Home")
        tracker.resume("launcher", "Main")
        assertFalse(tracker.watchedInFront)
    }

    @Test
    fun staysInFrontAcrossScreensAndSplitView() {
        tracker.resume("chat", "Home")
        tracker.pause("chat", "Home")
        tracker.resume("chat", "Conversation")
        tracker.resume("browser", "Main")
        assertTrue(tracker.watchedInFront)
    }

    @Test
    fun replayingEventsGivesTheSameResult() {
        repeat(2) {
            tracker.resume("chat", "Home")
            tracker.pause("chat", "Home")
        }
        assertFalse(tracker.watchedInFront)
    }
}
