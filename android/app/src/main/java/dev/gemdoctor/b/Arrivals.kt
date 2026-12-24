package dev.gemdoctor.b

class Arrivals(private val since: Long, done: Map<String, Long> = emptyMap()) {
    private class Pending(val file: MediaFile, val dueAt: Long, val failures: Int)

    private val finished = HashMap(done)
    private val pending = HashMap<String, Pending>()

    val done: Map<String, Long> get() = finished

    val isWaiting: Boolean get() = pending.isNotEmpty()

    fun offer(file: MediaFile, now: Long) {
        if (!WatchRules.isCandidate(file, since) || finished[file.id] == file.size) return
        val known = pending[file.id]?.file
        if (known != null && known.size == file.size && known.modified == file.modified) return
        pending[file.id] = Pending(file, now + SETTLE_MS, 0)
    }

    fun due(now: Long): List<MediaFile> =
        pending.values.filter { it.dueAt <= now }.map { it.file }.sortedByDescending { it.modified }

    fun complete(file: MediaFile) {
        pending.remove(file.id)
        finished[file.id] = file.size
    }

    fun fail(file: MediaFile, now: Long) {
        val failures = (pending[file.id]?.failures ?: 0) + 1
        if (failures >= MAX_FAILURES) complete(file)
        else pending[file.id] = Pending(file, now + SETTLE_MS * failures * 2, failures)
    }

    fun forget(id: String) {
        pending.remove(id)
    }

    companion object {
        const val SETTLE_MS = 600L
        private const val MAX_FAILURES = 4
    }
}
