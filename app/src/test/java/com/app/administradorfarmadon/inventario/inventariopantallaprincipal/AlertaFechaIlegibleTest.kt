package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vencimiento.logica.DetectorVencimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fecha ilegible: un dato que falta, NO una mercadería caducada.
 *
 * El panel de alertas y la cinta "Vencidos" tienen que contar lo mismo: si la
 * fecha ilegible se anunciara como vencimiento, el panel mostraría más
 * vencidos que la cinta y el filtro, y la persona no sabría cuánta
 * mercadería hay que retirar del anaquel.
 */
class AlertaFechaIlegibleTest {

    private fun productoConLote(vencimiento: String) = PharmProduct(
        id = "prod-1",
        name = "Paracetamol 500mg",
        presentation = "Caja x 10",
        code = "7750001",
        category = "Analgésicos",
        stock = 10,
        stockFisico = 10.0,
        minStock = 2,
        expiryDate = vencimiento,
        status = "Disponible",
        lotes = listOf(
            LoteProducto(
                loteId = "lote-1",
                numero = "LOTE-101",
                vencimiento = vencimiento,
                cantidad = 10.0
            )
        )
    )

    @Test
    fun `una fecha ilegible avisa que hay que revisarla y no que esta vencida`() {
        val producto = productoConLote("no se lee")

        val alertas = DetectorVencimiento.detectar(producto, System.currentTimeMillis())

        assertTrue(
            "La fecha ilegible debe avisar con su propio tipo",
            alertas.any { it.tipo == TipoAlerta.VENCIMIENTO_ILEGIBLE }
        )
        assertFalse(
            "La fecha ilegible no es un vencimiento: no debe anunciarse como VENCIDO",
            alertas.any { it.tipo == TipoAlerta.VENCIDO }
        )
        assertTrue(
            "El mensaje debe mostrar la fecha tal como está escrita, para poder corregirla",
            alertas.first { it.tipo == TipoAlerta.VENCIMIENTO_ILEGIBLE }.mensaje.contains("«no se lee»")
        )
    }

    @Test
    fun `la cinta de vencidos y el filtro no cuentan la fecha ilegible`() {
        val producto = productoConLote("no se lee")

        assertFalse(
            "Un lote con fecha ilegible no cuenta como mercadería vencida",
            InventarioFilterLogic.esVencido(producto)
        )
    }

    @Test
    fun `un lote realmente vencido si se anuncia como vencido`() {
        val producto = productoConLote("01/01/2020")

        val alertas = DetectorVencimiento.detectar(producto, System.currentTimeMillis())

        assertTrue(alertas.any { it.tipo == TipoAlerta.VENCIDO })
        assertTrue(InventarioFilterLogic.esVencido(producto))
    }

    @Test
    fun `un dia se escribe en singular al vencer manana y al vencer ayer`() {
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val hoyMs = System.currentTimeMillis()
        val manana = sdf.format(Date(hoyMs + 86_400_000L))
        val ayer = sdf.format(Date(hoyMs - 86_400_000L))

        val venceManana = DetectorVencimiento.detectar(productoConLote(manana), hoyMs)
            .first { it.tipo == TipoAlerta.VENCIMIENTO_CRITICO }
        assertTrue(venceManana.mensaje.contains("Vence en 1 día ("))
        assertFalse(venceManana.mensaje.contains("1 días"))

        val vencioAyer = DetectorVencimiento.detectar(productoConLote(ayer), hoyMs)
            .first { it.tipo == TipoAlerta.VENCIDO }
        assertTrue(vencioAyer.mensaje.contains("hace 1 día ("))
        assertFalse(vencioAyer.mensaje.contains("1 días"))
    }
}
