package com.app.administradorfarmadon.configuracion.usuarios.logica

import com.app.administradorfarmadon.compartido.logica.PermisosEspeciales
import com.app.administradorfarmadon.modulos.domain.ModuloResuelto
import java.text.Normalizer
import java.util.Locale

/**
 * Matriz de herramientas recomendadas por rol de farmacia.
 *
 * El rol es una etiqueta de responsabilidad, pero al crear un colaborador el
 * dueño no debería empezar con las ocho herramientas encendidas: un cajero
 * heredaría compras, facturación y reportes sin necesitarlos. Esta matriz
 * propone el punto de partida profesional de cada rol y el dueño conserva la
 * última palabra: puede apagar o encender cualquier herramienta después.
 *
 * Reglas de la matriz:
 * - El dueño ve todo el plan contratado.
 * - El administrador opera todo el negocio, salvo la estructura de la cuenta
 *   (sedes, personal y plan), que sigue reservada al dueño.
 * - El supervisor opera mostrador, inventario, compras, clientes, reportes y
 *   soporte; no administra la estructura ni los documentos fiscales.
 * - El farmacéutico y el cajero operan mostrador, inventario, clientes y
 *   soporte. No ven compras, facturación, reportes ni configuración.
 * - Un rol personalizado o desconocido conserva el comportamiento histórico:
 *   todas las herramientas del plan encendidas para que el dueño ajuste.
 *
 * La comparación usa el código canónico del módulo y, como respaldo, su
 * nombre visible sin acentos ni mayúsculas. Así la matriz no se rompe si un
 * plan antiguo guardó el nombre en lugar del código.
 */
object PresetPermisosRol {

    private val CAJERO = setOf("ventas", "inventario", "clientes_crm", "soporte")
    private val FARMACEUTICO = setOf("ventas", "inventario", "clientes_crm", "soporte")
    private val SUPERVISOR = setOf(
        "ventas", "inventario", "compras", "clientes_crm", "reportes", "soporte"
    )
    private val ADMINISTRADOR = setOf(
        "ventas", "inventario", "compras", "facturacion",
        "clientes_crm", "reportes", "soporte"
    )
    private val DUENO = setOf(
        "ventas", "inventario", "compras", "facturacion",
        "sucursales", "clientes_crm", "reportes", "soporte"
    )

    private val ESPECIALES_DUENO = PermisosEspeciales.TODAS.toSet()
    private val ESPECIALES_ADMINISTRADOR = setOf(
        PermisosEspeciales.GESTIONAR_PERSONAL,
        PermisosEspeciales.GESTIONAR_SEDES,
        PermisosEspeciales.CONFIGURAR_POS,
        PermisosEspeciales.CONFIGURAR_PAGOS,
        PermisosEspeciales.CONFIGURAR_FACTURACION,
        PermisosEspeciales.OPERAR_DINERO,
        PermisosEspeciales.TRASLADAR_STOCK
    )
    private val ESPECIALES_SUPERVISOR = setOf(
        PermisosEspeciales.OPERAR_DINERO,
        PermisosEspeciales.TRASLADAR_STOCK
    )
    private val ESPECIALES_SIN_PERMISOS = emptySet<String>()

    /**
     * Construye el mapa de permisos que se guardará en la ficha.
     *
     * @param rolNombre Nombre del rol elegido (etiqueta del catálogo).
     * @param herramientas Herramientas que el plan contratado deja usar.
     * @return Mapa módulo → habilitado, con una entrada por herramienta del plan.
     */
    fun permisosPara(
        rolNombre: String,
        herramientas: List<ModuloResuelto>
    ): Map<String, Boolean> {
        val recomendados = recomendadosPara(rolNombre)
        return herramientas.associate { herramienta ->
            herramienta.modulo to (recomendados == null || coincide(herramienta, recomendados))
        }
    }

    /**
     * Construye el mapa de permisos especiales recomendado para un rol.
     *
     * El dueño siempre recibe todo. Un rol personalizado recibe todo apagado:
     * el dueño decide a mano qué le abre, sin regalar dinero ni configuración.
     *
     * @param rolNombre Nombre del rol elegido.
     * @param esDueno Si la ficha es la cuenta titular.
     * @return Mapa clave → habilitado, con una entrada por permiso especial.
     */
    fun permisosEspecialesPara(
        rolNombre: String,
        esDueno: Boolean = false
    ): Map<String, Boolean> {
        val recomendados = especialesPara(rolNombre)
        return PermisosEspeciales.TODAS.associate { clave ->
            clave to (esDueno || (recomendados?.contains(clave) == true))
        }
    }

    /**
     * Devuelve las claves especiales recomendadas para un rol.
     *
     * @param rolNombre Nombre del rol.
     * @return Claves recomendadas o null si el rol es personalizado.
     */
    private fun especialesPara(rolNombre: String): Set<String>? = when (normalizar(rolNombre)) {
        "dueno", "propietario", "titular" -> ESPECIALES_DUENO
        "administrador", "admin", "gerente" -> ESPECIALES_ADMINISTRADOR
        "supervisor", "supervisora", "encargado", "encargada" -> ESPECIALES_SUPERVISOR
        "farmaceutico", "farmaceutica", "quimico farmaceutico" -> ESPECIALES_SIN_PERMISOS
        "cajero", "cajera" -> ESPECIALES_SIN_PERMISOS
        else -> null
    }

    /**
     * Devuelve las herramientas recomendadas para un rol, o null si el rol es
     * personalizado y no hay una matriz profesional que aplicar.
     *
     * @param rolNombre Nombre del rol.
     * @return Códigos recomendados o null para un rol sin preset.
     */
    fun recomendadosPara(rolNombre: String): Set<String>? = when (normalizar(rolNombre)) {
        "dueno", "propietario", "titular" -> DUENO
        "administrador", "admin", "gerente" -> ADMINISTRADOR
        "supervisor", "supervisora", "encargado", "encargada" -> SUPERVISOR
        "farmaceutico", "farmaceutica", "quimico farmaceutico" -> FARMACEUTICO
        "cajero", "cajera" -> CAJERO
        else -> null
    }

    /**
     * Compara una herramienta del plan con los códigos recomendados.
     *
     * @param herramienta Herramienta resuelta del plan.
     * @param codigos Códigos canónicos recomendados para el rol.
     * @return true si la herramienta pertenece al preset.
     */
    private fun coincide(herramienta: ModuloResuelto, codigos: Set<String>): Boolean {
        if (herramienta.modulo in codigos) return true
        return when (normalizar(herramienta.nombre)) {
            "punto de venta", "punto de venta pos", "pos", "ventas" -> "ventas" in codigos
            "inventario", "inventario y stock" -> "inventario" in codigos
            "compras", "compras y proveedores" -> "compras" in codigos
            "facturacion", "facturacion electronica" -> "facturacion" in codigos
            "sucursales", "sucursales y sedes", "sedes y sucursales" -> "sucursales" in codigos
            "crm", "crm y fidelizacion", "clientes", "clientes y fidelizacion" -> "clientes_crm" in codigos
            "analitica", "analitica y reportes", "reportes" -> "reportes" in codigos
            "soporte", "soporte al cliente" -> "soporte" in codigos
            else -> false
        }
    }

    /**
     * Normaliza un texto para comparar nombres escritos con acentos, mayúsculas
     * o espacios repetidos.
     *
     * @param texto Texto original.
     * @return Texto en minúsculas, sin acentos y con espacios simples.
     */
    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
