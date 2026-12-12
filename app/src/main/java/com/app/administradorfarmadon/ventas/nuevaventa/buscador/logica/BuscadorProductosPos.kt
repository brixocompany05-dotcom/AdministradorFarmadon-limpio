package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository

/**
 * Módulo especializado en la detección de códigos, control de antirebote para escáneres físicos
 * y orquestación de búsqueda de productos para el Punto de Venta (POS).
 */
object BuscadorProductosPos {

    private const val TAG = "BuscadorProductosPos"
    private val REGEX_LIMPIAR_CODIGO = Regex("[^a-zA-Z0-9_-]")
    private val REGEX_FRACCION = Regex("-(B|U)\\d+$", RegexOption.IGNORE_CASE)

    /**
     * Antirebote para escáner físico de mostrador (< 500 ms).
     * Devuelve true si el escaneo debe ser ignorado por ser duplicado accidental del lector láser.
     */
    fun esReboteEscaner(
        codigo: String,
        ultimoCodigoEscaneado: String,
        ultimoTimestampMs: Long,
        ahoraMs: Long = System.currentTimeMillis()
    ): Boolean {
        val esRebote = codigo.isNotBlank() &&
                codigo.equals(ultimoCodigoEscaneado, ignoreCase = true) &&
                (ahoraMs - ultimoTimestampMs) < 220L
        if (esRebote) {
            Log.w(
                TAG,
                "Rebote de escáner ignorado para '$codigo' (${ahoraMs - ultimoTimestampMs} ms)"
            )
            return true
        }
        return false
    }

    /**
     * Verifica si el texto de búsqueda coincide exactamente con un código del producto:
     * - Código de barras o código base.
     * - Códigos secundarios / alias.
     * - Códigos de barras de presentaciones individuales o códigos anteriores.
     * - Fracciones de venta (-B2, -U10, etc.).
     */
    fun esCoincidenciaExactaCodigo(prod: MoldeProductos, texto: String): Boolean {
        val codLimpio = texto.trim().replace(REGEX_LIMPIAR_CODIGO, "").uppercase()
        if (codLimpio.isBlank()) return false

        val codProdLimpio = prod.codigo.replace(REGEX_LIMPIAR_CODIGO, "").uppercase()
        if (codProdLimpio == codLimpio) return true

        if (prod.codigosSecundarios.any {
                it.replace(REGEX_LIMPIAR_CODIGO, "").uppercase() == codLimpio
            }) return true

        if (prod.presentaciones.any { pres ->
                !pres.esSoloConteo &&
                    ((pres.codigoBarras.isNotBlank() && pres.codigoBarras.replace(
                        REGEX_LIMPIAR_CODIGO,
                        ""
                    ).uppercase() == codLimpio) ||
                        pres.codigosAnteriores.any {
                            it.replace(REGEX_LIMPIAR_CODIGO, "").uppercase() == codLimpio
                        })
            }) return true

        val matchFraccion = REGEX_FRACCION.find(codLimpio)
        if (matchFraccion != null) {
            val baseCodigo = codLimpio.substring(0, matchFraccion.range.first)
            if (baseCodigo == codProdLimpio || prod.codigosSecundarios.any {
                    it.replace(
                        REGEX_LIMPIAR_CODIGO,
                        ""
                    ).uppercase() == baseCodigo
                }) {
                return true
            }
        }
        return false
    }

    /**
     * Busca el molde cuyo código coincide EXACTAMENTE con el código escaneado.
     *
     * Trabaja contra una colección en memoria (la foto viva del inventario o el
     * resultado de una consulta): sin red, sin debounce. Es el camino rápido
     * del escaneo directo en el mostrador.
     *
     * @param moldes Moldes vivos a revisar.
     * @param codigo Código escaneado.
     * @return El molde que tiene ese código, o null si nadie lo tiene.
     */
    fun moldePorCodigoBarras(moldes: Collection<MoldeProductos>, codigo: String): MoldeProductos? {
        val limpio = codigo.trim()
        if (limpio.isBlank()) return null
        return moldes.asSequence()
            .filter { molde -> esCoincidenciaExactaCodigo(molde, limpio) }
            .distinctBy { it.indice }
            .firstOrNull()
    }

    /**
     * Ejecuta la búsqueda completa en el repositorio de inventario con tope de seguridad de 300 resultados.
     */
    /**
     * Ejecuta la búsqueda completa en el repositorio de inventario con tope de seguridad de 300 resultados.
     *
     * @param onProgreso aviso opcional tras cada página (lista acumulada en orden de llegada,
     * página final o no). Permite dibujar la primera página sin esperar a acumular todo el tope;
     * el resultado devuelto sigue siendo el autoritativo (tope y marca de parcial).
     */
    suspend fun buscarTodoLoQueCoincida(
        inventarioRepository: InventarioFirestoreRepository,
        farmaciaId: String,
        sucursalId: String,
        texto: String,
        limite: Int = 300,
        onProgreso: ((List<MoldeProductos>, Boolean) -> Unit)? = null
    ): InventarioFirestoreRepository.ResultadoBusquedaCompleta {
        return inventarioRepository.buscarTodoLoQueCoincida(farmaciaId, sucursalId, texto, limite, onProgreso = onProgreso)
    }
}
