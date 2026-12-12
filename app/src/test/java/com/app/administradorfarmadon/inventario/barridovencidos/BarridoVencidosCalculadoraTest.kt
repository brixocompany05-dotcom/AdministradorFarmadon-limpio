package com.app.administradorfarmadon.inventario.barridovencidos

import com.app.administradorfarmadon.inventario.barridovencidos.logica.BarridoVencidosCalculadora
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.DestinoBarrido
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BarridoVencidosCalculadoraTest {

    private fun producto(
        id: String = "p1",
        activo: Boolean = true,
        lotes: List<LoteProducto>
    ) = PharmProduct(
        id = id,
        name = "Producto $id",
        presentation = "Caja",
        code = "775{id}000000".replace("{id}", id),
        category = "General",
        stock = 0,
        minStock = 1,
        expiryDate = "",
        status = "Disponible",
        activo = activo,
        lotes = lotes
    )

    private fun lote(
        numero: String,
        vencimiento: String,
        cantidad: Double = 10.0,
        bloqueada: Double = 0.0,
        costo: Double = 2.0,
        proveedor: String = "Distribuidora X",
        factura: String = "F001-000100",
        noValorizado: Boolean = false
    ) = LoteProducto(
        numero = numero,
        vencimiento = vencimiento,
        cantidad = cantidad,
        cantidadBloqueada = bloqueada,
        costoCompraUnitario = costo,
        nroFactura = factura,
        proveedorNombre = proveedor,
        noValorizado = noValorizado
    )

    @Test
    fun soloEntraElLoteVencidoConFechaValidaYExistencia() {
        val productos = listOf(
            producto(
                lotes = listOf(
                    lote("VENCIDO-1", "01/2026"),
                    lote("VIGENTE-1", "12/2028"),
                    lote("ILEGIBLE-1", "abc"),
                    lote("SIN-STOCK", "01/2026", cantidad = 0.0),
                    lote("SOLO-BLOQUEADO", "02/2026", cantidad = 0.0, bloqueada = 3.0)
                )
            ),
            producto(id = "p2", activo = false, lotes = listOf(lote("PAUSADO-1", "01/2026")))
        )

        val lineas = BarridoVencidosCalculadora.construirLineas(productos)

        assertEquals(2, lineas.size)
        assertEquals(2, BarridoVencidosCalculadora.contarLotesVencidos(productos))
        val vencido = lineas.first { it.loteNumero == "VENCIDO-1" }
        assertEquals(20.0, vencido.valorTotal, 0.001)
        assertEquals("Distribuidora X", vencido.proveedorEtiqueta)
        assertTrue(BarridoVencidosCalculadora.puedeDevolverProveedor(vencido))
        assertNull(BarridoVencidosCalculadora.motivoNoElegible(vencido, DestinoBarrido.DAR_DE_BAJA))
        assertNull(
            BarridoVencidosCalculadora.motivoNoElegible(vencido, DestinoBarrido.DEVOLVER_PROVEEDOR)
        )
        val soloBloqueado = lineas.first { it.loteNumero == "SOLO-BLOQUEADO" }
        assertNotNull(
            BarridoVencidosCalculadora.motivoNoElegible(soloBloqueado, DestinoBarrido.CUARENTENA)
        )
    }

    @Test
    fun muestraYSinProveedor_noSeMetenEnLaMismaBolsa() {
        val productos = listOf(
            producto(
                lotes = listOf(
                    lote("MUESTRA-1", "01/2026", noValorizado = true),
                    lote(
                        "SIN-PROV-1",
                        "01/2026",
                        proveedor = "Sin Proveedor",
                        factura = "S/C"
                    )
                )
            )
        )
        val lineas = BarridoVencidosCalculadora.construirLineas(productos)
        assertEquals(2, lineas.size)

        val muestra = lineas.first { it.loteNumero == "MUESTRA-1" }
        assertTrue(muestra.esMuestra)
        assertNotNull(
            BarridoVencidosCalculadora.motivoNoElegible(muestra, DestinoBarrido.DAR_DE_BAJA)
        )
        assertNotNull(
            BarridoVencidosCalculadora.motivoNoElegible(muestra, DestinoBarrido.DEVOLVER_PROVEEDOR)
        )

        val sinProv = lineas.first { it.loteNumero == "SIN-PROV-1" }
        assertFalse(BarridoVencidosCalculadora.puedeDevolverProveedor(sinProv))
        assertNotNull(
            BarridoVencidosCalculadora.motivoNoElegible(sinProv, DestinoBarrido.DEVOLVER_PROVEEDOR)
        )
        assertNull(
            BarridoVencidosCalculadora.motivoNoElegible(sinProv, DestinoBarrido.DAR_DE_BAJA)
        )
    }

    @Test
    fun gruposAgrupanPorProveedorConSuValor() {
        val productos = listOf(
            producto(
                lotes = listOf(
                    lote("A-1", "01/2026", cantidad = 10.0, costo = 2.0),
                    lote("A-2", "02/2026", cantidad = 5.0, costo = 4.0)
                )
            ),
            producto(
                id = "p9",
                lotes = listOf(
                    lote("B-1", "01/2026", cantidad = 1.0, costo = 100.0, proveedor = "Lab Y")
                )
            )
        )
        val grupos = BarridoVencidosCalculadora.grupos(
            BarridoVencidosCalculadora.construirLineas(productos)
        )

        assertEquals(2, grupos.size)
        assertEquals("Lab Y", grupos.first().proveedor)
        assertEquals(100.0, grupos.first().valorTotal, 0.001)
        assertEquals(2, grupos[1].cantidadLotes)
        assertEquals(40.0, grupos[1].valorTotal, 0.001)
    }

    @Test
    fun cadaCompensacionExigeLoMismoQueEnLaFichaDelLote() {
        val sinFactura = BarridoVencidosCalculadora.construirLineas(
            listOf(
                producto(
                    lotes = listOf(lote("SIN-FACT-1", "01/2026", factura = "S/C"))
                )
            )
        ).single()
        assertNotNull(
            BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                sinFactura,
                CompensacionProveedor.NOTA_CREDITO
            )
        )
        assertNull(
            BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                sinFactura,
                CompensacionProveedor.REEMBOLSO
            )
        )
        assertNull(
            BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                sinFactura,
                CompensacionProveedor.CANJE
            )
        )

        val sinCosto = BarridoVencidosCalculadora.construirLineas(
            listOf(
                producto(
                    lotes = listOf(lote("SIN-COSTO-1", "01/2026", costo = 0.0))
                )
            )
        ).single()
        assertNotNull(
            BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                sinCosto,
                CompensacionProveedor.NOTA_CREDITO
            )
        )
        assertNotNull(
            BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                sinCosto,
                CompensacionProveedor.REEMBOLSO
            )
        )
        assertNull(
            BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                sinCosto,
                CompensacionProveedor.CANJE
            )
        )

        val sinProveedor = BarridoVencidosCalculadora.construirLineas(
            listOf(
                producto(
                    lotes = listOf(
                        lote(
                            "SIN-PROV-2",
                            "01/2026",
                            proveedor = "Sin proveedor identificado",
                            factura = "S/C"
                        )
                    )
                )
            )
        ).single()
        CompensacionProveedor.entries.forEach { compensacion ->
            assertNotNull(
                BarridoVencidosCalculadora.motivoCompensacionNoDisponible(
                    sinProveedor,
                    compensacion
                )
            )
        }
        assertEquals(
            "Reposición",
            BarridoVencidosCalculadora.etiquetaCompensacion(CompensacionProveedor.CANJE)
        )
        assertEquals(
            "Sin compensación",
            BarridoVencidosCalculadora.etiquetaCompensacion(
                CompensacionProveedor.SIN_COMPENSACION
            )
        )
    }
}
