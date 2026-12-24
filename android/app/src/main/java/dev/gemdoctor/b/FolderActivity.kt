package dev.gemdoctor.b

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import dev.gemdoctor.ui.Palette
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.bold
import dev.gemdoctor.ui.outlineButton
import dev.gemdoctor.ui.primaryButton
import dev.gemdoctor.ui.screen
import dev.gemdoctor.ui.showState

class FolderActivity : Activity() {
    private lateinit var settings: WatchSettings
    private lateinit var folderText: TextView
    private lateinit var stateText: TextView
    private lateinit var toggle: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = WatchSettings(this)
        folderText = body(size = 12f, color = Palette.muted)
        stateText = body().bold()
        toggle = primaryButton { toggleProtection() }
        screen("Vigiar a pasta") {
            add(stateText, 20)
            add(toggle, 12)
            add(outlineButton("Escolher pasta") { chooseFolder() }, 8)
            add(folderText, 12)
            add(body(
                "Os áudios e vídeos que chegarem no WhatsApp depois de ligar a proteção são analisados " +
                    "no próprio aparelho. Se parecer o gemidão, você recebe um aviso.\n\n" +
                    "Toque em \"Escolher pasta\", abra Android/media/com.whatsapp e confirme em \"Usar esta pasta\".",
                13f,
            ), 24)
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        WatchService.onStateChange = { runOnUiThread { render() } }
        if (settings.enabled && settings.hasAccess() && !WatchService.isRunning) {
            startForegroundService(Intent(this, WatchService::class.java))
        }
        render()
    }

    override fun onPause() {
        WatchService.onStateChange = null
        super.onPause()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        render()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode != PICK_FOLDER || resultCode != RESULT_OK || uri == null) return
        if (!WatchRules.isWhatsAppPath(DocumentsContract.getTreeDocumentId(uri))) {
            Toast.makeText(this, "Essa não parece ser a pasta do WhatsApp.", Toast.LENGTH_LONG).show()
            return
        }
        val wasEnabled = settings.enabled
        settings.grant(uri)
        if (wasEnabled) WatchService.start(this)
        render()
    }

    private fun chooseFolder() {
        val initial = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents", "primary:Android/media/com.whatsapp",
        )
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .putExtra(DocumentsContract.EXTRA_INITIAL_URI, initial)
        @Suppress("DEPRECATION")
        startActivityForResult(intent, PICK_FOLDER)
    }

    private fun toggleProtection() {
        if (settings.enabled) WatchService.stop(this) else WatchService.start(this)
        render()
    }

    private fun render() {
        val access = settings.hasAccess()
        val enabled = access && settings.enabled
        val notifications = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        stateText.showState(
            enabled && notifications,
            when {
                !enabled -> "Proteção desligada"
                !notifications -> "Ligada, mas as notificações estão bloqueadas: você não será avisado"
                else -> "Proteção ligada"
            },
        )
        folderText.text = if (access) {
            "Pasta: ${DocumentsContract.getTreeDocumentId(settings.folder).substringAfter(':')}"
        } else {
            "Nenhuma pasta escolhida"
        }
        toggle.text = if (enabled) "Desligar proteção" else "Ligar proteção"
        toggle.isEnabled = access
    }

    private companion object {
        const val PICK_FOLDER = 1
    }
}
