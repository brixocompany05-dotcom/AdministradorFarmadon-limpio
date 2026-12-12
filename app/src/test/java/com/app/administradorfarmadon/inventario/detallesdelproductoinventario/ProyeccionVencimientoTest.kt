package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.EstadoProyeccionLote
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

/**
 * Reglas duras de la proyección de vencimiento.
 *
 * Lo que se prueba no es un texto: es la cuenta. Sin ventas registradas no
 * existe forma de saber cuánto se consumirá, así que la app no puede declarar
 * una pérdida completa. El riesgo monetario solo se declara cuando el
 * vencimiento entra en la ventana de alerta real.
 */
class ProyeccionVencimientoTest {

    /**
     * Arma un lote de 2 cajas con costo unitario S/1.
     *
     * @param vencimiento Texto de vencimiento "MM/yyyy".
     * @return Lote listo para proyectar.
     */
    private fun loteConVencimiento(vencimiento: String): LoteProducto = LoteProducto(
        numero = "LOT-IBU-001",
        loteId = "LOT-IBU-001",
        vencimiento = vencimiento,
        cantidad = 2.0,
        cantidadBloqueada = 0.0,
        costoCompraUnitario = 1.0,
        costoUltimoIngreso = 2.0,
        costoUltimoIngresoUnitario = 1.0
    )

    /**
     * Formatea un mes como "MM/yyyy", igual que la ficha real.
     *
     * @param mes Mes calendario.
     * @return Texto de vencimiento.
     */
    private fun textoVencimiento(mes: YearMonth): String =
        String.format(java.util.Locale.US, "%02d/%d", mes.monthValue, mes.year)

    @Test
    fun sinVentasYVencimientoLejanoNoDeclaraRiesgo() {
        val lote = loteConVencimiento(textoVencimiento(YearMonth.now().plusMonths(7)))
        val proyeccion = AnaliticaRotacionHelper.proyectarLotesSecuencialFefo(
            lotesActivos = listOf(lote),
            diasAlertaVencimiento = 60,
            promedioDiario = 0.0,
            totalVendido30Dias = 0.0,
            ahoraMs = System.currentTimeMillis()
        ).single()

        assertEquals(0.0, proyeccion.dineroEnRiesgo, 0.0001)
        assertEquals(0.0, proyeccion.unidadesSobrantesPorVencimiento, 0.0001)
        assertEquals(EstadoProyeccionLote.SIN_ROTACION_ESTANCADO, proyeccion.estado)
        assertTrue(proyeccion.explicacionSincera.contains("todavía no hay una pérdida proyectada"))
    }

    @Test
    fun sinVentasPeroVenceDentroDeLaAlertaSiDeclaraRiesgo() {
        val lote = loteConVencimiento(textoVencimiento(YearMonth.now()))
        val proyeccion = AnaliticaRotacionHelper.proyectarLotesSecuencialFefo(
            lotesActivos = listOf(lote),
            diasAlertaVencimiento = 60,
            promedioDiario = 0.0,
            totalVendido30Dias = 0.0,
            ahoraMs = System.currentTimeMillis()
        ).single()

        assertTrue(proyeccion.dineroEnRiesgo > 0.0)
        assertTrue(proyeccion.unidadesSobrantesPorVencimiento > 0.0)
        assertTrue(proyeccion.explicacionSincera.contains("corren riesgo"))
    }
}
