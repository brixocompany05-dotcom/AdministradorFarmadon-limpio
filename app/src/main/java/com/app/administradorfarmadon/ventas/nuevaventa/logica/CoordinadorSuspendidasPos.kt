package com.app.administradorfarmadon.ventas.nuevaventa.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.BorradorVentaLocal
import com.app.administradorfarmadon.ventas.compartido.datos.VentaBorradorLocalStore
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.RENOVACION_RECLAMO_VENTA_SUSPENDIDA_MS
import com.app.administradorfarmadon.ventas.compartido.modelo.REINTENTO_RENOVACION_RECLAMO_VENTA_SUSPENDIDA_MS
import com.app.administradorfarmadon.ventas.compartido.modelo.VentaSuspendida
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DetectorDuplicidadTerapeuticaPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ValidadorCobroPos
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.logica.FusionSuspendidaPos
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.logica.GestorVentasSuspendidasPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Dueño de pausar y reanudar ventas. Al reanudar, lo pausado se revalida contra
 * el stock fresco: lo que ya no tiene stock se retira con aviso, nunca se vende
 * humo. Si lo actual está ocupado, primero se protege en pausa antes de traer
 * la otra (nada se pierde en el camino).
 */
internal class CoordinadorSuspendidasPos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val ventasRepository: VentasRepository,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val frescura: VigilanteFrescuraPos,
    /** Guarda el carrito en esta tablet y devuelve si quedó confirmado. */
    private val alPersistir: () -> Boolean,
    /** Borra el borrador local y devuelve si el disco lo confirmó. */
    private val alLimpiarBorrador: () -> Boolean,
    private val alCancelarBusqueda: () -> Unit,
    private val alCancelarDeshacer: () -> Unit
) {
    private var suspensionEnCurso = false
    private var huellaSuspensionActual: String = ""
    private var huellaGuardadoReanudacion: String = ""

    /**
     * Suspende (pausa) la venta en SEGUNDO PLANO.
     *
     * Al tocar Pausar:
     * 1. Se guarda un rescate local ANTES de tocar la pantalla (hoja aparte del
     *    borrador normal). Si el disco no responde, no se toca nada.
     * 2. La pantalla se limpia AL INSTANTE y la cajera sigue atendiendo mientras
     *    el servidor guarda la pausa (transacción atómica en la nube).
     * 3. Si el guardado falla, la venta vuelve al carrito fusionada (nada
     *    inventado, nada perdido) y el rescate se descarta.
     *
     * Si la tablet muere en pleno guardado, al reabrir la app el rescate se
     * resuelve por la huella: si la pausa llegó, se descarta; si no llegó,
     * la venta se restaura en el carrito.
     */
    fun suspenderVentaDirecta() {
        if (suspensionEnCurso || leer().ventaEnDuda) {
            if (leer().ventaEnDuda) actualizar { it.copy(error = "Esta venta está en verificación. Resuélvela antes de suspender.") }
            return
        }
        if (huellaSuspensionActual.isBlank()) {
            huellaSuspensionActual = "susp_${java.util.UUID.randomUUID()}"
        }
        val estado = leer()
        leer().motivoBloqueoTurno("suspender ventas en curso")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        if (estado.carrito.isEmpty()) {
            actualizar { it.copy(error = "El carrito está vacío, no hay nada que suspender.") }
            return
        }

        // 1. Rescate local ANTES de tocar nada: si el disco no responde, el
        //    carrito queda intacto y el botón reporta, sin inventar nada.
        val huella = huellaSuspensionActual
        val rescate = BorradorVentaLocal(
            idempotenciaId = huella,
            items = estado.carrito,
            cliente = estado.cliente,
            tipoComprobante = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(
                estado.cliente.tipoDocumento, estado.cliente.numeroDocumento,
                com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
            ),
            descuento = estado.descuento,
            confirmoReceta = estado.recetaTodoVerificado,
            timestamp = System.currentTimeMillis(),
            pausaOrigenId = estado.pausaOrigenId
        )
        if (!VentaBorradorLocalStore.guardarRescateSuspendida(
                farmaciaId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                cajeroId = SessionManager.idCajera,
                borrador = rescate
            )
        ) {
            actualizar { it.copy(error = "No se pudo guardar la copia de seguridad en esta tablet. Intente de nuevo.") }
            return
        }

        suspensionEnCurso = true

        // 2. Pantalla limpia AL INSTANTE (igual que una pausa exitosa de antes).
        actualizar {
            it.copy(
                suspendiendoVenta = true,
                carrito = emptyList(),
                mapaDisponibilidad = emptyMap(),
                alertaItemProducto = null,
                cliente = ClienteDeVenta(),
                descuento = 0.0,
                resultadoConsultaDoc = null,
                mostrarDialogoDescuento = false,
                lineasPago = emptyList(),
                idempotenciaIdActual = "",
                pausaOrigenId = "",
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                itemEliminadoParaDeshacer = null,
                tokenDeshacerItem = 0L,
                error = null
            )
        }

        // El borrador de esta tablet debe confirmar su limpieza; si el disco
        // falla, volvemos atrás ahora y nada se pierde.
        if (!alLimpiarBorrador()) {
            suspensionEnCurso = false
            VentaBorradorLocalStore.limpiarRescateSuspendida(
                farmaciaId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                cajeroId = SessionManager.idCajera
            )
            // Restauramos exactamente lo que había.
            val mapaRestaurado = DisponibilidadStockPos.calcularMapaDisponibilidad(
                carrito = estado.carrito,
                mapaProductos = frescura.mapaMoldes
            )
            actualizar {
                it.copy(
                    suspendiendoVenta = false,
                    carrito = estado.carrito,
                    mapaDisponibilidad = mapaRestaurado,
                    cliente = estado.cliente,
                    descuento = estado.descuento,
                    error = "No se pudo guardar en esta tablet (espacio o disco). Tu venta sigue intacta."
                )
            }
            return
        }
        alPersistir()
        frescura.cancelar()

        // 3. La pausa viaja por la red mientras la cajera sigue atendiendo.
        scope.launch {
            val res = ventasRepository.suspenderVenta(
                items = estado.carrito,
                cliente = estado.cliente,
                descuento = estado.descuento,
                idempotenciaId = huella
            )
            suspensionEnCurso = false
            res.onSuccess { ventaCreada ->
                huellaSuspensionActual = ""
                VentaBorradorLocalStore.limpiarRescateSuspendida(
                    farmaciaId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    cajeroId = SessionManager.idCajera
                )
                alCancelarBusqueda()
                alCancelarDeshacer()
                frescura.limpiarCache()
                actualizar {
                    it.copy(
                        suspendiendoVenta = false,
                        mensajeExito = "Venta pausada como ${ventaCreada.nota}."
                    )
                }
                frescura.sincronizar()
            }.onFailure { err ->
                // Recupera: la venta vuelve al carrito fusionada con lo que haya hoy.
                val fusion = fusionarRescateEnCarrito(itemsRescatados = estado.carrito)
                val hayQueDevolverCliente = fusion.restaurarPersonalizacion
                VentaBorradorLocalStore.limpiarRescateSuspendida(
                    farmaciaId = SessionManager.clienteIdGarantizado,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    cajeroId = SessionManager.idCajera
                )
                actualizar {
                    it.copy(
                        suspendiendoVenta = false,
                        carrito = fusion.items,
                        mapaDisponibilidad = fusion.mapaDisponibilidad,
                        cliente = if (hayQueDevolverCliente) estado.cliente else it.cliente,
                        descuento = if (hayQueDevolverCliente) estado.descuento else it.descuento,
                        mensajeExito = null,
                        error = "No se pudo pausar (${mensajeHumano(err, "pausar la venta")}). Recuperamos tu venta al carrito."
                    )
                }
                alPersistir()
                frescura.sincronizar()
            }
        }
    }

    /**
     * Fusiona los items rescatados con lo que haya en el carrito en este
     * instante (por si la cajera ya empezó otra venta mientras la pausa se
     * guardaba en segundo plano). No se crean líneas duplicadas: lo que ya
     * estaba suma cantidades sobre la misma presentación.
     *
     * @param itemsRescatados Items de la venta que se estaba pausando.
     */
    private fun fusionarRescateEnCarrito(itemsRescatados: List<ItemVenta>): ResultadoFusion {
        val actuales = leer().carrito
        val fusion = FusionSuspendidaPos.fusionar(itemsRescatados = itemsRescatados, carritoActual = actuales)
        val mapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
            carrito = fusion,
            mapaProductos = frescura.mapaMoldes
        )
        return ResultadoFusion(
            items = fusion,
            mapaDisponibilidad = mapa,
            restaurarPersonalizacion = actuales.isEmpty()
        )
    }

    fun abrirSheetSuspendidas() {
        if (leer().procesandoCobro || leer().suspendiendoVenta) return
        leer().motivoBloqueoTurno("recuperar ventas suspendidas")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        // Limpieza silenciosa: si una pausa quedó a medio consumir, se cierra
        // ahora y luego se borra; nunca se muestra dos veces (R3/R9).
        scope.launch {
            val origenPendiente = leer().pausaOrigenId
            if (origenPendiente.isNotBlank()) {
                ventasRepository.consumirPausa(origenPendiente)
            }
            ventasRepository.purgarPausasConsumidas()
        }
        actualizar { it.copy(mostrarSheetSuspendidas = true, error = null) }
    }

    fun cerrarSheetSuspendidas() {
        if (leer().reanudandoVentaId != null || leer().descartandoVentaId != null) return
        actualizar { it.copy(mostrarSheetSuspendidas = false) }
    }

    fun solicitarReanudarVenta(v: VentaSuspendida) {
        // La pausa que ya originó el carrito actual no se vuelve a reanudar:
        // sus productos ya están cargados y sumarlos otra vez los duplicaría.
        if (v.id == leer().pausaOrigenId) {
            actualizar {
                it.copy(
                    error = "Esta pausa ya está en tu carrito. Sus productos no se vuelven a cargar."
                )
            }
            return
        }
        if (leer().estaOcupado() || leer().descartandoVentaId != null || leer().ventaEnDuda) {
            if (leer().ventaEnDuda) actualizar { it.copy(error = "Esta venta está en verificación. Resuélvela antes de reanudar otra.") }
            return
        }
        leer().motivoBloqueoTurno("recuperar ventas suspendidas")?.let { motivo ->
            actualizar {
                it.copy(
                    mostrarSheetSuspendidas = false,
                    error = motivo
                )
            }
            return
        }
        if (leer().carrito.isEmpty()) {
            ejecutarReanudacionReemplazando(v)
        } else {
            actualizar {
                it.copy(
                    ventaPendienteReanudacion = v,
                    mostrarSheetSuspendidas = false,
                    error = null
                )
            }
        }
    }

    fun reanudarVentaSuspendida(v: VentaSuspendida) {
        solicitarReanudarVenta(v)
    }

    fun cancelarDialogoReanudacion() {
        if (leer().reanudandoVentaId != null) return
        actualizar { it.copy(ventaPendienteReanudacion = null) }
    }

    fun confirmarReanudacionVaciarYReanudar() {
        if (leer().reanudandoVentaId != null) return
        val venta = leer().ventaPendienteReanudacion ?: return
        val actualItems = leer().carrito.toList()
        if (actualItems.isEmpty()) {
            ejecutarReanudacionReemplazando(venta)
            return
        }
        val actualCliente = leer().cliente
        val actualDescuento = leer().descuento
        actualizar { it.copy(reanudandoVentaId = venta.id, error = null) }
        scope.launch {
            if (huellaGuardadoReanudacion.isBlank()) {
                huellaGuardadoReanudacion = "susp_${java.util.UUID.randomUUID()}"
            }
            val resGuarda = ventasRepository.suspenderVenta(
                items = actualItems,
                cliente = actualCliente,
                descuento = actualDescuento,
                idempotenciaId = huellaGuardadoReanudacion
            )
            if (resGuarda.isFailure) {
                actualizar {
                    it.copy(
                        reanudandoVentaId = null,
                        error = mensajeHumano(resGuarda.exceptionOrNull(), "proteger tu venta actual en pausa")
                    )
                }
                return@launch
            }
            val pausaNueva = resGuarda.getOrNull()
            huellaGuardadoReanudacion = ""
            frescura.limpiarCache()
            actualizar {
                it.copy(
                    carrito = emptyList(),
                    mapaDisponibilidad = emptyMap(),
                    cliente = ClienteDeVenta(),
                    descuento = 0.0,
                    lineasPago = emptyList(),
                    pausaOrigenId = "",
                    reanudandoVentaId = null,
                    ventaPendienteReanudacion = venta,
                    mensajeExito = "Lo actual se guardó como ${pausaNueva?.nota ?: "pausa"}. Trayendo la otra..."
                )
            }
            alPersistir()
            ejecutarReanudacionReemplazando(venta)
        }
    }

    fun confirmarReanudacionAnadirACarrito() {
        if (leer().reanudandoVentaId != null) return
        val venta = leer().ventaPendienteReanudacion ?: return
        ejecutarReanudacionAnadiendo(venta)
    }

    private fun ejecutarReanudacionReemplazando(v: VentaSuspendida) {
        if (leer().reanudandoVentaId != null) return
        actualizar { it.copy(reanudandoVentaId = v.id, error = null) }
        scope.launch {
            // Cada intento tiene su propio claimId: solo esta terminal puede
            // consumir o devolver la pausa que acaba de reclamar (R26).
            val claimId = "claim_${UUID.randomUUID()}"
            val res = ventasRepository.reanudarVentaSuspendida(v.id, claimId)
            res.onSuccess { ventaRecuperada ->
                val renovacion = iniciarRenovacionReclamo(v.id, claimId)
                try {
                    val estadoPrevio = leer()
                    val farmaciaId = SessionManager.clienteIdGarantizado
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    val resFrescos = inventarioRepository.obtenerMoldesFrescos(farmaciaId, sucursalId, ventaRecuperada.items.map { it.productoId })
                    val causaFrescos = resFrescos.exceptionOrNull()
                    if (causaFrescos != null) {
                        // Aborto: devolver la pausa a la lista, sin perder nada.
                        val restaurado = restaurarPausaConReintento(v.id, claimId)
                        actualizar {
                            it.copy(
                                reanudandoVentaId = null,
                                ventaPendienteReanudacion = null,
                                error = if (restaurado.isSuccess) {
                                    mensajeHumano(causaFrescos, "confirmar el stock") + " La pausa se conservó intacta."
                                } else {
                                    mensajeHumano(causaFrescos, "confirmar el stock") +
                                        " Además, otra terminal tomó esta pausa mientras la verificábamos. No se tocó tu carrito."
                                }
                            )
                        }
                        return@onSuccess
                    }
                    val frescos = resFrescos.getOrThrow()
                    frescura.limpiarCache()
                    frescura.guardarTodos(frescos)
                    val reval = DisponibilidadStockPos.revalidarItemsPausados(
                        items = ventaRecuperada.items,
                        moldesFrescos = frescos,

                    )
                    if (reval.items.isEmpty()) {
                        val restaurado = restaurarPausaConReintento(v.id, claimId)
                        actualizar {
                            it.copy(
                                reanudandoVentaId = null,
                                mostrarSheetSuspendidas = false,
                                ventaPendienteReanudacion = null,
                                error = if (restaurado.isSuccess) {
                                    "La venta pausada ya no tiene stock disponible (${reval.eliminados.firstOrNull() ?: "sin unidades vigentes"}). Se conservó la pausa intacta."
                                } else {
                                    "La venta pausada ya no tiene stock disponible. Además, otra terminal tomó esta pausa mientras la verificábamos."
                                }
                            )
                        }
                        return@onSuccess
                    }
                    val subNuevo = kotlin.math.round(reval.items.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0
                    var descFinal = ventaRecuperada.descuento
                    if (descFinal >= subNuevo && subNuevo > 0.0) {
                        descFinal = DisponibilidadStockPos.topeDescuentoPermitido(subNuevo, leer().posConfig)
                    }
                    val mapaInicial = DisponibilidadStockPos.calcularMapaDisponibilidad(
                        carrito = reval.items,
                        mapaProductos = frescura.mapaMoldes,

                    )
                    val detalleCambios = buildList {
                        if (reval.eliminados.isNotEmpty()) add("Se retiraron ${reval.eliminados.size} sin stock")
                        if (reval.ajustados.isNotEmpty()) add("Se ajustaron ${reval.ajustados.size} a lo disponible")
                        if (reval.preciosActualizados.isNotEmpty()) add("Se actualizaron ${reval.preciosActualizados.size} precios")
                    }.joinToString(". ")
                    val mensaje = if (detalleCambios.isBlank()) {
                        "Venta pausada reanudada en el carrito."
                    } else {
                        "Venta pausada reanudada con limpieza automática. $detalleCambios."
                    }
                    // El reclamo pudo perderse mientras se verificaba el stock.
                    // Se aborta antes de tocar la pantalla: la pausa es de otra
                    // terminal y esta canasta no debe cobrarse dos veces (R26).
                    if (renovacion.perdido) {
                        abortarReanudacionPorReclamoPerdido(estadoPrevio)
                        return@onSuccess
                    }
                    actualizar {
                        val (formulasPausa, ingredientesPausa) =
                            DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
                                formulasActuales = it.formulasClinicasPorProducto,
                                ingredientesActuales = it.ingredientesPorProducto,
                                productos = frescos.values
                            )
                        ValidadorCobroPos.autoAjustarLineasPago(
                            it.copy(
                                reanudandoVentaId = null,
                                carrito = reval.items,
                                mapaDisponibilidad = mapaInicial,
                                formulasClinicasPorProducto = formulasPausa,
                                ingredientesPorProducto = ingredientesPausa,
                                cliente = ventaRecuperada.cliente,
                                descuento = descFinal,
                                mostrarSheetSuspendidas = false,
                                ventaPendienteReanudacion = null,
                                lineasPago = emptyList(),
                                pausaOrigenId = v.id,
                                mensajeExito = mensaje,
                                error = if (reval.eliminados.isNotEmpty()) reval.eliminados.take(2).joinToString("; ") else null
                            )
                        )
                    }
                    // Primero se guarda el carrito en esta tablet y luego se cierra
                    // la pausa: si el guardado local no se confirma, la pausa se
                    // devuelve y el carrito vuelve a como estaba (sin pérdidas).
                    // Segunda verificación: si el reclamo se perdió justo después
                    // de aplicar la canasta, se vuelve al carrito anterior y no se
                    // guarda una copia local que pudiera cobrarse dos veces.
                    if (renovacion.perdido) {
                        abortarReanudacionPorReclamoPerdido(estadoPrevio)
                        return@onSuccess
                    }
                    val guardadoLocal = alPersistir()
                    if (!guardadoLocal) {
                        val restaurado = restaurarPausaConReintento(v.id, claimId)
                        actualizar {
                            it.copy(
                                carrito = estadoPrevio.carrito,
                                mapaDisponibilidad = estadoPrevio.mapaDisponibilidad,
                                cliente = estadoPrevio.cliente,
                                descuento = estadoPrevio.descuento,
                                lineasPago = estadoPrevio.lineasPago,
                                pausaOrigenId = estadoPrevio.pausaOrigenId,
                                reanudandoVentaId = null,
                                ventaPendienteReanudacion = null,
                                error = if (restaurado.isSuccess) {
                                    "No pudimos guardar tu carrito en esta tablet, así que la pausa quedó intacta. Reintenta en un momento."
                                } else {
                                    "No pudimos guardar tu carrito en esta tablet y otra terminal tomó la pausa. Revisa la lista de pausas."
                                }
                            )
                        }
                        return@onSuccess
                    }
                    val consumo = consumirPausaSegura(v.id, claimId)
                    if (consumo.isFailure) {
                        val causa = consumo.exceptionOrNull()
                        if (esReclamoPerdido(causa)) {
                            // Otra terminal se quedó con la pausa después de guardar:
                            // se devuelve el carrito anterior y se vuelve a guardar
                            // para no dejar una copia cobrable por duplicado.
                            abortarReanudacionPorReclamoPerdido(estadoPrevio, persistir = true)
                        } else {
                            actualizar {
                                it.copy(
                                    error = "La venta ya está en tu carrito. " +
                                        mensajeHumano(causa, "cerrar la pausa en la nube")
                                )
                            }
                        }
                    }
                    frescura.sincronizar()
                } finally {
                    renovacion.job.cancel()
                }
            }.onFailure { err ->
                actualizar {
                    it.copy(
                        reanudandoVentaId = null,
                        ventaPendienteReanudacion = null,
                        error = mensajeHumano(err, "reanudar la venta en pausa")
                    )
                }
            }
        }
    }

    private fun ejecutarReanudacionAnadiendo(v: VentaSuspendida) {
        if (leer().reanudandoVentaId != null) return
        actualizar { it.copy(reanudandoVentaId = v.id, error = null) }
        scope.launch {
            val claimId = "claim_${UUID.randomUUID()}"
            val res = ventasRepository.reanudarVentaSuspendida(v.id, claimId)
            res.onSuccess { ventaRecuperada ->
                val renovacion = iniciarRenovacionReclamo(v.id, claimId)
                try {
                    val estadoPrevio = leer()
                    val fusionado = GestorVentasSuspendidasPos.fusionarItemsVenta(estadoPrevio.carrito, ventaRecuperada.items)

                    val farmaciaId = SessionManager.clienteIdGarantizado
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    val resFrescos = inventarioRepository.obtenerMoldesFrescos(farmaciaId, sucursalId, fusionado.map { it.productoId })
                    val causaFrescos = resFrescos.exceptionOrNull()
                    if (causaFrescos != null) {
                        val restaurado = restaurarPausaConReintento(v.id, claimId)
                        actualizar {
                            it.copy(
                                reanudandoVentaId = null,
                                ventaPendienteReanudacion = null,
                                mostrarSheetSuspendidas = false,
                                error = if (restaurado.isSuccess) {
                                    mensajeHumano(causaFrescos, "confirmar el stock") + " La pausa se conservó intacta."
                                } else {
                                    mensajeHumano(causaFrescos, "confirmar el stock") +
                                        " Además, otra terminal tomó esta pausa mientras la verificábamos."
                                }
                            )
                        }
                        return@onSuccess
                    }
                    val frescos = resFrescos.getOrThrow()
                    frescura.guardarTodos(frescos)
                    val reval = DisponibilidadStockPos.revalidarItemsPausados(
                        items = fusionado,
                        moldesFrescos = frescos,

                    )
                    if (reval.items.isEmpty()) {
                        val restaurado = restaurarPausaConReintento(v.id, claimId)
                        actualizar {
                            it.copy(
                                reanudandoVentaId = null,
                                ventaPendienteReanudacion = null,
                                mostrarSheetSuspendidas = false,
                                error = if (restaurado.isSuccess) {
                                    "Al juntar la venta pausada todo quedó sin stock disponible. La pausa se conservó intacta."
                                } else {
                                    "Al juntar la venta pausada todo quedó sin stock disponible. Además, otra terminal tomó esta pausa."
                                }
                            )
                        }
                        return@onSuccess
                    }

                    val clienteFinal = GestorVentasSuspendidasPos.resolverClienteFusion(leer().cliente, ventaRecuperada.cliente)
                    val subCombinado = kotlin.math.round(reval.items.sumOf { it.precioUnitario * it.cantidad } * 100.0) / 100.0
                    val (descuentoFinal, avisoTope) = GestorVentasSuspendidasPos.resolverDescuentoFusion(
                        descuentoActual = leer().descuento,
                        descuentoRecuperado = ventaRecuperada.descuento,
                        subtotalCombinado = subCombinado,
                        posConfig = leer().posConfig
                    )

                    val mapaActualizado = DisponibilidadStockPos.calcularMapaDisponibilidad(
                        carrito = reval.items,
                        mapaProductos = frescura.mapaMoldes,

                    )
                    val detalleCambios = buildList {
                        if (reval.eliminados.isNotEmpty()) add("se retiraron ${reval.eliminados.size} sin stock")
                        if (reval.ajustados.isNotEmpty()) add("se ajustaron ${reval.ajustados.size} a lo disponible")
                        if (reval.preciosActualizados.isNotEmpty()) add("se actualizaron ${reval.preciosActualizados.size} precios")
                        if (avisoTope != null) add("descuento recortado al tope")
                    }.joinToString(", ")

                    // El reclamo pudo perderse mientras se verificaba el stock.
                    // No se toca la pantalla: la pausa es de otra terminal.
                    if (renovacion.perdido) {
                        abortarReanudacionPorReclamoPerdido(estadoPrevio)
                        return@onSuccess
                    }

                    actualizar {
                        val (formulasFusion, ingredientesFusion) =
                            DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
                                formulasActuales = it.formulasClinicasPorProducto,
                                ingredientesActuales = it.ingredientesPorProducto,
                                productos = frescos.values
                            )
                        ValidadorCobroPos.autoAjustarLineasPago(
                            it.copy(
                                reanudandoVentaId = null,
                                carrito = reval.items,
                                mapaDisponibilidad = mapaActualizado,
                                formulasClinicasPorProducto = formulasFusion,
                                ingredientesPorProducto = ingredientesFusion,
                                cliente = clienteFinal,
                                descuento = descuentoFinal,
                                mostrarSheetSuspendidas = false,
                                ventaPendienteReanudacion = null,
                                pausaOrigenId = v.id,
                                mensajeExito = if (detalleCambios.isBlank()) "Productos añadidos al carrito actual." else "Productos añadidos con limpieza automática: $detalleCambios.",
                                error = avisoTope ?: if (reval.eliminados.isNotEmpty()) reval.eliminados.take(2).joinToString("; ") else null
                            )
                        )
                    }
                    // Mismo orden que en "reemplazar": sin guardado local confirmado
                    // no se consume la pausa, y el carrito vuelve a como estaba.
                    // Si el reclamo se perdió tras aplicar la canasta, se vuelve al
                    // carrito anterior y no se guarda una copia local.
                    if (renovacion.perdido) {
                        abortarReanudacionPorReclamoPerdido(estadoPrevio)
                        return@onSuccess
                    }
                    val guardadoLocal = alPersistir()
                    if (!guardadoLocal) {
                        val restaurado = restaurarPausaConReintento(v.id, claimId)
                        actualizar {
                            it.copy(
                                carrito = estadoPrevio.carrito,
                                mapaDisponibilidad = estadoPrevio.mapaDisponibilidad,
                                cliente = estadoPrevio.cliente,
                                descuento = estadoPrevio.descuento,
                                lineasPago = estadoPrevio.lineasPago,
                                pausaOrigenId = estadoPrevio.pausaOrigenId,
                                reanudandoVentaId = null,
                                ventaPendienteReanudacion = null,
                                error = if (restaurado.isSuccess) {
                                    "No pudimos guardar tu carrito en esta tablet, así que la pausa quedó intacta. Reintenta en un momento."
                                } else {
                                    "No pudimos guardar tu carrito en esta tablet y otra terminal tomó la pausa. Revisa la lista de pausas."
                                }
                            )
                        }
                        return@onSuccess
                    }
                    val consumo = consumirPausaSegura(v.id, claimId)
                    if (consumo.isFailure) {
                        val causa = consumo.exceptionOrNull()
                        if (esReclamoPerdido(causa)) {
                            // Otra terminal se quedó con la pausa después de guardar:
                            // se devuelve el carrito anterior y se vuelve a guardar
                            // para no dejar una copia cobrable por duplicado.
                            abortarReanudacionPorReclamoPerdido(estadoPrevio, persistir = true)
                        } else {
                            actualizar {
                                it.copy(
                                    error = "La venta ya está en tu carrito. " +
                                        mensajeHumano(causa, "cerrar la pausa en la nube")
                                )
                            }
                        }
                    }
                    frescura.sincronizar()
                } finally {
                    renovacion.job.cancel()
                }
            }.onFailure { err ->
                actualizar {
                    it.copy(
                        reanudandoVentaId = null,
                        ventaPendienteReanudacion = null,
                        error = mensajeHumano(err, "juntar la venta en pausa")
                    )
                }
            }
        }
    }

    /**
     * Devuelve la pausa a la lista si la reanudación se abortó. Reintenta una
     * vez y respeta el reclamo: si otra terminal ya la tomó, no se toca.
     */
    private suspend fun restaurarPausaConReintento(id: String, claimId: String): Result<Unit> {
        var ultimo: Result<Unit> = Result.failure(IllegalStateException("No se pudo devolver la pausa."))
        repeat(2) {
            ultimo = ventasRepository.restaurarPausa(id, claimId)
            if (ultimo.isSuccess) return ultimo
            if (ultimo.exceptionOrNull()?.message?.contains("Otra terminal") == true) return ultimo
        }
        return ultimo
    }

    /**
     * Aborta una reanudación cuando el servidor confirmó que otra terminal ya
     * es dueña de la pausa. Devuelve la pantalla al carrito anterior sin tocar
     * la pausa. Si [persistir] es true, vuelve a guardar ese carrito anterior
     * para no dejar en disco una copia que pudiera cobrarse dos veces.
     */
    private fun abortarReanudacionPorReclamoPerdido(
        estadoPrevio: NuevaVentaUiState,
        persistir: Boolean = false
    ) {
        actualizar {
            it.copy(
                carrito = estadoPrevio.carrito,
                mapaDisponibilidad = estadoPrevio.mapaDisponibilidad,
                cliente = estadoPrevio.cliente,
                descuento = estadoPrevio.descuento,
                lineasPago = estadoPrevio.lineasPago,
                pausaOrigenId = estadoPrevio.pausaOrigenId,
                reanudandoVentaId = null,
                ventaPendienteReanudacion = null,
                mostrarSheetSuspendidas = false,
                error = "Otra terminal tomó esta pausa primero. Tu carrito quedó como estaba."
            )
        }
        if (persistir) alPersistir()
    }

    /**
     * Renueva el reclamo de la pausa mientras la reanudación siga en curso,
     * para que una red lenta no la libere antes de tiempo (R9/R26).
     *
     * Un fallo de red NO se toma como pérdida: se reintenta pronto. Solo se
     * marca [RenovacionReclamo.perdido] cuando el servidor confirma que otra
     * terminal ya es la dueña; el flujo principal consulta esa marca antes de
     * aplicar y de guardar la canasta.
     */
    private fun iniciarRenovacionReclamo(id: String, claimId: String): RenovacionReclamo {
        val renovacion = RenovacionReclamo()
        renovacion.job = scope.launch {
            while (isActive) {
                delay(RENOVACION_RECLAMO_VENTA_SUSPENDIDA_MS)
                while (isActive) {
                    val res = ventasRepository.renovarReclamo(id, claimId)
                    if (res.isSuccess) {
                        if (!res.getOrDefault(false)) {
                            renovacion.perdido = true
                            return@launch
                        }
                        break
                    }
                    // La red falló: el reclamo puede seguir siendo nuestro.
                    delay(REINTENTO_RENOVACION_RECLAMO_VENTA_SUSPENDIDA_MS)
                }
            }
        }
        return renovacion
    }

    /**
     * Reclamo vivo de una reanudación. [perdido] solo se marca con la
     * confirmación del servidor de que otra terminal ya es dueña.
     */
    private class RenovacionReclamo {
        lateinit var job: Job
        @Volatile var perdido: Boolean = false
    }

    /**
     * Consume la pausa que ya vive en el carrito local. Devuelve el resultado
     * para que el flujo decida: si otra terminal se quedó con la pausa, el
     * carrito se devuelve a como estaba; si fue la red, el carrito es válido y
     * la pausa queda en la cola local para cerrarse al abrir la app (R3/R9).
     */
    private suspend fun consumirPausaSegura(id: String, claimId: String): Result<Unit> {
        var res = ventasRepository.consumirPausa(id, claimId)
        if (res.isFailure && !esReclamoPerdido(res.exceptionOrNull())) {
            // Un segundo intento cubre el parpadeo corto de red.
            delay(600)
            res = ventasRepository.consumirPausa(id, claimId)
        }
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val cajeroId = SessionManager.idCajera
        if (res.isSuccess) {
            VentaBorradorLocalStore.quitarPausaPendienteConsumo(
                farmaciaId, sucursalId, cajeroId, id
            )
            return res
        }
        if (esFalloDeRed(res.exceptionOrNull())) {
            // El carrito ya está guardado; la pausa se cierra sola al recuperar
            // señal, incluso si la venta se completa antes.
            VentaBorradorLocalStore.agregarPausaPendienteConsumo(
                farmaciaId, sucursalId, cajeroId, id
            )
        }
        return res
    }

    /** El servidor confirmó que otra terminal ya es dueña de la pausa. */
    private fun esReclamoPerdido(causa: Throwable?): Boolean =
        causa?.message?.contains("Otra terminal", ignoreCase = true) == true

    /** Fallo de red/lectura: no significa que la pausa se haya perdido. */
    private fun esFalloDeRed(causa: Throwable?): Boolean {
        val texto = causa?.message.orEmpty().lowercase()
        return texto.contains("unavailable") || texto.contains("network") ||
            texto.contains("timeout") || texto.contains("connection") ||
            texto.contains("failed to get document")
    }

    /**
     * Traduce los fallos de la nube a una frase humana con siguiente paso.
     * Los mensajes de regla de negocio ya vienen claros desde el repositorio.
     */
    private fun mensajeHumano(causa: Throwable?, accion: String): String {
        val texto = causa?.message.orEmpty().trim()
        val reglaConocida = listOf(
            "AISLAMIENTO DE CAJA",
            "Esta venta en pausa",
            "Esta venta suspendida",
            "Otra terminal",
            "Los datos de la venta",
            "No hay sesión",
            "No hay productos",
            "No hay cajero"
        ).any { texto.startsWith(it, ignoreCase = true) }
        if (reglaConocida && texto.isNotBlank()) return texto

        val minus = texto.lowercase()
        return when {
            minus.contains("permission") || minus.contains("permission_denied") ->
                "Tu usuario no tiene permiso para esta acción en esta sucursal. Pide apoyo al administrador."
            esFalloDeRed(causa) ->
                "No pudimos conectar con la nube. No se perdió nada; revisa tu conexión y reintenta."
            else ->
                "No pudimos $accion. No se perdió nada; reintenta en un momento."
        }
    }

    fun descartarVentaSuspendida(id: String) {
        if (leer().estaOcupado() || leer().descartandoVentaId != null) return
        actualizar {
            it.copy(
                descartandoVentaId = id,
                confirmarEliminarSuspendidaId = null,
                error = null
            )
        }
        scope.launch {
            val res = ventasRepository.eliminarSuspendida(id)
            res.onSuccess {
                actualizar { it.copy(descartandoVentaId = null) }
            }.onFailure { err ->
                actualizar {
                    it.copy(
                        descartandoVentaId = null,
                        error = mensajeHumano(err, "eliminar la venta en pausa")
                    )
                }
            }
        }
    }

    fun solicitarDescartarSuspendida(id: String) {
        if (leer().descartandoVentaId != null) return
        actualizar { it.copy(confirmarEliminarSuspendidaId = id, error = null) }
    }

    fun cancelarDescartarSuspendida() {
        if (leer().descartandoVentaId != null) return
        actualizar { it.copy(confirmarEliminarSuspendidaId = null) }
    }

    /**
     * Resultado de fusionar los items de rescate con el carrito vivo:
     * items fusionados (sin duplicar líneas), mapa de disponibilidad y si
     * corresponde restaurar también cliente y descuento (nadie los tocó).
     */
    private data class ResultadoFusion(
        val items: List<ItemVenta>,
        val mapaDisponibilidad: Map<String, DisponibilidadItemCarrito>,
        val restaurarPersonalizacion: Boolean
    )
}