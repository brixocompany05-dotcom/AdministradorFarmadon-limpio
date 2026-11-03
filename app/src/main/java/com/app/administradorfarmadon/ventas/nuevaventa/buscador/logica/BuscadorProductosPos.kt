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
        val codLimpio = texto.trim().replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()
        if (codLimpio.isBlank()) return false

        val codProdLimpio = prod.codigo.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()
        if (codProdLimpio == codLimpio) return true

        if (prod.codigosSecundarios.any {
                it.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase() == codLimpio
            }) return true

        if (prod.presentaciones.any { pres ->
                (pres.codigoBarras.isNotBlank() && pres.codigoBarras.replace(
                    Regex("[^a-zA-Z0-9_-]"),
                    ""
                ).uppercase() == codLimpio) ||
                        pres.codigosAnteriores.any {
                            it.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase() == codLimpio
                        }
            }) return true

        val matchFraccion = Regex("-(B|U)\\d+$", RegexOption.IGNORE_CASE).find(codLimpio)
        if (matchFraccion != null) {
            val baseCodigo = codLimpio.substring(0, matchFraccion.range.first)
            if (baseCodigo == codProdLimpio || prod.codigosSecundarios.any {
                    it.replace(
                        Regex("[^a-zA-Z0-9_-]"),
                        ""
                    ).uppercase() == baseCodigo
                }) {
                return true
            }
        }
        return false
    }

    /**
     * Ejecuta la búsqueda completa en el repositorio de inventario con tope de seguridad de 300 resultados.
     */
    suspend fun buscarTodoLoQueCoincida(
        inventarioRepository: InventarioFirestoreRepository,
        farmaciaId: String,
        sucursalId: String,
        texto: String,
        limite: Int = 300
    ): InventarioFirestoreRepository.ResultadoBusquedaCompleta {
        return inventarioRepository.buscarTodoLoQueCoincida(farmaciaId, sucursalId, texto, limite)
    }
}
