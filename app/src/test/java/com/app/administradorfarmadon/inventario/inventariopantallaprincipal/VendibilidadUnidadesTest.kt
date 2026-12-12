package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vendibilidad.logica.DetectorVendibilidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Alcance de venta: cajas contra tabletas se comparan en la MISMA unidad.
 *
 * El stock se cuenta en envases (cajas, frascos) y cada presentación declara
 * cuántas unidades de contenido consume. Si el detector compara "20 cajas"
 * contra "100 tabletas" sin convertir, la campana grita que no alcanza ni para
 * una caja cuando en el estante hay 2.000 tabletas.
 */
class VendibilidadUnidadesTest {

    private fun producto(
        empaque: String,
        contenido: String,
        unidadContenido: String,
        stockEnvases: Double,
        presentaciones: List<PresentacionResumen>
    ) = PharmProduct(
        id = "prod-1",
        name = "Amoxicilina 500mg",
        presentation = "$empaque · 500mg",
        code = "7750001",
        category = "Antibióticos",
        empaque = empaque,
        stock = stockEnvases.toInt(),
        stockFisico = stockEnvases,
        minStock = 0,
        expiryDate = "—",
        status = "Disponible",
        content = contenido,
        contentUnit = unidadContenido,
        presentaciones = presentaciones
    )

    private val cajaX100 = PresentacionResumen(
        id = "pres-caja",
        nombre = "Caja x 100",
        precio = 45.0,
        unidades = 100,
        unidadMedida = "Tab"
    )

    private val tabletaSuelta = PresentacionResumen(
        id = "pres-tableta",
        nombre = "Tableta",
        precio = 0.5,
        unidades = 1,
        unidadMedida = "Tab"
    )

    @Test
    fun `veinte cajas de cien tabletas alcanzan para la caja`() {
        val p = producto("Caja", "100", "Tab", 20.0, listOf(cajaX100, tabletaSuelta))

        val alertas = DetectorVendibilidad.detectar(p)

        assertFalse(
            "2.000 tabletas en el estante alcanzan de sobra para una caja de 100",
            alertas.any { it.tipo == TipoAlerta.PRESENTACION_AGOTADA }
        )
    }

    @Test
    fun `media caja no alcanza para una caja y lo dice en tabletas`() {
        val p = producto("Caja", "100", "Tab", 0.5, listOf(cajaX100))

        val alerta = DetectorVendibilidad.detectar(p)
            .firstOrNull { it.tipo == TipoAlerta.PRESENTACION_AGOTADA }

        assertTrue("Con 50 tabletas no se vende una caja de 100", alerta != null)
        assertEquals("50 Tab", alerta?.valorActual)
        assertTrue(alerta?.mensaje.orEmpty().contains("50 Tab"))
    }

    @Test
    fun `un jarabe de un litro y medio se compara en mililitros`() {
        val p = producto(
            empaque = "Frasco",
            contenido = "1.5",
            unidadContenido = "L",
            stockEnvases = 3.0,
            presentaciones = listOf(
                PresentacionResumen(id = "pres-frasco", nombre = "Frasco x 1.5 L", precio = 18.0, unidades = 1500, unidadMedida = "ml")
            )
        )

        val alertas = DetectorVendibilidad.detectar(p)

        assertFalse(
            "4.500 ml disponibles alcanzan para un frasco de 1.500 ml",
            alertas.any { it.tipo == TipoAlerta.PRESENTACION_AGOTADA }
        )
    }

    @Test
    fun `sin contenido conocido no se inventa una alarma de alcance`() {
        // Hay 20 envases en el estante, pero la ficha no dice cuánto trae cada uno:
        // sin ese dato no se puede afirmar que "no alcanza" (R3: no inventar verdad).
        val p = producto("Caja", "", "", 20.0, listOf(cajaX100))

        val alertas = DetectorVendibilidad.detectar(p)

        assertFalse(
            "Sin contenido del envase no se puede afirmar que no alcanza",
            alertas.any { it.tipo == TipoAlerta.PRESENTACION_AGOTADA }
        )
    }

    @Test
    fun `producto con unidad cerrada sin contenido fraccionable detecta venta a perdida`() {
        // Por ejemplo un termómetro digital o crema que no se fracciona (contenidoEnvase = 0.0)
        // Costo = 25.0, Precio venta = 20.0 (venta a pérdida)
        val p = PharmProduct(
            id = "prod-termometro",
            name = "Termómetro Digital",
            presentation = "Unidad",
            code = "7750002",
            category = "Dispositivos",
            empaque = "Unidad",
            stock = 5,
            stockFisico = 5.0,
            minStock = 0,
            expiryDate = "—",
            status = "Disponible",
            content = "",
            contentUnit = "",
            purchasePrice = 25.0,
            presentaciones = listOf(
                PresentacionResumen(
                    id = "pres-unidad",
                    nombre = "Unidad",
                    precio = 20.0,
                    unidades = 1,
                    unidadMedida = "Und"
                )
            )
        )

        val alertas = DetectorVendibilidad.detectar(p)

        assertTrue(
            "Debe alertar margen bajo cuando una unidad cerrada se vende por debajo del costo",
            alertas.any { it.tipo == TipoAlerta.MARGEN_BAJO }
        )
    }

    @Test
    fun `lote mas proximo a costo cero usa el costo de referencia de lotes comprados`() {
        // Si el lote próximo a vencer entró con costo 0 (ej. muestra), pero existen lotes comprados
        // valorizados en 30.0, se usa ese costo de referencia y alerta si el precio es 25.0
        val loteMuestra = LoteProducto(
            loteId = "lote-muestra",
            numero = "LOTE-MUESTRA",
            cantidad = 2.0,
            vencimiento = "2026-11-01",
            costoCompraUnitario = 0.0
        )
        val loteComprado = LoteProducto(
            loteId = "lote-comprado",
            numero = "LOTE-COMPRADO",
            cantidad = 10.0,
            vencimiento = "2027-01-01",
            costoCompraUnitario = 30.0
        )

        val p = PharmProduct(
            id = "prod-jarabe",
            name = "Jarabe Infantil",
            presentation = "Frasco x 120ml",
            code = "7750003",
            category = "Jarabes",
            empaque = "Frasco",
            stock = 12,
            stockFisico = 12.0,
            minStock = 0,
            expiryDate = "2026-11-01",
            status = "Disponible",
            content = "120",
            contentUnit = "ml",
            lotes = listOf(loteMuestra, loteComprado),
            presentaciones = listOf(
                PresentacionResumen(
                    id = "pres-frasco",
                    nombre = "Frasco x 120ml",
                    precio = 25.0,
                    unidades = 120,
                    unidadMedida = "ml"
                )
            )
        )

        val alertas = DetectorVendibilidad.detectar(p)

        assertTrue(
            "Debe usar el costo de los lotes valorizados cuando el lote proximo tiene costo 0",
            alertas.any { it.tipo == TipoAlerta.MARGEN_BAJO }
        )
    }

    @Test
    fun `sin contenido conocido y presentacion multiunidad no inventa falsa venta a perdida`() {
        val p = producto("Caja", "", "", 20.0, listOf(cajaX100)).copy(
            purchasePrice = 30.0
        )

        val alertas = DetectorVendibilidad.detectar(p)

        assertFalse(
            "Sin contenido base del envase no debe multiplicar el costo de la caja por 100 unidades",
            alertas.any { it.tipo == TipoAlerta.MARGEN_BAJO }
        )
    }

    @Test
    fun `producto cuyo unico lote es noValorizado no dispara falsa perdida por precioCompra historico`() {
        val loteDonacion = LoteProducto(
            loteId = "lote-donacion",
            numero = "LOTE-DON",
            cantidad = 5.0,
            vencimiento = "2027-05-01",
            costoCompraUnitario = 0.0,
            noValorizado = true
        )
        val p = PharmProduct(
            id = "prod-donacion",
            name = "Alcohol Medicinal",
            presentation = "Frasco",
            code = "7750004",
            category = "Antisépticos",
            empaque = "Frasco",
            stock = 5,
            stockFisico = 5.0,
            minStock = 0,
            expiryDate = "2027-05-01",
            status = "Disponible",
            content = "",
            contentUnit = "",
            purchasePrice = 25.0,
            lotes = listOf(loteDonacion),
            presentaciones = listOf(
                PresentacionResumen(
                    id = "pres-frasco",
                    nombre = "Frasco",
                    precio = 15.0,
                    unidades = 1,
                    unidadMedida = "Und"
                )
            )
        )

        val alertas = DetectorVendibilidad.detectar(p)

        assertFalse(
            "Si el único lote activo es noValorizado (donación/muestra), su costo real es 0 y no hay pérdida",
            alertas.any { it.tipo == TipoAlerta.MARGEN_BAJO }
        )
    }

    @Test
    fun `presentacion de solo conteo sin precio no genera alerta de sin precio`() {
        val blisterSoloConteo = PresentacionResumen(
            id = "pres-blister",
            nombre = "Blíster x 5 Tab",
            precio = 0.0,
            unidades = 5,
            unidadMedida = "Tab",
            esSoloConteo = true
        )
        val p = producto(
            empaque = "Caja",
            contenido = "10",
            unidadContenido = "Tab",
            stockEnvases = 5.0,
            presentaciones = listOf(cajaX100.copy(unidades = 10, nombre = "Caja x 10 Tab"), blisterSoloConteo)
        )

        val alertas = DetectorVendibilidad.detectar(p)

        assertFalse(
            "Una presentación de solo conteo nunca debe disparar alerta de Sin precio",
            alertas.any { it.tipo == TipoAlerta.PRESENTACION_SIN_PRECIO }
        )
    }
}
