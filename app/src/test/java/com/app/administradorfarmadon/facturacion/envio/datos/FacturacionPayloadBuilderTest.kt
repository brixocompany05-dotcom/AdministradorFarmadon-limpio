package com.app.administradorfarmadon.facturacion.envio.datos

import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FacturacionPayloadBuilderTest {

    private val emisorValido = EmisorFiscal(
        ruc = "20601234567",
        razonSocial = "BOTICA FARMADON S.A.C.",
        direccionFiscal = "Av. Principal 123",
        personaId = "pid_test",
        personaToken = "token_test",
        verificadoOk = true
    )

    @Test
    fun construirFileName_formatoOficialSunat() {
        val fileNameBoleta = FacturacionPayloadBuilder.construirFileName(
            rucEmisor = "20601234567",
            tipoDoc = "BOLETA",
            serie = "B001",
            correlativo = 42L
        )
        assertEquals("20601234567-03-B001-00000042", fileNameBoleta)

        val fileNameFactura = FacturacionPayloadBuilder.construirFileName(
            rucEmisor = "20601234567",
            tipoDoc = "FACTURA",
            serie = "F001",
            correlativo = 1L
        )
        assertEquals("20601234567-01-F001-00000001", fileNameFactura)

        val fileNameNotaCredito = FacturacionPayloadBuilder.construirFileName(
            rucEmisor = "20601234567",
            tipoDoc = "NOTA_CREDITO",
            serie = "BC01",
            correlativo = 5L
        )
        assertEquals("20601234567-07-BC01-00000005", fileNameNotaCredito)
    }

    @Test
    fun mapearTipoComprobanteSunat_sinElse03_tipoDesconocidoLanzaExcepcion() {
        assertEquals("01", FacturacionPayloadBuilder.mapearTipoComprobanteSunat("FACTURA"))
        assertEquals("03", FacturacionPayloadBuilder.mapearTipoComprobanteSunat("BOLETA"))
        assertEquals("07", FacturacionPayloadBuilder.mapearTipoComprobanteSunat("NOTA_CREDITO"))
        assertEquals("RA", FacturacionPayloadBuilder.mapearTipoComprobanteSunat("COMUNICACION_BAJA"))

        try {
            FacturacionPayloadBuilder.mapearTipoComprobanteSunat("TICKET_INTERNO")
            fail("Debe lanzar excepción para tipos desconocidos en lugar de convertir en boleta 03")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("no soportado") == true)
        }
    }

    @Test
    fun calcularDesgloseIgv_calculoMatematicoExacto() {
        // Tasa y regla publicadas (PE v3: IGV 18 incluido) — jamás literales internos.
        val desglose = FacturacionPayloadBuilder.calcularDesgloseIgv(10.0, 18.0, true)
        assertEquals(10.0, desglose.total, 0.001)
        assertEquals(8.47, desglose.baseGravada, 0.001)
        assertEquals(1.53, desglose.igv, 0.001)
        assertEquals(desglose.total, desglose.baseGravada + desglose.igv, 0.01)

        val desgloseCien = FacturacionPayloadBuilder.calcularDesgloseIgv(118.0, 18.0, true)
        assertEquals(118.0, desgloseCien.total, 0.001)
        assertEquals(100.0, desgloseCien.baseGravada, 0.001)
        assertEquals(18.0, desgloseCien.igv, 0.001)
    }

    @Test
    fun construirSendBillPayload_boletaConItemsReales() {
        val doc = FacturacionDocumento(
            id = "doc123",
            tipo = "BOLETA",
            serie = "B001",
            correlativo = 42L,
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "12345678",
            clienteNombre = "Juan Perez",
            total = 10.0,
            fechaMs = 1700000000000L
        )

        val venta = Venta(
            id = "venta123",
            monedaCodigo = "PEN",
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    nombreProducto = "Paracetamol 500mg",
                    cantidad = 1,
                    precioUnitario = 10.0,
                    subtotal = 10.0
                )
            ),
            cliente = ClienteDeVenta(
                tipoDocumento = "DNI",
                numeroDocumento = "12345678",
                nombre = "Juan Perez"
            )
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, venta)

        assertEquals("pid_test", payload["personaId"])
        assertEquals("token_test", payload["personaToken"])
        assertEquals("20601234567-03-B001-00000042", payload["fileName"])

        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val tipoMap = documentBodyMap["cbc:InvoiceTypeCode"] as Map<String, Any?>
        assertEquals("03", tipoMap["_text"])
        @Suppress("UNCHECKED_CAST")
        val idMap = documentBodyMap["cbc:ID"] as Map<String, Any?>
        assertEquals("B001-00000042", idMap["_text"])

        @Suppress("UNCHECKED_CAST")
        val clienteParty = (documentBodyMap["cac:AccountingCustomerParty"] as Map<String, Any?>)["cac:Party"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val clienteId = (clienteParty["cac:PartyIdentification"] as Map<String, Any?>)["cbc:ID"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val clienteAttrs = clienteId["_attributes"] as Map<String, Any?>
        assertEquals("1", clienteAttrs["schemeID"])
        assertEquals("12345678", clienteId["_text"])

        @Suppress("UNCHECKED_CAST")
        val taxTotal = documentBodyMap["cac:TaxTotal"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val igvText = (taxTotal["cbc:TaxAmount"] as Map<String, Any?>)["_text"] as Number
        assertEquals(1.53, igvText.toDouble(), 0.001)

        @Suppress("UNCHECKED_CAST")
        val monetaryTotal = documentBodyMap["cac:LegalMonetaryTotal"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val payableText = (monetaryTotal["cbc:PayableAmount"] as Map<String, Any?>)["_text"] as Number
        assertEquals(10.00, payableText.toDouble(), 0.001)
    }

    @Test
    fun construirSendBillPayload_boletaSimpleSinDocumento() {
        // Boleta simple de mostrador: sin DNI ni nombre. Debe emitirse como
        // clientes varios (tipo "0" + ceros) sin lanzar excepción.
        val doc = FacturacionDocumento(
            id = "docSimple",
            tipo = "BOLETA",
            serie = "B001",
            correlativo = 43L,
            clienteTipoDoc = "NINGUNO",
            clienteNumeroDoc = "",
            clienteNombre = "Consumidor Final",
            total = 25.5,
            fechaMs = 1700000000000L
        )

        val venta = Venta(
            id = "ventaSimple",
            monedaCodigo = "PEN",
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    nombreProducto = "Alcohol 70°",
                    cantidad = 1,
                    precioUnitario = 25.5,
                    subtotal = 25.5
                )
            ),
            cliente = ClienteDeVenta()
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, venta)

        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val clienteParty = (documentBodyMap["cac:AccountingCustomerParty"] as Map<String, Any?>)["cac:Party"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val clienteId = (clienteParty["cac:PartyIdentification"] as Map<String, Any?>)["cbc:ID"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val clienteAttrs = clienteId["_attributes"] as Map<String, Any?>
        assertEquals("0", clienteAttrs["schemeID"])
        assertEquals("00000000", clienteId["_text"])
    }

    @Test
    fun construirSendBillPayload_notaCreditoConDevolucionReal() {
        val doc = FacturacionDocumento(
            id = "nc123",
            tipo = "NOTA_CREDITO",
            serie = "BC01",
            correlativo = 1L,
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "12345678",
            clienteNombre = "Juan Perez",
            total = 10.0,
            motivo = "DEVOLUCIÓN DE MERCADERÍA",
            fechaMs = 1700000000000L
        )

        val ventaOriginal = Venta(
            id = "vOriginal",
            monedaCodigo = "PEN",
            serie = "B001",
            correlativo = 42L,
            tipoComprobante = "BOLETA"
        )

        val devolucion = DevolucionVenta(
            id = "dev1",
            ventaId = "vOriginal",
            items = listOf(
                ItemDevolucion(
                    productoId = "p1",
                    nombreProducto = "Paracetamol 500mg",
                    cantidad = 1,
                    precioUnitario = 10.0,
                    monto = 10.0
                )
            )
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, ventaOriginal, devolucion)

        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        assertEquals("20601234567-07-BC01-00000001", payload["fileName"])

        @Suppress("UNCHECKED_CAST")
        val billingRef = documentBodyMap["cac:BillingReference"] as? Map<String, Any?>
        assertNotNull(billingRef)
        @Suppress("UNCHECKED_CAST")
        val invoiceRef = billingRef?.get("cac:InvoiceDocumentReference") as? Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        assertEquals("03", (invoiceRef?.get("cbc:DocumentTypeCode") as? Map<String, Any?>)?.get("_text"))
        @Suppress("UNCHECKED_CAST")
        assertEquals("B001-00000042", (invoiceRef?.get("cbc:ID") as? Map<String, Any?>)?.get("_text"))
    }

    @Test
    fun construirSendBillPayload_guardsAdversariales_rechazanAntesDeQuemarNumero() {
        val ventaBase = Venta(
            id = "v1",
            monedaCodigo = "PEN",
            items = listOf(ItemVenta(productoId = "p1", nombreProducto = "Paracetamol", cantidad = 1, precioUnitario = 10.0, subtotal = 10.0))
        )
        val docBase = FacturacionDocumento(
            id = "d1",
            tipo = "BOLETA",
            serie = "B001",
            correlativo = 1L,
            total = 10.0,
            fechaMs = 1700000000000L
        )

        // 1. Total <= 0
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docBase.copy(total = 0.0), ventaBase)
            fail("Total 0 debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("mayor a 0") == true)
        }

        // 2. Serie vacía
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docBase.copy(serie = ""), ventaBase)
            fail("Serie vacía debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("serie") == true)
        }

        // 3. Correlativo <= 0
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docBase.copy(correlativo = 0L), ventaBase)
            fail("Correlativo 0 debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("correlativo") == true)
        }

        // 4. Fecha inválida (<= 0)
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docBase.copy(fechaMs = 0L), ventaBase)
            fail("FechaMs <= 0 debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("fechaMs") == true)
        }

        // 5. Items vacíos (sin líneas inventadas)
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docBase, ventaBase.copy(items = emptyList()))
            fail("Venta sin ítems debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("al menos un ítem real") == true)
        }

        // 6. FACTURA con DNI o RUC incompleto
        val docFacturaInvalida = docBase.copy(
            tipo = "FACTURA",
            serie = "F001",
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "12345678"
        )
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docFacturaInvalida, ventaBase)
            fail("Factura con DNI debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("RUC") == true)
        }

        // 7. DNI con formato incompleto (menos de 8 dígitos)
        val docDniCorto = docBase.copy(
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "123"
        )
        try {
            FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, docDniCorto, ventaBase)
            fail("DNI incompleto debe lanzar excepción")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message?.contains("DNI") == true)
        }
    }

    @Test
    fun construirSendBillPayload_conRedondeoPositivo_noCortaFactorYCuadraTotal() {
        // Venta de 12.35 subtotal redondeada a 12.40 (+0.05)
        val doc = FacturacionDocumento(
            id = "doc_redondeo",
            tipo = "BOLETA",
            serie = "B001",
            correlativo = 100L,
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "12345678",
            clienteNombre = "Juan Perez",
            total = 12.40,
            fechaMs = 1700000000000L
        )

        val venta = Venta(
            id = "venta_redondeo",
            monedaCodigo = "PEN",
            subtotal = 12.35,
            redondeo = 0.05,
            total = 12.40,
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    nombreProducto = "Amoxicilina 500mg",
                    cantidad = 1,
                    precioUnitario = 12.35,
                    subtotal = 12.35
                )
            )
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, venta)
        assertNotNull(payload)
        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val monetaryTotal = documentBodyMap["cac:LegalMonetaryTotal"] as Map<String, Any?>
        assertEquals(12.40, ((monetaryTotal["cbc:PayableAmount"] as Map<String, Any?>)["_text"] as Number).toDouble(), 0.001)

        @Suppress("UNCHECKED_CAST")
        val detalles = documentBodyMap["cac:InvoiceLine"] as List<Map<String, Any?>>
        val totalDetalles = detalles.sumOf { linea ->
            val baseLinea = ((linea["cbc:LineExtensionAmount"] as Map<String, Any?>)["_text"] as Number).toDouble()
            val igvLinea = (((linea["cac:TaxTotal"] as Map<String, Any?>)["cbc:TaxAmount"] as Map<String, Any?>)["_text"] as Number).toDouble()
            baseLinea + igvLinea
        }
        assertEquals(12.40, totalDetalles, 0.01)
    }

    @Test
    fun construirSendBillPayload_notaCreditoCuadraUltimaLineaConElTotalPorRedondeo() {
        // Anulación total de una factura con venta redondeada hacia arriba:
        // los ítems sintéticos suman 12.35 pero el comprobante va por 12.40.
        // La última línea debe absorber el ajuste para no descuadrar en SUNAT.
        val doc = FacturacionDocumento(
            id = "nc_redondeo",
            tipo = "NOTA_CREDITO",
            serie = "BC01",
            correlativo = 9L,
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "12345678",
            clienteNombre = "Juan Perez",
            total = 12.40,
            motivo = "ANULACIÓN TOTAL DE B001-00000042",
            fechaMs = 1700000000000L
        )

        val ventaOriginal = Venta(
            id = "vRedondeada",
            monedaCodigo = "PEN",
            serie = "B001",
            correlativo = 42L,
            tipoComprobante = "BOLETA"
        )

        val devolucion = DevolucionVenta(
            id = "devRedondeada",
            ventaId = "vRedondeada",
            items = listOf(
                ItemDevolucion(
                    productoId = "p1",
                    nombreProducto = "Amoxicilina 500mg",
                    cantidad = 1,
                    precioUnitario = 12.35,
                    monto = 12.35
                )
            )
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, ventaOriginal, devolucion)

        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val detalles = documentBodyMap["cac:CreditNoteLine"] as List<Map<String, Any?>>
        val totalDetalles = detalles.sumOf { linea ->
            val baseLinea = ((linea["cbc:LineExtensionAmount"] as Map<String, Any?>)["_text"] as Number).toDouble()
            val igvLinea = (((linea["cac:TaxTotal"] as Map<String, Any?>)["cbc:TaxAmount"] as Map<String, Any?>)["_text"] as Number).toDouble()
            baseLinea + igvLinea
        }
        assertEquals(12.40, totalDetalles, 0.001)

        val ultima = detalles.last()
        val cantidad = ((ultima["cbc:CreditedQuantity"] as Map<String, Any?>)["_text"] as Number).toInt()
        @Suppress("UNCHECKED_CAST")
        val pricingList = (ultima["cac:PricingReference"] as Map<String, Any?>)["cac:AlternativeConditionPrice"] as Map<String, Any?>
        val precioUnitario = ((pricingList["cbc:PriceAmount"] as Map<String, Any?>)["_text"] as Number).toDouble()
        assertEquals(12.40, precioUnitario * cantidad, 0.011)
    }

    @Test
    fun construirSendBillPayload_ventaExoneradaCeroPorciento_emiteCodigo20YTributo9997Exo() {
        val doc = FacturacionDocumento(
            id = "b_exo_1",
            tipo = "BOLETA",
            serie = "B001",
            correlativo = 99L,
            clienteTipoDoc = "DNI",
            clienteNumeroDoc = "12345678",
            clienteNombre = "Paciente Selva",
            total = 25.0,
            fechaMs = 1700000000000L
        )
        val ventaExonerada = Venta(
            id = "b_exo_1",
            monedaCodigo = "PEN",
            serie = "B001",
            correlativo = 99L,
            tipoComprobante = "BOLETA",
            impuestoTasa = 0.0,
            impuestoIncluido = true,
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    nombreProducto = "Vitamina C Exonerada",
                    cantidad = 1,
                    precioUnitario = 25.0,
                    subtotal = 25.0
                )
            )
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, ventaExonerada)

        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val taxSubtotals = (documentBodyMap["cac:TaxTotal"] as Map<String, Any?>)["cac:TaxSubtotal"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val taxSchemeDoc = ((taxSubtotals.first()["cac:TaxCategory"] as Map<String, Any?>)["cac:TaxScheme"] as Map<String, Any?>)
        assertEquals("9997", (taxSchemeDoc["cbc:ID"] as Map<String, Any?>)["_text"])
        assertEquals("EXO", (taxSchemeDoc["cbc:Name"] as Map<String, Any?>)["_text"])

        @Suppress("UNCHECKED_CAST")
        val lineas = documentBodyMap["cac:InvoiceLine"] as List<Map<String, Any?>>
        @Suppress("UNCHECKED_CAST")
        val lineaTaxSubtotals = ((lineas.first()["cac:TaxTotal"] as Map<String, Any?>)["cac:TaxSubtotal"] as List<Map<String, Any?>>)
        @Suppress("UNCHECKED_CAST")
        val categoriaLinea = lineaTaxSubtotals.first()["cac:TaxCategory"] as Map<String, Any?>
        assertEquals("20", (categoriaLinea["cbc:TaxExemptionReasonCode"] as Map<String, Any?>)["_text"])
        @Suppress("UNCHECKED_CAST")
        val esquemaLinea = categoriaLinea["cac:TaxScheme"] as Map<String, Any?>
        assertEquals("9997", (esquemaLinea["cbc:ID"] as Map<String, Any?>)["_text"])
        assertEquals("EXO", (esquemaLinea["cbc:Name"] as Map<String, Any?>)["_text"])
    }

    @Test
    fun construirSendBillPayload_normalizaTasaDecimal018A18PorcientoYCodigoUuid30Chars() {
        val doc = FacturacionDocumento(
            id = "b_cambio_1",
            tipo = "BOLETA",
            serie = "B001",
            correlativo = 7L,
            clienteTipoDoc = "NINGUNO",
            clienteNumeroDoc = "",
            clienteNombre = "Consumidor Final",
            total = 30.0,
            fechaMs = 1700000000000L
        )
        val ventaConTasaDecimal = Venta(
            id = "b_cambio_1",
            monedaCodigo = "PEN",
            serie = "B001",
            correlativo = 7L,
            tipoComprobante = "BOLETA",
            impuestoTasa = 0.18,
            impuestoIncluido = true,
            items = listOf(
                ItemVenta(
                    productoId = "5659639b-d26d-4bd7-91b4-c0c4047892f2",
                    nombreProducto = "Amoxicilina 500mg",
                    cantidad = 1,
                    precioUnitario = 30.0,
                    subtotal = 30.0
                )
            )
        )

        val payload = FacturacionPayloadBuilder.construirSendBillPayload(emisorValido, doc, ventaConTasaDecimal)

        @Suppress("UNCHECKED_CAST")
        val documentBodyMap = payload["documentBody"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val lineas = documentBodyMap["cac:InvoiceLine"] as List<Map<String, Any?>>
        val primeraLinea = lineas.first()

        @Suppress("UNCHECKED_CAST")
        val lineaTaxSubtotals = ((primeraLinea["cac:TaxTotal"] as Map<String, Any?>)["cac:TaxSubtotal"] as List<Map<String, Any?>>)
        @Suppress("UNCHECKED_CAST")
        val categoriaLinea = lineaTaxSubtotals.first()["cac:TaxCategory"] as Map<String, Any?>
        val percent = ((categoriaLinea["cbc:Percent"] as Map<String, Any?>)["_text"] as Number).toDouble()
        assertEquals(18.0, percent, 0.001)

        @Suppress("UNCHECKED_CAST")
        val itemMap = primeraLinea["cac:Item"] as Map<String, Any?>
        @Suppress("UNCHECKED_CAST")
        val sellerId = ((itemMap["cac:SellersItemIdentification"] as Map<String, Any?>)["cbc:ID"] as Map<String, Any?>)["_text"] as String
        assertTrue("El código SUNAT no debe exceder 30 caracteres (fue ${sellerId.length})", sellerId.length <= 30)
        assertTrue("El código SUNAT debe ser alfanumérico limpio", sellerId.all { it.isLetterOrDigit() || it == '_' })
    }
}
