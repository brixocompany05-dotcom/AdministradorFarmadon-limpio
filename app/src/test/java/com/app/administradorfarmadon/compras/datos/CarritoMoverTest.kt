package com.app.administradorfarmadon.compras.datos

import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la fusión de líneas al pasar el pedido sin proveedor al carrito
 * del proveedor elegido: suma cantidades, conserva la firma de cada persona y
 * no deja líneas en cero.
 */
class CarritoMoverTest {

    private val datos = CarritoReposicionDatos(mockk<FirebaseFirestore>(relaxed = true))

    private fun item(cantidad: Double, aportes: Map<String, Int> = emptyMap()): Map<String, Any> =
        mapOf(
            "cantidad" to cantidad,
            "contribuidores" to aportes.mapValues { (_, c) ->
                mapOf("cantidad" to c, "actualizadoMs" to 1000L)
            }
        )

    @Suppress("UNCHECKED_CAST")
    private fun aportes(fusionado: Map<String, Any>): Map<String, Int> {
        val crudos = fusionado["contribuidores"] as Map<String, Map<String, Any>>
        return crudos.mapValues { (_, valor) -> valor["cantidad"] as Int }
    }

    @Test
    fun `suma cantidades y conserva los aportes de ambas lineas`() {
        val fusionado = datos.fusionarItemParaMover(
            existente = item(2.0, mapOf("Ana" to 2)),
            nuevo = item(3.0, mapOf("Luis" to 3)),
            ahoraMs = 2000L,
            usuarioKey = "Luis",
            atribuirMovidoAUsuario = false
        )

        requireNotNull(fusionado)
        assertEquals(5, (fusionado["cantidad"] as Number).toInt())
        assertEquals(mapOf("Ana" to 2, "Luis" to 3), aportes(fusionado))
    }

    @Test
    fun `si el origen no trae firma se atribuye a quien mueve el pedido`() {
        val fusionado = datos.fusionarItemParaMover(
            existente = null,
            nuevo = item(4.0),
            ahoraMs = 2000L,
            usuarioKey = "Ana",
            atribuirMovidoAUsuario = true
        )

        requireNotNull(fusionado)
        assertEquals(4, (fusionado["cantidad"] as Number).toInt())
        assertEquals(mapOf("Ana" to 4), aportes(fusionado))
    }

    @Test
    fun `una linea que queda en cero desaparece`() {
        val fusionado = datos.fusionarItemParaMover(
            existente = item(2.0, mapOf("Ana" to 2)),
            nuevo = item(-2.0),
            ahoraMs = 2000L,
            usuarioKey = "Ana",
            atribuirMovidoAUsuario = true
        )

        assertNull(fusionado)
    }

    @Test
    fun `un origen sin contribuidores no inventa firmas si no se le pide`() {
        val fusionado = datos.fusionarItemParaMover(
            existente = item(1.0, mapOf("Ana" to 1)),
            nuevo = item(1.0),
            ahoraMs = 2000L,
            usuarioKey = "Luis",
            atribuirMovidoAUsuario = false
        )

        requireNotNull(fusionado)
        assertEquals(2, (fusionado["cantidad"] as Number).toInt())
        assertEquals(mapOf("Ana" to 1), aportes(fusionado))
        assertTrue((fusionado["contribuidores"] as Map<*, *>).isNotEmpty())
    }
}
