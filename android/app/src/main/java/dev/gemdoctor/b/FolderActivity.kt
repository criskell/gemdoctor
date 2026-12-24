package dev.gemdoctor.b

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.DocumentsContract
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import dev.gemdoctor.R
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.bold
import dev.gemdoctor.ui.button
import dev.gemdoctor.ui.filled
import dev.gemdoctor.ui.screen
import dev.gemdoctor.ui.showState

class FolderActivity : Activity() {
    private lateinit var settings: WatchSettings
    private lateinit var folderText: TextView
    private lateinit var stateText: TextView
    private lateinit var toggle: Button
    private lateinit var choose: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settings = WatchSettings(this)
        folderText = body(size = 13f)
        stateText = body(size = 16f).bold()
        toggle = button(icon = R.drawable.ic_power) { toggleProtection() }
        choose = button(icon = R.drawable.ic_folder) { chooseFolder() }
        screen("Vigiar a pasta", R.drawable.ic_folder) {
            add(stateText, 20)
            add(folderText, 4)
            add(toggle, 16)
            add(choose, 12)
            add(body(
                "O app analisa no próprio celular os áudios e vídeos que chegarem no WhatsApp " +
                    "depois que você ligar. Se um deles for o gemidão, você recebe um aviso.",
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
        stateText.showState(enabled)
        folderText.text = when {
            !access -> "Para ligar, o app precisa ver a pasta do WhatsApp. Na próxima tela, toque em \"Usar esta pasta\"."
            enabled && !notifications -> "As notificações estão bloqueadas, então você não será avisado."
            else -> "Pasta: ${DocumentsContract.getTreeDocumentId(settings.folder).substringAfter(':')}"
        }
        toggle.visibility = if (access) View.VISIBLE else View.GONE
        toggle.text = if (enabled) "Desligar" else "Ligar"
        toggle.filled(!enabled)
        choose.text = if (access) "Trocar pasta" else "Escolher pasta"
        choose.filled(!access)
    }

    private companion object {
        const val PICK_FOLDER = 1
    }
}
