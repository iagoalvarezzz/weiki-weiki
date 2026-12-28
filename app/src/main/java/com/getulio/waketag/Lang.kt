package com.getulio.waketag

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import java.util.Locale

/**
 * Idioma de los textos que se montan en Kotlin (fechas, "quedan 8 h"...). Los demás textos están
 * en res/values (inglés, el de reserva), res/values-es (español) y res/values-gl (gallego).
 */
enum class Lang {
    ES, EN, GL;

    companion object {
        /** El idioma con el que está configurado [c] (ya envuelto por [Locales.wrap]). */
        fun of(c: Context): Lang = when (c.resources.configuration.locales[0].language) {
            "es" -> ES
            "gl" -> GL
            else -> EN
        }
    }
}

/**
 * Idioma elegido en Ajustes: automático (el del móvil), español, inglés o gallego. No usa AndroidX: cada
 * pantalla, el servicio de la alarma y las notificaciones envuelven su Context con [wrap].
 */
object Locales {
    const val AUTO = "auto"
    const val ES = "es"
    const val EN = "en"
    const val GL = "gl"
    val ALL = listOf(AUTO, ES, GL, EN)

    fun wrap(base: Context): Context {
        val chosen = Prefs.language(base)
        if (chosen == AUTO) return base
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale(chosen))
        return base.createConfigurationContext(config)
    }
}

/** Base de las pantallas: aplica el idioma elegido y se rehace si cambia mientras estaba abierta. */
abstract class LocalizedActivity : Activity() {
    private var createdWith: String? = null

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Locales.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        createdWith = Prefs.language(this)
        super.onCreate(savedInstanceState)
    }

    override fun onResume() {
        super.onResume()
        if (createdWith != null && createdWith != Prefs.language(this)) recreate()
    }

    protected val lang: Lang get() = Lang.of(this)
}
