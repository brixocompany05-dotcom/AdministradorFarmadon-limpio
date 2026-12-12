package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.BuscadorEquivalentesPos
import com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica.IngredienteActivoPos

/**
 * Coincidencia clínica de un mismo principio activo entre dos o más productos
 * distintos dentro del carrito actual.
 */
data class AlertaDuplicidadTerapeuticaPos(
    val ingredienteClave: String,
    val ingredienteVisible: String,
    val productosInvolucrados: List<String>,
    val productoIdsInvolucrados: Set<String>
)

/**
 * Detector puro JVM de duplicidad terapéutica en el mostrador POS.
 *
 * Avisa cuando la persona agrega dos o más productos distintos que comparten
 * un mismo principio activo (por ejemplo, un antigripal con paracetamol más
 * paracetamol en tabletas), conservando la venta sin bloqueos para que el
 * personal confirme antes de cobrar.
 */
object DetectorDuplicidadTerapeuticaPos {

    private data class AcumuladorIngrediente(
        var nombreVisible: String,
        val productosPorId: LinkedHashMap<String, String> = linkedMapOf()
    )

    /**
     * Evalúa [carrito] con los principios activos ya extraídos por `productoId`.
     * Ignora líneas repetidas del mismo `productoId` (por ejemplo, caja + blíster
     * del mismo medicamento) y productos sin principio activo registrado.
     */
    fun detectar(
        carrito: List<ItemVenta>,
        ingredientesPorProducto: Map<String, List<IngredienteActivoPos>>
    ): List<AlertaDuplicidadTerapeuticaPos> {
        if (carrito.size < 2 || ingredientesPorProducto.isEmpty()) return emptyList()

        val porIngrediente = linkedMapOf<String, AcumuladorIngrediente>()

        for (item in carrito) {
            val productoId = item.productoId.trim()
            if (productoId.isBlank()) continue
            val ingredientes = ingredientesPorProducto[productoId].orEmpty()
            if (ingredientes.isEmpty()) continue

            val nombreProducto = item.nombreProducto.trim().ifBlank { productoId }
            for (ingrediente in ingredientes) {
                if (ingrediente.clave.isBlank()) continue
                val acumulador = porIngrediente.getOrPut(ingrediente.clave) {
                    AcumuladorIngrediente(nombreVisible = ingrediente.nombreVisible)
                }
                if (ingrediente.nombreVisible.length > acumulador.nombreVisible.length) {
                    acumulador.nombreVisible = ingrediente.nombreVisible
                }
                acumulador.productosPorId.putIfAbsent(productoId, nombreProducto)
            }
        }

        return porIngrediente.entries
            .filter { (_, acc) -> acc.productosPorId.size >= 2 }
            .map { (clave, acc) ->
                AlertaDuplicidadTerapeuticaPos(
                    ingredienteClave = clave,
                    ingredienteVisible = acc.nombreVisible,
                    productosInvolucrados = acc.productosPorId.values.toList(),
                    productoIdsInvolucrados = acc.productosPorId.keys.toSet()
                )
            }
    }

    /**
     * Fusiona fórmulas legibles e ingredientes activos desde [productos] hacia los
     * mapas del `UiState`, manteniendo consistencia incluso si un producto cambia
     * o limpia su principio activo en inventario.
     */
    fun fusionarMetadataClinica(
        formulasActuales: Map<String, String>,
        ingredientesActuales: Map<String, List<IngredienteActivoPos>>,
        productos: Collection<MoldeProductos>
    ): Pair<Map<String, String>, Map<String, List<IngredienteActivoPos>>> {
        if (productos.isEmpty()) return formulasActuales to ingredientesActuales

        val formulas = formulasActuales.toMutableMap()
        val ingredientes = ingredientesActuales.toMutableMap()

        for (prod in productos) {
            val id = prod.indice
            if (id.isBlank()) continue

            val formula = BuscadorEquivalentesPos.describirFormula(prod)
            if (formula.isNotBlank()) formulas[id] = formula else formulas.remove(id)

            val activos = BuscadorEquivalentesPos.extraerIngredientesActivos(prod)
            if (activos.isNotEmpty()) ingredientes[id] = activos else ingredientes.remove(id)
        }

        return formulas to ingredientes
    }
}
