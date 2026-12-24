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
import dev.gemdoctor.R
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.bold
import dev.gemdoctor.ui.button
import dev.gemdoctor.ui.filled
import dev.gemdoctor.ui.screen
import dev.gemdoctor.ui.showState

class QuietActivity : Activity() {
    private lateinit var prefs: QuietPrefs
    private lateinit var status: TextView
    private lateinit var need: TextView
    private lateinit var access: Button
    private lateinit var toggle: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = QuietPrefs(this)
        status = body(size = 16f).bold()
        need = body("Para ligar, o app precisa saber quando o WhatsApp está aberto. Na próxima tela, escolha GemDoctor e permita.", 13f)
        access = button("Permitir acesso ao uso", R.drawable.ic_key) {
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }
        toggle = button(icon = R.drawable.ic_power) { toggleProtection() }
        screen("Volume zero sem fone", R.drawable.ic_headphones) {
            add(status, 20)
            add(need, 4)
            add(access, 16)
            add(toggle, 12)
            add(body(
                "Com o WhatsApp aberto e sem fone, o volume de mídia fica em zero. " +
                    "Ele volta quando você sai do WhatsApp ou conecta um fone. " +
                    "Para ouvir um áudio, toque em \"Ouvir\" na notificação.",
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
        status.showState(allowed && prefs.enabled)
        need.visibility = if (allowed) View.GONE else View.VISIBLE
        access.visibility = need.visibility
        toggle.visibility = if (allowed || prefs.enabled) View.VISIBLE else View.GONE
        toggle.text = if (prefs.enabled) "Desligar" else "Ligar"
        toggle.filled(!prefs.enabled)
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 0)
        }
    }
}
