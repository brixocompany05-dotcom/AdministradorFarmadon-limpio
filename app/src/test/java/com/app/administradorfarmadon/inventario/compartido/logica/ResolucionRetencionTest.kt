package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la resolución de unidades retenidas.
 *
 * Una compra y una muestra no se resuelven igual: la compra puede volver al
 * proveedor o irse a pérdida; la muestra vuelve al laboratorio o se descarta
 * sin costo. Una unidad retenida nunca se libera sin decidir.
 */
class ResolucionRetencionTest {

    @Test
    fun `una compra ofrece liberar, devolver al proveedor o dar de baja`() {
        assertEquals(
            listOf(
                OpcionResolucionRetencion.LIBERAR,
                OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
                OpcionResolucionRetencion.DAR_DE_BAJA
            ),
            ReglasResolucionRetencion.opciones(esMuestra = false)
        )
    }

    @Test
    fun `una compra sin proveedor no ofrece devolver lo que no se puede reclamar`() {
        assertEquals(
            listOf(
                OpcionResolucionRetencion.LIBERAR,
                OpcionResolucionRetencion.DAR_DE_BAJA
            ),
            ReglasResolucionRetencion.opciones(
                esMuestra = false,
                puedeDevolverProveedor = false
            )
        )
    }

    @Test
    fun `una muestra ofrece liberar, volver al laboratorio o descartarse`() {
        assertEquals(
            listOf(
                OpcionResolucionRetencion.LIBERAR,
                OpcionResolucionRetencion.DEVOLVER_LABORATORIO,
                OpcionResolucionRetencion.DESCARTAR_MUESTRA
            ),
            ReglasResolucionRetencion.opciones(esMuestra = true)
        )
    }

    @Test
    fun `devolver al proveedor o al laboratorio exige guia`() {
        assertTrue(ReglasResolucionRetencion.requiereGuia(OpcionResolucionRetencion.DEVOLVER_PROVEEDOR))
        assertTrue(ReglasResolucionRetencion.requiereGuia(OpcionResolucionRetencion.DEVOLVER_LABORATORIO))
        assertFalse(ReglasResolucionRetencion.requiereGuia(OpcionResolucionRetencion.LIBERAR))
        assertFalse(ReglasResolucionRetencion.requiereGuia(OpcionResolucionRetencion.DESCARTAR_MUESTRA))
    }

    @Test
    fun `dar de baja exige un motivo auditables`() {
        assertTrue(ReglasResolucionRetencion.requiereMotivoBaja(OpcionResolucionRetencion.DAR_DE_BAJA))
        assertFalse(ReglasResolucionRetencion.requiereMotivoBaja(OpcionResolucionRetencion.LIBERAR))
        assertTrue(ReglasResolucionRetencion.motivosBaja.isNotEmpty())
        assertTrue(ReglasResolucionRetencion.motivosBaja.all { it.trim().length >= 5 })
    }

    @Test
    fun `el titulo de liberar cambia entre compra y muestra`() {
        assertEquals(
            "Volver a la venta",
            ReglasResolucionRetencion.titulo(OpcionResolucionRetencion.LIBERAR, esMuestra = false)
        )
        assertEquals(
            "Volver a disponible",
            ReglasResolucionRetencion.titulo(OpcionResolucionRetencion.LIBERAR, esMuestra = true)
        )
    }

    @Test
    fun `los motivos de devolucion son claros y auditables`() {
        assertTrue(ReglasResolucionRetencion.motivosDevolucion.isNotEmpty())
        assertTrue(ReglasResolucionRetencion.motivosDevolucion.all { it.trim().length >= 5 })
    }

    @Test
    fun `una muestra danada se recomienda descartar`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = true,
            motivoBloqueo = "Empaque roto o frasco deteriorado",
            puedeDevolverProveedor = false
        )

        assertEquals(OpcionResolucionRetencion.DESCARTAR_MUESTRA, recomendacion.opcion)
    }

    @Test
    fun `una muestra separada para devolucion se recomienda devolver al origen`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = true,
            motivoBloqueo = "Separación para devolución a distribuidor",
            puedeDevolverProveedor = false
        )

        assertEquals(OpcionResolucionRetencion.DEVOLVER_LABORATORIO, recomendacion.opcion)
    }

    @Test
    fun `una compra con alerta sanitaria se recomienda devolver al proveedor`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = false,
            motivoBloqueo = "Alerta sanitaria oficial o retiro de mercado",
            puedeDevolverProveedor = true
        )

        assertEquals(OpcionResolucionRetencion.DEVOLVER_PROVEEDOR, recomendacion.opcion)
    }

    @Test
    fun `una compra rota sin reclamo se recomienda dar de baja`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = false,
            motivoBloqueo = "Empaque roto o frasco deteriorado",
            puedeDevolverProveedor = true
        )

        assertEquals(OpcionResolucionRetencion.DAR_DE_BAJA, recomendacion.opcion)
    }

    @Test
    fun `una inspeccion preventiva se recomienda liberar`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = false,
            motivoBloqueo = "Inspección preventiva interna",
            puedeDevolverProveedor = true
        )

        assertEquals(OpcionResolucionRetencion.LIBERAR, recomendacion.opcion)
    }

    @Test
    fun `sin proveedor una alerta sanitaria se resuelve como baja`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = false,
            motivoBloqueo = "Alerta sanitaria oficial o retiro de mercado",
            puedeDevolverProveedor = false
        )

        assertEquals(OpcionResolucionRetencion.DAR_DE_BAJA, recomendacion.opcion)
    }

    @Test
    fun `un producto equivocado se recomienda reponer con otro`() {
        assertEquals(
            CompensacionProveedor.CANJE,
            ReglasResolucionRetencion.recomendarCompensacion("Producto equivocado")
        )
    }

    @Test
    fun `un retiro de mercado se recomienda cerrar con nota de credito`() {
        assertEquals(
            CompensacionProveedor.NOTA_CREDITO,
            ReglasResolucionRetencion.recomendarCompensacion("Retiro de mercado")
        )
    }

    @Test
    fun `la compensacion guardada se lee con compatibilidad`() {
        assertEquals(CompensacionProveedor.CANJE, CompensacionProveedor.desde("CANJE_FISICO"))
        assertEquals(
            CompensacionProveedor.NOTA_CREDITO,
            CompensacionProveedor.desde("NOTA_CREDITO_DINERO")
        )
        assertEquals(
            CompensacionProveedor.SIN_COMPENSACION,
            CompensacionProveedor.desde("sin_compensacion")
        )
    }

    @Test
    fun `una retencion sin motivo con factura se recomienda devolver`() {
        val recomendacion = ReglasResolucionRetencion.recomendar(
            esMuestra = false,
            motivoBloqueo = "",
            puedeDevolverProveedor = true
        )

        assertEquals(OpcionResolucionRetencion.DEVOLVER_PROVEEDOR, recomendacion.opcion)
    }

    @Test
    fun `un reclamo resuelto ya no queda pendiente`() {
        assertTrue(EstadoReclamoProveedor.estaPendiente("PENDIENTE_NOTA_CREDITO"))
        assertFalse(EstadoReclamoProveedor.estaPendiente("RESUELTO"))
    }
}
