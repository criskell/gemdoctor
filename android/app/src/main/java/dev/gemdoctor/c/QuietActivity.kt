package dev.gemdoctor.c

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.bold
import dev.gemdoctor.ui.outlineButton
import dev.gemdoctor.ui.primaryButton
import dev.gemdoctor.ui.screen
import dev.gemdoctor.ui.showState

class QuietActivity : Activity() {
    private lateinit var prefs: QuietPrefs
    private lateinit var status: TextView
    private lateinit var access: Button
    private lateinit var toggle: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = QuietPrefs(this)
        status = body().bold()
        access = outlineButton("Permitir acesso ao uso") {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        toggle = primaryButton { toggleProtection() }
        screen("Volume zero") {
            add(status, 20)
            add(access, 12)
            add(toggle, 8)
            add(body(
                "Com o WhatsApp aberto e sem fone, o volume de mídia fica no zero. " +
                    "Ele volta quando você sai do WhatsApp ou conecta um fone. " +
                    "Para ouvir um áudio, toque em \"Ouvir\" na notificação.",
                13f,
            ), 24)
        }
        requestNotifications()
    }

    override fun onResume() {
        super.onResume()
        if (prefs.enabled || prefs.saved != null) QuietService.sync(this)
        render()
    }

    private fun toggleProtection() {
        prefs.enabled = !prefs.enabled
        QuietService.sync(this)
        render()
    }

    private fun render() {
        val allowed = ForegroundApps.hasAccess(this)
        access.visibility = if (allowed) View.GONE else View.VISIBLE
        toggle.text = if (prefs.enabled) "Desligar" else "Ligar"
        toggle.isEnabled = allowed || prefs.enabled
        status.showState(
            allowed && prefs.enabled,
            when {
                !allowed -> "Falta permitir o acesso ao uso para saber quando o WhatsApp está aberto."
                prefs.enabled -> "Proteção ligada"
                else -> "Proteção desligada"
            },
        )
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }
}
