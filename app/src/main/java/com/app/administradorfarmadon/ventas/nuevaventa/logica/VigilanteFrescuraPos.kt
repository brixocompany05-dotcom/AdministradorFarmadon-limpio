package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DetectorDuplicidadTerapeuticaPos
import com.app.administradorfarmadon.ventas.nuevaventa.sincronizacion.logica.SincronizadorInventarioPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Vigía de frescura del mostrador (R8: la pantalla muestra la verdad vigente).
 * Mantiene la escucha viva de los productos visibles (búsqueda + carrito) y
 * solo confirma un borrado real con lectura completa: el vivo por chunks puede
 * llegar parcial, así que la ausencia sola no borra nada. Sin red no se asume nada.
 */
internal class VigilanteFrescuraPos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val inventarioRepository: InventarioFirestoreRepository
) {
    companion object {
        private const val TAG = "VigilanteFrescuraPos"
    }

    /** Moldes frescos por producto, compartidos con el carrito y la reanudación. */
    val mapaMoldes = mutableMapOf<String, MoldeProductos>()

    /** Ids con borrado confirmado por lectura completa. */
    private val idsBorradosConfirmados = mutableSetOf<String>()
    private var ultimosIdsObservados: Set<String> = emptySet()
    private var job: Job? = null

    fun moldeDe(productoId: String): MoldeProductos? = mapaMoldes[productoId]

    fun guardarMolde(productoId: String, molde: MoldeProductos) {
        mapaMoldes[productoId] = molde
    }

    fun guardarTodos(moldes: Map<String, MoldeProductos>) {
        moldes.forEach { (id, molde) -> mapaMoldes[id] = molde }
    }

    fun olvidarMolde(productoId: String) {
        mapaMoldes.remove(productoId)
    }

    /** Limpia el molde cacheado y los borrados confirmados (cambio de sede, venta cobrada, carrito vaciado). */
    fun limpiarCache() {
        mapaMoldes.clear()
        idsBorradosConfirmados.clear()
    }

    fun cancelar() {
        job?.cancel()
        job = null
        ultimosIdsObservados = emptySet()
    }

    /** R8: reintento manual del listener de frescura tras un aviso no bloqueante. */
    fun reintentar() {
        actualizar { it.copy(errorFrescura = null) }
        ultimosIdsObservados = emptySet()
        sincronizar()
    }

    fun sincronizar() {
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            job?.cancel()
            job = null
            ultimosIdsObservados = emptySet()
            return
        }

        val state = leer()
        // Escucha acotada a lo visible + carrito: mas de 20 resultados seria
        // releer hasta 300 documentos por tecla. El resto queda con el dato
        // puntual de la busqueda (se refresca al volver a escribir / Enter).
        val idsResultados = state.resultadosBusqueda.take(20).map { it.indice }.filter { it.isNotBlank() }
        val idsCarrito = state.carrito.map { it.productoId }.filter { it.isNotBlank() }
        val nuevosIds = (idsResultados + idsCarrito).distinct().filterNot { it.startsWith("mock_") }.toSet()

        if (nuevosIds == ultimosIdsObservados && job?.isActive == true) return
        ultimosIdsObservados = nuevosIds

        job?.cancel()
        if (nuevosIds.isEmpty()) {
            job = null
            return
        }

        job = scope.launch {
            inventarioRepository.observarProductosPorIds(farmaciaId, sucursalId, nuevosIds.toList())
                .catch { e ->
                    Log.e(TAG, "Error en observador de productos activos: ${e.message}", e)
                    ultimosIdsObservados = emptySet()
                    actualizar { actual ->
                        actual.copy(
                            errorFrescura = "No se pudo actualizar stock/precio (${e.message ?: "sin conexión"}). Reintenta para ver la verdad vigente."
                        )
                    }
                }
                .collect { productosFrescos ->
                    if (leer().errorFrescura != null) {
                        actualizar { it.copy(errorFrescura = null) }
                    }
                    val syncRes = SincronizadorInventarioPos.aplicarProductosFrescos(
                        state = leer(),
                        productosFrescos = productosFrescos,
                        productosEnCarrito = mapaMoldes
                    )
                    var estadoNuevo = syncRes.estado
                    var avisoNuevo = syncRes.aviso
                    // Borrado real: el vivo por chunks puede llegar parcial, así que la
                    // ausencia solo se confirma con una lectura completa. Sin red no se asume nada.
                    val recibidos = productosFrescos.map { it.indice }.toSet()
                    idsBorradosConfirmados.retainAll { id ->
                        id !in recibidos && estadoNuevo.carrito.any { it.productoId == id }
                    }
                    val sospechosos = estadoNuevo.carrito.filter { item ->
                        item.productoId !in recibidos &&
                            !item.productoId.startsWith("mock_") &&
                            item.productoId !in idsBorradosConfirmados
                    }
                    if (sospechosos.isNotEmpty()) {
                        val conf = inventarioRepository.obtenerMoldesFrescos(
                            farmaciaId,
                            sucursalId,
                            sospechosos.map { it.productoId }
                        )
                        val mapaConf = conf.getOrNull()
                        if (mapaConf != null) {
                            mapaConf.forEach { (id, molde) -> mapaMoldes[id] = molde }
                            val nuevosBorrados = sospechosos
                                .filter { it.productoId !in mapaConf.keys }
                                .map { it.productoId }
                                .toSet()
                            if (nuevosBorrados.isNotEmpty()) {
                                idsBorradosConfirmados.addAll(nuevosBorrados)
                                if (avisoNuevo == null) {
                                    val primero = sospechosos.firstOrNull { it.productoId in nuevosBorrados }
                                    avisoNuevo = "'${primero?.nombreProducto ?: "El producto"}' ya no existe en inventario."
                                }
                            }
                        }
                    }
                    if (idsBorradosConfirmados.isNotEmpty()) {
                        idsBorradosConfirmados.forEach { mapaMoldes.remove(it) }
                        val mapaBloq = estadoNuevo.mapaDisponibilidad.toMutableMap()
                        var cambioMapa = false
                        estadoNuevo.carrito.forEach { item ->
                            if (item.productoId in idsBorradosConfirmados) {
                                val clave = "${item.productoId}_${item.presentacionId}"
                                val bloqueado = DisponibilidadItemCarrito.ProductoAgotado(
                                    "'${item.nombreProducto}' ya no existe en inventario."
                                )
                                if (mapaBloq[clave] != bloqueado) {
                                    mapaBloq[clave] = bloqueado
                                    cambioMapa = true
                                }
                            }
                        }
                        if (cambioMapa) estadoNuevo = estadoNuevo.copy(mapaDisponibilidad = mapaBloq)
                    }
                    if (syncRes.huboCambios || avisoNuevo != null || estadoNuevo != syncRes.estado) {
                        val (formulasFrescas, ingredientesFrescos) =
                            DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
                                formulasActuales = estadoNuevo.formulasClinicasPorProducto,
                                ingredientesActuales = estadoNuevo.ingredientesPorProducto,
                                productos = productosFrescos
                            )
                        actualizar { current ->
                            estadoNuevo.copy(
                                formulasClinicasPorProducto = formulasFrescas,
                                ingredientesPorProducto = ingredientesFrescos,
                                error = avisoNuevo ?: current.error
                            )
                        }
                    } else if (productosFrescos.any {
                            val estadoActual = leer()
                            (it.indice !in estadoActual.formulasClinicasPorProducto ||
                                it.indice !in estadoActual.ingredientesPorProducto) &&
                                BuscadorEquivalentesPos.puedeBuscarEquivalentes(it)
                        }
                    ) {
                        actualizar { current ->
                            val (formulasExtra, ingredientesExtra) =
                                DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
                                    formulasActuales = current.formulasClinicasPorProducto,
                                    ingredientesActuales = current.ingredientesPorProducto,
                                    productos = productosFrescos
                                )
                            current.copy(
                                formulasClinicasPorProducto = formulasExtra,
                                ingredientesPorProducto = ingredientesExtra
                            )
                        }
                    }
                }
        }
    }
}