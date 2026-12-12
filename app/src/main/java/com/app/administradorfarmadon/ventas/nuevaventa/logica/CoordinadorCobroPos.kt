package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets
import com.app.administradorfarmadon.facturacion.envio.worker.FacturacionEnvioWorker
import com.app.administradorfarmadon.ventas.compartido.datos.VentaBorradorLocalStore
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.ContratoVenta
import com.app.administradorfarmadon.ventas.compartido.logica.DiagnosticoOperacionPos
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.GestorBorradorPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.GestorCobroPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ValidadorCobroPos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Dueño del cobro (R3/R9/F2: un solo reloj, una sola identidad).
 * La venta se anuncia solo cuando el servidor la confirma; ante un error se
 * conserva el carrito y se muestra la causa real con su siguiente paso. Si la
 * respuesta se pierde, el reintento reconoce la misma venta por idempotencia:
 * jamás crea otra. La boleta es papel aparte: fallar el papel nunca pierde
 * ni duplica la venta (ver [VerdadPapel]).
 */
internal class CoordinadorCobroPos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val ventasRepository: VentasRepository,
    private val clientesRepository: ClientesRepository,
    private val frescura: VigilanteFrescuraPos,
    private val alPersistir: () -> Unit,
    private val alAutoAsignarCliente: (ResultadoDocUi.Encontrado) -> Unit,
    private val alCancelarConsultaDoc: () -> Unit,
    private val alCancelarDeshacer: () -> Unit
) {
    companion object {
        private const val TAG = "CobroPos"
    }

    private fun mostrarFaltasParaCobrar(faltas: List<String>): Boolean {
        if (faltas.isEmpty()) return true
        actualizar {
            it.copy(error = "Te falta para cobrar:\n" + faltas.joinToString("\n") { "• $it" })
        }
        return false
    }

    fun abrirOverlayCobro() {
        if (leer().estaOcupado()) return
        val estadoActual = leer()
        val faltas = ValidadorCobroPos.motivosNoListoParaCobrar(
            estado = estadoActual,
            validarPago = false
        )
        if (!mostrarFaltasParaCobrar(faltas)) return
        continuarAperturaCobro(estadoActual)
    }

    private fun continuarAperturaCobro(estadoActual: NuevaVentaUiState) {
        val idIdem = estadoActual.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }

        val resDoc = estadoActual.resultadoConsultaDoc
        if (estadoActual.cliente.numeroDocumento.isBlank() && resDoc is ResultadoDocUi.Encontrado &&
            estadoActual.busquedaTexto.isBlank()
        ) {
            alAutoAsignarCliente(resDoc)
        }

        actualizar { current ->
            val conOverlay = current.copy(
                mostrarOverlayCobro = true,
                idempotenciaIdActual = idIdem,
                error = null
            )
            // Una sola regla decide si el pago se autocompleta (R25): si hay varios
            // métodos activos, la cajera elige y aquí NO se fabrica ninguna línea.
            ValidadorCobroPos.autoAjustarLineasPago(conOverlay)
        }
        alPersistir()
    }

    fun toggleCanjearPuntos() {
        val actual = leer()
        if (actual.estaOcupado() || actual.ventaEnDuda) return
        val nuevoValor = !actual.canjearPuntosActivos
        if (nuevoValor && !actual.resumenCanjePuntos.esElegible) return
        actualizar { current ->
            ValidadorCobroPos.autoAjustarLineasPago(
                current.copy(
                    canjearPuntosActivos = nuevoValor,
                    error = null
                )
            )
        }
        alPersistir()
    }

    fun cerrarOverlayCobro() {
        if (leer().procesandoCobro) return
        actualizar { it.copy(mostrarOverlayCobro = false) }
    }

    fun actualizarLineasPago(nuevasLineas: List<PagoVenta>) {
        if (leer().procesandoCobro) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se pueden cambiar los pagos hasta resolverla.") }
            return
        }
        val activas = leer().metodosPagoDisponibles
        if (nuevasLineas.isNotEmpty() && activas.isNotEmpty()) {
            val idsActivas = activas.map { it.id }.toSet()
            val tiposActivos = activas.map { it.tipoId }.toSet()
            val invalida = nuevasLineas.firstOrNull { linea ->
                // El fiado no es instancia de métodos de pago: manda el
                // interruptor maestro de la sede (lo revalida la transacción).
                if (linea.tipoId == com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato.TIPO_PAGO) {
                    !leer().posConfig.fiado.activo
                } else if (linea.instanciaId.isNotBlank()) linea.instanciaId !in idsActivas
                else linea.tipoId !in tiposActivos
            }
            if (invalida != null) {
                actualizar {
                    it.copy(error = "El método '${invalida.nombreMetodo.ifBlank { invalida.tipoId }}' ya no está activo en esta sucursal. Elige uno activo.")
                }
                return
            }
        }
        actualizar { it.copy(lineasPago = nuevasLineas) }
    }

    /**
     * Cobra la venta actual.
     *
     * La huella de idempotencia se crea y se guarda ANTES de tocar la red: un
     * doble toque o un reintento reutiliza la misma huella. Si la respuesta se
     * pierde, la venta queda "en duda" y se puede consultar sin afirmar que no
     * se registró (R9/R10/R26).
     */
    fun confirmarVenta(context: Context? = null) {
        val estado = leer()
        if (estado.consultandoVentaEnDuda) {
            actualizar { it.copy(error = "Espera a que termine la verificación de la venta antes de cobrar.") }
            return
        }
        if (estado.estaOcupado()) return
        val faltas = ValidadorCobroPos.motivosNoListoParaCobrar(
            estado = estado,
            validarPago = true
        )
        if (!mostrarFaltasParaCobrar(faltas)) return

        // La huella se crea y se guarda ANTES de lanzar la red: un doble toque
        // reutiliza la misma venta y un fallo de red puede consultarla después.
        val idIdem = estado.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }
        actualizar {
            it.copy(
                idempotenciaIdActual = idIdem,
                procesandoCobro = true,
                error = null
            )
        }
        // El borrador local debe llevar la MISMA huella que el cobro: si la app
        // se cierra a mitad de la red, la recuperación sabe qué venta consultar.
        alPersistir()

        scope.launch {
            var ventaExitosa: Venta? = null
            try {
                val res = GestorCobroPos.procesarCobro(
                    ventasRepository = ventasRepository,
                    items = estado.carrito,
                    cliente = estado.cliente,
                    pagos = estado.lineasPago,
                    descuento = estado.descuento,
                    confirmoReceta = estado.recetaTodoVerificado,
                    recetaVerificadaPor = if (estado.requiereReceta && estado.recetaTodoVerificado) SessionManager.nombreUsuario else "",
                    recetaVerificadaEnMs = if (estado.requiereReceta && estado.recetaTodoVerificado) HoraServidor.ahoraMs() else 0L,
                    idempotenciaId = idIdem,
                    cajaSesionId = estado.estadoCaja.sesionId,
                    puntosCanjeadosSolicitados = estado.puntosACanjear,
                    descuentoPuntosSolicitado = estado.descuentoPorPuntos
                )
                val cobro = res.getOrThrow()
                ventaExitosa = cobro.venta
                aplicarVentaExitosa(cobro.venta, context, cobro.avisoCliente)
                // El cliente se registra en el directorio sin retener la respuesta:
                // la venta ya está guardada y la pantalla ya avanzó al éxito.
                scope.launch {
                    val resDir = GestorCobroPos.autoRegistrarClienteEnDirectorio(
                        clientesRepository,
                        cobro.venta,
                        estado.directorioClientes
                    )
                    val aviso = resDir.exceptionOrNull()?.message?.let { "Cliente no quedó guardado ($it)." }
                    if (aviso != null) {
                        actualizar { actual ->
                            if (actual.ventaExitosa?.id != cobro.venta.id) actual
                            else actual.copy(mensajeExito = (actual.mensajeExito ?: "") + " $aviso")
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val ventaRecuperada = try {
                    ventasRepository.consultarVentaPorIdempotencia(idIdem).getOrNull()
                } catch (_: Exception) {
                    null
                }
                // Si el turno o la huella cambiaron mientras la red respondía,
                // el resultado pertenece a la venta anterior: no se aplica a la nueva.
                if (leer().idempotenciaIdActual != idIdem ||
                    leer().estadoCaja.sesionId != estado.estadoCaja.sesionId
                ) {
                    return@launch
                }
                if (ventaRecuperada != null) {
                    val mismoContrato = ContratoVenta.coincide(
                        itemsActuales = estado.carrito,
                        itemsVenta = ventaRecuperada.items,
                        descuentoActual = estado.descuentoTotalAplicado,
                        descuentoVenta = ventaRecuperada.descuento,
                        pagosActuales = estado.lineasPago,
                        pagosVenta = ventaRecuperada.pagos,
                        clienteActual = estado.cliente,
                        clienteVenta = ventaRecuperada.cliente,
                        cajaSesionActual = estado.estadoCaja.sesionId,
                        cajaSesionVenta = ventaRecuperada.cajaSesionId
                    )
                    if (mismoContrato) {
                        ventaExitosa = ventaRecuperada
                        val resDir = try {
                            GestorCobroPos.autoRegistrarClienteEnDirectorio(
                                clientesRepository,
                                ventaRecuperada,
                                estado.directorioClientes
                            )
                        } catch (re: Exception) {
                            Result.failure(re)
                        }
                        val avisoRecuperado = resDir.exceptionOrNull()?.message?.let { "Cliente no quedó guardado ($it)." }
                        aplicarVentaExitosa(ventaRecuperada, context, avisoRecuperado)
                    } else {
                        // Conflicto: la huella ya registró otra venta con carrito distinto.
                        actualizar {
                            it.copy(
                                ventaEnDuda = true,
                                procesandoCobro = false,
                                error = "La venta anterior ya quedó guardada con otros datos. Descarta esta verificación; la venta guardada no se borra y tu canasta actual se conserva para empezar de nuevo."
                            )
                        }
                    }
                } else {
                    val diag = DiagnosticoOperacionPos.analizar(e)
                    actualizar {
                        it.copy(
                            ventaEnDuda = true,
                            procesandoCobro = false,
                            error = "Estamos verificando si la venta se registró. Usa 'Consultar' o 'Descartar'. ${diag.mensajeCompleto()}"
                        )
                    }
                }
            } finally {
                if (ventaExitosa == null) {
                    actualizar {
                        it.copy(
                            procesandoCobro = false
                        )
                    }
                    frescura.sincronizar()
                }
            }
        }
    }

    /**
     * Consulta al servidor si la venta en duda llegó a registrarse. Si coincide
     * con el carrito actual, se aplica como exitosa (vacía el carrito). Si la
     * huella ya registró otra venta con carrito distinto, se informa el
     * conflicto. Si no existe, se informa que no se registró (reintentar o
     * descartar). Un fallo de lectura no se confunde con "no existe": se avisa
     * sin descartar nada (R3/R19).
     */
    fun consultarVentaEnDuda() {
        val actual = leer()
        if (!actual.ventaEnDuda || actual.consultandoVentaEnDuda || actual.procesandoCobro) return
        val idIdem = actual.idempotenciaIdActual
        val sesionId = actual.estadoCaja.sesionId
        actualizar { it.copy(consultandoVentaEnDuda = true, error = null) }
        scope.launch {
            try {
                val res = try {
                    ventasRepository.consultarVentaPorIdempotencia(idIdem)
                } catch (e: Exception) {
                    Result.failure(e)
                }
                // Si el turno o la huella cambiaron mientras consultábamos, el
                // resultado ya no pertenece a esta venta: no se aplica a la nueva.
                if (leer().idempotenciaIdActual != idIdem || leer().estadoCaja.sesionId != sesionId) {
                    return@launch
                }
                // No se puede confundir "no existe" con "no se pudo leer" (R3/R19):
                // un fallo de red jamás debe afirmar que la venta no se registró.
                if (res.isFailure) {
                    actualizar {
                        it.copy(
                            error = "No se pudo verificar la venta (${res.exceptionOrNull()?.message ?: "sin conexión"}). No se descartó nada; reintenta cuando vuelva la señal."
                        )
                    }
                    return@launch
                }
                val ventaRecuperada = res.getOrNull()
                if (ventaRecuperada != null) {
                    val estadoActual = leer()
                    val mismoContrato = ContratoVenta.coincide(
                        itemsActuales = estadoActual.carrito,
                        itemsVenta = ventaRecuperada.items,
                        descuentoActual = estadoActual.descuentoTotalAplicado,
                        descuentoVenta = ventaRecuperada.descuento,
                        pagosActuales = estadoActual.lineasPago,
                        pagosVenta = ventaRecuperada.pagos,
                        clienteActual = estadoActual.cliente,
                        clienteVenta = ventaRecuperada.cliente,
                        cajaSesionActual = estadoActual.estadoCaja.sesionId,
                        cajaSesionVenta = ventaRecuperada.cajaSesionId
                    )
                    if (mismoContrato) {
                        val resDir = try {
                            GestorCobroPos.autoRegistrarClienteEnDirectorio(
                                clientesRepository,
                                ventaRecuperada,
                                estadoActual.directorioClientes
                            )
                        } catch (re: Exception) {
                            Result.failure(re)
                        }
                        val avisoRecuperado = resDir.exceptionOrNull()?.message?.let { "Cliente no quedó guardado ($it)." }
                        aplicarVentaExitosa(ventaRecuperada, null, avisoRecuperado)
                    } else {
                        actualizar {
                            it.copy(
                                error = "La venta anterior ya quedó guardada con otros datos. Descarta esta verificación; la venta guardada no se borra y tu canasta actual se conserva para empezar de nuevo."
                            )
                        }
                    }
                } else {
                    actualizar {
                        it.copy(
                            error = "No se registró la venta. Puedes reintentar o descartar."
                        )
                    }
                }
            } finally {
                actualizar { it.copy(consultandoVentaEnDuda = false) }
            }
        }
    }

    /**
     * Descarta la venta en duda sin perder trabajo ni ventas ya guardadas:
     * - Si la huella no tiene venta, la limpia para reintentar con una nueva.
     * - Si la huella ES esta misma venta, no la descarta: debe aplicarse con
     *   "Consultar" para no ocultar un cobro real.
     * - Si la huella pertenece a OTRA venta ya guardada, libera la huella sin
     *   tocar esa venta ni la canasta actual; al cobrar se genera una nueva.
     */
    fun descartarVentaEnDuda() {
        val actual = leer()
        if (!actual.ventaEnDuda || actual.consultandoVentaEnDuda || actual.procesandoCobro) return
        val idIdem = actual.idempotenciaIdActual
        val sesionId = actual.estadoCaja.sesionId
        actualizar { it.copy(consultandoVentaEnDuda = true, error = null) }
        scope.launch {
            try {
                val res = try {
                    ventasRepository.consultarVentaPorIdempotencia(idIdem)
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (leer().idempotenciaIdActual != idIdem || leer().estadoCaja.sesionId != sesionId) {
                    return@launch
                }
                if (res.isFailure) {
                    actualizar {
                        it.copy(error = "No se pudo verificar la venta (${res.exceptionOrNull()?.message ?: "sin conexión"}). No se descartó la huella.")
                    }
                    return@launch
                }
                val ventaRecuperada = res.getOrNull()
                if (ventaRecuperada != null) {
                    val estadoActual = leer()
                    val mismoContrato = ContratoVenta.coincide(
                        itemsActuales = estadoActual.carrito,
                        itemsVenta = ventaRecuperada.items,
                        descuentoActual = estadoActual.descuentoTotalAplicado,
                        descuentoVenta = ventaRecuperada.descuento,
                        pagosActuales = estadoActual.lineasPago,
                        pagosVenta = ventaRecuperada.pagos,
                        clienteActual = estadoActual.cliente,
                        clienteVenta = ventaRecuperada.cliente,
                        cajaSesionActual = estadoActual.estadoCaja.sesionId,
                        cajaSesionVenta = ventaRecuperada.cajaSesionId
                    )
                    if (mismoContrato) {
                        // La huella ES esta misma venta: descartarla sería ocultar
                        // una venta ya cobrada. Se aplica con "Consultar".
                        actualizar { it.copy(error = "Esta venta ya se registró. Usa 'Consultar' para aplicarla antes de descartar.") }
                    } else {
                        // La huella pertenece a OTRA venta ya guardada. La canasta
                        // actual no se tocó y recibe una huella nueva para cobrar.
                        val idNueva = "v_${UUID.randomUUID()}"
                        actualizar {
                            it.copy(
                                ventaEnDuda = false,
                                idempotenciaIdActual = idNueva,
                                error = "La venta anterior ya quedó registrada con otros datos. Tu canasta actual sigue intacta; puedes cobrarla de nuevo."
                            )
                        }
                        alPersistir()
                    }
                    return@launch
                }
                actualizar {
                    it.copy(
                        ventaEnDuda = false,
                        idempotenciaIdActual = "v_${UUID.randomUUID()}",
                        error = null
                    )
                }
                alPersistir()
            } finally {
                actualizar { it.copy(consultandoVentaEnDuda = false) }
            }
        }
    }

    private fun aplicarVentaExitosa(ventaCompletada: Venta, context: Context? = null, avisoCliente: String? = null) {
        GestorBorradorPos.limpiarBorrador(
            farmaciaId = SessionManager.clienteIdGarantizado,
            sucursalId = SessionManager.sucursalIdEfectiva,
            cajeroId = SessionManager.idCajera
        )
        frescura.limpiarCache()
        alCancelarDeshacer()

        // Foto de la impresora al momento del cobro (R3: la persona lo ve antes de decidir).
        var nombreImpresora = leer().impresoraNombre
        var hayImpresora = leer().tieneImpresora
        var btApagado = leer().bluetoothApagado
        if (context != null) {
            leerFotoImpresora(context)?.let { foto ->
                hayImpresora = foto.tieneImpresora
                nombreImpresora = foto.nombre
                btApagado = foto.bluetoothApagado
            }
        }
        val intentarImprimir = context != null

        // La pausa que originó este carrito se cierra cuando la venta ya quedó
        // registrada, aunque el consumo anterior haya fallado por red (R9/R26).
        val pausaOrigenIdAntesDelCobro = leer().pausaOrigenId
        alCancelarConsultaDoc()
        actualizar {
            it.copy(
                procesandoCobro = false,
                mostrarOverlayCobro = false,
                ventaExitosa = ventaCompletada,
                ventaEnDuda = false,
                consultandoVentaEnDuda = false,
                carrito = emptyList(),
                descuento = 0.0,
                canjearPuntosActivos = false,
                lineasPago = emptyList(),
                idempotenciaIdActual = "",
                pausaOrigenId = "",
                cliente = ClienteDeVenta(),
                itemEliminadoParaDeshacer = null,
                tokenDeshacerItem = 0L,
                tieneImpresora = hayImpresora,
                impresoraNombre = nombreImpresora,
                bluetoothApagado = btApagado,
                imprimiendoTicket = intentarImprimir,
                mensajeImpresion = null,
                errorImpresion = null,
                mensajeExito = "¡Venta ${ventaCompletada.numeroCompleto} registrada exitosamente!" +
                    (avisoCliente?.let { " $it" } ?: ""),
                resultadoConsultaDoc = null,
                consultandoDoc = false,
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                mapaDisponibilidad = emptyMap(),
                alertaItemProducto = null
            )
        }
        frescura.sincronizar()

        if (pausaOrigenIdAntesDelCobro.isNotBlank()) {
            // Cierre definitivo de la pausa que originó el carrito vendido. Si la
            // red falla aquí, la cola local y la purga la cierran al abrir la app.
            scope.launch {
                val res = ventasRepository.consumirPausa(pausaOrigenIdAntesDelCobro)
                if (res.isSuccess) {
                    VentaBorradorLocalStore.quitarPausaPendienteConsumo(
                        farmaciaId = SessionManager.clienteIdGarantizado,
                        sucursalId = SessionManager.sucursalIdEfectiva,
                        cajeroId = SessionManager.idCajera,
                        pausaId = pausaOrigenIdAntesDelCobro
                    )
                }
                ventasRepository.purgarPausasConsumidas()
            }
        }

        // Aviso al envío de facturación: la venta YA quedó guardada; el reintento
        // corre por su cuenta cuando haya red, sin bloquear el mostrador. El nombre
        // es único por farmacia: no duplica aunque se llame dos veces.
        if (context != null) {
            FacturacionEnvioWorker.encolarReintento(context, SessionManager.clienteIdGarantizado)
        }

        val farmaciaPostVenta = SessionManager.clienteIdGarantizado
        val sucursalPostVenta = SessionManager.sucursalIdEfectiva
        val productosVendidosIds = ventaCompletada.items.mapNotNull { it.productoId.takeIf { id -> id.isNotBlank() } }.distinct()
        if (farmaciaPostVenta.isNotBlank() && sucursalPostVenta.isNotBlank() && productosVendidosIds.isNotEmpty()) {
            scope.launch {
                com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                    .evaluarProductosPostOperacion(
                        farmaciaId = farmaciaPostVenta,
                        sucursalId = sucursalPostVenta,
                        productIds = productosVendidosIds
                    )
            }
        }

        // Boleta Bluetooth en segundo plano: la venta YA quedó guardada.
        // La persona ve "Enviando a la impresora…" y luego la verdad:
        // enviada (verifica el papel) o pendiente (reimprime en Ventas del día).
        // Fallar el papel jamás la pierde ni la duplica (R3). Nada de PDF.
        // El panel vuelve al mostrador a los 600ms o al primer toque; la impresión
        // sigue en segundo plano y el papel se reimprime en Ventas del día.
        if (context != null) {
            val ctxApp = context.applicationContext
            val ventaId = ventaCompletada.id
            scope.launch {
                val resImpresion = GestorCobroPos.imprimirComprobante(
                    context = ctxApp,
                    ventasRepository = ventasRepository,
                    venta = ventaCompletada,
                    ticketConfig = leer().posConfig.ticket
                )
                resImpresion.onSuccess {
                    actualizar { actual ->
                        if (actual.ventaExitosa?.id != ventaId) actual else actual.copy(
                            imprimiendoTicket = false,
                            mensajeImpresion = "enviado",
                            errorImpresion = null
                        )
                    }
                    // Enviar bytes no es imprimir: la pantalla dice "enviado" y
                    // espera la confirmación de la persona, no cierra sola.
                }.onFailure { err ->
                    // La causa real queda en el log para diagnóstico; en pantalla
                    // la verdad sin tecnicismos ni trabas.
                    val msg = if (ImpresionTickets.esSinImpresora(err)) {
                        ImpresionTickets.mensajeSinPrefijo(err)
                    } else {
                        err.message ?: "No se pudo imprimir. La venta quedó guardada."
                    }
                    Log.w(TAG, "Boleta no salió (venta $ventaId guardada): $msg")
                    actualizar { actual ->
                        if (actual.ventaExitosa?.id != ventaId) actual else actual.copy(
                            imprimiendoTicket = false,
                            mensajeImpresion = null,
                            errorImpresion = "pendiente"
                        )
                    }
                }
            }
        }
    }
}