package dev.gemdoctor

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import dev.gemdoctor.a.CaptureActivity
import dev.gemdoctor.b.FolderActivity
import dev.gemdoctor.c.QuietActivity
import dev.gemdoctor.ui.Palette
import dev.gemdoctor.ui.add
import dev.gemdoctor.ui.body
import dev.gemdoctor.ui.card
import dev.gemdoctor.ui.screen
import dev.gemdoctor.ui.title

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        screen("GemDoctor") {
            add(body("Escolha como se proteger do gemidão."), 20)
            listOf(
                Triple("Ouvir e cortar", "Zera o volume quando reconhece o som.", CaptureActivity::class.java),
                Triple("Vigiar a pasta", "Avisa quando o áudio chega no WhatsApp.", FolderActivity::class.java),
                Triple("Volume zero sem fone", "Mantém o WhatsApp mudo sem fone.", QuietActivity::class.java),
            ).forEach { (name, detail, target) ->
                add(card({ startActivity(Intent(this@MainActivity, target)) }) {
                    add(title(name, 20f))
                    add(body(detail, 13f), 8)
                }, 12)
            }
            add(body("Para checar um áudio, compartilhe com \"É gemidão?\".", 12f, Palette.muted), 20)
        }
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }
}
