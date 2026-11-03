package com.app.administradorfarmadon.suscripcion.alertas.datos

import android.content.Context
import android.content.SharedPreferences

/**
 * Vistos de avisos guardados en el teléfono.
 *
 * Respaldo del "ya lo vi": si la persona descarta un aviso sin internet y la app
 * se cierra, el visto sobrevive y el aviso no vuelve a aparecer al reabrir. Cada
 * usuario tiene su propio espacio, así nadie hereda vistos ajenos. Si aún no se
 * inicializó (pruebas), todo responde vacío sin romperse.
 */
object AcusesLeidasPrefs {
    private const val PREF_NAME = "farmadon_avisos_leidas"
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
    }

    /**
     * Ids ya vistos por un usuario, guardados en el teléfono.
     *
     * @param usuarioUid dueño de los vistos.
     * @return ids vistos, o vacío si no hay ninguno.
     */
    fun leidasDe(usuarioUid: String): Set<String> {
        if (usuarioUid.isBlank()) return emptySet()
        return prefs?.getStringSet(claveLeidas(usuarioUid), emptySet())?.toSet() ?: emptySet()
    }

    /**
     * Guarda un visto en el teléfono, con tope por usuario.
     *
     * @param usuarioUid dueño del visto.
     * @param alertaId aviso que la persona ya vio.
     */
    fun agregarLeida(usuarioUid: String, alertaId: String) {
        if (usuarioUid.isBlank() || alertaId.isBlank()) return
        val p = prefs ?: return
        val actuales = p.getStringSet(claveLeidas(usuarioUid), emptySet())?.toMutableSet() ?: mutableSetOf()
        if (actuales.add(alertaId)) {
            p.edit().putStringSet(claveLeidas(usuarioUid), actuales.toList().takeLast(AlertaSuscripcionRepository.MAX_HISTORIAL_LEIDAS).toSet()).apply()
        }
    }

    /**
     * Acuses aún no confirmados por el servidor, para reintentarlos al abrir.
     *
     * @param usuarioUid dueño de los acuses.
     * @return ids pendientes de subir, o vacío si no hay ninguno.
     */
    fun pendientesDe(usuarioUid: String): Set<String> {
        if (usuarioUid.isBlank()) return emptySet()
        return prefs?.getStringSet(clavePendientes(usuarioUid), emptySet())?.toSet() ?: emptySet()
    }

    /**
     * Reemplaza los acuses pendientes de un usuario en el teléfono.
     *
     * @param usuarioUid dueño de los acuses.
     * @param ids pendientes actuales de subir al servidor.
     */
    fun guardarPendientes(usuarioUid: String, ids: Set<String>) {
        if (usuarioUid.isBlank()) return
        prefs?.edit()?.putStringSet(clavePendientes(usuarioUid), ids.toSet())?.apply()
    }

    private fun claveLeidas(usuarioUid: String) = "leidas_$usuarioUid"

    private fun clavePendientes(usuarioUid: String) = "pendientes_$usuarioUid"
}
