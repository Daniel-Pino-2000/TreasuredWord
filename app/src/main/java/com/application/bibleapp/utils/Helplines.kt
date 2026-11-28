package com.application.bibleapp.utils

import android.content.Context
import android.content.res.Resources
import android.telephony.TelephonyManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.util.Locale

/**
 * Find A Helpline's free crisis lines (ThroughLine), opened at the person's own country where it
 * has a page (#444), so someone in danger doesn't have to pick a country first. Link only, its name
 * shown beside it.
 */
object Helplines {

    /** The directory's home, which lists every country. Checked by hand 2026-11-02: curl 200. */
    const val HOME_URL = "https://findahelpline.com/"

    /**
     * Countries with their own page, `https://findahelpline.com/countries/<code>`: the 180 the home
     * page linked to on 2026-11-28 (curl 200 on us, de, ph, kr, cn, gb, ng, za and id; an unknown
     * code is a 404, so anything else opens [HOME_URL]).
     */
    private val COUNTRIES = """
        ad ae ag al am ar at au aw az ba bb bd be bf bg bh bi bj bm bn bo br bs bt bw by ca ch ci cl cn co
        cr cu cv cw cy cz de dj dk dm do dz ec ee es fi fj fo fr ga gb gd ge gf gg gh gi gl gm gp gr gt gu
        gy hk hn hr ht hu id ie il im in iq ir is it je jm jo jp ke kg kh ki kr kw ky kz la lb lc li lk lr
        lt lu lv ma mc md me mg mk mm mn mo mq mr mt mu mv mw mx my mz na nc ne ng ni nl no np nr nz om pa
        pe pg ph pk pl pr ps pt py qa re ro rs ru rw sb sc se sg si sk sl sv sz tg th tl tm tn to tr tt tw
        tz ua ug us uy ve vn vu ws xk ye yt za zm zw
    """.trim().split(Regex("\\s+")).toSet()

    /** The page for [countryCode] (ISO 3166 alpha-2, any case), or [HOME_URL] without one. */
    fun url(countryCode: String?): String {
        val code = countryCode?.trim()?.lowercase(Locale.ROOT)
        return if (code != null && code in COUNTRIES) "${HOME_URL}countries/$code" else HOME_URL
    }

    /**
     * Where the phone is: its mobile network's country, else its SIM's, else the phone's own
     * region setting. Not the app's language, whose region may be another country's or missing.
     */
    fun phoneCountry(context: Context): String? {
        val telephony = context.getSystemService(TelephonyManager::class.java)
        val fromTelephony = runCatching { listOf(telephony?.networkCountryIso, telephony?.simCountryIso) }.getOrNull().orEmpty()
        return (fromTelephony + Resources.getSystem().configuration.locales[0].country)
            .firstOrNull { !it.isNullOrBlank() }
    }
}

/** [Helplines.url] for where this phone is. */
@Composable
fun rememberHelplineUrl(): String {
    val context = LocalContext.current
    return remember(context) { Helplines.url(Helplines.phoneCountry(context)) }
}
