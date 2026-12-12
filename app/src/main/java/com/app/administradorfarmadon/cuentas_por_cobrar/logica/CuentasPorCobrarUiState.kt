package com.app.administradorfarmadon.cuentas_por_cobrar.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.configuracion.pos.modelo.PosFiadoConfig
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCuentaCorriente

enum class PestanaCartera {
    CON_DEUDA,
    CON_CREDITO
}

/**
 * Estado único e inmutable para el submódulo opcional de Cuentas por cobrar (Fiado).
 *
 * Todos los resúmenes (`totalPorCobrarCentimos`, `cuentasVisiblesFiltradas`, `fiadoActivo`)
 * se derivan puramente de la fuente de verdad sin copias paralelas.
 */
data class CuentasPorCobrarUiState(
    val pestanaActiva: PestanaCartera = PestanaCartera.CON_DEUDA,
    val cargandoLista: Boolean = true,
    val errorLista: String? = null,
    val deudas: List<CuentaCorriente> = emptyList(),
    val cuentasConCredito: List<CuentaCorriente> = emptyList(),
    val directorioClientes: List<ClienteFarmacia> = emptyList(),
    val mostrarSelectorCliente: Boolean = false,
    val busquedaSelectorCliente: String = "",
    val busqueda: String = "",
    val cuentaSeleccionada: CuentaCorriente? = null,
    val movimientos: List<MovimientoCuentaCorriente> = emptyList(),
    val cargandoDetalle: Boolean = false,
    val errorDetalle: String? = null,
    val mostrarAbono: Boolean = false,
    val guardandoCreditoCliente: Boolean = false,
    val configuracionPos: PosConfig? = null,
    val cargandoConfig: Boolean = true,
    val errorConfig: String? = null,
    val guardandoConfig: Boolean = false,
    val mensajeConfig: String? = null,
    val esErrorConfig: Boolean = false,
    val metodosAbono: List<Pair<String, String>> = listOf("EFECTIVO" to "Efectivo"),
    val simboloMoneda: String = SessionManager.monedaSimbolo.ifBlank { "S/" },
    val esDueno: Boolean = PermisosSesion.esDueno
) {
    val fiadoConfig: PosFiadoConfig
        get() = configuracionPos?.fiado ?: PosFiadoConfig()

    val fiadoActivo: Boolean
        get() = configuracionPos?.fiado?.activo == true

    val totalPorCobrarCentimos: Long
        get() = deudas.sumOf { it.saldoCentimos }

    val deudasFiltradas: List<CuentaCorriente>
        get() = filtrarCuentas(deudas)

    val cuentasVisible: List<CuentaCorriente>
        get() = when (pestanaActiva) {
            PestanaCartera.CON_DEUDA -> filtrarCuentas(deudas)
            PestanaCartera.CON_CREDITO -> filtrarCuentas(cuentasConCredito)
        }

    val clientesDirectorioFiltrados: List<ClienteFarmacia>
        get() {
            val q = busquedaSelectorCliente.trim().lowercase()
            val base = directorioClientes.filter { it.numeroDocumento.isNotBlank() && it.nombre.isNotBlank() }
            if (q.isEmpty()) return base.take(40)
            return base.filter {
                it.nombre.lowercase().contains(q) || it.numeroDocumento.lowercase().contains(q)
            }.take(40)
        }

    private fun filtrarCuentas(lista: List<CuentaCorriente>): List<CuentaCorriente> {
        val q = busqueda.trim().lowercase()
        if (q.isEmpty()) return lista
        return lista.filter {
            it.nombreCliente.lowercase().contains(q) ||
                it.numeroDocumento.lowercase().contains(q)
        }
    }

    fun contarVencidas(ahoraMs: Long): Int =
        deudas.count { it.proximoVencimientoMs in 1..ahoraMs }
}
