package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.content.Context
import com.app.administradorfarmadon.inventario.compartido.modelo.EtiquetaPendienteItem
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Fachada de etiquetas 50x30 (una por trabajo, en orden, con freno al fallar).
 * Si no hay impresora configurada avisa SISTEMA para usar el PDF actual.
 */
object ImpresionEtiquetas {

    data class Pedido(
        val titulo: String,
        val codigo: String,
        val precioVenta: Double,
        val lineaExtra: String = "",
        val presentacionId: String = ""
    )

    sealed interface Resultado {
        data object Ok : Resultado
        /**
         * Falló algo: mensaje humano para mostrar y caer al sistema.
         * [enviadas] = etiquetas que la impresora aceptó antes del fallo, para no
         * repetir papel a ciegas al reintentar.
         */
        data class Fallo(val mensaje: String, val enviadas: Int = 0) : Resultado
        /** Sin impresora: ir directo al sistema, sin aviso. */
        data object Sistema : Resultado
    }

    suspend fun imprimir(context: Context, pedidos: List<Pedido>): Resultado {
        // Barrera universal (R3/R15): un lote con el mismo código repetido —o con una
        // etiqueta sin código— no llega al papel por NINGÚN camino. Se verifica aquí,
        // en la única puerta de impresión de etiquetas, no en cada botón.
        CodigoEtiquetaRegla.conflictoDeCodigos(
            codigos = pedidos.map {
                CodigoEtiquetaRegla.CodigoDePresentacion(codigo = it.codigo, nombre = it.titulo)
            },
            exigirCodigo = true
        )?.let { return Resultado.Fallo(it) }

        var enviadas = 0
        for (pedido in pedidos) {
            when (val destino = ImpresionBluetoothGateway.imprimirEtiqueta(
                context, pedido.titulo, pedido.codigo, pedido.precioVenta, pedido.lineaExtra
            )) {
                is ImpresionBluetoothGateway.Destino.Bluetooth ->
                    if (!destino.ok) {
                        return Resultado.Fallo(
                            conConteo(enviadas, pedidos.size, destino.mensaje),
                            enviadas
                        )
                    }
                is ImpresionBluetoothGateway.Destino.Sistema ->
                    return Resultado.Sistema
            }
            enviadas++
        }
        return Resultado.Ok
    }

    /**
     * Verdad completa del lote: cuántas etiquetas se enviaron antes del fallo.
     * Sin esto la persona reintenta y gasta papel repitiendo las que ya salieron.
     * "Enviadas" es lo único que la app sabe: jamás afirma que el papel está en mano.
     */
    private fun conConteo(enviadas: Int, total: Int, mensaje: String): String =
        if (enviadas in 1 until total) "Enviadas: $enviadas de $total. $mensaje" else mensaje

    /**
     * Cuenta por presentación las etiquetas que la impresora aceptó.
     *
     * Se usa el mismo conteo en la pantalla y en el guardado. Con un fallo
     * parcial solo suma las primeras [enviadas]; nunca infla el historial con
     * papel que no salió.
     *
     * @param pedidos Etiquetas del trabajo, en orden de envío.
     * @param enviadas Cuántas aceptó la impresora antes de terminar o fallar.
     * @return Presentación → etiquetas enviadas.
     */
    fun conteosEnviados(pedidos: List<Pedido>, enviadas: Int): Map<String, Int> {
        val limite = enviadas.coerceIn(0, pedidos.size)
        return pedidos.take(limite)
            .map { it.presentacionId }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
    }

    /**
     * Convierte pendientes (etiquetas por cambio de precio) en pedidos con su
     * código exclusivo por presentación. Ignora presentaciones eliminadas:
     * jamás imprime nombre y precio muertos.
     */
    fun pedidosDesdePendientes(
        producto: MoldeProductos,
        items: List<EtiquetaPendienteItem>
    ): List<Pedido> =
        items.mapNotNull { item ->
            val pres = producto.presentaciones.firstOrNull { it.presentacionId == item.presentacionId }
                ?: return@mapNotNull null
            Pedido(
                titulo = "${producto.nombre} (${item.nombre.ifBlank { pres.nombre }})",
                codigo = CodigoEtiquetaRegla.codigoFinal(producto, pres),
                precioVenta = if (item.precio > 0) item.precio else pres.precioventa,
                lineaExtra = producto.concentracion,
                presentacionId = pres.presentacionId
            )
        }

    /**
     * Tanda de etiquetas que la ficha tiene pendientes de reimprimir HOY.
     *
     * Dueña única de la regla (R25/F1): la usan el botón de la ficha y la
     * impresión de toda la sede desde el panel de alertas, para que el número
     * que se ve y el papel que sale sean siempre el mismo. Una presentación
     * eliminada nunca entra (imprimiría nombre y precio muertos); la ficha
     * vieja con aviso simple cae a su presentación principal.
     *
     * @param producto Ficha con sus avisos de etiqueta.
     * @return Un pedido por etiqueta vigente (vacío = no hay nada que imprimir).
     */
    fun pedidosDePendientes(producto: MoldeProductos): List<Pedido> {
        val items = if (producto.etiquetasPendientesLista.isNotEmpty()) {
            producto.etiquetasPendientesLista.filter { item ->
                producto.presentaciones.any { it.presentacionId == item.presentacionId }
            }
        } else {
            val pres = producto.presentaciones.firstOrNull { it.presentacionId == producto.etiquetaPendientePresentacionId }
                ?: producto.presentaciones.firstOrNull()
                ?: return emptyList()
            listOf(
                EtiquetaPendienteItem(
                    presentacionId = pres.presentacionId,
                    nombre = pres.nombre,
                    precio = if (producto.etiquetaPendientePrecio > 0) producto.etiquetaPendientePrecio else pres.precioventa,
                    cantidad = pres.cantidad.toInt()
                )
            )
        }
        return pedidosDesdePendientes(producto, items)
    }
}
