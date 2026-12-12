package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.util.Log
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentaBorradorLocalStore
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.estadoOperativo
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.ESTADO_PAUSA_RECUPERANDO
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoOperativoTurno
import com.app.administradorfarmadon.ventas.compartido.modelo.VENTANA_RECUPERACION_VENTA_SUSPENDIDA_MS
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.GestorBorradorPos
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.ResultadoRecuperacionBorrador
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.suspendidas.logica.FusionSuspendidaPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ValidadorCobroPos
import com.app.administradorfarmadon.ventas.nuevaventa.sesion.logica.GestorSesionPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Dueño de las escuchas vivas del mostrador (R8: la pantalla muestra la verdad vigente).
 * Levanta y reanuda las lecturas (turno de caja, métodos de pago, pausadas, clientes,
 * emisor fiscal y reglas de la sede); ante un cambio de sede reinicia el mostrador.
 * Si una lectura falla, el aviso se ve en la franja: jamás queda oculto tras un log.
 */
internal class CoordinadorObservadoresPos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val cajaRepository: CajaRepository,
    private val metodosPagoRepository: MetodosPagoRepository,
    private val ventasRepository: VentasRepository,
    private val clientesRepository: ClientesRepository,
    private val facturacionConfigRepository: FacturacionConfigRepository,
    private val posConfigRepository: PosConfigRepository,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val frescura: VigilanteFrescuraPos,
    private val alTurnoCambiado: () -> Unit,
    private val alPersistir: () -> Unit,
    private val alLimpiarBorrador: () -> Boolean,
    private val alCancelarBusqueda: () -> Unit,
    private val alPosConfigActualizada: () -> Unit = {}
) {
    companion object {
        private const val TAG = "ObservadoresPos"
    }

    private val observadoresJobs = mutableListOf<Job>()
    private var sucursalObserverJob: Job? = null
    private var jobPosConfig: Job? = null

    // Cache reactivo para cálculo puro de Checklist (R1/R3/R8)
    private var ultimoEmisor: EmisorFiscal? = null

    fun iniciar() {
        observarCambiosDeSucursal()
        scope.launch {
            NetworkHealthMonitor.estadoFlow.collect { estadoRed ->
                actualizar { current ->
                    current.copy(
                        isOnline = estadoRed.tieneSalidaInternet,
                        conexionLenta = estadoRed.esConexionLenta
                    )
                }
            }
        }
        scope.launch {
            SessionManager.fidelizacionConfigFlow.collect { fidConfig ->
                actualizar { current ->
                    val actualizado = current.copy(
                        fidelizacionConfig = fidConfig,
                        canjearPuntosActivos = if (fidConfig.activo) current.canjearPuntosActivos else false
                    )
                    if (actualizado.canjearPuntosActivos != current.canjearPuntosActivos) {
                        ValidadorCobroPos.autoAjustarLineasPago(actualizado)
                    } else {
                        actualizado
                    }
                }
            }
        }
    }

    private fun observarCambiosDeSucursal() {
        sucursalObserverJob?.cancel()
        sucursalObserverJob = scope.launch {
            var ultimaSucursal: String? = null
            var ultimoCajero: String? = null
            combine(SessionManager.sucursalFlow, SessionManager.cajeroFlow) { suc, caj ->
                suc to caj
            }.collect { (sucursal, cajero) ->
                if (sucursal != ultimaSucursal || cajero != ultimoCajero) {
                    val esCambioReal = ultimaSucursal != null || ultimoCajero != null
                    ultimaSucursal = sucursal
                    ultimoCajero = cajero
                    if (esCambioReal) {
                        reiniciarPorCambioDeSucursal()
                    } else {
                        iniciarObservadores()
                    }
                }
            }
        }
    }

    private fun reiniciarPorCambioDeSucursal() {
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        frescura.cancelar()
        alCancelarBusqueda()
        frescura.limpiarCache()
        actualizar {
            it.copy(
                carrito = emptyList(),
                mapaDisponibilidad = emptyMap(),
                descuento = 0.0,
                lineasPago = emptyList(),
                busquedaTexto = "",
                buscando = false,
                resultadosBusqueda = emptyList(),
                busquedaTruncada = false,
                busquedaSinResultados = false,
                alertaItemProducto = null,
                cliente = ClienteDeVenta(),
                consultandoDoc = false,
                resultadoConsultaDoc = null,
                idempotenciaIdActual = "",
                ventaEnDuda = false,
                consultandoVentaEnDuda = false,
                errorFrescura = null,
                error = null,
                mensajeExito = "Cambiaste de sede: tu canasta anterior quedó guardada en el borrador.",
                pulsoDiaTickets = 0,
                pulsoDiaNeto = 0.0,
                pulsoDiaListo = false,
                imprimiendoTicket = false,
                mensajeImpresion = null,
                errorImpresion = null,
                cajaConsultada = false,
                cajaLecturaVigente = false,
                errorCaja = null,
                errorMetodosPago = null,
                metodosPagoLecturaVigente = false,
                errorSuspendidas = null,
                errorClientes = null,
                errorEmisor = null
            )
        }
        iniciarObservadores()
    }

    private fun iniciarObservadores() {
        val sucursalId = SessionManager.sucursalIdEfectiva
        val farmaciaId = SessionManager.clienteIdGarantizado
        val cajeroId = SessionManager.idCajera

        // 0. Reglas POS de la Sucursal
        if (sucursalId.isNotBlank()) {
            observarPosConfig(sucursalId)
        }

        // 1. Estado de Caja individual del cajero
        observadoresJobs += scope.launch {
            var ultimoSesionId: String? = null
            var ultimoEstadoOperativo: EstadoOperativoTurno? = null
            var borradorYaVerificado = false

            cajaRepository.observarEstadoCaja(cajeroId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando estado de caja: ${e.message}", e)
                    actualizar { it.copy(errorCaja = "No se pudo consultar el turno (${e.message ?: "sin conexión"}).", cajaLecturaVigente = false) }
                }
                .collect { nuevoEstado ->
                    val operNuevo = nuevoEstado.estadoOperativo
                    val cambioTurno = ultimoSesionId != null && ultimoSesionId != nuevoEstado.sesionId
                    val pasoANoOperativo = ultimoEstadoOperativo == EstadoOperativoTurno.OPERATIVO &&
                            operNuevo != EstadoOperativoTurno.OPERATIVO

                    if (cambioTurno || pasoANoOperativo || operNuevo == EstadoOperativoTurno.TURNO_VENCIDO) {
                        if (leer().carrito.isNotEmpty()) {
                            // Regla de POS: al cerrar el turno no se arrastra la
                            // canasta de la jornada anterior. Se borra el borrador
                            // local de ESTA cuenta y se vacía la pantalla; nada
                            // queda pendiente del turno que terminó.
                            alLimpiarBorrador()
                            alTurnoCambiado()
                            actualizar {
                                it.copy(
                                    error = null,
                                    mensajeExito = "El turno cerró: la canasta en curso se vació para no arrastrar productos de la jornada anterior."
                                )
                            }
                        }
                        // Reiniciar la bandera para que el nuevo turno verifique el borrador (Punto 1).
                        borradorYaVerificado = false
                    }

                    ultimoSesionId = nuevoEstado.sesionId
                    ultimoEstadoOperativo = operNuevo

                    actualizar {
                        it.copy(
                            estadoCaja = nuevoEstado,
                            errorCaja = null,
                            cajaConsultada = true,
                            cajaLecturaVigente = true
                        )
                    }
                    recalcularChecklist()

                    if (!borradorYaVerificado) {
                        borradorYaVerificado = true
                        if (operNuevo == EstadoOperativoTurno.OPERATIVO) {
                            verificarYRecuperarBorrador(nuevoEstado)
                            verificarYRecuperarRescate(nuevoEstado)
                        }
                        // Si no es operativo, el borrador no se toca todavía; cuando el
                        // turno vuelva a ser operativo se evalúa: los de jornadas
                        // anteriores se descartan solos y se anuncian en pantalla.
                    }
                }
        }

        // 1.5 Pulso del día (informativo): comprobantes de hoy con su neto real.
        // No bloquea nada ni muestra error en mostrador; si falla la escucha, la
        // franja simplemente no aparece (pulsoDiaListo = false).
        observadoresJobs += scope.launch {
            ventasRepository.observarVentasDelDia(cajeroId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando ventas del día (pulso): ${e.message}", e)
                    actualizar { it.copy(pulsoDiaListo = false) }
                }
                .collect { ventasHoy ->
                    val tickets = ventasHoy.size
                    val neto = ventasHoy.sumOf { it.totalNetoComprobante }
                    actualizar { it.copy(pulsoDiaTickets = tickets, pulsoDiaNeto = neto, pulsoDiaListo = true) }
                }
        }

        // 2. Métodos de Pago Activos de la Sucursal
        if (sucursalId.isNotBlank()) {
            observadoresJobs += scope.launch {
                metodosPagoRepository.observarMetodosPago(sucursalId)
                    .catch { e ->
                        Log.e(TAG, "Error escuchando métodos de pago: ${e.message}", e)
                        actualizar { it.copy(errorMetodosPago = "No se pudieron confirmar los métodos de pago (${e.message ?: "sin conexión"}).", metodosPagoLecturaVigente = false) }
                    }
                    .collect { lista ->
                        actualizar { it.copy(errorMetodosPago = null, metodosPagoLecturaVigente = true) }
                        val activas = lista.filter { m -> m.activa }
                        val idsActivas = activas.map { it.id }.toSet()
                        val tiposActivos = activas.map { it.tipoId }.toSet()

                        actualizar { state ->
                            val lineasDesactivadas = state.lineasPago.filterNot { linea ->
                                if (linea.instanciaId.isNotBlank()) linea.instanciaId in idsActivas
                                else linea.tipoId in tiposActivos
                            }

                            val avisoDesactivado = if (lineasDesactivadas.isNotEmpty()) {
                                val nombres = lineasDesactivadas.map { it.nombreMetodo.ifBlank { it.tipoId } }.distinct()
                                "El método de pago '${nombres.joinToString(", ")}' fue desactivado en la farmacia. Selecciona un método activo."
                            } else null

                            // La línea del método desactivado se retira, pero NO se fabrica
                            // otra: elegir el método es decisión de la cajera (R22/F2).
                            val lineasValidas = state.lineasPago.filterNot { it in lineasDesactivadas }

                            state.copy(
                                metodosPagoDisponibles = activas,
                                lineasPago = lineasValidas,
                                error = avisoDesactivado ?: state.error
                            )
                        }
                        recalcularChecklist()
                    }
            }
        }

        // 3. Ventas Suspendidas
        observadoresJobs += scope.launch {
            // Cierre de pausas cuyo consumo falló por red: se reintenta con la
            // sesión actual antes de pintar la lista. Nunca se toca una pausa ajena.
            val pendientes = VentaBorradorLocalStore.obtenerPausasPendientesConsumo(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                cajeroId = cajeroId
            )
            pendientes.forEach { idPausa ->
                val res = ventasRepository.consumirPausa(idPausa)
                if (res.isSuccess) {
                    VentaBorradorLocalStore.quitarPausaPendienteConsumo(
                        farmaciaId = farmaciaId,
                        sucursalId = sucursalId,
                        cajeroId = cajeroId,
                        pausaId = idPausa
                    )
                }
            }
            // Higiene al iniciar sesión: las pausas ya consumidas no deben
            // reaparecer ni contarse en el cierre de caja (R3/R9).
            ventasRepository.purgarPausasConsumidas()
            ventasRepository.observarSuspendidas(SessionManager.idCajera)
                .catch { e ->
                    Log.e(TAG, "Error escuchando suspendidas: ${e.message}", e)
                    actualizar { it.copy(errorSuspendidas = mensajeErrorSuspendidas(e)) }
                }
                .collect { suspList ->
                    val ahora = HoraServidor.ahoraMs()
                    val visibles = suspList.filter { susp ->
                        if (susp.estado != ESTADO_PAUSA_RECUPERANDO) true
                        else (ahora - susp.recuperandoEnMs) > VENTANA_RECUPERACION_VENTA_SUSPENDIDA_MS
                    }
                    actualizar { it.copy(ventasSuspendidas = visibles, errorSuspendidas = null) }
                }
        }

        // 4. Directorio de Clientes
        observadoresJobs += scope.launch {
            clientesRepository.observarClientes()
                .catch { e ->
                    Log.e(TAG, "Error escuchando directorio de clientes: ${e.message}", e)
                    actualizar { it.copy(errorClientes = "No se pudo cargar el directorio de clientes (${e.message ?: "sin conexión"}).") }
                }
                .collect { clientes ->
                    actualizar { it.copy(directorioClientes = clientes, errorClientes = null) }
                }
        }

        // 5. Facturación Electrónica SUNAT
        if (farmaciaId.isNotBlank()) {
            observadoresJobs += scope.launch {
                facturacionConfigRepository.observarEmisor(farmaciaId)
                    .catch { e ->
                        Log.e(TAG, "Error escuchando emisor fiscal: ${e.message}", e)
                        actualizar { it.copy(errorEmisor = "No se pudo confirmar el emisor fiscal (${e.message ?: "sin conexión"}).") }
                    }
                    .collect { emisor ->
                        ultimoEmisor = emisor
                        val completo = emisor?.estaCompleta == true
                        actualizar { it.copy(emisorCompleto = completo, errorEmisor = null) }
                        recalcularChecklist()
                    }
            }
        }
    }

    /**
     * Escucha las reglas del POS de la sede. Si la lectura falla (red/permiso), el aviso
     * se ve en la franja de estado del mostrador (R19/F6): no queda oculto tras un log ni
     * se sustituye por topes ficticios. Al cobrar, la operación se re-valida contra el
     * servidor (VentasRepository), así que un fallo de escucha jamás habilita topes falsos.
     */
    private fun observarPosConfig(sucursalId: String) {
        jobPosConfig?.cancel()
        jobPosConfig = scope.launch {
            posConfigRepository.observar(sucursalId)
                .catch { e ->
                    Log.e(TAG, "Error escuchando posConfig: ${e.message}", e)
                    actualizar {
                        it.copy(
                            errorLecturaPos = "No se pudieron leer las reglas de la sede (${e.message ?: "sin conexión"}). Reintenta para continuar."
                        )
                    }
                }
                .collect { config ->
                    actualizar { it.copy(posConfig = config, errorLecturaPos = null) }
                    recalcularChecklist()
                    // Las reglas de la sede cambian lo que el cliente puede
                    // fiar (interruptor maestro): recargar su cuenta.
                    alPosConfigActualizada()
                }
        }
    }

    /**
     * Reintenta las escuchas en vivo cuando una falló (p. ej. las reglas de la sede tras
     * un corte de red). NO vacía el carrito: solo reanuda las lecturas (R8/R14).
     */
    fun reconectar() {
        observadoresJobs.forEach { it.cancel() }
        observadoresJobs.clear()
        jobPosConfig?.cancel()
        actualizar {
            it.copy(
                errorCaja = null,
                cajaConsultada = false,
                cajaLecturaVigente = false,
                errorMetodosPago = null,
                metodosPagoLecturaVigente = false,
                errorSuspendidas = null,
                errorClientes = null,
                errorEmisor = null
            )
        }
        iniciarObservadores()
    }

    private fun recalcularChecklist() {
        val estado = leer()
        val checklistActualizado = GestorSesionPos.calcularChecklist(
            estadoCaja = estado.estadoCaja,
            posConfig = estado.posConfig,
            metodosActivos = estado.metodosPagoDisponibles,
            emisor = ultimoEmisor
        )

        actualizar {
            it.copy(
                checklist = checklistActualizado,
                emisorCompleto = ultimoEmisor?.estaCompleta == true,
                checklistCargado = true
            )
        }
    }

    /**
     * Rescate de una pausa que se estaba guardando en segundo plano cuando la
     * tablet cerró: al abrir se confirma por huella si la pausa llegó a la
     * nube; si llegó, el rescate se descarta; si no llegó, la venta vuelve al
     * carrito (fusión sin duplicar líneas, con revalidación fresca de stock,
     * precios y vencimientos).
     */
    private fun verificarYRecuperarRescate(estadoCaja: EstadoCaja = leer().estadoCaja) {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val cajeroId = SessionManager.idCajera
        if (farmaciaId.isBlank() || sucursalId.isBlank() || cajeroId.isBlank()) return
        if (estadoCaja.estadoOperativo != EstadoOperativoTurno.OPERATIVO) return
        scope.launch {
            val rescate = VentaBorradorLocalStore.obtenerRescateSuspendida(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                cajeroId = cajeroId
            ) ?: return@launch
            if (rescate.items.isEmpty()) {
                VentaBorradorLocalStore.limpiarRescateSuspendida(farmaciaId = farmaciaId, sucursalId = sucursalId, cajeroId = cajeroId)
                return@launch
            }
            // 1) ¿La pausa llegó al servidor? (documento determinístico por huella)
            val resPausa = ventasRepository.obtenerSuspendidaPorHuella(cajeroId, rescate.idempotenciaId)
            val pausa = resPausa.getOrNull()
            if (pausa != null) {
                VentaBorradorLocalStore.limpiarRescateSuspendida(farmaciaId = farmaciaId, sucursalId = sucursalId, cajeroId = cajeroId)
                actualizar { it.copy(mensajeExito = "Tu pausa «${pausa.nota.ifBlank { "Pausa" }}» está en Pausadas.") }
                return@launch
            }
            if (resPausa.isFailure) {
                // Sin red: se conserva el rescate y se reintenta en el próximo arranque.
                return@launch
            }
            // 2) No llegó: la venta vuelve al carrito con los datos frescos del servidor.
            val resFrescos = inventarioRepository.obtenerMoldesFrescos(
                farmaciaId, sucursalId, rescate.items.map { it.productoId }
            )
            if (resFrescos.isFailure) return@launch // Sin datos frescos no se adivina; se reintenta al abrir.
            val frescos = resFrescos.getOrThrow()
            frescura.mapaMoldes.clear()
            frescos.forEach { (id, molde) -> frescura.mapaMoldes[id] = molde }

            val revalidado = DisponibilidadStockPos.revalidarItemsPausados(
                items = rescate.items,
                moldesFrescos = frescos
            )
            if (revalidado.items.isEmpty()) {
                VentaBorradorLocalStore.limpiarRescateSuspendida(farmaciaId = farmaciaId, sucursalId = sucursalId, cajeroId = cajeroId)
                return@launch
            }
            val fusion = FusionSuspendidaPos.fusionar(itemsRescatados = revalidado.items, carritoActual = leer().carrito)
            val mapa = DisponibilidadStockPos.calcularMapaDisponibilidad(carrito = fusion, mapaProductos = frescura.mapaMoldes)
            val avisoCambios = buildList {
                if (revalidado.eliminados.isNotEmpty()) add("se retiraron ${revalidado.eliminados.size} sin stock")
                if (revalidado.ajustados.isNotEmpty()) add("se ajustaron ${revalidado.ajustados.size} a lo disponible")
                if (revalidado.preciosActualizados.isNotEmpty()) add("se actualizaron ${revalidado.preciosActualizados.size} precios")
            }.joinToString(". ")
            actualizar { actual ->
                val hayCarritoPrevio = actual.carrito.isNotEmpty()
                val subtotalRestaurado = kotlin.math.round(
                    revalidado.items.sumOf { it.precioUnitario * it.cantidad } * 100.0
                ) / 100.0
                val descuentoRestaurado = if (rescate.descuento >= subtotalRestaurado && subtotalRestaurado > 0.0) {
                    DisponibilidadStockPos.topeDescuentoPermitido(subtotalRestaurado, actual.posConfig)
                } else {
                    rescate.descuento
                }
                actual.copy(
                    carrito = fusion,
                    mapaDisponibilidad = mapa,
                    cliente = if (!hayCarritoPrevio) rescate.cliente else actual.cliente,
                    descuento = if (!hayCarritoPrevio) descuentoRestaurado else actual.descuento,
                    mensajeExito = if (avisoCambios.isBlank()) {
                        "Recuperamos la venta que se estaba pausando."
                    } else {
                        "Venta recuperada. $avisoCambios."
                    }
                )
            }
            alPersistir()
            alPosConfigActualizada()
            frescura.sincronizar()
            VentaBorradorLocalStore.limpiarRescateSuspendida(farmaciaId = farmaciaId, sucursalId = sucursalId, cajeroId = cajeroId)
        }
    }

    private fun verificarYRecuperarBorrador(estadoCaja: EstadoCaja = leer().estadoCaja) {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val cajeroId = SessionManager.idCajera
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return

        scope.launch {
            val res = GestorBorradorPos.recuperarBorrador(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId,
                cajeroId = cajeroId,
                estadoCaja = estadoCaja,
                posConfig = leer().posConfig,
                ventasRepository = ventasRepository,
                inventarioRepository = inventarioRepository,

                productosEnCarritoMap = frescura.mapaMoldes
            )

            when (res) {
                is ResultadoRecuperacionBorrador.SinBorrador -> Unit
                is ResultadoRecuperacionBorrador.FalloLectura -> {
                    actualizar { it.copy(error = res.motivo) }
                }
                is ResultadoRecuperacionBorrador.VentaYaRegistrada -> {
                    actualizar { actual ->
                        val base = if (actual.carrito.isEmpty() && actual.busquedaTexto.isBlank()) {
                            actual.limpiarVentaActual()
                        } else {
                            // La persona ya empezó una venta nueva: no se la borra.
                            actual
                        }
                        base.copy(mensajeExito = res.mensajeExito)
                    }
                }
                is ResultadoRecuperacionBorrador.BorradorDescartadoPorOtroDia -> {
                    // No se arrastró nada: se empieza limpio y se anuncia.
                    actualizar { it.copy(mensajeExito = res.motivo) }
                }
                is ResultadoRecuperacionBorrador.Descartado -> {
                    actualizar { actual ->
                        val base = if (actual.carrito.isEmpty() && actual.busquedaTexto.isBlank()) {
                            actual.limpiarVentaActual()
                        } else {
                            // La persona ya empezó una venta nueva: no se la borra.
                            actual
                        }
                        base.copy(error = res.motivo)
                    }
                    frescura.sincronizar()
                }
                is ResultadoRecuperacionBorrador.Exito -> {
                    var recuperacionAplicada = false
                    actualizar { actual ->
                        // Se decide dentro de la actualización atómica y se vuelve a
                        // evaluar si hay contención; el último valor manda (R26).
                        recuperacionAplicada = actual.carrito.isEmpty() && actual.busquedaTexto.isBlank()
                        if (!recuperacionAplicada) {
                            // La recuperación llegó tarde y ya hay una venta nueva en curso:
                            // se conserva intacta y se avisa sin pisarla (R14/R26).
                            // La pausa de origen NO se consume aquí: sigue siendo la
                            // copia de seguridad de la canasta que no se pudo aplicar.
                            actual.copy(
                                error = if (res.pausaOrigenId.isNotBlank()) {
                                    "Se encontró una canasta anterior, pero ya tienes una venta en curso. No se tocó tu venta actual; la canasta anterior sigue en la lista de pausas."
                                } else {
                                    "Se encontró una canasta anterior, pero ya tienes una venta en curso. No se tocó tu venta actual."
                                }
                            )
                        } else {
                            ValidadorCobroPos.autoAjustarLineasPago(
                                actual.limpiarVentaActual().copy(
                                    carrito = res.items,
                                    mapaDisponibilidad = res.mapaDisponibilidad,
                                    cliente = res.cliente,
                                    descuento = res.descuento,
                                    idempotenciaIdActual = res.idempotenciaId,
                                    pausaOrigenId = res.pausaOrigenId,
                                    mensajeExito = res.mensajeExito,
                                    error = res.error
                                )
                            )
                        }
                    }
                    // Si no se aplicó, no se persiste ni se consume la pausa: así
                    // una búsqueda nueva no borra la canasta anterior que todavía
                    // se conserva en la lista de pausas (R3/R9). La pausa de origen
                    // solo se cierra cuando su canasta ya quedó aplicada en esta tablet.
                    if (recuperacionAplicada) {
                        alPersistir()
                        // El borrador trajo cliente: su cuenta se recarga ya.
                        alPosConfigActualizada()
                        if (res.pausaOrigenId.isNotBlank()) {
                            ventasRepository.consumirPausa(res.pausaOrigenId)
                            ventasRepository.purgarPausasConsumidas()
                        }
                    }
                    frescura.sincronizar()
                }
            }
        }
    }

    /**
     * Traduce el fallo del escucha de pausas a una frase humana. La lista se
     * reintenta con el botón REINTENTAR o al volver a abrir la pantalla.
     */
    private fun mensajeErrorSuspendidas(causa: Throwable?): String {
        val texto = causa?.message.orEmpty().lowercase()
        return when {
            texto.contains("permission") || texto.contains("permission_denied") ->
                "Tu usuario no tiene permiso para ver las ventas en pausa de esta sucursal. Pide apoyo al administrador."
            texto.contains("unavailable") || texto.contains("network") ||
                texto.contains("timeout") || texto.contains("connection") ||
                texto.contains("failed to get document") ->
                "No pudimos conectar con la nube para cargar tus ventas en pausa. Revisa tu conexión y toca REINTENTAR."
            else ->
                "No pudimos cargar tus ventas en pausa. Toca REINTENTAR para volver a intentarlo."
        }
    }
}