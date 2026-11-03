package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.datos.ClientesRepository
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.nuevaventa.cliente.logica.GestorClientesPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Dueño del cliente de la venta: enlace con el directorio, consulta de
 * documento y alta manual. La venta siempre puede quedar en consumidor final:
 * el cliente suma datos, jamás bloquea el cobro por sí solo.
 */
internal class CoordinadorClientePos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val clientesRepository: ClientesRepository,
    private val alPersistir: () -> Unit
) {
    companion object {
        private const val TAG = "ClientePos"
    }

    private var jobConsultaDoc: Job? = null

    fun cancelarConsulta() {
        jobConsultaDoc?.cancel()
        jobConsultaDoc = null
    }

    fun establecerCliente(cliente: ClienteDeVenta) {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede cambiar el cliente hasta resolverla.") }
            return
        }
        val idEnlazado = if (cliente.tipoDocumento != "NINGUNO" && cliente.numeroDocumento.isNotBlank()) {
            leer().directorioClientes.firstOrNull { it.numeroDocumento == cliente.numeroDocumento.trim() }?.id
                ?: cliente.numeroDocumento.trim()
        } else ""

        actualizar {
            it.copy(
                cliente = cliente.copy(clienteId = idEnlazado)
            )
        }
        alPersistir()
    }

    fun guardarClienteYEstablecer(cliente: ClienteDeVenta, guardarEnDirectorio: Boolean = true) {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede cambiar el cliente hasta resolverla.") }
            return
        }
        scope.launch {
            if (guardarEnDirectorio) {
                val res = GestorClientesPos.guardarClienteEnDirectorio(
                    clientesRepository = clientesRepository,
                    cliente = cliente,
                    creadoPor = SessionManager.nombreUsuario
                )
                res.onFailure { err ->
                    actualizar { it.copy(error = "Venta enlazada, pero la ficha no se guardó en el directorio: ${err.message}") }
                }
            }
            val pais = try { SessionManager.paisIso.trim().uppercase() } catch (_: Exception) { "" }
            val numLimpio = CatalogoPaises.normalizarDocumento(pais, cliente.numeroDocumento).trim()
            val clienteSaneado = cliente.copy(
                tipoDocumento = if (numLimpio.isBlank()) "NINGUNO" else cliente.tipoDocumento.trim().uppercase(),
                numeroDocumento = numLimpio,
                nombre = cliente.nombre.trim(),
                clienteId = numLimpio
            )
            actualizar { it.copy(cliente = clienteSaneado) }
            alPersistir()
        }
    }

    fun consultarDocumentoCliente(tipo: String, numero: String, autoAsignarSiEncontrado: Boolean = true) {
        jobConsultaDoc?.cancel()
        jobConsultaDoc = scope.launch {
            actualizar {
                it.copy(
                    consultandoDoc = true,
                    resultadoConsultaDoc = null,
                    error = null
                )
            }
            val res = GestorClientesPos.consultarDocumento(tipo, numero, leer().directorioClientes)
            if (autoAsignarSiEncontrado && res is ResultadoDocUi.Encontrado) {
                aplicarResultadoCliente(res)
            } else {
                actualizar {
                    it.copy(
                        consultandoDoc = false,
                        resultadoConsultaDoc = res
                    )
                }
            }
        }
    }

    fun aplicarResultadoCliente(res: ResultadoDocUi.Encontrado) {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede cambiar el cliente hasta resolverla.") }
            return
        }
        jobConsultaDoc?.cancel()
        val nuevoCliente = ClienteDeVenta(
            tipoDocumento = res.tipo,
            numeroDocumento = res.numero,
            nombre = res.nombreCompleto,
            direccion = res.direccion,
            clienteId = res.numero
        )
        actualizar {
            it.copy(
                cliente = nuevoCliente,
                consultandoDoc = false,
                resultadoConsultaDoc = null,
                mensajeExito = "Cliente asignado a la venta: ${res.nombreCompleto}"
            )
        }
        alPersistir()
    }

    fun limpiarResultadoConsultaDoc() {
        jobConsultaDoc?.cancel()
        actualizar { it.copy(consultandoDoc = false, resultadoConsultaDoc = null) }
    }

    fun consultarDocumentoAuto(numero: String, autoAsignarSiEncontrado: Boolean = true) {
        val numLimpio = numero.filter { it.isDigit() }.trim()
        if (numLimpio.isBlank()) {
            limpiarCliente()
            limpiarResultadoConsultaDoc()
            return
        }
        val tipo = when (numLimpio.length) {
            8 -> "DNI"
            11 -> "RUC"
            else -> {
                limpiarResultadoConsultaDoc()
                return
            }
        }
        consultarDocumentoCliente(tipo, numLimpio, autoAsignarSiEncontrado)
    }

    fun asignarClienteManual(
        tipo: String,
        numero: String,
        nombre: String,
        direccion: String = "",
        guardarEnDirectorio: Boolean = true
    ) {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede cambiar el cliente hasta resolverla.") }
            return
        }
        jobConsultaDoc?.cancel()
        val resValidacion = GestorClientesPos.validarClienteManual(tipo, numero, nombre, direccion)
        resValidacion.onFailure { err ->
            actualizar { it.copy(error = err.message) }
            return
        }
        val nuevoCliente = resValidacion.getOrThrow()

        actualizar {
            it.copy(
                cliente = nuevoCliente,
                consultandoDoc = false,
                error = null,
                mensajeExito = "Cliente asignado a la venta: ${nuevoCliente.nombre}"
            )
        }
        alPersistir()

        if (guardarEnDirectorio && nuevoCliente.numeroDocumento.isNotBlank()) {
            scope.launch {
                val resDir = try {
                    GestorClientesPos.guardarClienteEnDirectorio(
                        clientesRepository = clientesRepository,
                        cliente = nuevoCliente,
                        creadoPor = SessionManager.nombreUsuario
                    )
                } catch (e: Exception) {
                    Result.failure(e)
                }
                if (resDir.isFailure) {
                    val causa = resDir.exceptionOrNull()?.message ?: "sin conexión"
                    Log.w(TAG, "No se pudo auto-guardar en directorio: $causa")
                    actualizar { actual ->
                        actual.copy(mensajeExito = "Cliente asignado a la venta: ${nuevoCliente.nombre} (no quedó guardado: $causa).")
                    }
                }
            }
        }
    }

    fun limpiarCliente() {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede cambiar el cliente hasta resolverla.") }
            return
        }
        jobConsultaDoc?.cancel()
        actualizar {
            it.copy(
                cliente = ClienteDeVenta(
                    tipoDocumento = "NINGUNO",
                    numeroDocumento = "",
                    nombre = "Consumidor Final",
                    clienteId = ""
                ),
                consultandoDoc = false,
                resultadoConsultaDoc = null,
                error = null
            )
        }
        alPersistir()
    }
}