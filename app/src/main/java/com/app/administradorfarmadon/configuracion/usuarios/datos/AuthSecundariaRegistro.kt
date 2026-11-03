package com.app.administradorfarmadon.configuracion.usuarios.datos

import android.content.Context
import android.util.Log
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth

/**
 * Único dueño de la conexión secundaria de registro de personal.
 *
 * Crear la clave de un colaborador con la conexión principal expulsaría al
 * administrador de su propia sesión. Esta conexión aparte evita eso. Se prepara
 * una sola vez al arrancar la app ([preparar]) para que el primer registro del
 * día no cargue con su preparación ni con su fallo; si algún proceso la pide
 * sin haber pasado por el arranque, [obtener] la crea en el momento como
 * respaldo honesto (con aviso en el registro técnico, no en silencio).
 */
object AuthSecundariaRegistro {

    private const val NOMBRE_APP = "SecondaryAuthApp"

    /**
     * Prepara la conexión secundaria de registro.
     *
     * Llamar una vez al arrancar la app. Es idempotente: si ya existe, no hace
     * nada. No usa red, solo deja listo el registro local de Firebase.
     *
     * @param context Contexto de la aplicación.
     */
    fun preparar(context: Context) {
        try {
            FirebaseApp.getInstance(NOMBRE_APP)
        } catch (e: Exception) {
            val defaultApp = FirebaseApp.getInstance()
            FirebaseApp.initializeApp(context.applicationContext, defaultApp.options, NOMBRE_APP)
        }
    }

    /**
     * Devuelve la conexión de registro lista para crear credenciales.
     *
     * En uso normal la conexión ya viene preparada del arranque. El respaldo
     * solo existe para procesos que no pasaron por ahí.
     *
     * @return Conexión de registro de personal.
     */
    fun obtener(): FirebaseAuth {
        val app = try {
            FirebaseApp.getInstance(NOMBRE_APP)
        } catch (e: Exception) {
            Log.w("FARMADON_AUTH", "SecondaryAuthApp no estaba preparada, se crea en el momento: ${e.message}", e)
            val defaultApp = FirebaseApp.getInstance()
            FirebaseApp.initializeApp(defaultApp.applicationContext, defaultApp.options, NOMBRE_APP)
        }
        return FirebaseAuth.getInstance(app)
    }
}
