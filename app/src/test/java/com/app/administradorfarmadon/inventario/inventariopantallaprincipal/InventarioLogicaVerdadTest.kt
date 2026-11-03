package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventoryMetricsCalculator
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.stock.logica.DetectorStock
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vencimiento.logica.DetectorVencimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InventarioLogicaVerdadTest {

    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US)

    @Test
    fun stockFraccional_noDisparaAgotado_sinoStockBajo() {
        val productoFraccional = PharmProduct(
            id = "prod-1",
            name = "Amoxicilina 500mg",
            presentation = "Caja x 10",
            code = "7750001",
            category = "Antibióticos",
            stock = 0, // Redondeado a entero era 0
            stockFisico = 0.4, // Quedan 4 cápsulas
            minStock = 2,
            stockHumanReadable = "0 cajas + 4 cápsulas",
            expiryDate = "25/12/2026",
            status = "Disponible",
            nearestLoteNumero = "LOTE-101",
            lotes = listOf(
                LoteProducto(
                    loteId = "lote-1",
                    numero = "LOTE-101",
                    vencimiento = "25/12/2026",
                    cantidad = 0.4
                )
            )
        )

        val alertasStock = DetectorStock.detectar(productoFraccional)
        // No debe generar STOCK_AGOTADO porque hay 4 cápsulas físicas
        assertFalse("No debe marcarse como agotado si queda stock físico", alertasStock.any { it.tipo == TipoAlerta.STOCK_AGOTADO })
        // Debe avisar stock bajo porque 0.4 < minStock (2)
        assertTrue("Debe alertar stock bajo respecto al mínimo", alertasStock.any { it.tipo == TipoAlerta.STOCK_BAJO })
        val alertaBajo = alertasStock.first { it.tipo == TipoAlerta.STOCK_BAJO }
        assertEquals("0 cajas + 4 cápsulas", alertaBajo.valorActual)
    }

    @Test
    fun stockFraccional_noSilenciaAlertaDeVencimiento() {
        val hoyMs = System.currentTimeMillis()
        val fechaManana = sdf.format(Date(hoyMs + 86_400_000L))

        val productoConFraccionPorVencer = PharmProduct(
            id = "prod-2",
            name = "Ibuprofeno 400mg",
            presentation = "Caja x 20",
            code = "7750002",
            category = "Analgésicos",
            stock = 0, // Redondeado a entero era 0
            stockFisico = 0.25, // 5 tabletas
            minStock = 1,
            expiryDate = fechaManana,
            status = "Por vencer",
            nearestLoteNumero = "LOTE-999",
            lotes = listOf(
                LoteProducto(
                    loteId = "lote-999",
                    numero = "LOTE-999",
                    vencimiento = fechaManana,
                    cantidad = 0.25
                )
            )
        )

        val alertasVenc = DetectorVencimiento.detectar(productoConFraccionPorVencer, hoyMs)
        // Con el fix, no se devuelve emptyList() por culpa de p.stock == 0
        assertTrue("La alerta de vencimiento no debe silenciarse si hay stock físico", alertasVenc.isNotEmpty())
        assertEquals(TipoAlerta.VENCIMIENTO_CRITICO, alertasVenc.first().tipo)
    }

    @Test
    fun detectorVencimiento_sinLotesActivos_noGeneraAlertas() {
        val hoyMs = System.currentTimeMillis()
        val fechaHoy = sdf.format(Date(hoyMs))

        val productoSinLotes = PharmProduct(
            id = "prod-3",
            name = "Alcohol en gel",
            presentation = "Frasco 500ml",
            code = "7750003",
            category = "Higiene",
            stock = 0,
            stockFisico = 0.0,
            minStock = 1,
            expiryDate = fechaHoy,
            status = "Agotado",
            nearestLoteNumero = "",
            lotes = emptyList() // Sin lotes físicos: el anaquel está vacío
        )

        val alertasVenc = DetectorVencimiento.detectar(productoSinLotes, hoyMs)
        // Verdad de negocio: sin lote no hay stock físico, y sin stock físico no hay nada que pueda vencer
        assertTrue("No debe generar alertas de vencimiento si no hay lotes activos", alertasVenc.isEmpty())
    }

    @Test
    fun detectorVencimiento_loteVenceHoy_diceVenceHoy() {
        val hoyMs = System.currentTimeMillis()
        val fechaHoy = sdf.format(Date(hoyMs))

        val productoConLoteHoy = PharmProduct(
            id = "prod-4",
            name = "Paracetamol Jarabe",
            presentation = "Frasco 120ml",
            code = "7750004",
            category = "Analgésicos",
            stock = 5,
            stockFisico = 5.0,
            minStock = 1,
            expiryDate = fechaHoy,
            status = "Por vencer",
            nearestLoteNumero = "L-HOY",
            lotes = listOf(
                LoteProducto(
                    loteId = "lote-hoy",
                    numero = "L-HOY",
                    vencimiento = fechaHoy,
                    cantidad = 5.0
                )
            )
        )

        val alertasVenc = DetectorVencimiento.detectar(productoConLoteHoy, hoyMs)
        assertTrue(alertasVenc.isNotEmpty())
        val alerta = alertasVenc.first()
        assertEquals(TipoAlerta.VENCIMIENTO_CRITICO, alerta.tipo)
        assertTrue("El mensaje debe decir 'Vence hoy' y detallar el lote", alerta.mensaje.contains("Vence hoy"))
    }

    @Test
    fun metricasInventario_incluyeStockFraccionalEnAlertas() {
        val hoy = System.currentTimeMillis()
        val calculator = InventoryMetricsCalculator()

        val productoFraccional = PharmProduct(
            id = "p-1",
            name = "Prueba",
            presentation = "Caja",
            code = "123",
            category = "Test",
            stock = 0,
            stockFisico = 0.3,
            minStock = 2,
            expiryDate = "21/09/2026",
            status = "Por vencer",
            expiryTimestamp = hoy + 100_000L
        )

        val lowStockCount = calculator.calculateLowStockCount(listOf(productoFraccional))
        assertEquals(1, lowStockCount)

        val nearExpiryCount = calculator.calculateNearExpiryCount(listOf(productoFraccional))
        assertEquals(1, nearExpiryCount)
    }

    @Test
    fun filtroStockBajoMinimo_soloAplicaCuandoMinStockMayorACero() {
        val productoSinMinimo = PharmProduct(
            id = "prod-sin-min",
            name = "Shampoo Anticaspa",
            presentation = "Frasco",
            code = "SH-1",
            category = "Cuidado Personal",
            stock = 0,
            stockFisico = 0.0,
            minStock = 0, // Sin alerta configurada
            expiryDate = "—",
            status = "Agotado"
        )

        val productoConMinimo = PharmProduct(
            id = "prod-con-min",
            name = "Jarabe Tos",
            presentation = "Frasco",
            code = "JB-1",
            category = "Respiratorio",
            stock = 1,
            stockFisico = 1.0,
            minStock = 5, // Mínimo configurado en 5
            expiryDate = "—",
            status = "Stock bajo"
        )

        val filtros = com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState(
            stockBajoMinimo = true
        )

        val filtrados = com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic.applyFilters(
            listOf(productoSinMinimo, productoConMinimo),
            filtros
        )

        // No debe incluir el producto sin mínimo aunque esté en 0
        assertFalse("El producto con minStock=0 no debe salir en bajo mínimo", filtrados.any { it.id == "prod-sin-min" })
        // Debe incluir el producto que sí tiene mínimo configurado y está por debajo
        assertTrue("El producto con minStock=5 y stock=1 debe salir en bajo mínimo", filtrados.any { it.id == "prod-con-min" })
    }

    @Test
    fun filtroSoloConLotes_reconoceLotesFraccionales_yExcluyeSinLotes() {
        val productoConLoteFraccional = PharmProduct(
            id = "prod-lote-frac",
            name = "Azitromicina 500mg",
            presentation = "Caja x 10",
            code = "AZ-1",
            category = "Antibióticos",
            stock = 0,
            stockFisico = 0.4,
            minStock = 1,
            expiryDate = "30/11/2026",
            status = "Disponible",
            lotes = listOf(
                LoteProducto(
                    loteId = "lote-f1",
                    numero = "L-552",
                    vencimiento = "30/11/2026",
                    cantidad = 0.4
                )
            )
        )

        val productoSinLotes = PharmProduct(
            id = "prod-sin-lotes",
            name = "Venda Elástica",
            presentation = "Unidad",
            code = "VD-1",
            category = "Primeros Auxilios",
            stock = 10,
            stockFisico = 10.0,
            minStock = 2,
            expiryDate = "—",
            status = "Disponible",
            lotes = emptyList()
        )

        val filtros = com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState(
            soloConLotes = true
        )

        val filtrados = com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic.applyFilters(
            listOf(productoConLoteFraccional, productoSinLotes),
            filtros
        )

        assertTrue("El producto con lote fraccional debe ser incluido", filtrados.any { it.id == "prod-lote-frac" })
        assertFalse("El producto sin lotes registrados no debe ser incluido", filtrados.any { it.id == "prod-sin-lotes" })
    }

    @Test
    fun analiticaRotacion_productoAltaRotacion_prediceRotacionSegura() {
        val ahoraMs = System.currentTimeMillis()
        val fechaVencimiento70Dias = sdf.format(Date(ahoraMs + 70L * 86_400_000L))

        val lote = LoteProducto(
            loteId = "lote-para",
            numero = "L-PARACETAMOL",
            vencimiento = fechaVencimiento70Dias,
            cantidad = 10.0,
            costoCompraUnitario = 2.5
        )

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-para"
            nombre = "Paracetamol 500mg"
            precioCompra = 2.5
            lotes = mapOf("lote-para" to lote)
        }

        // 60 unidades vendidas en los últimos 30 días (2 cajas/día)
        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-1",
                productoId = "prod-para",
                tipo = "VENTA_POS",
                cantidad = -60.0,
                fechaMs = ahoraMs - (5L * 86_400_000L) // Vendido hace 5 días
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        assertEquals(60.0, resumen.totalVendidoUltimos30Dias, 0.01)
        assertEquals(2.0, resumen.promedioVentaDiaria, 0.01)
        assertEquals(5, resumen.diasStockAutonomia) // 10 / 2 = 5 días de stock
        assertFalse(resumen.hayLotesEnRiesgo)
        assertEquals(0.0, resumen.totalDineroEnRiesgo, 0.01)
        assertEquals(com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.EstadoProyeccionLote.ROTACION_SEGURA, resumen.lotesAnalizados.first().estado)
    }

    @Test
    fun analiticaRotacion_productoBajaRotacion_prediceRiesgoSobranteYCapital() {
        val ahoraMs = System.currentTimeMillis()
        val fechaVencimiento70Dias = sdf.format(Date(ahoraMs + 70L * 86_400_000L))

        val lote = LoteProducto(
            loteId = "lote-crema",
            numero = "L-CREMA",
            vencimiento = fechaVencimiento70Dias,
            cantidad = 10.0,
            costoCompraUnitario = 40.0
        )

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-crema"
            nombre = "Crema Cicatrizante 50g"
            precioCompra = 40.0
            lotes = mapOf("lote-crema" to lote)
        }

        // Solo 1 unidad vendida en el último mes
        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-2",
                productoId = "prod-crema",
                tipo = "VENTA_POS",
                cantidad = -1.0,
                fechaMs = ahoraMs - (10L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        assertEquals(1.0, resumen.totalVendidoUltimos30Dias, 0.01)
        assertTrue(resumen.hayLotesEnRiesgo)
        val proyLote = resumen.lotesAnalizados.first()
        assertEquals(com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.EstadoProyeccionLote.RIESGO_SOBRANTE, proyLote.estado)
        assertTrue("Debe calcular sobrante mayor a 7 unidades", proyLote.unidadesSobrantesEstimadas >= 7.0)
        assertTrue("Debe calcular capital en riesgo mayor a S/ 250", proyLote.dineroEnRiesgo >= 250.0)
    }

    @Test
    fun analiticaRotacion_normalizaFormatoComercial_sinMezclarNombreProducto() {
        val ahoraMs = System.currentTimeMillis()

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-ricino"
            nombre = "Aceite de Ricino 60ml"
            empaque = "Botella"
            precioCompra = 5.0
            presentaciones.add(
                com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto(
                    presentacionId = "pres-1",
                    nombre = "Aceite de Ricino 60ml", // Presentación que traía el nombre del producto
                    empaque = "Botella",
                    cantidad = 1.0,
                    precioventa = 10.0
                )
            )
        }

        // 2 movimientos: uno con el nombre del producto y otro con 'Botella'
        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-1",
                productoId = "prod-ricino",
                tipo = "VENTA_POS",
                presentacionNombre = "Aceite de Ricino 60ml",
                unidadVisual = "Botella",
                cantidad = -2.0,
                fechaMs = ahoraMs - (2L * 86_400_000L)
            ),
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-2",
                productoId = "prod-ricino",
                tipo = "VENTA_POS",
                presentacionNombre = "Botella",
                unidadVisual = "Botella",
                cantidad = -2.0,
                fechaMs = ahoraMs - (1L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        assertEquals(4.0, resumen.totalVendidoUltimos30Dias, 0.01)
        // Debe haber EXACTAMENTE 1 solo formato ("Botella") con 4 unidades (100%), no dos partidos al 50%
        assertEquals(1, resumen.desglosePresentaciones.size)
        val unicoFormato = resumen.desglosePresentaciones.first()
        assertEquals("Botella", unicoFormato.presentacionNombre)
        assertEquals(4.0, unicoFormato.unidadesVendidas, 0.01)
        assertEquals(100.0, unicoFormato.porcentajeTotal, 0.01)

        // Verifica que 4 unidades vendidas en el mes se clasifiquen como VENTA SEMANAL (~1 unid/semana), nunca "Clase C / 0.1 al día / hueso"
        assertEquals(com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.FrecuenciaDemanda.VENTA_SEMANAL, resumen.frecuenciaDemanda)
        assertEquals("VENTA SEMANAL", resumen.frecuenciaDemanda.etiqueta)
        assertTrue("El detalle debe expresar cadencia semanal (~1 unid/semana)", resumen.ritmoDetalle.contains("unid/semana"))
        assertFalse("Prohibido usar términos despectivos o jerga como 'hueso'", resumen.ritmoDetalle.contains("hueso", ignoreCase = true))
    }

    @Test
    fun analiticaRotacion_fefoSecuencial_lotesSimultaneosMismoVencimiento_noMultiplicaDemanda() {
        val ahoraMs = System.currentTimeMillis()
        val fechaVence5Dias = sdf.format(Date(ahoraMs + 5L * 86_400_000L))

        // Caso auditado:
        // Venta diaria: 2 unidades (60 en 30 días)
        // Lote A: 20 unidades, vence en 5 días
        // Lote B: 20 unidades, vence en 5 días
        // Lote C: 20 unidades, vence en 5 días
        // Demanda en 5 días: 2 * 5 = 10 unidades
        // Algoritmo determinista FEFO:
        // - Lote A: vende 10, sobran 10
        // - Lote B: vende 0, sobran 20
        // - Lote C: vende 0, sobran 20
        // Total vendido proyectado = 10 (NO 30)
        // Total sobrante = 50 unidades en riesgo
        val lotes = mapOf(
            "lote-A" to LoteProducto(loteId = "lote-A", numero = "LOTE-A", vencimiento = fechaVence5Dias, cantidad = 20.0, costoCompraUnitario = 10.0),
            "lote-B" to LoteProducto(loteId = "lote-B", numero = "LOTE-B", vencimiento = fechaVence5Dias, cantidad = 20.0, costoCompraUnitario = 10.0),
            "lote-C" to LoteProducto(loteId = "lote-C", numero = "LOTE-C", vencimiento = fechaVence5Dias, cantidad = 20.0, costoCompraUnitario = 10.0)
        )

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-test-fefo"
            nombre = "Solución Inyectable"
            precioCompra = 10.0
            this.lotes = lotes
        }

        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-1",
                productoId = "prod-test-fefo",
                tipo = "VENTA_POS",
                cantidad = -60.0,
                fechaMs = ahoraMs - (5L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        assertEquals(60.0, resumen.totalVendidoUltimos30Dias, 0.01)
        assertEquals(2.0, resumen.promedioVentaDiaria, 0.01)

        val lotesProy = resumen.lotesAnalizados
        assertEquals(3, lotesProy.size)

        val totalVendidasProyectadas = lotesProy.sumOf { it.unidadesEstimadasVenta }
        val totalSobrantesProyectadas = lotesProy.sumOf { it.unidadesSobrantesEstimadas }

        // Comprobación matemática crucial de la auditoría:
        // En 5 días a 2 unid/día solo se pueden vender 10 unidades en total, NUNCA 30
        assertEquals(10.0, totalVendidasProyectadas, 0.01)
        assertEquals(50.0, totalSobrantesProyectadas, 0.01)
        assertEquals(500.0, resumen.totalDineroEnRiesgo, 0.01) // 50 unid * S/ 10 costo
        assertEquals(50.0, resumen.totalUnidadesEnRiesgo, 0.01)

        val loteA = lotesProy.first { it.numeroLote == "LOTE-A" }
        assertEquals(10.0, loteA.unidadesEstimadasVenta, 0.01)
        assertEquals(10.0, loteA.unidadesSobrantesEstimadas, 0.01)

        val loteB = lotesProy.first { it.numeroLote == "LOTE-B" }
        assertEquals(0.0, loteB.unidadesEstimadasVenta, 0.01)
        assertEquals(20.0, loteB.unidadesSobrantesEstimadas, 0.01)

        val loteC = lotesProy.first { it.numeroLote == "LOTE-C" }
        assertEquals(0.0, loteC.unidadesEstimadasVenta, 0.01)
        assertEquals(20.0, loteC.unidadesSobrantesEstimadas, 0.01)
    }

    @Test
    fun analiticaRotacion_demandaNeta_descuentaDevolucionesYAnulaciones() {
        val ahoraMs = System.currentTimeMillis()

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-neto"
            nombre = "Jarabe Infantil 120ml"
            precioCompra = 8.0
        }

        // Salidas brutas = 20, Devolución = 3, Anulación = 2 -> Demanda neta = 15 unidades
        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "m1",
                productoId = "prod-neto",
                tipo = "VENTA_POS",
                cantidad = -20.0,
                fechaMs = ahoraMs - (10L * 86_400_000L)
            ),
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "m2",
                productoId = "prod-neto",
                tipo = "ENTRADA_DEVOLUCION",
                cantidad = 3.0,
                fechaMs = ahoraMs - (8L * 86_400_000L)
            ),
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "m3",
                productoId = "prod-neto",
                tipo = "ANULACION_VENTA",
                cantidad = 2.0,
                fechaMs = ahoraMs - (5L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        assertEquals(15.0, resumen.totalVendidoUltimos30Dias, 0.01)
        assertEquals(0.5, resumen.promedioVentaDiaria, 0.01) // 15 / 30 = 0.5 unid/día
    }

    @Test
    fun analiticaRotacion_fefoSecuencial_loteAgotadoAntesDeVencer_avanzaRelojTemporal() {
        val ahoraMs = System.currentTimeMillis()
        val fechaVence10Dias = sdf.format(Date(ahoraMs + 10L * 86_400_000L))

        // Caso auditado:
        // Ritmo = 2/día (60 ventas en 30 días)
        // Lote A: 4 unidades, vence en 10 días
        // Lote B: 100 unidades, vence en 10 días
        // Debe ocurrir:
        // 4 / 2 = 2 días para agotar Lote A.
        // Reloj t avanza a 2.0 días.
        // Para Lote B: quedan 10 - 2 = 8 días de ventana.
        // Capacidad restante: 8 * 2 = 16 unidades.
        // Sobrante B: 100 - 16 = 84 unidades.
        // Total vendido proyectado = 4 + 16 = 20 unidades (exactamente 10 días * 2 unid/día).
        // NUNCA A = 4 y B = 20 (lo que sumaría 24 superando la demanda total de 20).
        val lotes = mapOf(
            "lote-A" to LoteProducto(loteId = "lote-A", numero = "LOTE-A", vencimiento = fechaVence10Dias, cantidad = 4.0, costoCompraUnitario = 5.0),
            "lote-B" to LoteProducto(loteId = "lote-B", numero = "LOTE-B", vencimiento = fechaVence10Dias, cantidad = 100.0, costoCompraUnitario = 5.0)
        )

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-reloj"
            nombre = "Antibiótico Suspensión"
            precioCompra = 5.0
            this.lotes = lotes
        }

        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-1",
                productoId = "prod-reloj",
                tipo = "VENTA_POS",
                cantidad = -60.0,
                fechaMs = ahoraMs - (2L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        assertEquals(60.0, resumen.totalVendidoUltimos30Dias, 0.01)
        assertEquals(2.0, resumen.promedioVentaDiaria, 0.01)

        val lotesProy = resumen.lotesAnalizados
        val loteA = lotesProy.first { it.numeroLote == "LOTE-A" }
        val loteB = lotesProy.first { it.numeroLote == "LOTE-B" }

        // Lote A se agota en 2 días: 4 vendidas, 0 sobrante
        assertEquals(4.0, loteA.unidadesEstimadasVenta, 0.01)
        assertEquals(0.0, loteA.unidadesSobrantesEstimadas, 0.01)
        assertEquals(0.0, loteA.unidadesSobrantesPorVencimiento, 0.01)

        // Lote B consume desde t = 2 días hasta t = 10 días (8 días * 2 unid/día = 16 unidades)
        assertEquals(16.0, loteB.unidadesEstimadasVenta, 0.01)
        assertEquals(84.0, loteB.unidadesSobrantesEstimadas, 0.01)
        assertEquals(84.0, loteB.unidadesSobrantesPorVencimiento, 0.01)

        // Verificación de conservación estricta: 4 + 16 = 20 vendidas (exactamente 10 días * 2/día)
        assertEquals(20.0, loteA.unidadesEstimadasVenta + loteB.unidadesEstimadasVenta, 0.01)
        assertEquals(84.0, resumen.totalUnidadesEnRiesgo, 0.01)
    }

    @Test
    fun analiticaRotacion_fefoSecuencial_lotesVentana5Dias_4y100unidades_resulta4y6() {
        val ahoraMs = System.currentTimeMillis()
        val fechaVence5Dias = sdf.format(Date(ahoraMs + 5L * 86_400_000L))

        // Caso auditado explícito:
        // Lote A: 4 unidades, vence en 5 días
        // Lote B: 100 unidades, vence en 5 días
        // Ritmo: 2 unidades/día (demanda total en 5 días = 10)
        // Lote A consume 4 (t avanza a 2 días).
        // Demanda restante en los 5 días: 10 - 4 = 6 unidades.
        // Lote B vende 6 unidades, sobran 94.
        // Total vendido proyectado = 10 unidades (NUNCA A=4, B=20 que sumaría 24).
        val lotes = mapOf(
            "lote-A" to LoteProducto(loteId = "lote-A", numero = "LOTE-A", vencimiento = fechaVence5Dias, cantidad = 4.0, costoCompraUnitario = 5.0),
            "lote-B" to LoteProducto(loteId = "lote-B", numero = "LOTE-B", vencimiento = fechaVence5Dias, cantidad = 100.0, costoCompraUnitario = 5.0)
        )

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-5dias"
            nombre = "Jarabe Tos"
            precioCompra = 5.0
            this.lotes = lotes
        }

        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-1",
                productoId = "prod-5dias",
                tipo = "VENTA_POS",
                cantidad = -60.0,
                fechaMs = ahoraMs - (2L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        val loteA = resumen.lotesAnalizados.first { it.numeroLote == "LOTE-A" }
        val loteB = resumen.lotesAnalizados.first { it.numeroLote == "LOTE-B" }

        assertEquals(4.0, loteA.unidadesEstimadasVenta, 0.01)
        assertEquals(0.0, loteA.unidadesSobrantesEstimadas, 0.01)

        assertEquals(6.0, loteB.unidadesEstimadasVenta, 0.01)
        assertEquals(94.0, loteB.unidadesSobrantesEstimadas, 0.01)

        assertEquals(10.0, loteA.unidadesEstimadasVenta + loteB.unidadesEstimadasVenta, 0.01)
    }

    @Test
    fun analiticaRotacion_demandaNeta_devolucionVentaAntigua_noCastigaVentasRecientes() {
        val ahoraMs = System.currentTimeMillis()
        val diaMs = 86_400_000L

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-devolucion-antigua"
            nombre = "Alcohol Medicinal 70%"
            precioCompra = 3.0
        }

        // Venta 1: hace 45 días (fuera de la ventana de 30 días), 10 unidades
        // Venta 2: hace 10 días (dentro de los 30 días), 8 unidades
        // Devolución: hace 2 días, devuelve 10 unidades de la Venta 1 (referenciaId = "v1")
        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-v1",
                productoId = "prod-devolucion-antigua",
                tipo = "VENTA_POS",
                cantidad = -10.0,
                fechaMs = ahoraMs - (45L * diaMs),
                referenciaId = "v1"
            ),
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-v2",
                productoId = "prod-devolucion-antigua",
                tipo = "VENTA_POS",
                cantidad = -8.0,
                fechaMs = ahoraMs - (10L * diaMs),
                referenciaId = "v2"
            ),
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "mov-dev-v1",
                productoId = "prod-devolucion-antigua",
                tipo = "ENTRADA_DEVOLUCION",
                cantidad = 10.0,
                fechaMs = ahoraMs - (2L * diaMs),
                referenciaId = "v1" // Devuelve la Venta 1 de hace 45 días
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        // La devolución de la venta de hace 45 días cancela la Venta 1 (fuera de la ventana).
        // Las ventas reales de los últimos 30 días siguen siendo las 8 unidades de Venta 2,
        // NUNCA 0 ni negativo por culpa de una devolución de meses atrás.
        assertEquals(8.0, resumen.totalVendidoUltimos30Dias, 0.01)
    }

    @Test
    fun analiticaRotacion_distingueStockBloqueadoDeRiesgoVencimiento() {
        val ahoraMs = System.currentTimeMillis()
        val fechaVence60Dias = sdf.format(Date(ahoraMs + 60L * 86_400_000L))

        // Lote con 10 vendibles y 5 bloqueadas en cuarentena
        val lote = LoteProducto(
            loteId = "lote-cuarentena",
            numero = "LOTE-CUAR",
            vencimiento = fechaVence60Dias,
            cantidad = 10.0,
            cantidadBloqueada = 5.0,
            costoCompraUnitario = 20.0
        )

        val producto = com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos().apply {
            indice = "prod-cuar"
            nombre = "Gotas Oftálmicas"
            precioCompra = 20.0
            lotes = mapOf("lote-cuar" to lote)
        }

        // 60 unidades vendidas en 30 días (2/día). El stock vendible (10 unid) se vende en 5 días.
        val movimientos = listOf(
            com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario(
                id = "m1",
                productoId = "prod-cuar",
                tipo = "VENTA_POS",
                cantidad = -60.0,
                fechaMs = ahoraMs - (5L * 86_400_000L)
            )
        )

        val resumen = com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper.calcular(
            producto = producto,
            movimientos = movimientos,
            ahoraMs = ahoraMs
        )

        val proy = resumen.lotesAnalizados.first()
        // El stock vendible rota perfectamente a tiempo (0 riesgo de vencimiento)
        assertEquals(10.0, proy.unidadesEstimadasVenta, 0.01)
        assertEquals(0.0, proy.unidadesSobrantesPorVencimiento, 0.01)

        // Las 5 unidades bloqueadas están identificadas como cuarentena, no como merma por caducidad
        assertEquals(5.0, proy.unidadesBloqueadas, 0.01)
        assertEquals(5.0, proy.unidadesSobrantesEstimadas, 0.01)
        assertEquals(100.0, proy.dineroEnRiesgo, 0.01) // 5 * 20

        // En el resumen global:
        assertEquals(0.0, resumen.totalUnidadesRiesgoVencimiento, 0.01)
        assertEquals(5.0, resumen.totalUnidadesBloqueadas, 0.01)
        assertEquals(5.0, resumen.totalUnidadesEnRiesgo, 0.01)
    }
}

