package dev.gemdoctor.a

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionConfig
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.bold
import dev.gemdoctor.ui.primaryButton
import dev.gemdoctor.ui.screen
import dev.gemdoctor.ui.showState

class CaptureActivity : Activity() {
    private lateinit var toggle: Button
    private lateinit var state: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = body().bold()
        toggle = primaryButton {
            if (CaptureService.running) CaptureService.stop(this) else requestAudio()
        }
        screen("Ouvir e cortar") {
            add(state, 20)
            add(toggle, 12)
            add(body(EXPLANATION, 13f), 24)
        }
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

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        if (requestCode != REQUEST_AUDIO || grantResults.isEmpty()) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            requestProjection()
            return
        }
        Toast.makeText(this, "Sem a permissão de áudio não dá para ouvir.", Toast.LENGTH_LONG).show()
        if (!shouldShowRequestPermissionRationale(Manifest.permission.RECORD_AUDIO)) {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
            )
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode != REQUEST_PROJECTION) return
        if (resultCode == RESULT_OK && data != null) {
            CaptureService.start(this, resultCode, data)
        } else {
            Toast.makeText(this, "Sem a autorização de captura a proteção fica desligada.", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestAudio() {
        val wanted = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = wanted.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) requestProjection() else requestPermissions(missing.toTypedArray(), REQUEST_AUDIO)
    }

    private fun requestProjection() {
        val manager = getSystemService(MediaProjectionManager::class.java)
        val consent = if (Build.VERSION.SDK_INT >= 34) {
            manager.createScreenCaptureIntent(MediaProjectionConfig.createConfigForDefaultDisplay())
        } else {
            manager.createScreenCaptureIntent()
        }
        startActivityForResult(consent, REQUEST_PROJECTION)
    }

    private fun render() {
        val running = CaptureService.running
        state.showState(running, if (running) "Proteção ligada" else "Proteção desligada")
        toggle.text = if (running) "Desligar" else "Ligar"
    }

    private companion object {
        const val REQUEST_AUDIO = 1
        const val REQUEST_PROJECTION = 2
        const val EXPLANATION =
            "Enquanto estiver ligado, o app ouve uma cópia do que o celular está tocando. " +
                "Se reconhecer o gemidão, zera o volume de mídia na hora, avisa você e " +
                "devolve o volume alguns segundos depois.\n\n" +
                "O começo do áudio (cerca de 2 segundos) ainda vai tocar.\n\n" +
                "O Android vai pedir permissão de áudio e de captura de tela. A imagem da tela " +
                "não é usada, e nenhum som é gravado nem enviado para lugar nenhum.\n\n" +
                "Alguns apps não deixam copiar o áudio deles; nesses casos não há o que cortar."
    }
}
