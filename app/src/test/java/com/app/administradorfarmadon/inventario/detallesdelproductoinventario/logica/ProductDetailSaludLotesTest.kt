package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteInfo
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.ProductoBase
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class ProductDetailSaludLotesTest {

    private fun fechaEnDias(dias: Long): String {
        val hoy = Instant.ofEpochMilli(HoraServidor.ahoraMs())
            .atZone(ZoneId.systemDefault())
            .toLocalDate()
        return hoy.plusDays(dias).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    @Test
    fun `ventana de alerta respeta la configuracion real del producto`() {
        val prod90 = MoldeProductos(
            productoBase = ProductoBase(indice = "p1", nombre = "Producto 90"),
            loteInfo = LoteInfo(diasAlertaVencimiento = 90)
        )
        val prod45 = MoldeProductos(
            productoBase = ProductoBase(indice = "p2", nombre = "Producto 45"),
            loteInfo = LoteInfo(diasAlertaVencimiento = 45)
        )
        val prodSinConfig = MoldeProductos(
            productoBase = ProductoBase(indice = "p3", nombre = "Producto default"),
            loteInfo = LoteInfo(diasAlertaVencimiento = 0)
        )

        assertEquals(90, ProductDetailMapper.diasAlertaVencimientoEfectivo(prod90))
        assertEquals(45, ProductDetailMapper.diasAlertaVencimientoEfectivo(prod45))
        assertEquals(AlertaVencimiento.DIAS_AVISO_DEFECTO, ProductDetailMapper.diasAlertaVencimientoEfectivo(prodSinConfig))
    }

    @Test
    fun `lote en 45 dias es Por vencer si el producto avisa a 90 y Vigente si avisa a 30`() {
        val fecha45 = fechaEnDias(45)
        assertEquals(
            SaludVencimientoLote.POR_VENCER,
            ProductDetailMapper.clasificarVencimientoLote(fecha45, diasAlerta = 90)
        )
        assertEquals(
            SaludVencimientoLote.VIGENTE,
            ProductDetailMapper.clasificarVencimientoLote(fecha45, diasAlerta = 30)
        )
    }

    @Test
    fun `el dia exacto del vencimiento sigue siendo Por vencer y ayer ya es Vencido`() {
        val venceHoy = fechaEnDias(0)
        val vencioAyer = fechaEnDias(-1)

        assertEquals(
            SaludVencimientoLote.POR_VENCER,
            ProductDetailMapper.clasificarVencimientoLote(venceHoy, diasAlerta = 90)
        )
        assertEquals(
            SaludVencimientoLote.VENCIDO,
            ProductDetailMapper.clasificarVencimientoLote(vencioAyer, diasAlerta = 90)
        )
        assertEquals(
            SaludVencimientoLote.SIN_FECHA,
            ProductDetailMapper.clasificarVencimientoLote("", diasAlerta = 90)
        )
    }
}
