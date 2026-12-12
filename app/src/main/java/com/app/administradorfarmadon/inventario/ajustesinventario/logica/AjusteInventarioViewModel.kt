package com.app.administradorfarmadon.inventario.ajustesinventario.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePendienteStore
import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePersistido
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.compras.casos.AplicarIngresoNoCompra
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Ajuste de inventario NO comercial (muestras, donaciones, mermas, etc.).
 * Proceso separado de la compra: no crea factura, no toca pedidos ni cuentas por pagar.
 */
class AjusteInventarioViewModel @JvmOverloads constructor(
    private val aplicarIngresoNoCompra: AplicarIngresoNoCompra = AplicarIngresoNoCompra(),
    private val aplicarSalidaAjuste: AplicarSalidaAjuste = AplicarSalidaAjuste()
) : ViewModel() {

    /**
     * Identidad congelada de un intento de ajuste (R9): se reutiliza hasta que
     * la nube responda de forma definitiva.
     */
    private data class IdentidadIntento(
        val idem: String,
        val farmaciaId: String,
        val productoId: String,
        val sucursalId: String
    )

    /**
     * Intento sin confirmar que sobrevive a la pantalla (R26): si la red se
     * cortó o la nube no respondió, salir y volver al mismo producto NO puede
     * abrir la puerta a un ajuste duplicado.
     *
     * @param reintentable Verdadero cuando repetirlo con la misma identidad
     *   sigue siendo seguro; falso en un conflicto, que solo se resuelve
     *   cerrando y revisando el kardex.
     */
    private data class IntentoEnDuda(
        val esSalida: Boolean,
        val identidad: IdentidadIntento,
        val mensajeError: String,
        val reintentable: Boolean,
        val repetir: () -> Unit
    )

    /** Intentos sin confirmar por flujo, farmacia, producto y sede. */
    private val intentosEnDuda = mutableMapOf<String, IntentoEnDuda>()

    /** Intento en duda que corresponde al aviso visible (botón Reintentar). */
    private var dudaVisible: IntentoEnDuda? = null
    private var selloExito = 0
    private var generacionContexto = 0

    private val _state = MutableStateFlow(AjusteInventarioUiState())
    val state: StateFlow<AjusteInventarioUiState> = _state.asStateFlow()

    /**
     * Abre el diálogo de ajuste para un producto, con estado limpio.
     *
     * Limpia la pantalla anterior y suelta los conflictos ya cerrados; los
     * intentos sin confirmar sobreviven para reanudarse con la misma identidad
     * (R26). Además invalida el contexto anterior: si había un guardado en
     * vuelo, su respuesta tardía se descarta y jamás pinta la pantalla del
     * producto nuevo.
     *
     * @param producto Producto que se va a ajustar.
     */
    fun abrir(producto: MoldeProductos) {
        generacionContexto += 1
        depurarConflictosCerrados()
        dudaVisible = null
        selloExito = 0
        _state.update {
            it.copy(
                producto = producto,
                mostrandoDialogo = true,
                procesando = false,
                mensajeError = null,
                exito = false,
                reintentoDisponible = false,
                errorRequiereReabrir = false,
                mensajeAviso = null
            )
        }
    }

    fun cerrar() {
        if (_state.value.procesando) return
        _state.update { it.copy(mostrandoDialogo = false) }
    }

    /**
     * Publica un aviso no bloqueante para la persona (espera al guardado, el
     * lote cambió). El aviso sobrevive al giro y lo cierra la persona.
     *
     * @param mensaje Texto claro y humano.
     */
    fun avisar(mensaje: String) {
        _state.update { it.copy(mensajeAviso = mensaje) }
    }

    /** Cierra el aviso no bloqueante cuando la persona ya lo leyó. */
    fun limpiarAviso() {
        _state.update { it.copy(mensajeAviso = null) }
    }

    /**
     * Limpia el error visible para que la persona corrija sin reenviar lo mismo.
     *
     * La identidad congelada NO se libera aquí: si el intento quedó en duda, un
     * guardado nuevo con identidad nueva podría duplicar. El choque real se
     * resuelve cerrando y volviendo a empezar.
     */
    fun limpiarError() {
        _state.update {
            it.copy(
                mensajeError = null,
                reintentoDisponible = false,
                errorRequiereReabrir = false
            )
        }
    }

    /**
     * Al salir del registro se limpia la pantalla: la próxima vez arranca desde
     * la decisión. Los intentos sin confirmar SE CONSERVAN para reanudarse con
     * la misma identidad al volver al producto y jamás duplicar (R26); los
     * conflictos ya cerrados se sueltan. También invalida el contexto para que
     * una respuesta tardía no pinte la pantalla nueva.
     */
    fun reiniciar() {
        generacionContexto += 1
        depurarConflictosCerrados()
        dudaVisible = null
        selloExito = 0
        _state.update { AjusteInventarioUiState() }
    }

    /**
     * Reanuda un intento sin confirmar al volver al producto (R26).
     *
     * Si este producto y sede dejaron un intento sin respuesta definitiva,
     * vuelve a ofrecer el reintento con la MISMA identidad: la nube reconoce la
     * operación y jamás la duplica. También rescata del dispositivo el intento
     * que sobrevivió al cierre de la app.
     *
     * @param producto Producto cuya ficha se acaba de abrir.
     * @param esSalida Verdadero para salida, falso para entrada.
     */
    fun reanudarDuda(producto: MoldeProductos, esSalida: Boolean) {
        if (producto.indice.isBlank() || _state.value.procesando || _state.value.mensajeError != null) return
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val clave = claveDuda(esSalida, farmaciaId, producto.indice, sucursalId)
        val enMemoria = intentosEnDuda[clave]?.takeIf { it.reintentable }
        val intento = enMemoria
            ?: intentoDesdeDispositivo(producto, esSalida, farmaciaId, sucursalId)
            ?: return
        intentosEnDuda[clave] = intento
        dudaVisible = intento
        _state.update {
            it.copy(
                mensajeError = intento.mensajeError,
                reintentoDisponible = true,
                errorRequiereReabrir = false
            )
        }
    }

    /**
     * Indica si este producto y sede ya tienen un intento sin confirmar.
     *
     * Se consulta antes de un guardado nuevo para no borrar esa identidad si
     * el intento actual termina en un rechazo local (R9, R26).
     *
     * @param esSalida Verdadero para salida, falso para entrada.
     * @param productoId Producto dueño del intento.
     * @return Verdadero si hay una duda en memoria o en el dispositivo.
     */
    private fun hayDudaPara(esSalida: Boolean, productoId: String): Boolean {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        return intentosEnDuda.containsKey(claveDuda(esSalida, farmaciaId, productoId, sucursalId)) ||
            IntentoAjustePendienteStore.buscar(esSalida, farmaciaId, productoId, sucursalId) != null
    }

    /**
     * Acompaña un rechazo con el recordatorio de que el intento anterior sigue
     * sin confirmarse, para que nadie registre dos veces la misma mercancía.
     */
    private fun mensajeConDudaPrevia(texto: String, dudaPrevia: Boolean): String =
        if (dudaPrevia) "$texto$MENSAJE_DUDA_PREVIA" else texto

    /**
     * Identidad del intento (R9, R26): si el mismo producto y sede tienen un
     * intento sin confirmar, se reutiliza su identidad aunque la persona edite
     * cantidad o motivo; si no, nace una nueva.
     *
     * Congelada, el servidor responde "ya aplicada" (mismo contenido) o
     * "conflicto" (contenido editado) y jamás duplica. Se libera solo cuando la
     * nube confirma el resultado (aplicada o conflicto); un rechazo local no
     * borra una duda anterior.
     *
     * @param esSalida Verdadero para salida, falso para entrada.
     * @param productoId Producto dueño del intento.
     * @return La identidad a usar en este intento.
     */
    private fun identidadPara(esSalida: Boolean, productoId: String): IdentidadIntento {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        intentosEnDuda[claveDuda(esSalida, farmaciaId, productoId, sucursalId)]?.let { return it.identidad }
        // Si la app se cerró a mitad de camino, la duda queda en el dispositivo:
        // se rescata su identidad para que la nube reconozca el intento.
        val persistido = IntentoAjustePendienteStore.buscar(esSalida, farmaciaId, productoId, sucursalId)
        if (persistido != null) {
            return IdentidadIntento(persistido.idem, farmaciaId, productoId, sucursalId)
        }
        return IdentidadIntento(UUID.randomUUID().toString(), farmaciaId, productoId, sucursalId)
    }

    /**
     * Anota un intento sin respuesta definitiva: queda disponible para repetirse
     * con la misma identidad, en memoria y en el dispositivo, hasta que la nube
     * lo resuelva.
     */
    private fun anotarDuda(
        esSalida: Boolean,
        identidad: IdentidadIntento,
        mensaje: String,
        loteNumero: String,
        cantidad: Double,
        tipo: String,
        motivo: String,
        repetir: () -> Unit,
        vencimiento: String = "",
        costoUnitario: Double = 0.0
    ) {
        val intento = IntentoEnDuda(
            esSalida = esSalida,
            identidad = identidad,
            mensajeError = mensaje,
            reintentable = true,
            repetir = repetir
        )
        intentosEnDuda[claveDuda(esSalida, identidad)] = intento
        dudaVisible = intento
        IntentoAjustePendienteStore.guardar(
            IntentoAjustePersistido(
                esSalida = esSalida,
                idem = identidad.idem,
                farmaciaId = identidad.farmaciaId,
                productoId = identidad.productoId,
                sucursalId = identidad.sucursalId,
                mensajeError = mensaje,
                loteNumero = loteNumero,
                cantidad = cantidad,
                tipo = tipo,
                motivo = motivo,
                vencimiento = vencimiento,
                costoUnitario = costoUnitario
            )
        )
    }

    /**
     * Anota un conflicto: la nube ya tiene un intento con esta identidad y otros
     * datos. La identidad se conserva mientras la pantalla siga abierta
     * (liberarla duplicaría) y se suelta al cerrar, sin ofrecer reintento.
     */
    private fun anotarConflicto(esSalida: Boolean, identidad: IdentidadIntento) {
        val intento = IntentoEnDuda(
            esSalida = esSalida,
            identidad = identidad,
            mensajeError = MENSAJE_CONFLICTO_AJUSTE,
            reintentable = false,
            repetir = {}
        )
        intentosEnDuda[claveDuda(esSalida, identidad)] = intento
        dudaVisible = null
        IntentoAjustePendienteStore.eliminar(
            esSalida,
            identidad.farmaciaId,
            identidad.productoId,
            identidad.sucursalId
        )
    }

    /**
     * Respuesta definitiva de la nube: el intento de este producto y sede quedó
     * resuelto y su identidad se libera.
     */
    private fun finalizarDuda(esSalida: Boolean, identidad: IdentidadIntento) {
        val clave = claveDuda(esSalida, identidad)
        intentosEnDuda.remove(clave)
        if (dudaVisible?.let { claveDuda(it.esSalida, it.identidad) } == clave) {
            dudaVisible = null
        }
        IntentoAjustePendienteStore.eliminar(
            esSalida,
            identidad.farmaciaId,
            identidad.productoId,
            identidad.sucursalId
        )
    }

    /** Suelta los conflictos cerrados: solo se resuelven cerrando y revisando el kardex. */
    private fun depurarConflictosCerrados() {
        intentosEnDuda.values.removeAll { !it.reintentable }
    }

    /**
     * Rescata del dispositivo un intento sin confirmar que sobrevivió al cierre
     * de la app y lo deja listo para reintentarse con la misma identidad.
     */
    private fun intentoDesdeDispositivo(
        producto: MoldeProductos,
        esSalida: Boolean,
        farmaciaId: String,
        sucursalId: String
    ): IntentoEnDuda? {
        val persistido = IntentoAjustePendienteStore.buscar(esSalida, farmaciaId, producto.indice, sucursalId)
            ?: return null
        val repetir: () -> Unit = if (esSalida) {
            { registrarSalida(producto, persistido.loteNumero, persistido.cantidad, persistido.tipo, persistido.motivo) }
        } else {
            {
                registrarEntrada(
                    producto,
                    persistido.loteNumero,
                    persistido.vencimiento,
                    persistido.cantidad,
                    persistido.tipo,
                    persistido.motivo,
                    persistido.costoUnitario
                )
            }
        }
        return IntentoEnDuda(
            esSalida = esSalida,
            identidad = IdentidadIntento(
                persistido.idem,
                persistido.farmaciaId,
                persistido.productoId,
                persistido.sucursalId
            ),
            mensajeError = persistido.mensajeError,
            reintentable = true,
            repetir = repetir
        )
    }

    /** Clave de la duda: flujo, farmacia, producto y sede. */
    private fun claveDuda(esSalida: Boolean, farmaciaId: String, productoId: String, sucursalId: String): String =
        "${if (esSalida) "S" else "E"}|$farmaciaId|$productoId|$sucursalId"

    /** Clave de la duda a partir de su identidad. */
    private fun claveDuda(esSalida: Boolean, identidad: IdentidadIntento): String =
        claveDuda(esSalida, identidad.farmaciaId, identidad.productoId, identidad.sucursalId)

    /**
     * Registra una entrada de ajuste (muestra, donación, sobrante, carga inicial).
     *
     * Conserva la identidad del intento hasta una respuesta definitiva y, al
     * terminar con éxito, programa un cierre que solo se cumple si esta sigue
     * siendo la operación actual (un guardado nuevo cancela el cierre viejo).
     *
     * @param producto Producto que recibe la mercadería.
     * @param loteNumero Número de lote ingresado.
     * @param vencimiento Vencimiento "MM/AAAA" del lote.
     * @param cantidad Cantidad que entra.
     * @param tipo Tipo de ajuste.
     * @param motivo Motivo visible en el kardex.
     * @param costoUnitario Costo unitario (solo carga inicial).
     * @param onSuccess Aviso inmediato al confirmarse el guardado.
     */
    fun registrarEntrada(
        producto: MoldeProductos,
        loteNumero: String,
        vencimiento: String,
        cantidad: Double,
        tipo: String,
        motivo: String,
        costoUnitario: Double = 0.0,
        onSuccess: () -> Unit = {}
    ) {
        // R3: el producto llega por parámetro desde la pantalla que lo tiene en la mano.
        // Jamás depender de un estado cargado por alguien más: si falta, el error es visible.
        if (producto.indice.isBlank()) {
            _state.update { it.copy(mensajeError = "No se pudo identificar el producto. Cierra y vuelve a abrir la ficha.", exito = false, reintentoDisponible = false, errorRequiereReabrir = true, mensajeAviso = null) }
            return
        }
        val p = producto
        if (_state.value.procesando) return
        val dudaPrevia = hayDudaPara(esSalida = false, productoId = p.indice)
        val identidad = identidadPara(esSalida = false, productoId = p.indice)
        dudaVisible = null
        val repetir = {
            registrarEntrada(p, loteNumero, vencimiento, cantidad, tipo, motivo, costoUnitario, onSuccess)
        }
        val generacionCapturada = generacionContexto
        _state.update {
            it.copy(
                procesando = true,
                mensajeError = null,
                exito = false,
                reintentoDisponible = false,
                errorRequiereReabrir = false,
                mensajeAviso = null
            )
        }
        viewModelScope.launch {
            val cmd = ComandoOperacionCompras.IngresoNoCompra(
                operacionId = identidad.idem,
                farmaciaId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                usuarioEmail = SessionManager.email,
                usuarioNombre = SessionManager.nombreUsuario,
                productId = p.indice,
                productoNombre = p.nombre,
                empaque = p.empaque,
                loteNumero = loteNumero,
                vencimiento = vencimiento,
                cantidad = cantidad,
                tipo = tipo,
                motivo = motivo,
                costoUnitario = costoUnitario,
                usuarioRol = SessionManager.rol
            )
            val res = aplicarIngresoNoCompra.ejecutar(cmd)
            if (!respuestaContextoVigente(generacionCapturada, generacionContexto)) return@launch
            _state.update { it.copy(mensajeAviso = null) }
            when (res) {
                is ResultadoOperacionFinanciera.Aplicada,
                is ResultadoOperacionFinanciera.YaAplicada -> {
                    finalizarDuda(false, identidad)
                    selloExito += 1
                    val selloActual = selloExito
                    _state.update { it.copy(procesando = false, mensajeError = null, exito = true, reintentoDisponible = false, errorRequiereReabrir = false) }
                    viewModelScope.launch {
                        delay(1800)
                        if (!respuestaContextoVigente(generacionCapturada, generacionContexto)) return@launch
                        val estado = _state.value
                        if (cierreExitoVigente(selloActual, selloExito, estado.exito, estado.procesando)) {
                            _state.update { it.copy(exito = false, mostrandoDialogo = false) }
                        }
                    }
                    onSuccess()
                    val farmaciaPost = SessionManager.clienteIdGarantizado
                    val sucursalPost = SessionManager.sucursalIdEfectiva
                    if (farmaciaPost.isNotBlank() && sucursalPost.isNotBlank()) {
                        viewModelScope.launch {
                            com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                                .evaluarProductosPostOperacion(farmaciaPost, sucursalPost, listOf(p.indice))
                        }
                    }
                }
                is ResultadoOperacionFinanciera.Conflicto -> {
                    // Contenido editado sobre intento ya registrado: la identidad
                    // SIGUE congelada (liberarla duplicaría) y se orienta al kardex.
                    anotarConflicto(false, identidad)
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = MENSAJE_CONFLICTO_AJUSTE, reintentoDisponible = false, errorRequiereReabrir = true) }
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> {
                    // Un rechazo local no confirma el intento anterior: su identidad
                    // se conserva para que un guardado corregido siga siendo el mismo.
                    val aviso = TraductorErroresHumanos.traducir(res.error, "registrar el ajuste")
                    val texto = mensajeConDudaPrevia(aviso.texto(), dudaPrevia)
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = texto, reintentoDisponible = false, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> {
                    val texto = TraductorErroresHumanos.traducir(res.error, "registrar el ajuste").texto()
                    anotarDuda(
                        esSalida = false,
                        identidad = identidad,
                        mensaje = texto,
                        loteNumero = loteNumero,
                        cantidad = cantidad,
                        tipo = tipo,
                        motivo = motivo,
                        repetir = repetir,
                        vencimiento = vencimiento,
                        costoUnitario = costoUnitario
                    )
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = texto, reintentoDisponible = true, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.Pendiente -> {
                    anotarDuda(
                        esSalida = false,
                        identidad = identidad,
                        mensaje = res.mensaje,
                        loteNumero = loteNumero,
                        cantidad = cantidad,
                        tipo = tipo,
                        motivo = motivo,
                        repetir = repetir,
                        vencimiento = vencimiento,
                        costoUnitario = costoUnitario
                    )
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = res.mensaje, reintentoDisponible = true, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.Desconocido -> {
                    // Sin confirmar: el intento SE CONSERVA para que el reintento use la
                    // misma identidad y la nube reconozca la operación en vez de duplicarla.
                    val aviso = TraductorErroresHumanos.pendienteSinConfirmar(res.motivo, "el ajuste")
                    anotarDuda(
                        esSalida = false,
                        identidad = identidad,
                        mensaje = aviso.texto(),
                        loteNumero = loteNumero,
                        cantidad = cantidad,
                        tipo = tipo,
                        motivo = motivo,
                        repetir = repetir,
                        vencimiento = vencimiento,
                        costoUnitario = costoUnitario
                    )
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = aviso.texto(), reintentoDisponible = true, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.Cancelada -> {
                    val texto = mensajeConDudaPrevia(res.motivo, dudaPrevia)
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = texto, reintentoDisponible = false, errorRequiereReabrir = false) }
                }
            }
        }
    }

    /**
     * Registra una salida de ajuste (merma, daño, pérdida, error de conteo).
     *
     * Conserva la identidad del intento hasta una respuesta definitiva y, al
     * terminar con éxito, programa un cierre que solo se cumple si esta sigue
     * siendo la operación actual (un guardado nuevo cancela el cierre viejo).
     *
     * @param producto Producto dueño del lote.
     * @param loteNumero Número de lote del que sale.
     * @param cantidad Cantidad que sale.
     * @param tipo Tipo de ajuste.
     * @param motivo Motivo visible en el kardex.
     * @param onSuccess Aviso inmediato al confirmarse el guardado.
     */
    fun registrarSalida(
        producto: MoldeProductos,
        loteNumero: String,
        cantidad: Double,
        tipo: String,
        motivo: String,
        onSuccess: () -> Unit = {}
    ) {
        if (producto.indice.isBlank()) {
            _state.update { it.copy(mensajeError = "No se pudo identificar el producto. Cierra y vuelve a abrir la ficha.", exito = false, reintentoDisponible = false, errorRequiereReabrir = true, mensajeAviso = null) }
            return
        }
        val p = producto
        if (_state.value.procesando) return
        val dudaPrevia = hayDudaPara(esSalida = true, productoId = p.indice)
        val identidad = identidadPara(esSalida = true, productoId = p.indice)
        dudaVisible = null
        val repetir = { registrarSalida(p, loteNumero, cantidad, tipo, motivo, onSuccess) }
        val generacionCapturada = generacionContexto
        _state.update {
            it.copy(
                procesando = true,
                mensajeError = null,
                exito = false,
                reintentoDisponible = false,
                errorRequiereReabrir = false,
                mensajeAviso = null
            )
        }
        viewModelScope.launch {
            val cmd = ComandoOperacionCompras.SalidaAjuste(
                operacionId = identidad.idem,
                farmaciaId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                usuarioEmail = SessionManager.email,
                usuarioNombre = SessionManager.nombreUsuario,
                productId = p.indice,
                productoNombre = p.nombre,
                loteNumero = loteNumero,
                cantidad = cantidad,
                tipo = tipo,
                motivo = motivo,
                usuarioRol = SessionManager.rol
            )
            val res = aplicarSalidaAjuste.ejecutar(cmd)
            if (!respuestaContextoVigente(generacionCapturada, generacionContexto)) return@launch
            _state.update { it.copy(mensajeAviso = null) }
            when (res) {
                is ResultadoOperacionFinanciera.Aplicada,
                is ResultadoOperacionFinanciera.YaAplicada -> {
                    finalizarDuda(true, identidad)
                    selloExito += 1
                    val selloActual = selloExito
                    _state.update { it.copy(procesando = false, mensajeError = null, exito = true, reintentoDisponible = false, errorRequiereReabrir = false) }
                    viewModelScope.launch {
                        delay(1800)
                        if (!respuestaContextoVigente(generacionCapturada, generacionContexto)) return@launch
                        val estado = _state.value
                        if (cierreExitoVigente(selloActual, selloExito, estado.exito, estado.procesando)) {
                            _state.update { it.copy(exito = false, mostrandoDialogo = false) }
                        }
                    }
                    onSuccess()
                    val farmaciaPost = SessionManager.clienteIdGarantizado
                    val sucursalPost = SessionManager.sucursalIdEfectiva
                    if (farmaciaPost.isNotBlank() && sucursalPost.isNotBlank()) {
                        viewModelScope.launch {
                            com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher
                                .evaluarProductosPostOperacion(farmaciaPost, sucursalPost, listOf(p.indice))
                        }
                    }
                }
                is ResultadoOperacionFinanciera.Conflicto -> {
                    // Contenido editado sobre intento ya registrado: la identidad
                    // SIGUE congelada (liberarla duplicaría) y se orienta al kardex.
                    anotarConflicto(true, identidad)
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = MENSAJE_CONFLICTO_AJUSTE, reintentoDisponible = false, errorRequiereReabrir = true) }
                }
                is ResultadoOperacionFinanciera.ErrorPermanente -> {
                    // Un rechazo local no confirma el intento anterior: su identidad
                    // se conserva para que un guardado corregido siga siendo el mismo.
                    val aviso = TraductorErroresHumanos.traducir(res.error, "registrar el ajuste")
                    val texto = mensajeConDudaPrevia(aviso.texto(), dudaPrevia)
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = texto, reintentoDisponible = false, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.ErrorReintentable -> {
                    val texto = TraductorErroresHumanos.traducir(res.error, "registrar el ajuste").texto()
                    anotarDuda(
                        esSalida = true,
                        identidad = identidad,
                        mensaje = texto,
                        loteNumero = loteNumero,
                        cantidad = cantidad,
                        tipo = tipo,
                        motivo = motivo,
                        repetir = repetir
                    )
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = texto, reintentoDisponible = true, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.Pendiente -> {
                    anotarDuda(
                        esSalida = true,
                        identidad = identidad,
                        mensaje = res.mensaje,
                        loteNumero = loteNumero,
                        cantidad = cantidad,
                        tipo = tipo,
                        motivo = motivo,
                        repetir = repetir
                    )
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = res.mensaje, reintentoDisponible = true, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.Desconocido -> {
                    // Sin confirmar: el intento SE CONSERVA para que el reintento use la
                    // misma identidad y la nube reconozca la operación en vez de duplicarla.
                    val aviso = TraductorErroresHumanos.pendienteSinConfirmar(res.motivo, "el ajuste")
                    anotarDuda(
                        esSalida = true,
                        identidad = identidad,
                        mensaje = aviso.texto(),
                        loteNumero = loteNumero,
                        cantidad = cantidad,
                        tipo = tipo,
                        motivo = motivo,
                        repetir = repetir
                    )
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = aviso.texto(), reintentoDisponible = true, errorRequiereReabrir = false) }
                }
                is ResultadoOperacionFinanciera.Cancelada -> {
                    val texto = mensajeConDudaPrevia(res.motivo, dudaPrevia)
                    _state.update { it.copy(procesando = false, exito = false, mensajeError = texto, reintentoDisponible = false, errorRequiereReabrir = false) }
                }
            }
        }
    }

    /**
     * Reintenta el intento en duda visible con la MISMA identidad.
     *
     * Si la nube ya lo había guardado, responde "ya aplicada" y la idempotencia
     * impide duplicar stock, lotes o merma.
     */
    fun reintentar() {
        dudaVisible?.takeIf { it.reintentable }?.repetir?.invoke()
    }
}

/**
 * Decide si el cierre automático por éxito sigue vigente.
 *
 * Solo cierra cuando el éxito en pantalla es el de la operación actual (mismo
 * sello), nadie empezó otro guardado y el éxito sigue visible. Un guardado
 * nuevo cancela el cierre viejo para no cerrar su propia pantalla.
 *
 * @param selloProgramado Sello de la operación que programó el cierre.
 * @param selloActual Sello de la operación actual.
 * @param exito Verdadero si el éxito sigue en pantalla.
 * @param procesando Verdadero si hay un guardado en curso.
 * @return Verdadero cuando corresponde cerrar ahora.
 */
internal fun cierreExitoVigente(
    selloProgramado: Int,
    selloActual: Int,
    exito: Boolean,
    procesando: Boolean
): Boolean = selloProgramado == selloActual && exito && !procesando

/**
 * Decide si la respuesta de un guardado pertenece al contexto actual.
 *
 * Cada guardado captura la generación vigente al arrancar; abrir otro
 * producto o reiniciar avanza la generación e invalida lo anterior. Si la
 * generación cambió, la respuesta es tardía y se descarta sin tocar la
 * pantalla nueva (ni éxito, ni error, ni cierre automático).
 *
 * @param generacionCapturada Generación vigente cuando arrancó el guardado.
 * @param generacionActual Generación vigente al llegar la respuesta.
 * @return Verdadero cuando la respuesta es del contexto actual.
 */
internal fun respuestaContextoVigente(
    generacionCapturada: Int,
    generacionActual: Int
): Boolean = generacionCapturada == generacionActual

/**
 * Aviso cuando el intento choca con uno ya registrado de distinto contenido (R19).
 *
 * La persona editó tras un corte y el intento original sí se había guardado:
 * se le dice qué pasó y cómo seguir, sin liberar la identidad (duplicaría).
 */
private const val MENSAJE_CONFLICTO_AJUSTE =
    "Ya se había guardado un ajuste con otros datos. Revisá el kardex; para registrar otro ajuste, cerrá y empezá de nuevo."

/**
 * Recordatorio honesto cuando un rechazo local ocurre sobre un intento anterior
 * que sigue sin confirmarse: la nube pudo haberlo aplicado (R9, R19).
 */
private const val MENSAJE_DUDA_PREVIA =
    " El intento anterior sigue sin confirmarse: revisá el kardex antes de volver a registrar."
