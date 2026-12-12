package com.app.administradorfarmadon.inventario.compartido.datos

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del candado que impide mezclar una compra real con una muestra.
 *
 * Si la recepción de compra sumara mercadería a un lote `noValorizado`, la
 * marca de muestra desaparecería, las muestras quedarían vendibles y el costo
 * de la compra se diluiría entre unidades que nunca costaron nada.
 */
class CompraSobreMuestraTest {

    @Test
    fun `una compra no puede sumarse a un lote de muestra`() {
        val error = runCatching {
            FaseItemsInventario.validarCompraSobreLoteExistente(
                numeroLote = "LOT-ALC-001",
                loteExistente = mapOf("noValorizado" to true, "cantidad" to 5.0)
            )
        }.exceptionOrNull()

        assertTrue("Debe rechazarse la fusión", error is IllegalArgumentException)
        assertTrue(
            "El mensaje debe decir qué hacer",
            error?.message.orEmpty().contains("número de lote distinto")
        )
    }

    @Test
    fun `una compra sí puede sumarse a un lote comercial existente`() {
        val error = runCatching {
            FaseItemsInventario.validarCompraSobreLoteExistente(
                numeroLote = "LOT-COM-001",
                loteExistente = mapOf("noValorizado" to false, "cantidad" to 10.0)
            )
        }.exceptionOrNull()

        assertTrue("Un lote comercial se puede reabastecer", error == null)
    }

    @Test
    fun `un lote nuevo no tiene nada que validar`() {
        val error = runCatching {
            FaseItemsInventario.validarCompraSobreLoteExistente(
                numeroLote = "LOT-NUEVO",
                loteExistente = null
            )
        }.exceptionOrNull()

        assertTrue("Un lote nuevo se recibe sin problema", error == null)
    }
}
