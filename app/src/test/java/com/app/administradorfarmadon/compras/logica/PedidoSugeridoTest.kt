package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del borrador de pedido sugerido.
 *
 * Regla: se propone solo lo que falta para volver al mínimo, descontando
 * lo que ya viene en camino y sin tocar lo que la persona ya agregó.
 */
class PedidoSugeridoTest {

    private fun producto(
        id: String = "p1",
        stock: Int = 0,
        minStock: Int = 3,
        activo: Boolean = true,
        demandaDiaria: Double = 0.0,
        cicloCompraDias: Int = 0,
        reposicionActualizadaMs: Long = 0L
    ): PharmProduct = PharmProduct(
        id = id,
        name = "Producto $id",
        presentation = "Caja",
        code = "COD-$id",
        category = "General",
        stock = stock,
        minStock = minStock,
        demandaDiariaFisica = demandaDiaria,
        cicloCompraDias = cicloCompraDias,
        reposicionActualizadaMs = reposicionActualizadaMs,
        expiryDate = "",
        status = "Disponible",
        activo = activo
    )

    private fun enCamino(unidades: Int): Map<String, ProductoEnCamino> = mapOf(
        "p1" to ProductoEnCamino(unidades = unidades, ordenes = listOf("P-1"))
    )

    @Test
    fun `en el minimo sin demanda medida propone al menos una unidad`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(producto(stock = 3, minStock = 3)),
            enCamino = emptyMap(),
            carrito = emptyMap()
        )

        assertEquals(1, sugerencias.size)
        assertEquals(1, sugerencias.first().cantidad)
    }

    @Test
    fun `con demanda medida cubre la revision ademas del minimo`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(
                producto(
                    stock = 3,
                    minStock = 3,
                    demandaDiaria = 0.5,
                    cicloCompraDias = 7,
                    reposicionActualizadaMs = 1L
                )
            ),
            enCamino = emptyMap(),
            carrito = emptyMap()
        )

        // Mínimo 3 + 3.5 de la semana → objetivo 7; quedan 3 en estante.
        assertEquals(4, sugerencias.first().cantidad)
        assertTrue(!sugerencias.first().pisoDeSeguridad)
    }

    @Test
    fun `agotado sin minimo propone una unidad`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(producto(stock = 0, minStock = 0)),
            enCamino = emptyMap(),
            carrito = emptyMap()
        )

        assertEquals(1, sugerencias.first().cantidad)
        assertTrue(sugerencias.first().pisoDeSeguridad)
    }

    @Test
    fun `descuenta lo que ya viene en camino`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(producto(stock = 1, minStock = 3)),
            enCamino = enCamino(2),
            carrito = emptyMap()
        )

        assertTrue(sugerencias.isEmpty())
    }

    @Test
    fun `si lo que viene no alcanza propone solo la diferencia`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(producto(stock = 1, minStock = 3)),
            enCamino = enCamino(1),
            carrito = emptyMap()
        )

        assertEquals(1, sugerencias.first().cantidad)
    }

    @Test
    fun `no repite lo que la persona ya agrego al borrador`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(producto(stock = 0, minStock = 3)),
            enCamino = emptyMap(),
            carrito = mapOf("p1" to 2)
        )

        assertTrue(sugerencias.isEmpty())
    }

    @Test
    fun `no sugiere productos inactivos ni productos sanos`() {
        val sugerencias = calcularSugerenciasReposicion(
            productos = listOf(
                producto(id = "inactivo", stock = 0, activo = false),
                producto(id = "sano", stock = 10, minStock = 3)
            ),
            enCamino = emptyMap(),
            carrito = emptyMap()
        )

        assertTrue(sugerencias.isEmpty())
    }

    @Test
    fun `el carrito plano suma el mismo producto en varios grupos`() {
        val plano = carritoPlano(
            mapOf(
                "Prov A" to mapOf("p1" to 2, "p2" to 1),
                "Prov B" to mapOf("p1" to 3)
            )
        )

        assertEquals(5, plano["p1"])
        assertEquals(1, plano["p2"])
    }

    @Test
    fun `sugiere antes de agotarse cuando la demanda supera el stock aunque este arriba del minimo`() {
        val prod = producto(stock = 5, minStock = 2).copy(
            demandaDiariaFisica = 1.0,
            tiempoReposicionDias = 7,
            cicloCompraDias = 7,
            reposicionActualizadaMs = 1_700_000_000_000L
        )

        val sugerencia = calcularSugerenciaProducto(prod, yaEnCamino = 0)

        assertEquals(4, sugerencia?.cantidad)
        assertEquals(5, diasCoberturaEstimada(prod))
    }
}
