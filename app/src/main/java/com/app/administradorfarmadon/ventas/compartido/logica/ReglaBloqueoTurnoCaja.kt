package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoOperativoTurno
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * ÚNICA PUERTA OPERATIVA DEL TURNO (R1/R3/R14).
 *
 * "Turno vencido = Solo resolver el cierre"
 *
 * La fecha vive en DiasContables (única verdad). Aquí solo vive la
 * decisión: ¿ESTE cajero puede ejecutar ESTA acción con ESTE turno?
 * Una regla → una puerta → un camino. Sin validadores duplicados por acción.
 */
object ReglaBloqueoTurnoCaja {

    const val MENSAJE_BLOQUEO_TURNO_VENCIDO =
        "BLOQUEO OPERATIVO: Existe un turno de caja pendiente de cierre de una fecha anterior. No se permiten ventas ni operaciones en caja. La única acción permitida es resolver el cierre del turno."

    fun esOperativo(
        estadoCaja: EstadoCaja,
        cajeroIdEsperado: String = "",
        ahoraMs: Long = HoraServidor.ahoraMs()
    ): Boolean {
        if (!aislamientoOk(estadoCaja, cajeroIdEsperado)) return false
        return estadoOperativoDe(estadoCaja, ahoraMs) == EstadoOperativoTurno.OPERATIVO
    }

    /**
     * Única exigencia. [permiteVencido] solo es true para los actos de
     * conciliación en Cierre de Caja (ajuste de cierre e ingreso/egreso de
     * declaración): viven SOLO en Cierre de Caja y se permiten con turno
     * vigente O vencido con sesión abierta, siempre del propio cajero.
     */
    fun exigirTurnoOperativo(
        estadoCaja: EstadoCaja,
        accion: String,
        cajeroIdEsperado: String = "",
        ahoraMs: Long = HoraServidor.ahoraMs(),
        permiteVencido: Boolean = false
    ) {
        verificarAislamientoCajero(estadoCaja, cajeroIdEsperado)

        when (estadoOperativoDe(estadoCaja, ahoraMs)) {
            EstadoOperativoTurno.OPERATIVO -> return
            EstadoOperativoTurno.TURNO_VENCIDO -> {
                if (permiteVencido) return
                val fecha = estadoCaja.fechaAperturaLegible().ifBlank {
                    val fmt = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply { timeZone = zonaLima() }
                    fmt.format(Date(estadoCaja.aperturaMs))
                }
                throw IllegalStateException(
                    "BLOQUEO OPERATIVO: Tu turno de caja del $fecha está vencido. " +
                        "No se permite $accion. La única acción permitida es resolver el cierre del turno pendiente."
                )
            }
            EstadoOperativoTurno.CAJA_CERRADA -> {
                throw IllegalStateException("Tu caja está cerrada. Debes realizar la apertura formal antes de $accion.")
            }
        }
    }

    /** Aislamiento estricto por cajero (R1): nadie opera la caja de otro. */
    private fun verificarAislamientoCajero(estadoCaja: EstadoCaja, cajeroIdEsperado: String) {
        if (cajeroIdEsperado.isNotBlank()) {
            val propietarioTurno = estadoCaja.cajeroId.ifBlank { estadoCaja.abiertoPorId }.trim()
            if (propietarioTurno.isNotBlank() && propietarioTurno != cajeroIdEsperado.trim()) {
                val titular = estadoCaja.abiertoPorNombre.ifBlank { "otro usuario" }
                throw IllegalStateException(
                    "AISLAMIENTO DE CAJA: Este turno de caja pertenece al cajero '$titular'. " +
                        "No puedes operar, cobrar ni modificar transacciones en la caja de otro cajero."
                )
            }
        }
    }

    private fun aislamientoOk(estadoCaja: EstadoCaja, cajeroIdEsperado: String): Boolean {
        if (cajeroIdEsperado.isBlank()) return true
        val propietarioTurno = estadoCaja.cajeroId.ifBlank { estadoCaja.abiertoPorId }.trim()
        return propietarioTurno.isBlank() || propietarioTurno == cajeroIdEsperado.trim()
    }

    /**
     * Única validación no explosiva para la UI: misma puerta que [exigirTurnoOperativo]
     * pero devolviendo Result para pintar el error donde ocurre (R3).
     */
    fun validarOperacionMutante(
        estadoCaja: EstadoCaja,
        accion: String,
        cajeroIdEsperado: String = "",
        ahoraMs: Long = HoraServidor.ahoraMs(),
        permiteVencido: Boolean = false
    ): Result<Unit> =
        try {
            exigirTurnoOperativo(estadoCaja, accion, cajeroIdEsperado, ahoraMs, permiteVencido)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
}
