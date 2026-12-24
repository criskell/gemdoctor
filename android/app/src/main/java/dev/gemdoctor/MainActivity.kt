package dev.gemdoctor

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import dev.gemdoctor.a.CaptureActivity
import dev.gemdoctor.b.FolderActivity
import dev.gemdoctor.c.QuietActivity
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.divider
import dev.gemdoctor.ui.dp
import dev.gemdoctor.ui.row
import dev.gemdoctor.ui.screen

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen("GemDoctor", margin = 0) {
            add(divider(), 32)
            listOf(
                Triple("Ouvir e cortar", "Zera o volume quando reconhece o som.", CaptureActivity::class.java),
                Triple("Vigiar a pasta", "Avisa quando o áudio chega no WhatsApp.", FolderActivity::class.java),
                Triple("Volume zero sem fone", "Mantém o WhatsApp mudo sem fone.", QuietActivity::class.java),
            ).forEach { (name, detail, target) ->
                add(row(name, detail) { startActivity(Intent(this@MainActivity, target)) })
                add(divider())
            }
            add(body("Para checar um áudio, compartilhe com \"É\u00A0gemidão?\".").apply {
                setPadding(dp(24), dp(24), dp(24), 0)
            })
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }
}
