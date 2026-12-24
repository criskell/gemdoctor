package dev.gemdoctor.b

data class MediaFile(
    val id: String,
    val name: String,
    val folder: String,
    val size: Long,
    val modified: Long,
)

object WatchRules {
    const val MAX_BYTES = 64L * 1024 * 1024

    private const val CLOCK_SLACK_MS = 2_000L

    private val extensions = setOf("opus", "ogg", "mp3", "m4a", "aac", "amr", "wav", "flac", "mp4", "3gp", "mkv", "webm", "mov")

    private val wrappers = setOf("com.whatsapp", "com.whatsapp.w4b", "whatsapp", "whatsapp business", "media", "accounts")

    private val mediaSuffixes = listOf(
        " audio", " voice notes", " video", " video notes", " animated gifs", " stickers", " documents",
    )

    fun isWhatsAppPath(documentId: String): Boolean = documentId.contains("whatsapp", ignoreCase = true)

    fun isMediaFolder(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("whatsapp") && mediaSuffixes.any { lower.endsWith(it) }
    }

    fun shouldEnter(name: String, insideMedia: Boolean): Boolean {
        if (name.startsWith(".")) return false
        val lower = name.lowercase()
        if (lower == "sent" || lower == "private") return false
        return insideMedia || isMediaFolder(name) || lower in wrappers || lower.all { it.isDigit() }
    }

    fun isCandidate(file: MediaFile, since: Long): Boolean =
        !file.name.startsWith(".") &&
            file.name.substringAfterLast('.', "").lowercase() in extensions &&
            file.size <= MAX_BYTES &&
            file.modified >= since - CLOCK_SLACK_MS
}
