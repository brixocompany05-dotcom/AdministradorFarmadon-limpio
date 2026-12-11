package com.app.administradorfarmadon.notificaciones

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta

/**
 * Evaluador puro y determinista de transiciones de alertas (testeable en JVM sin Android).
 */
internal object EvaluadorTransicionAlertas {

    val TIPOS_PUSH_INVENTARIO = setOf(
        TipoAlerta.VENCIDO,
        TipoAlerta.STOCK_AGOTADO,
        TipoAlerta.STOCK_BAJO,
        TipoAlerta.VENCIMIENTO_PROXIMO,
        TipoAlerta.VENCIMIENTO_CRITICO
    )

    /** Push con verdad por lote: cada lote lleva su propio estado de aviso. */
    private val TIPOS_PUSH_POR_LOTE = setOf(
        TipoAlerta.VENCIDO,
        TipoAlerta.VENCIMIENTO_PROXIMO,
        TipoAlerta.VENCIMIENTO_CRITICO
    )
    private val TIPOS_PUSH_POR_LOTE_NOMBRES = TIPOS_PUSH_POR_LOTE.map { it.name }.toSet()

    /**
     * Clave de estado persistido: el vencimiento va por lote
     * (`producto|tipo|lote`); el stock sigue por producto, igual que antes.
     */
    fun claveEstado(alerta: AlertaProducto): String =
        claveEstado(alerta.productId, alerta.tipo.name, alerta.subclave)

    fun claveEstado(productId: String, tipo: String, subclave: String): String =
        if (tipo in TIPOS_PUSH_POR_LOTE_NOMBRES) {
            "$productId|$tipo|$subclave"
        } else {
            productId
        }

    data class ResultadoTransicion(
        val porNotificar: List<AlertaProducto>,
        val nuevosEstados: Map<String, String>
    )

    // Escalera de aviso por producto o lote: el próximo a vencer abre la escalera (avisa
    // antes de que duela), el crítico vuelve a avisar al entrar a ≤30 días, y desde
    // ahí cada peldaño superior avisa una vez.
    private fun rangoGravedad(tipoNombre: String?): Int = when (tipoNombre) {
        TipoAlerta.VENCIMIENTO_PROXIMO.name -> 1
        TipoAlerta.VENCIMIENTO_CRITICO.name -> 2
        TipoAlerta.STOCK_BAJO.name -> 3
        TipoAlerta.STOCK_AGOTADO.name -> 4
        TipoAlerta.VENCIDO.name -> 5
        else -> 0
    }

    fun evaluar(
        alertasActuales: List<AlertaProducto>,
        estadosPrevios: Map<String, String>,
        readAlertKeys: Set<String> = emptySet(),
        evaluadosIds: Set<String> = emptySet(),
        esUniversoCompleto: Boolean = true
    ): ResultadoTransicion {
        val alertasPush = alertasActuales
            .filter { it.tipo in TIPOS_PUSH_INVENTARIO }
            .distinctBy { claveEstado(it) }

        val clavesPresentes = alertasPush.map { claveEstado(it) }.toSet()
        val nuevosEstados = if (esUniversoCompleto) {
            mutableMapOf()
        } else {
            // Solo se reescribe lo evaluado: se conserva el estado de los demás
            // productos y se borra el de los evaluados que ya no están (incluye la
            // clave legada por producto de un lote vencido que ahora va por lote).
            estadosPrevios.filterKeys { clave ->
                clave.substringBefore("|") !in evaluadosIds || clave in clavesPresentes
            }.toMutableMap()
        }

        val porNotificar = mutableListOf<AlertaProducto>()
        for (alerta in alertasPush) {
            val pid = alerta.productId
            val clave = claveEstado(alerta)
            val estadoNuevo = alerta.tipo.name
            // Migración suave: el vencido guardado por producto (clave legada) vale
            // como estado previo del lote, para no repetir el aviso tras actualizar.
            val estadoPrevio = estadosPrevios[clave]
                ?: if (alerta.tipo in TIPOS_PUSH_POR_LOTE) estadosPrevios[pid] else null
            nuevosEstados[clave] = estadoNuevo

            val readKey = InventarioAlertasLogic.claveVisto(pid, alerta.tipo.name, alerta.subclave)
            val yaLeida = readKey in readAlertKeys
            val esEscalamientoONueva = rangoGravedad(estadoNuevo) > rangoGravedad(estadoPrevio)

            if (!yaLeida && esEscalamientoONueva) {
                porNotificar.add(alerta)
            }
        }

        return ResultadoTransicion(
            porNotificar = porNotificar,
            nuevosEstados = nuevosEstados
        )
    }
}
