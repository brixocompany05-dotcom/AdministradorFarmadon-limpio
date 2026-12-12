package com.app.administradorfarmadon.facturacion.envio.datos

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Construye el `documentBody` UBL 2.1 en el formato JSON exacto que exige
 * APISUNAT para `/personas/v1/sendBill`.
 *
 * APISUNAT no recibe un JSON simplificado: recibe el árbol UBL con llaves
 * `cbc:*`/`cac:*` y nodos `_text`/`_attributes`. Enviar otro esquema hace que
 * su servidor falle leyendo `_text` de un nodo inexistente. Esta clase es la
 * única puerta de construcción del comprobante fiscal.
 */
object FacturacionPayloadBuilder {

    /**
     * Construye el nombre de archivo oficial exigido por SUNAT:
     * RUC-TIPO-SERIE-CORRELATIVO8 (ej: 20601234567-03-B001-00000042)
     */
    fun construirFileName(rucEmisor: String, tipoDoc: String, serie: String, correlativo: Long): String {
        val codigoTipo = mapearTipoComprobanteSunat(tipoDoc)
        val correlativo8 = String.format(Locale.US, "%08d", correlativo)
        return "${rucEmisor.trim()}-$codigoTipo-${serie.trim()}-$correlativo8"
    }

    /**
     * Mapeo de códigos SUNAT:
     * 01: Factura
     * 03: Boleta
     * 07: Nota de Crédito
     * RA: Comunicación de Baja
     *
     * Sin else -> 03: Cualquier tipo no soportado lanza IllegalArgumentException para no quemar número.
     */
    fun mapearTipoComprobanteSunat(tipo: String): String {
        return when (tipo.uppercase().trim()) {
            "FACTURA", "01" -> "01"
            "BOLETA", "03" -> "03"
            "NOTA_CREDITO", "NOTA DE CREDITO", "NC", "07" -> "07"
            "COMUNICACION_BAJA", "BAJA", "ANULADO", "RA" -> "RA"
            else -> throw IllegalArgumentException("Tipo de comprobante no soportado para facturación electrónica: '$tipo'")
        }
    }

    /**
     * Mapeo de tipo de documento del cliente para SUNAT:
     * 1: DNI (8 dígitos)
     * 6: RUC (11 dígitos)
     * 4: Carnet de Extranjería
     * 7: Pasaporte
     * 0: Sin documento / Varios
     *
     * El código fiscal nace de la ficha nacional PUBLICADA (codigoSunat por
     * documento); las ramas CE/Pasaporte/0 son catálogo SUNAT del módulo fiscal
     * (ley peruana) y quedan aquí, no en la ficha genérica.
     */
    fun mapearTipoDocClienteSunat(tipoDoc: String, numDoc: String, paisIso: String = ""): String {
        val t = tipoDoc.uppercase().trim()
        val n = numDoc.trim()
        com.app.administradorfarmadon.compartido.logica.ConfigNacional
            .codigoFiscalDoc(t, n, paisIso)?.let { return it }
        return when {
            t == "DNI" || (n.length == 8 && n.all { it.isDigit() }) -> "1"
            t == "RUC" || (n.length == 11 && n.all { it.isDigit() }) -> "6"
            t == "CE" || t.contains("EXTRANJER") -> "4"
            t == "PASAPORTE" -> "7"
            else -> "0"
        }
    }

    /**
     * Desglose de impuesto nacional para una línea de producto.
     * La TASA y la REGLA (incluido o no) nacen de la ficha PUBLICADA congelada
     * en la venta; jamás de un literal. Son dos cosas distintas:
     * tasa = porcentaje vigente (PE: 18), regla = precio/(1+tasa) si el precio
     * ya incluye el impuesto, o impuesto = total*tasa si no lo incluye.
     */
    fun calcularDesgloseIgv(montoTotal: Double, tasa: Double, incluido: Boolean): DesgloseIgv {
        val total = round2(montoTotal)
        val baseGravada = if (incluido) round2(total / (1.0 + (tasa / 100.0))) else total
        val igv = if (incluido) round2(total - baseGravada) else round2(total * (tasa / 100.0))
        return DesgloseIgv(
            total = total,
            baseGravada = baseGravada,
            igv = igv
        )
    }

    data class DesgloseIgv(
        val total: Double,
        val baseGravada: Double,
        val igv: Double
    )

    /**
     * Etiqueta humana del impuesto para cabeceras de reportes (ej: "IGV (18%)").
     * Nace del snapshot vigente; legado explícito cuando no hay ficha.
     */
    fun etiquetaImpuesto(codigo: String, tasa: Double): String {
        val cod = codigo.ifBlank { "IGV" }
        val tRaw = if (tasa >= 0) tasa else 18.0
        val t = if (tRaw > 0.0 && tRaw < 1.0) round2(tRaw * 100.0) else tRaw
        val tTxt = if (t == t.toLong().toDouble()) t.toLong().toString() else t.toString()
        return "$cod ($tTxt%)"
    }

    /**
     * Construye el JSON exacto para el endpoint /personas/v1/sendBill según la
     * especificación oficial APISUNAT (árbol UBL 2.1).
     *
     * Valida de punta a punta antes de emitir para evitar quemar correlativos
     * por errores de formato, datos vacíos o descuadres de céntimos.
     */
    fun construirSendBillPayload(
        emisor: EmisorFiscal,
        doc: FacturacionDocumento,
        venta: Venta?,
        devolucion: DevolucionVenta? = null
    ): Map<String, Any?> {
        val ruc = emisor.ruc.trim()
        if (ruc.length != 11 || !ruc.all { it.isDigit() }) {
            throw IllegalArgumentException("RUC de emisor inválido ($ruc): debe contener exactamente 11 dígitos numéricos.")
        }
        if (emisor.personaId.trim().isBlank() || emisor.personaToken.trim().isBlank()) {
            throw IllegalArgumentException("Credenciales APISUNAT incompletas en el emisor (personaId o personaToken vacíos).")
        }

        val tipoCodigo = mapearTipoComprobanteSunat(doc.tipo)
        val esNotaCredito = tipoCodigo == "07"
        val serie = doc.serie.trim()
        if (serie.isBlank()) {
            throw IllegalArgumentException("La serie del comprobante no puede estar vacía.")
        }
        val correlativo = doc.correlativo
        if (correlativo <= 0L) {
            throw IllegalArgumentException("El correlativo del comprobante ($correlativo) debe ser un número entero mayor a cero.")
        }
        if (doc.total <= 0.0) {
            throw IllegalArgumentException("El total del comprobante (S/ ${doc.total}) debe ser mayor a 0.00.")
        }
        if (doc.fechaMs <= 0L) {
            throw IllegalArgumentException("Fecha de emisión inválida: fechaMs debe ser un timestamp real mayor a 0.")
        }

        val fileName = construirFileName(ruc, doc.tipo, serie, correlativo)
        val correlativo8 = String.format(Locale.US, "%08d", correlativo)
        val numeroCompleto = "$serie-$correlativo8"

        val fechaEmision = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = ZonaComercial.horaria()
        }.format(Date(doc.fechaMs))
        val horaEmision = SimpleDateFormat("HH:mm:ss", Locale.US).apply {
            timeZone = ZonaComercial.horaria()
        }.format(Date(doc.fechaMs))

        // Validación estricta del cliente (códigos fiscales de la ficha publicada del país de la venta).
        val tipoDocCliente = mapearTipoDocClienteSunat(doc.clienteTipoDoc, doc.clienteNumeroDoc, venta?.paisIso ?: "")
        val numDocCliente = doc.clienteNumeroDoc.trim()

        if (tipoCodigo == "01") {
            // FACTURA exige cliente con RUC (tipo 6) de 11 dígitos
            if (tipoDocCliente != "6" || numDocCliente.length != 11 || !numDocCliente.all { it.isDigit() }) {
                throw IllegalArgumentException("Factura exige cliente con RUC válido de 11 dígitos numéricos (recibido: '$numDocCliente', tipo: '${doc.clienteTipoDoc}').")
            }
        } else {
            if (doc.clienteTipoDoc.trim().uppercase() == "DNI" && (numDocCliente.length != 8 || !numDocCliente.all { it.isDigit() })) {
                throw IllegalArgumentException("DNI de cliente inválido: debe tener 8 dígitos numéricos (recibido: '$numDocCliente').")
            }
            if (doc.clienteTipoDoc.trim().uppercase() == "RUC" && (numDocCliente.length != 11 || !numDocCliente.all { it.isDigit() })) {
                throw IllegalArgumentException("RUC de cliente inválido: debe tener 11 dígitos numéricos (recibido: '$numDocCliente').")
            }
        }

        val numDocClienteFinal = if (tipoDocCliente == "0") "00000000" else numDocCliente
        val nombreCliente = doc.clienteNombre.trim().ifBlank { "CLIENTES VARIOS" }

        // Tasa y regla desde el snapshot congelado en la venta histórica (grupo fiscal).
        // La NC usa la tasa de la venta ORIGEN, jamás la ficha viva actual.
        // Legado (ventas previas a la ficha, impuestoTasa<0): constantes Perú explícitas.
        // Normaliza tasas guardadas erróneamente como fracción decimal (ej. 0.18 -> 18.0) para evitar rechazo SUNAT 3462.
        val tasaRaw = venta?.impuestoTasa?.takeIf { it >= 0 } ?: 18.0
        val tasaVigente = if (tasaRaw > 0.0 && tasaRaw < 1.0) round2(tasaRaw * 100.0) else tasaRaw
        val incluidoVigente = venta?.impuestoIncluido ?: true
        val divisorVigente = 1.0 + (tasaVigente / 100.0)

        // Moneda congelada en la venta; el papel usa ESTA, no la sesión actual.
        // Si la venta no la tiene, se deduce del país congelado. Sin país ni moneda, no se emite el comprobante.
        val monedaDeVenta = venta?.monedaCodigo?.trim()?.ifBlank { null }
        val paisVenta = venta?.paisIso?.trim()?.ifBlank { null }
        val (monedaPais, _) = if (paisVenta != null) CatalogoPaises.monedaDe(paisVenta) else ("" to "")
        val monedaDoc = monedaDeVenta ?: monedaPais.ifBlank { null }
            ?: throw IllegalArgumentException("No se puede emitir el comprobante fiscal: la venta no registra moneda ni país válido para determinar la moneda.")

        val lineas = if (esNotaCredito) {
            construirLineasNotaCredito(devolucion, tasaVigente, incluidoVigente, divisorVigente)
        } else {
            construirLineasVenta(venta, tasaVigente, incluidoVigente, divisorVigente)
        }
        if (lineas.isEmpty()) {
            throw IllegalArgumentException("El comprobante exige al menos un ítem real vendido (sin líneas agregadas artificiales).")
        }

        val totalDocumento = round2(doc.total)
        ajustarUltimaLineaAlTotal(lineas, totalDocumento, tasaVigente)
        val totalBase = round2(lineas.sumOf { it.base })
        val totalIgv = round2(lineas.sumOf { it.igv })
        val totalLineas = round2(totalBase + totalIgv)
        if (abs(totalDocumento - totalLineas) > 0.10) {
            throw IllegalArgumentException(
                "El detalle del comprobante no cuadra con el total: líneas S/ $totalLineas vs total S/ $totalDocumento."
            )
        }

        val documentBody = linkedMapOf<String, Any?>(
            "cbc:UBLVersionID" to mapOf("_text" to "2.1"),
            "cbc:CustomizationID" to mapOf("_text" to "2.0"),
            "cbc:ID" to mapOf("_text" to numeroCompleto),
            "cbc:IssueDate" to mapOf("_text" to fechaEmision),
            "cbc:IssueTime" to mapOf("_text" to horaEmision)
        )

        if (!esNotaCredito) {
            documentBody["cbc:InvoiceTypeCode"] = mapOf(
                "_text" to tipoCodigo,
                "_attributes" to mapOf("listID" to "0101")
            )
        }

        documentBody["cbc:Note"] = listOf(
            mapOf(
                "_text" to numeroALetras(totalDocumento, monedaDoc),
                "_attributes" to mapOf("languageLocaleID" to "1000")
            )
        )
        documentBody["cbc:DocumentCurrencyCode"] = mapOf("_text" to monedaDoc)

        if (esNotaCredito) {
            if (venta == null || venta.serie.isBlank() || venta.correlativo <= 0L) {
                throw IllegalArgumentException("Nota de Crédito exige comprobante origen válido con serie y correlativo.")
            }
            val tipoModificado = mapearTipoComprobanteSunat(venta.tipoComprobante)
            val motivoCodigo = if (doc.devolucionId.isNotBlank()) "07" else "01"
            documentBody["cac:DiscrepancyResponse"] = mapOf(
                "cbc:ResponseCode" to mapOf("_text" to motivoCodigo),
                "cbc:Description" to mapOf("_text" to doc.motivo.ifBlank { "ANULACIÓN DE LA OPERACIÓN" })
            )
            documentBody["cac:BillingReference"] = mapOf(
                "cac:InvoiceDocumentReference" to mapOf(
                    "cbc:ID" to mapOf(
                        "_text" to "${venta.serie.trim()}-${String.format(Locale.US, "%08d", venta.correlativo)}"
                    ),
                    "cbc:DocumentTypeCode" to mapOf("_text" to tipoModificado)
                )
            )
        }

        documentBody["cac:AccountingSupplierParty"] = construirProveedor(emisor, ruc)
        documentBody["cac:AccountingCustomerParty"] = construirCliente(tipoDocCliente, numDocClienteFinal, nombreCliente)
        documentBody["cac:TaxTotal"] = construirTaxTotal(totalBase, totalIgv, monedaDoc, tasaVigente)
        documentBody["cac:LegalMonetaryTotal"] = construirLegalMonetaryTotal(totalBase, totalDocumento, monedaDoc)

        if (!esNotaCredito) {
            documentBody["cac:PaymentTerms"] = listOf(
                mapOf(
                    "cbc:ID" to mapOf("_text" to "FormaPago"),
                    "cbc:PaymentMeansID" to mapOf("_text" to "Contado")
                )
            )
        }

        val lineasUbl = lineas.mapIndexed { index, linea ->
            construirLineaUbl(linea, index, monedaDoc, tasaVigente, esNotaCredito)
        }
        documentBody[if (esNotaCredito) "cac:CreditNoteLine" else "cac:InvoiceLine"] = lineasUbl

        return mapOf(
            "personaId" to emisor.personaId.trim(),
            "personaToken" to emisor.personaToken.trim(),
            "fileName" to fileName,
            "documentBody" to documentBody
        )
    }

    /** Línea fiscal ya calculada, antes de convertirla al árbol UBL. */
    private data class LineaFiscal(
        val descripcion: String,
        val codigo: String,
        val cantidad: Int,
        val base: Double,
        val igv: Double,
        val valorUnitario: Double,
        val precioUnitario: Double
    )

    /**
     * Construye las líneas de una venta real (factura o boleta).
     * El descuento global de la venta se prorratea por línea para que la suma
     * de bases e IGV calce con el total cobrado.
     */
    private fun construirLineasVenta(
        venta: Venta?,
        tasa: Double,
        incluido: Boolean,
        divisor: Double
    ): MutableList<LineaFiscal> {
        val itemsSource: List<ItemVenta> = venta?.items ?: emptyList()
        if (itemsSource.isEmpty()) {
            throw IllegalArgumentException("El comprobante exige al menos un ítem real vendido (sin líneas agregadas artificiales).")
        }
        val sumaBruta = itemsSource.sumOf { round2(it.precioUnitario * it.cantidad) }
        val factorDesc = if (sumaBruta > 0.0 && venta != null && venta.subtotal > 0.0) {
            (venta.total / venta.subtotal).coerceAtLeast(0.0)
        } else 1.0

        return itemsSource.mapIndexed { index, itm ->
            val precioNeto = round2(itm.precioUnitario * factorDesc)
            val totalLinea = round2(precioNeto * itm.cantidad)
            val base = if (incluido) round2(totalLinea / divisor) else totalLinea
            val igv = if (incluido) round2(totalLinea - base) else round2(totalLinea * tasa / 100.0)
            val totalConIgv = round2(base + igv)
            LineaFiscal(
                descripcion = itm.nombreProducto.ifBlank { "PRODUCTO FARMACÉUTICO" },
                codigo = normalizarCodigoProductoSunat(itm.productoId, index),
                cantidad = itm.cantidad.coerceAtLeast(1),
                base = base,
                igv = igv,
                valorUnitario = if (itm.cantidad > 0) round2(base / itm.cantidad) else base,
                precioUnitario = if (itm.cantidad > 0) round2(totalConIgv / itm.cantidad) else totalConIgv
            )
        }.toMutableList()
    }

    /**
     * Construye las líneas reales de una Nota de Crédito desde los ítems
     * devueltos. Nunca agrega líneas artificiales.
     */
    private fun construirLineasNotaCredito(
        devolucion: DevolucionVenta?,
        tasa: Double,
        incluido: Boolean,
        divisor: Double
    ): MutableList<LineaFiscal> {
        if (devolucion == null || devolucion.items.isEmpty()) {
            throw IllegalArgumentException("Nota de Crédito exige los ítems devueltos reales de la devolución (lista vacía).")
        }
        return devolucion.items.mapIndexed { index, itm ->
            val totalLinea = round2(if (itm.monto > 0.0) itm.monto else (itm.precioUnitario * itm.cantidad))
            val base = if (incluido) round2(totalLinea / divisor) else totalLinea
            val igv = if (incluido) round2(totalLinea - base) else round2(totalLinea * tasa / 100.0)
            val totalConIgv = round2(base + igv)
            LineaFiscal(
                descripcion = itm.nombreProducto.ifBlank { "PRODUCTO DEVUELTO" },
                codigo = normalizarCodigoProductoSunat(itm.productoId, index),
                cantidad = itm.cantidad.coerceAtLeast(1),
                base = base,
                igv = igv,
                valorUnitario = if (itm.cantidad > 0) round2(base / itm.cantidad) else base,
                precioUnitario = if (itm.cantidad > 0) round2(totalConIgv / itm.cantidad) else totalConIgv
            )
        }.toMutableList()
    }

    /**
     * Cierra la última línea para que la suma exacta de líneas (base + IGV)
     * calce con el total del documento, absorbiendo el ajuste global dentro de
     * la tolerancia de céntimos. Si el descuadre es mayor, la emisión se
     * detiene antes de quemar el número.
     */
    private fun ajustarUltimaLineaAlTotal(
        lineas: MutableList<LineaFiscal>,
        totalDocumento: Double,
        tasa: Double
    ) {
        if (lineas.isEmpty()) return
        val totalLineas = round2(lineas.sumOf { it.base + it.igv })
        val diff = round2(totalDocumento - totalLineas)
        if (diff == 0.0 || abs(diff) > 0.10) return

        val last = lineas.last()
        val nuevoTotal = round2(last.base + last.igv + diff)
        val divisor = 1.0 + (tasa / 100.0)
        val nuevaBase = round2(nuevoTotal / divisor)
        val nuevoIgv = round2(nuevoTotal - nuevaBase)
        lineas[lineas.lastIndex] = last.copy(
            base = nuevaBase,
            igv = nuevoIgv,
            valorUnitario = if (last.cantidad > 0) round2(nuevaBase / last.cantidad) else nuevaBase,
            precioUnitario = if (last.cantidad > 0) round2(nuevoTotal / last.cantidad) else nuevoTotal
        )
    }

    /** Proveedor emisor en el árbol UBL exigido por APISUNAT. */
    private fun construirProveedor(emisor: EmisorFiscal, ruc: String): Map<String, Any> {
        return mapOf(
            "cac:Party" to mapOf(
                "cac:PartyIdentification" to mapOf(
                    "cbc:ID" to mapOf(
                        "_attributes" to mapOf("schemeID" to "6"),
                        "_text" to ruc
                    )
                ),
                "cac:PartyLegalEntity" to mapOf(
                    "cbc:RegistrationName" to mapOf("_text" to emisor.razonSocial.trim()),
                    "cac:RegistrationAddress" to mapOf(
                        "cbc:AddressTypeCode" to mapOf("_text" to "0000"),
                        "cac:AddressLine" to mapOf(
                            "cbc:Line" to mapOf("_text" to emisor.direccionFiscal.trim())
                        )
                    )
                )
            )
        )
    }

    /** Cliente adquiriente en el árbol UBL exigido por APISUNAT. */
    private fun construirCliente(
        tipoDoc: String,
        numDoc: String,
        nombre: String
    ): Map<String, Any> {
        return mapOf(
            "cac:Party" to mapOf(
                "cac:PartyIdentification" to mapOf(
                    "cbc:ID" to mapOf(
                        "_attributes" to mapOf("schemeID" to tipoDoc),
                        "_text" to numDoc
                    )
                ),
                "cac:PartyLegalEntity" to mapOf(
                    "cbc:RegistrationName" to mapOf("_text" to nombre)
                )
            )
        )
    }

    /** Totales de impuesto del documento (Gravado 1000 IGV o Exonerado 9997 EXO). */
    private fun construirTaxTotal(
        base: Double,
        igv: Double,
        moneda: String,
        tasa: Double
    ): Map<String, Any> {
        val esExonerado = tasa <= 0.0
        val idImpuesto = if (esExonerado) "9997" else "1000"
        val nombreImpuesto = if (esExonerado) "EXO" else "IGV"
        return mapOf(
            "cbc:TaxAmount" to mapOf(
                "_attributes" to mapOf("currencyID" to moneda),
                "_text" to igv
            ),
            "cac:TaxSubtotal" to listOf(
                mapOf(
                    "cbc:TaxableAmount" to mapOf(
                        "_attributes" to mapOf("currencyID" to moneda),
                        "_text" to base
                    ),
                    "cbc:TaxAmount" to mapOf(
                        "_attributes" to mapOf("currencyID" to moneda),
                        "_text" to igv
                    ),
                    "cac:TaxCategory" to mapOf(
                        "cac:TaxScheme" to mapOf(
                            "cbc:ID" to mapOf("_text" to idImpuesto),
                            "cbc:Name" to mapOf("_text" to nombreImpuesto),
                            "cbc:TaxTypeCode" to mapOf("_text" to "VAT")
                        )
                    )
                )
            )
        )
    }

    /** Totales monetarios del documento. */
    private fun construirLegalMonetaryTotal(
        base: Double,
        total: Double,
        moneda: String
    ): Map<String, Any> {
        return mapOf(
            "cbc:LineExtensionAmount" to mapOf(
                "_attributes" to mapOf("currencyID" to moneda),
                "_text" to base
            ),
            "cbc:TaxInclusiveAmount" to mapOf(
                "_attributes" to mapOf("currencyID" to moneda),
                "_text" to total
            ),
            "cbc:PayableAmount" to mapOf(
                "_attributes" to mapOf("currencyID" to moneda),
                "_text" to total
            )
        )
    }

    /** Línea UBL de factura/boleta o de nota de crédito. */
    private fun construirLineaUbl(
        linea: LineaFiscal,
        index: Int,
        moneda: String,
        tasa: Double,
        esNotaCredito: Boolean
    ): Map<String, Any> {
        val cantidadKey = if (esNotaCredito) "cbc:CreditedQuantity" else "cbc:InvoicedQuantity"
        val esExonerado = tasa <= 0.0
        val codigoAfectacion = if (esExonerado) "20" else "10"
        val idImpuesto = if (esExonerado) "9997" else "1000"
        val nombreImpuesto = if (esExonerado) "EXO" else "IGV"
        return linkedMapOf(
            "cbc:ID" to mapOf("_text" to index + 1),
            cantidadKey to mapOf(
                "_attributes" to mapOf("unitCode" to "NIU"),
                "_text" to linea.cantidad
            ),
            "cbc:LineExtensionAmount" to mapOf(
                "_attributes" to mapOf("currencyID" to moneda),
                "_text" to linea.base
            ),
            "cac:PricingReference" to mapOf(
                "cac:AlternativeConditionPrice" to mapOf(
                    "cbc:PriceAmount" to mapOf(
                        "_attributes" to mapOf("currencyID" to moneda),
                        "_text" to linea.precioUnitario
                    ),
                    "cbc:PriceTypeCode" to mapOf("_text" to "01")
                )
            ),
            "cac:TaxTotal" to mapOf(
                "cbc:TaxAmount" to mapOf(
                    "_attributes" to mapOf("currencyID" to moneda),
                    "_text" to linea.igv
                ),
                "cac:TaxSubtotal" to listOf(
                    mapOf(
                        "cbc:TaxableAmount" to mapOf(
                            "_attributes" to mapOf("currencyID" to moneda),
                            "_text" to linea.base
                        ),
                        "cbc:TaxAmount" to mapOf(
                            "_attributes" to mapOf("currencyID" to moneda),
                            "_text" to linea.igv
                        ),
                        "cac:TaxCategory" to mapOf(
                            "cbc:Percent" to mapOf("_text" to tasa),
                            "cbc:TaxExemptionReasonCode" to mapOf("_text" to codigoAfectacion),
                            "cac:TaxScheme" to mapOf(
                                "cbc:ID" to mapOf("_text" to idImpuesto),
                                "cbc:Name" to mapOf("_text" to nombreImpuesto),
                                "cbc:TaxTypeCode" to mapOf("_text" to "VAT")
                            )
                        )
                    )
                )
            ),
            "cac:Item" to mapOf(
                "cbc:Description" to mapOf("_text" to linea.descripcion),
                "cac:SellersItemIdentification" to mapOf(
                    "cbc:ID" to mapOf("_text" to linea.codigo)
                )
            ),
            "cac:Price" to mapOf(
                "cbc:PriceAmount" to mapOf(
                    "_attributes" to mapOf("currencyID" to moneda),
                    "_text" to linea.valorUnitario
                )
            )
        )
    }

    /**
     * Normaliza el código interno de producto para `cac:SellersItemIdentification/cbc:ID`
     * según especificación UBL 2.1 SUNAT (1 a 30 caracteres alfanuméricos, evitando observación 4269
     * cuando el `productoId` en Firestore es un UUID de 36 caracteres).
     */
    private fun normalizarCodigoProductoSunat(codigoRaw: String, index: Int): String {
        val limpio = codigoRaw.trim()
            .replace("-", "")
            .filter { it.isLetterOrDigit() || it == '_' }
            .take(30)
        return limpio.ifBlank { "PROD${index + 1}" }
    }

    private fun redondear2(valor: Double): Double = round2(valor)

    private fun round2(valor: Double): Double = round(valor * 100.0) / 100.0

    // ── Importe en letras (leyenda SUNAT 1000) ──────────────────────────────

    private val UNIDADES = arrayOf("", "UN", "DOS", "TRES", "CUATRO", "CINCO", "SEIS", "SIETE", "OCHO", "NUEVE")
    private val DECENAS = arrayOf("", "DIEZ", "VEINTE", "TREINTA", "CUARENTA", "CINCUENTA", "SESENTA", "SETENTA", "OCHENTA", "NOVENTA")
    private val ESPECIALES = mapOf(
        11 to "ONCE", 12 to "DOCE", 13 to "TRECE", 14 to "CATORCE", 15 to "QUINCE",
        16 to "DIECISÉIS", 17 to "DIECISIETE", 18 to "DIECIOCHO", 19 to "DIECINUEVE",
        21 to "VEINTIUNO", 22 to "VEINTIDÓS", 23 to "VEINTITRÉS", 24 to "VEINTICUATRO",
        25 to "VEINTICINCO", 26 to "VEINTISÉIS", 27 to "VEINTISIETE", 28 to "VEINTIOCHO",
        29 to "VEINTINUEVE"
    )
    private val CENTENAS = arrayOf(
        "", "CIENTO", "DOSCIENTOS", "TRESCIENTOS", "CUATROCIENTOS", "QUINIENTOS",
        "SEISCIENTOS", "SETECIENTOS", "OCHOCIENTOS", "NOVECIENTOS"
    )

    private fun centenasALetras(n: Int): String {
        if (n == 100) return "CIEN"
        val c = n / 100
        val resto = n % 100
        val centena = CENTENAS[c]
        if (resto == 0) return centena
        ESPECIALES[resto]?.let { return "$centena $it".trim() }
        val d = resto / 10
        val u = resto % 10
        return listOf(centena, DECENAS[d], UNIDADES[u]).filter { it.isNotBlank() }.joinToString(" Y ").trim()
    }

    private fun seccionALetras(n: Int, divisor: Int, singular: String, plural: String): String {
        val cientos = n / divisor
        if (cientos == 0) return ""
        if (cientos == 1) return singular
        return "${centenasALetras(cientos)} $plural"
    }

    private fun milesALetras(n: Int): String {
        val resto = n % 1000
        val strMiles = seccionALetras(n, 1000, "UN MIL", "MIL")
        val strCentenas = centenasALetras(resto)
        if (strMiles.isBlank()) return strCentenas
        return if (strCentenas.isBlank()) strMiles else "$strMiles $strCentenas"
    }

    private fun millonesALetras(n: Int): String {
        val resto = n % 1000000
        val strMillones = seccionALetras(n, 1000000, "UN MILLÓN", "MILLONES")
        val strMiles = milesALetras(resto)
        if (strMillones.isBlank()) return strMiles
        return if (strMiles.isBlank()) strMillones else "$strMillones $strMiles"
    }

    private fun enterosALetras(n: Int): String {
        if (n == 0) return "CERO"
        return millonesALetras(n)
    }

    /**
     * Leyenda 1000: importe total en letras con la moneda de la venta.
     * Es la misma leyenda que APISUNAT agrega en su generador oficial.
     */
    private fun numeroALetras(monto: Double, moneda: String): String {
        val entero = monto.toInt()
        val decimales = round((monto - entero) * 100.0).toInt()
        val nombreMoneda = when (moneda.uppercase(Locale.US)) {
            "PEN" -> "SOLES"
            "USD" -> "DÓLARES"
            else -> moneda
        }
        return "${enterosALetras(entero)} CON ${decimales.toString().padStart(2, '0')}/100 $nombreMoneda"
    }
}
