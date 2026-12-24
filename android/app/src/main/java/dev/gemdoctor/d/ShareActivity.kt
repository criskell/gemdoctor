package dev.gemdoctor.d

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle

class ShareActivity : Activity() {
    private lateinit var check: Check

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = VerdictView(this, ::finish)
        setContentView(view)
        view.showAnalysing()
        check = lastNonConfigurationInstance as? Check ?: Check(this, sharedUri())
        check.observe(view::show)
    }

    @Deprecated("Deprecated in Java")
    override fun onRetainNonConfigurationInstance(): Any = check

    override fun onDestroy() {
        check.stopObserving()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun sharedUri(): Uri? =
        intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: intent.clipData?.getItemAt(0)?.uri
}
