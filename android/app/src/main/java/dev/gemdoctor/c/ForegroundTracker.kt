package dev.gemdoctor.c

class ForegroundTracker(private val watched: Set<String>) {
    private val resumed = HashSet<Pair<String, String>>()

    val watchedInFront: Boolean
        get() = resumed.any { it.first in watched }

    fun resume(packageName: String, className: String) {
        resumed.add(packageName to className)
    }

    fun pause(packageName: String, className: String) {
        resumed.remove(packageName to className)
    }

    fun clear() = resumed.clear()
}
