package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo

/**
 * Catálogo que el panel derecho muestra para que la persona elija un valor.
 *
 * Es el modelo único que dibuja el panel cuando hay un catálogo abierto
 * (categoría, principio activo o forma farmacéutica). La lista de valores es
 * siempre la real: nunca se inventan nombres para llenar una lista (R11).
 *
 * El catálogo viaja con su estado honesto ([estado]): el panel distingue si la
 * nube todavía no respondió, si está actualizando, si confirmó que no hay
 * nada o si le negaron el acceso. Un catálogo que no se pudo leer nunca se
 * presenta como "catálogo vacío" (R28/F6).
 *
 * El buscador aparece solo cuando la lista es larga o cuando la persona
 * decide crear un valor nuevo: con pocas opciones, buscar sería ruido.
 *
 * @property titulo Nombre del catálogo ("Categoría", "Principio activo"...).
 * @property textoNuevo Etiqueta de la fila que abre el buscador para escribir
 *           un valor nuevo ("+ Crear nueva categoría"); null si este catálogo
 *           no se puede crear.
 * @property estado Estado real del catálogo (cargando, actualizando, vacío
 *           confirmado o sin acceso).
 * @property valorElegido Valor elegido hoy en la ficha.
 * @property busqueda Texto que la persona escribe en el panel.
 * @property busquedaActiva true cuando el panel muestra buscador y teclado.
 * @property textoCrear Etiqueta de la fila que crea lo escrito ("Crear «crem»");
 *           null cuando lo escrito ya existe o no se puede crear.
 * @property creando true mientras se está creando el valor escrito.
 * @property error Causa real de un fallo al crear el valor; null si no hubo.
 * @property onBuscar Aviso con el texto nuevo de la búsqueda.
 * @property onElegir Aviso con el valor real elegido del catálogo.
 * @property onCrear Aviso para crear el valor escrito.
 * @property onActivarBusqueda Aviso para abrir el buscador y poder escribir.
 * @property onCerrar Aviso para cerrar el catálogo y volver al campo.
 */
data class CatalogoParaElegir(
    val titulo: String,
    val textoNuevo: String?,
    val estado: EstadoCatalogo<String>,
    val valorElegido: String,
    val busqueda: String,
    val busquedaActiva: Boolean,
    val textoCrear: String?,
    val coincidenciaCanonica: String? = null,
    val creando: Boolean = false,
    val error: String? = null,
    val onBuscar: (String) -> Unit,
    val onElegir: (String) -> Unit,
    val onCrear: () -> Unit,
    val onActivarBusqueda: () -> Unit,
    val onCerrar: () -> Unit
) {
    /** Valores reales del catálogo; vacíos mientras la nube no contesta. */
    val valores: List<String>
        get() = estado.valoresConfirmados()

    /**
     * Valores que casan con lo que la persona está escribiendo.
     *
     * Con la búsqueda vacía salen todos; con algo escrito, los que contienen
     * el texto buscado y además el valor canónico existente al que resuelve un
     * sinónimo o variante (p. ej. "acetaminofén" → "Paracetamol" o
     * "Laboratorios Genfar" → "Genfar").
     *
     * @return Lista de valores filtrada.
     */
    val valoresFiltrados: List<String>
        get() {
            val consulta = busqueda.trim()
            if (consulta.isBlank()) return valores
            val porSubcadena = valores.filter { it.contains(consulta, ignoreCase = true) }
            val canonico = coincidenciaCanonica?.trim()?.takeIf { canon ->
                canon.isNotBlank() &&
                    valores.any { it.equals(canon, ignoreCase = true) } &&
                    porSubcadena.none { it.equals(canon, ignoreCase = true) }
            }
            return if (canonico != null) listOf(canonico) + porSubcadena else porSubcadena
        }
}

/**
 * Valores de un catálogo que la nube ya entregó.
 *
 * Mientras la lista sigue llegando o el acceso fue denegado no hay valores
 * que mostrar: el panel dice esa verdad en vez de inventar una lista vacía
 * (R28/F6).
 *
 * @return Nombres reales del catálogo, vacíos si todavía no se pudo leer.
 */
internal fun EstadoCatalogo<String>.valoresConfirmados(): List<String> =
    (this as? EstadoCatalogo.Disponible)?.items.orEmpty()
