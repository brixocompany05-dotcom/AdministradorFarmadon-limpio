package com.app.administradorfarmadon.inventario.compartido.logica

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Aviso en memoria de los productos creados en esta sesión.
 *
 * Compras trabaja con una foto del catálogo tomada al entrar; un producto
 * nacido después no existe en esa foto. Este aviso lleva solo el ID para que
 * el módulo relea la ficha canónica (R5.1) y la sume sin duplicar, sin
 * escuchar toda la colección y sin depender de la navegación.
 *
 * La lista es acotada y se consume al procesarse: nunca crece sin límite ni
 * guarda datos de negocio.
 */
object ProductosCreadosRecientes {

    private const val MAXIMO_PENDIENTES = 50

    private val _ids = MutableStateFlow<List<String>>(emptyList())

    /** IDs pendientes de incorporar a los catálogos de la sesión. */
    val ids: StateFlow<List<String>> = _ids.asStateFlow()

    /** Registra un producto recién creado. Repetir el mismo ID no lo duplica. */
    fun registrar(productoId: String) {
        val id = productoId.trim()
        if (id.isBlank()) return
        _ids.update { pendientes ->
            if (pendientes.contains(id)) pendientes
            else (pendientes + id).takeLast(MAXIMO_PENDIENTES)
        }
    }

    /** Marca como atendido un ID para que no se vuelva a procesar. */
    fun consumir(productoId: String) {
        _ids.update { pendientes -> pendientes - productoId }
    }
}
