package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Altas de detalle: la cuarentena anuncia decimales honestos y el Kardex
 * muestra un responsable honesto que jamás inventa autor. Dueña de ambos
 * textos: [AyudasDetalleProducto].
 */
class DetalleAltasTest {

    @Test
    fun `cuarentena anuncia dos y medio sin recortar a dos`() {
        assertEquals(
            "2.5 unidades en cuarentena",
            AyudasDetalleProducto.mensajeCuarentena(2.5, ponerEnCuarentena = true)
        )
        assertEquals(
            "2.5 unidades liberadas",
            AyudasDetalleProducto.mensajeCuarentena(2.5, ponerEnCuarentena = false)
        )
    }

    @Test
    fun `cuarentena muestra entero sin decimales sobrantes`() {
        assertEquals(
            "3 unidades en cuarentena",
            AyudasDetalleProducto.mensajeCuarentena(3.0, ponerEnCuarentena = true)
        )
        assertEquals(
            "3 unidades liberadas",
            AyudasDetalleProducto.mensajeCuarentena(3.0, ponerEnCuarentena = false)
        )
    }

    @Test
    fun `cuarentena de una tableta habla en su presentacion real`() {
        val paracetamol = MoldeProductos().apply {
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
            presentaciones = mutableListOf(
                PresentacionProducto(
                    presentacionId = "CAJA",
                    nombre = "Caja x 100 Tab",
                    empaque = "Caja",
                    cantidad = 100.0,
                    unidadMedida = "Tab"
                ),
                PresentacionProducto(
                    presentacionId = "BLISTER",
                    nombre = "Blíster x 10 Tab",
                    empaque = "Blíster",
                    cantidad = 10.0,
                    unidadMedida = "Tab"
                )
            )
        }

        assertEquals(
            "1 tableta en cuarentena",
            AyudasDetalleProducto.mensajeCuarentena(0.01, paracetamol, true)
        )
        assertEquals(
            "1 tableta liberada",
            AyudasDetalleProducto.mensajeCuarentena(0.01, paracetamol, false)
        )
        assertEquals(
            "2 tabletas en cuarentena",
            AyudasDetalleProducto.mensajeCuarentena(0.02, paracetamol, true)
        )
        assertEquals(
            "1 blíster en cuarentena",
            AyudasDetalleProducto.mensajeCuarentena(0.1, paracetamol, true)
        )
    }

    @Test
    fun `formato limpia ruido de calculo sin truncar`() {
        assertEquals("0.3", AyudasDetalleProducto.formatearCantidadExacta(0.1 + 0.2))
        assertEquals("2.25", AyudasDetalleProducto.formatearCantidadExacta(2.25))
        assertEquals("3", AyudasDetalleProducto.formatearCantidadExacta(3.0))
    }

    @Test
    fun `responsable vacio muestra sin registrar y nunca inventa autor`() {
        assertEquals("Sin registrar", AyudasDetalleProducto.nombreResponsableKardex(""))
        assertEquals("Sin registrar", AyudasDetalleProducto.nombreResponsableKardex("   "))
        assertEquals("María", AyudasDetalleProducto.nombreResponsableKardex("María"))
    }
}
