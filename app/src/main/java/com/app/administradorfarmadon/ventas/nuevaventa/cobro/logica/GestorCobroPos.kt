package com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica

import android.content.Context
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.configuracion.pos.modelo.PosTicketConfig
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.logica.GestorClientesPos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestor del flujo de cobro, idempotencia y comprobantes fiscales (R1 / R3 / R9 / R14).
 * Aísla la ejecución de la transacción de venta y el registro automático de clientes.
 */
object GestorCobroPos {

    /**
     * Venta registrada + aviso no bloqueante del auto-registro del cliente (null = todo guardado).
     */
    data class ResultadoCobro(
        val venta: Venta,
        val avisoCliente: String? = null
    )

    /**
     * Ejecuta el registro de la venta directamente (un solo intento por toque, sin bucle de reintentos).
     * La recuperación por idempotencia vive en NuevaVentaViewModel.confirmarVenta.
     */
    suspend fun procesarCobro(
        ventasRepository: VentasRepository,
        items: List<ItemVenta>,
        cliente: ClienteDeVenta = ClienteDeVenta(),
        pagos: List<PagoVenta> = emptyList(),
        descuento: Double = 0.0,
        confirmoReceta: Boolean = false,
        recetaVerificadaPor: String = "",
        recetaVerificadaEnMs: Long = 0L,
        idempotenciaId: String = "",
        cajaSesionId: String = "",
        origenCambioId: String = "",
        origenCambioNumero: String = "",
        puntosCanjeadosSolicitados: Long = 0L,
        descuentoPuntosSolicitado: Double = 0.0
    ): Result<ResultadoCobro> {
        // Nunca registrar líneas de pago en S/ 0.00 o vacías en una venta real (R1/R9).
        val pagosEfectivos = pagos.filter { it.monto > 0.009 }
        val res = ventasRepository.registrarVenta(
            items = items,
            cliente = cliente,
            pagos = pagosEfectivos,
            descuento = descuento,
            confirmoReceta = confirmoReceta,
            idempotenciaId = idempotenciaId,
            recetaVerificadaPor = recetaVerificadaPor,
            recetaVerificadaEnMs = recetaVerificadaEnMs,
            origenCambioId = origenCambioId,
            origenCambioNumero = origenCambioNumero,
            cajaSesionId = cajaSesionId,
            puntosCanjeadosSolicitados = puntosCanjeadosSolicitados,
            descuentoPuntosSolicitado = descuentoPuntosSolicitado
        )

        if (res.isSuccess) {
            // La venta ya quedó guardada: el registro del cliente en el directorio
            // corre en segundo plano desde el coordinador, sin retener esta respuesta.
            return Result.success(ResultadoCobro(venta = res.getOrThrow(), avisoCliente = null))
        }

        return Result.failure(res.exceptionOrNull() ?: IllegalStateException("No se pudo registrar la venta."))
    }

    /**
     * Guarda la ficha del cliente en el directorio si cuenta con documento válido y no es Consumidor Final.
     * Devuelve Result para que la UI avise sin bloquear cuando no se pudo guardar (R3/R9).
     */
    suspend fun autoRegistrarClienteEnDirectorio(
        clientesRepository: ClientesRepository,
        venta: Venta,
        directorioClientes: List<ClienteFarmacia>
    ): Result<Unit> {
        val cli = venta.cliente
        // Documento válido según EL PAÍS (R16): la K del RUT y demás formatos viven aquí.
        val pais = try {
            SessionManager.paisIso.trim().uppercase()
        } catch (_: Exception) { "" }
        val docCli = com.app.administradorfarmadon.organizacion.datos.CatalogoPaises.normalizarDocumento(pais, cli.numeroDocumento).trim()
        val nombreCli = cli.nombre.trim()
        val tipoCli = cli.tipoDocumento.trim().uppercase()
        val docValido = if (pais.isBlank() || pais == "PE") {
            (tipoCli == "DNI" && docCli.length == 8) || (tipoCli == "RUC" && docCli.length == 11)
        } else {
            com.app.administradorfarmadon.organizacion.datos.CatalogoPaises.documentoValido(pais, docCli)
        }
        val yaRegistrado = directorioClientes.firstOrNull {
            com.app.administradorfarmadon.organizacion.datos.CatalogoPaises.normalizarDocumento(pais, it.numeroDocumento) == docCli
        }

        if (docValido && nombreCli.isNotBlank() && !nombreCli.equals("Consumidor Final", ignoreCase = true) &&
            (yaRegistrado == null || !yaRegistrado.nombre.equals(nombreCli, ignoreCase = true))
        ) {
            return try {
                GestorClientesPos.guardarClienteEnDirectorio(
                    clientesRepository = clientesRepository,
                    cliente = cli,
                    creadoPor = SessionManager.nombreUsuario
                )
            } catch (e: Exception) {
                // El auto-registro del cliente no debe abortar la venta exitosa
                android.util.Log.w("GestorCobroPos", "No se pudo auto-registrar el cliente en el directorio: ${e.message}", e)
                Result.failure(e)
            }
        }
        return Result.success(Unit)
    }

    /**
     * Imprime la boleta SOLO por Bluetooth de la caja (decisión del dueño: nada de PDF).
     * La venta ya está guardada: fallar el papel jamás la pierde ni la duplica.
     * Sin impresora devuelve aviso visible para reimprimir en Ventas del día.
     */
    suspend fun imprimirComprobante(
        context: Context,
        ventasRepository: VentasRepository,
        venta: Venta,
        ticketConfig: PosTicketConfig = PosTicketConfig()
    ): Result<Unit> {
        val emisorRes = withContext(Dispatchers.IO) { ventasRepository.obtenerEmisor() }
        val emisor = emisorRes.getOrNull()
            ?: return Result.failure(Exception("No se pudieron obtener los datos de la farmacia para imprimir el comprobante: ${emisorRes.exceptionOrNull()?.message}"))

        val tieneEfectivo = venta.pagos.any { it.tipoId.equals("EFECTIVO", ignoreCase = true) }
        val pulsoCajon = ticketConfig.abrirCajonConEfectivo && tieneEfectivo

        return withContext(Dispatchers.IO) {
            com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionTickets.imprimir(
                context, venta, emisor, ticketConfig.copias, ticketConfig.pie, pulsoCajon
            )
        }
    }
}
