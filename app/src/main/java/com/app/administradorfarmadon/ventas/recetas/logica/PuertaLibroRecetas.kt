package com.app.administradorfarmadon.ventas.recetas.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import java.text.Normalizer
import java.util.Locale

/**
 * Quién puede ver (y exportar) el Libro de Control de Recetas Médicas.
 *
 * El Libro guarda datos sensibles de salud: paciente y su documento,
 * médico prescriptor y CMP, medicamento y lotes. Por eso no basta con
 * «tener Ventas»: lo ven las manos responsables del archivo —
 * - el dueño,
 * - quien opera dinero (administrador/supervisor según su ficha), y
 * - el farmacéutico / químico farmacéutico, la gestión técnica a la que
 *   DIGEMID le exige el libro (su rol ya existe en el catálogo).
 *
 * El cajero crea asientos al dispensar (flujo de cobro), pero no navega
 * ni exporta el archivo completo de la sede.
 *
 * Sin permisos nuevos: reutiliza el módulo `ventas` asignado (plan ×
 * asignación, la misma puerta del menú) y `operar_dinero` de la sesión.
 * Sin sesión publicada, cerrado.
 */
object PuertaLibroRecetas {

    /**
     * Lógica pura y testeable de la puerta.
     *
     * @param esDueno Sello de dueño de la sesión.
     * @param rolNombre Rol de la persona de la sesión.
     * @param tieneModuloVentas Módulo de Ventas visible para la persona.
     * @param operarDinero Permiso especial `operar_dinero` vigente.
     * @param inicializado Si la sesión ya publicó sus permisos.
     */
    fun puedeVer(
        esDueno: Boolean,
        rolNombre: String,
        tieneModuloVentas: Boolean,
        operarDinero: Boolean,
        inicializado: Boolean
    ): Boolean {
        if (!inicializado) return false
        if (!tieneModuloVentas) return false
        return esDueno || operarDinero || esFarmaceutico(rolNombre)
    }

    /** ¿La persona de la sesión actual puede ver el Libro? */
    fun puedeVerSesion(): Boolean = puedeVer(
        esDueno = PermisosSesion.esDueno,
        rolNombre = SessionManager.rol,
        tieneModuloVentas = PermisosSesion.puedeVerModulo("ventas"),
        operarDinero = PuertaDueno.puedeOperarDinero(SessionManager.rol),
        inicializado = PermisosSesion.estaInicializado()
    )

    /** Roles de gestión técnica ya existentes en el catálogo de la app. */
    fun esFarmaceutico(rolNombre: String): Boolean =
        normalizar(rolNombre) in ROLES_FARMACEUTICOS

    private val ROLES_FARMACEUTICOS = setOf(
        "farmaceutico",
        "farmaceutica",
        "quimico farmaceutico"
    )

    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("\\s+"), " ")
}
