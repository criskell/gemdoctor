package dev.gemdoctor.d

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import dev.gemdoctor.core.AudioDecoder
import kotlin.concurrent.thread

class Check(context: Context, uri: Uri?) {
    private var outcome: Outcome? = null
    private var observer: ((Outcome) -> Unit)? = null

    init {
        val application = context.applicationContext
        val main = Handler(Looper.getMainLooper())
        thread(name = "gemidao-check") {
            val result = runCatching { judge(uri?.let { AudioDecoder.decode(application, it) }) }
                .getOrDefault(Outcome(Verdict.UNREADABLE))
            main.post {
                outcome = result
                observer?.invoke(result)
            }
        }
    }

    fun observe(observer: (Outcome) -> Unit) {
        this.observer = observer
        outcome?.let(observer)
    }

    fun stopObserving() {
        observer = null
    }
}
