package dev.gemdoctor

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import dev.gemdoctor.a.CaptureActivity
import dev.gemdoctor.a.CaptureService
import dev.gemdoctor.b.FolderActivity
import dev.gemdoctor.b.WatchSettings
import dev.gemdoctor.c.ForegroundApps
import dev.gemdoctor.c.QuietActivity
import dev.gemdoctor.c.QuietPrefs
import dev.gemdoctor.d.ShareActivity
import dev.gemdoctor.ui.OptionRow
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.button
import dev.gemdoctor.ui.screen

class MainActivity : Activity() {
    private lateinit var capture: OptionRow
    private lateinit var folder: OptionRow
    private lateinit var quiet: OptionRow

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capture = option("Ouvir e cortar", "Zera o volume se ouvir gemidão.", R.drawable.ic_listen, CaptureActivity::class.java)
        folder = option("Vigiar a pasta", "Avisa quando chega no WhatsApp.", R.drawable.ic_folder, FolderActivity::class.java)
        quiet = option("Volume zero sem fone", "Mantém o WhatsApp mudo sem fone.", R.drawable.ic_headphones, QuietActivity::class.java)
        screen("GemDoctor", R.drawable.ic_muted, back = false) {
            add(body("Escolha como se proteger do gemidão."), 20)
            add(capture, 16)
            add(folder, 12)
            add(quiet, 12)
            add(button("Checar um áudio", R.drawable.ic_search) { chooseAudio() }, 28)
            add(body("No WhatsApp, você também pode compartilhar o áudio com \"É\u00A0gemidão?\".", 13f, R.color.secondary), 12)
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        CaptureService.onChange = ::render
        render()
    }

    override fun onPause() {
        CaptureService.onChange = null
        super.onPause()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode != PICK_AUDIO || resultCode != RESULT_OK || uri == null) return
        startActivity(Intent(this, ShareActivity::class.java).putExtra(Intent.EXTRA_STREAM, uri))
    }

    private fun option(name: String, detail: String, icon: Int, target: Class<out Activity>) =
        OptionRow(this, name, detail, icon) { startActivity(Intent(this, target)) }

    private fun chooseAudio() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
            .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("audio/*", "video/*", "application/ogg"))
        @Suppress("DEPRECATION")
        startActivityForResult(intent, PICK_AUDIO)
    }

    private fun render() {
        val watch = WatchSettings(this)
        capture.show(CaptureService.running)
        folder.show(watch.enabled && watch.hasAccess())
        quiet.show(QuietPrefs(this).enabled && ForegroundApps.hasAccess(this))
    }

    private companion object {
        const val PICK_AUDIO = 2
    }
}
