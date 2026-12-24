package dev.gemdoctor.a

class VolumeMemory {
    var saved: Int? = null
        private set

    fun remember(current: Int) {
        if (current > 0) saved = current
    }

    fun take(current: Int): Int? {
        val restore = saved.takeIf { current == 0 }
        saved = null
        return restore
    }
}
