package com.app.administradorfarmadon.inventario.compartido.logica

import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.CostoCompraPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.EtiquetaPendienteItem
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Fuente única de verdad para traducir un DocumentSnapshot de inventario (R25).
 * Centraliza la lectura de MoldeProductos y PharmProduct para garantizar que
 * lotes, costos, proveedores y existencias coincidan de punta a punta.
 */
object ProductoParser {

    // ---------- Helpers robustos (toleran String/Long/Double/nulo) ----------
    private fun docString(doc: DocumentSnapshot, vararg keys: String, fallback: String = ""): String {
        for (k in keys) {
            val v = doc.getString(k)
            if (!v.isNullOrBlank()) return v
            val raw = doc.get(k)
            if (raw is String && raw.isNotBlank()) return raw
        }
        return fallback
    }

    private fun docDouble(doc: DocumentSnapshot, vararg keys: String, fallback: Double = 0.0): Double {
        for (k in keys) {
            val d = doc.getDouble(k)
            if (d != null) return d
            val raw = doc.get(k) as? Number
            if (raw != null) return raw.toDouble()
        }
        return fallback
    }

    private fun docBoolean(doc: DocumentSnapshot, key: String, fallback: Boolean = false): Boolean {
        val b = doc.getBoolean(key)
        if (b != null) return b
        val raw = doc.get(key)
        if (raw is Boolean) return raw
        if (raw is String) return raw.equals("true", ignoreCase = true)
        return fallback
    }

    /**
     * Lee el envase de una ficha, separado de la dosis.
     *
     * El envase manda desde `contenido` + `contenidoUnidad`; el espejo
     * `medidaConcentracion` es el respaldo de fichas viejas y, para las muy
     * anteriores al espejo, se usa `concentracion` (que entonces era envase).
     * Nunca se devuelve un valor de dosis como envase.
     *
     * @param doc Documento del producto.
     * @return Texto del envase ("30 Tab", "1.5 L"), o vacío si no hay dato.
     */
    private fun envaseDesdeFicha(doc: DocumentSnapshot): String {
        val contenido = doc.get("contenido")?.toString()?.trim().orEmpty()
        val unidad = docString(doc, "contenidoUnidad").trim()
        if (contenido.isNotBlank() || unidad.isNotBlank()) {
            return listOf(contenido, unidad).filter { it.isNotBlank() }.joinToString(" ")
        }
        return docString(doc, "medidaConcentracion", "concentracion").trim()
    }

    /**
     * Lee la dosis real de una ficha, separada del envase.
     *
     * Prefiere la pareja canónica (`concentracion` + `concentracionUnidad`) y
     * usa `concentracionFarmaceutica` solo como texto legado de fichas viejas.
     *
     * @param doc Documento del producto.
     * @return Dosis legible ("500 mg"), o vacío si no hay dato verificable.
     */
    private fun dosisDesdeFicha(doc: DocumentSnapshot): String {
        // Un producto general no lleva dosis: su `concentracion` es el envase
        // heredado y no debe aparecer como concentración.
        if (docString(doc, "tipoProducto").equals("GENERAL", ignoreCase = true)) return ""
        return CatalogoFarmaceutico.dosisDesdeFicha(
            concentracion = docString(doc, "concentracion"),
            unidad = docString(doc, "concentracionUnidad"),
            legacy = docString(doc, "concentracionFarmaceutica"),
            envase = envaseDesdeFicha(doc)
        ).trim()
    }

    /**
     * Lee el número de factura de compra asignado a un lote.
     */
    fun leerFacturaLote(loteData: Map<*, *>?): String {
        if (loteData == null) return ""
        val fact = (loteData["factura"] as? String)?.trim()
        if (!fact.isNullOrBlank()) return fact
        val nroFact = (loteData["nroFactura"] as? String)?.trim()
        if (!nroFact.isNullOrBlank()) return nroFact
        val comp = (loteData["comprobante"] as? String)?.trim()
        if (!comp.isNullOrBlank()) return comp
        return ""
    }

    /**
     * Valida si un string de factura tiene estructura formal.
     */
    fun esFacturaFormal(nroFactura: String): Boolean {
        val f = nroFactura.trim().uppercase()
        if (f.isBlank()) return false
        val regexFormal = Regex("^[FBE]\\w{3}-\\d{1,8}$|^\\d{3,4}-\\d{1,8}$")
        return regexFormal.matches(f)
    }

    /**
     * Determina si el lote pertenece a una factura formal.
     */
    fun esLoteFormal(loteData: Map<*, *>?): Boolean {
        return esFacturaFormal(leerFacturaLote(loteData))
    }

    /**
     * Lectura unificada de lotes activos de un producto en Firestore (SSOT R25).
     *
     * Lee número, vencimiento, cantidad física y bloqueada, costo unitario real,
     * costo de último ingreso, proveedor y factura. Unifica la lectura para
     * [parseToMolde] y [parseToPharm] sin discrepancias de estado.
     */
    fun parsearLotesActivos(doc: DocumentSnapshot): MutableMap<String, LoteProducto> {
        val lotesMap = mutableMapOf<String, LoteProducto>()
        val lotesRaw = doc.get("lotes") as? Map<*, *> ?: return lotesMap
        lotesRaw.forEach { (k, v) ->
            if (v is Map<*, *>) {
                val num = v["numero"] as? String ?: k.toString()
                val venc = v["vencimiento"] as? String ?: ""
                val cant = (v["cantidad"] as? Number)?.toDouble() ?: 0.0
                val cantBloq = (v["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                // CERO ESTADO OBSOLETO / CERO LOTES FANTASMA:
                // Si un lote está totalmente agotado (0 disponible y 0 en cuarentena),
                // no tiene existencia física activa. Su trazabilidad vive intacta en Kardex.
                if (cant < 0.001 && cantBloq < 0.001) {
                    return@forEach
                }
                val prov = (v["proveedor"] as? String) ?: (v["proveedorNombre"] as? String) ?: ""
                val provId = v["proveedorId"] as? String ?: ""
                val fact = leerFacturaLote(v)
                val costoComp = (v["costoCompra"] as? Number)?.toDouble()
                    ?: (v["costoTotal"] as? Number)?.toDouble()
                    ?: 0.0
                val costoUnit = CostoRealLote.costoUnitario(v)
                val totalFisicoLote = cant + cantBloq
                val costoCompFinal = if (costoComp > 0.0) costoComp else if (costoUnit > 0.0 && totalFisicoLote > 0.0) CostoRealLote.monto(totalFisicoLote, costoUnit) else 0.0
                // Fecha de nacimiento real del lote (sin mentir): lee Timestamp o String
                val fechaRaw = v["fechaIngreso"] ?: v["fecha"] ?: v["createdAt"] ?: v["ultimaEntrada"]
                val fechaStr = when (fechaRaw) {
                    is Timestamp -> try { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(fechaRaw.toDate()) } catch (e: Exception) { android.util.Log.w("ProductoParser", "fechaRaw parse falló", e); "" }
                    is String -> fechaRaw.trim()
                    else -> ""
                }
                val createdAtStr = when (val ca = v["createdAt"]) {
                    is Timestamp -> try { SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(ca.toDate()) } catch (e: Exception) { android.util.Log.w("ProductoParser", "createdAt parse falló", e); "" }
                    is String -> ca.trim()
                    else -> ""
                }
                val loteIdVal = v["loteId"] as? String ?: FechaVencimientoHelper.llaveLote(num)
                lotesMap[k.toString()] = LoteProducto(
                    numero = num, vencimiento = venc, cantidad = cant, cantidadBloqueada = cantBloq,
                    proveedorNombre = prov, proveedorId = provId, nroFactura = fact, costoUltimoIngreso = costoCompFinal, costoCompraUnitario = costoUnit,
                    fecha = fechaStr, createdAt = createdAtStr, loteId = loteIdVal,
                    noValorizado = v["noValorizado"] == true,
                    motivoBloqueo = (v["motivoBloqueo"] as? String).orEmpty(),
                    origen = (v["origen"] as? String).orEmpty(),
                    esCanje = v["esCanje"] == true,
                    reclamoId = (v["reclamoId"] as? String).orEmpty(),
                    condicionPago = (v["condicionPago"] as? String).orEmpty(),
                    fechaVencimientoPago = (v["fechaVencimientoPago"] as? String).orEmpty(),
                    estadoPago = (v["estadoPago"] as? String).orEmpty().ifBlank { "PAGADO" },
                    ventasRegistradas = (v["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0,
                    retiroLoteId = (v["retiroLoteId"] as? String).orEmpty(),
                    retiroLoteActivo = v["retiroLoteActivo"] == true,
                    retiroLoteMotivo = (v["retiroLoteMotivo"] as? String).orEmpty(),
                    retiroLoteEnMs = (v["retiroLoteEnMs"] as? Number)?.toLong() ?: 0L,
                    retiroLotePor = (v["retiroLotePor"] as? String).orEmpty(),
                    retiroLoteEstado = (v["retiroLoteEstado"] as? String).orEmpty()
                )
            }
        }
        return lotesMap
    }

    /**
     * Lectura canónica del proveedor base del producto (SSOT R25).
     * Devuelve Pair(proveedorId, proveedorNombre) con exactamente el mismo orden y claves.
     */
    fun leerProveedorProducto(doc: DocumentSnapshot): Pair<String, String> {
        val id = docString(doc, "proveedorId", "proveedorBaseId")
        val nombre = docString(doc, "proveedorNombre", "proveedor", "proveedorBaseNombre", "distribuidor")
        return Pair(id, nombre)
    }

    // ---------- Parser canónico a MoldeProductos (usado por Detalles, Ingreso, Editar) ----------
    fun parseToMolde(doc: DocumentSnapshot): MoldeProductos? {
        if (!doc.exists()) return null
        return try {
            val id = doc.id
            val nombre = docString(doc, "nombre")
            val principioActivo = docString(doc, "principioActivo")
            val codigoBarras = docString(doc, "codigoBarras", "codigo")
            val categoria = docString(doc, "categoriaNombre", "categoriaPrincipal")
            val empaque = docString(doc, "empaque")
            // El molde conserva su semántica: `concentracion` es el envase y
            // `concentracionFarmaceutica` es la dosis legible.
            val medida = envaseDesdeFicha(doc)
            val requiereReceta = docBoolean(doc, "requiereReceta", false)
            val precioCompra = docDouble(doc, "precioCompra", "costoCompra", "costoUnitario", "costo")
            val precioVenta = docDouble(doc, "precioVenta", "precio")
            val ubicacion = docString(doc, "ubicacion")
            val ubicacionSecundaria = docString(doc, "ubicacionSecundaria")
            val stockMinimo = docDouble(doc, "stockMinimoBase", "stockMinimo")
            val activo = docBoolean(doc, "activo", true)
            val diasAlerta = (doc.getLong("diasAlertaVencimiento")?.toInt()
                ?: (doc.get("diasAlertaVencimiento") as? Number)?.toInt() ?: AlertaVencimiento.DIAS_AVISO_DEFECTO)
                .takeIf { it in 1..AlertaVencimiento.DIAS_AVISO_MAXIMO } ?: AlertaVencimiento.DIAS_AVISO_DEFECTO
            val permiteFraccionar = docBoolean(doc, "permiteFraccionar", false) || docBoolean(doc, "esFraccionable", false)
            val creadoPorUid = docString(doc, "creadoPorUid", "creadoPor")
            val creadoEnMillis = try {
                doc.getTimestamp("creadoEn")?.toDate()?.time
                    ?: doc.getTimestamp("creadoEl")?.toDate()?.time
                    ?: (doc.getLong("creadoEnMillis") ?: (doc.get("creadoEnMillis") as? Number)?.toLong() ?: 0L)
            } catch (e: Exception) {
                0L
            }
            val unidadBase = docString(doc, "unidadBase", "empaque")
            val lotesMap = parsearLotesActivos(doc)

            // REGLA LOTE AGOTADO: prohibido inventar LOTE-BASE (R12). Vacío honesto.
            // Si la farmacia no tiene lotes registrados, se respeta el vacío honesto.

            val registroSanitario = docString(doc, "registroSanitario")
            val concentracionFarmaceutica = dosisDesdeFicha(doc)
            val formaFarmaceutica = docString(doc, "formaFarmaceutica")
            val esRefrigerado = docBoolean(doc, "esRefrigerado", false) || (docString(doc, "temperaturaAlmacenamiento").contains("REFRIG", ignoreCase = true))
            val temperaturaAlmacenamiento = docString(doc, "temperaturaAlmacenamiento")
            val temperatura = if (temperaturaAlmacenamiento.isNotBlank()) temperaturaAlmacenamiento
                else if (esRefrigerado) "REFRIGERACION" else "AMBIENTE"
            val clasificacion = docString(doc, "clasificacionControl").ifBlank {
                if (requiereReceta) "CONTROLADO" else "VENTA_LIBRE"
            }

            // Presentaciones
            val presentacionesList = mutableListOf<PresentacionProducto>()
            val presRaw = doc.get("presentaciones") as? List<*>
            presRaw?.forEach { item ->
                if (item is Map<*, *>) {
                    val pId = item["presentacionId"] as? String ?: ""
                    val pNomGuardado = item["nombre"] as? String ?: ""
                    val pEmp = item["empaque"] as? String ?: ""
                    val pCant = (item["cantidad"] as? Number)?.toDouble() ?: 1.0
                    val pUni = item["unidadMedida"] as? String ?: ""
                    val pNom = CrearContrato.nombrePresentacionVisible(pNomGuardado, pEmp, pCant, pUni)
                    val pPre = (item["precioventa"] as? Number)?.toDouble() ?: 0.0
                    val pCod = item["codigoBarras"] as? String ?: ""
                    val pCodigosAnteriores = (item["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    val pPadre = (item["presentacionPadreId"] as? String).orEmpty()
                    val pSoloConteo = item["esSoloConteo"] as? Boolean ?: false
                    presentacionesList.add(
                        PresentacionProducto(
                            pId,
                            pNom,
                            pEmp,
                            pCant,
                            pUni,
                            pPre,
                            pCod,
                            pCodigosAnteriores,
                            pPadre,
                            pSoloConteo
                        )
                    )
                }
            }

            if (presentacionesList.isEmpty()) {
                // Ficha vieja sin presentaciones: la base hereda el envase y el
                // contenido maestro reales. Antes nacía con cantidad 1 y el
                // conteo mostraba una caja fantasma de una sola tableta.
                val contenidoMaster = doc.get("contenido")
                    ?.toString()
                    ?.replace(',', '.')
                    ?.toDoubleOrNull()
                    ?.takeIf { it > 0.0 }
                    ?: 1.0
                val unidadMaster = docString(doc, "contenidoUnidad").ifBlank { unidadBase }
                val empaqueMaster = empaque.ifBlank { "Unidad" }
                val presNombre = CrearContrato.nombrePresentacion(
                    empaqueMaster,
                    contenidoMaster,
                    unidadMaster
                )
                val precioPres = if (precioVenta > 0.0) precioVenta else docDouble(doc, "precio", "precioUnitario")
                presentacionesList.add(
                    PresentacionProducto(
                        presentacionId = "PRES_PRINCIPAL",
                        nombre = presNombre,
                        empaque = empaqueMaster,
                        cantidad = contenidoMaster,
                        unidadMedida = unidadMaster.ifBlank { "unidad" },
                        precioventa = precioPres,
                        codigoBarras = codigoBarras
                    )
                )
            }

            val codigosSecundarios = (doc.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            val etiquetaPendiente = docBoolean(doc, "etiquetaPendienteReimpresion", false)
            val etiquetaDetalle = docString(doc, "etiquetaPendienteDetalle")
            val etiquetaPresId = docString(doc, "etiquetaPendientePresentacionId")
            val etiquetaPrecio = docDouble(doc, "etiquetaPendientePrecio")
            val pendientesRaw = doc.get("etiquetasPendientesLista") as? List<*>
            val etiquetasPendientesLista = pendientesRaw?.mapNotNull { item ->
                if (item is Map<*, *>) EtiquetaPendienteItem(
                    presentacionId = item["presentacionId"] as? String ?: "",
                    nombre = item["nombre"] as? String ?: "",
                    precio = (item["precio"] as? Number)?.toDouble() ?: 0.0,
                    cantidad = (item["cantidad"] as? Number)?.toInt() ?: 1
                ) else null
            } ?: emptyList()
            val impresasPreviamente = docBoolean(doc, "etiquetasImpresasPreviamente", false) || doc.get("etiquetaUltimaImpresionEn") != null
            val etiquetasImpresasMap = (doc.get("etiquetasImpresasPorPresentacion") as? Map<*, *>)
                ?.mapNotNull { (clave, valor) ->
                    val id = clave as? String ?: return@mapNotNull null
                    val cantidad = (valor as? Number)?.toInt() ?: return@mapNotNull null
                    if (id.isNotBlank() && cantidad > 0) id to cantidad else null
                }
                ?.toMap()
                ?: emptyMap()

            val contenido = doc.get("contenido")?.toString() ?: ""
            val contenidoUnidad = docString(doc, "contenidoUnidad")
            val sugerenciasEnvase = (doc.get("sugerenciasEnvase") as? List<*>)?.mapNotNull { it?.toString() }
                ?: CatalogoEmpaques.obtenerEmpaquesCompatibles(empaque, contenidoUnidad.ifBlank { unidadBase })
            val sugerenciasPerfil = (doc.get("sugerenciasPerfil") as? List<*>)?.mapNotNull { it?.toString() }
                ?: CatalogoEmpaques.obtenerUnidadesCompatibles(empaque, contenidoUnidad.ifBlank { unidadBase })

            val (provId, provNombre) = leerProveedorProducto(doc)

            MoldeProductos(
                indice = id, nombre = nombre, principioActivo = principioActivo, codigo = codigoBarras,
                laboratorio = docString(doc, "laboratorio"),
                principiosActivos = parsearPrincipiosActivos(doc, principioActivo, concentracionFarmaceutica),
                categoriaPrincipal = categoria, categoriaNombre = categoria,
                tipoProducto = docString(doc, "tipoProducto"),
                proveedorBaseId = provId,
                proveedorBaseNombre = provNombre,
                empaque = empaque, contenido = contenido, contenidoUnidad = contenidoUnidad,
                // En el molde, concentración y su unidad siguen siendo envase.
                concentracion = medida, concentracionUnidad = contenidoUnidad,
                sugerenciasEnvase = sugerenciasEnvase, sugerenciasPerfil = sugerenciasPerfil,
                requiereReceta = requiereReceta, precioCompra = precioCompra,
                ubicacion = ubicacion, ubicacionSecundaria = ubicacionSecundaria, stockMinimoBase = stockMinimo,
                registroSanitario = registroSanitario, concentracionFarmaceutica = concentracionFarmaceutica,
                formaFarmaceutica = formaFarmaceutica,
                condicionComercial = docString(doc, "condicionComercial"),
                temperaturaAlmacenamiento = temperatura,
                clasificacionControl = clasificacion, presentaciones = presentacionesList, lotes = lotesMap,
                presentacionPrincipalId = docString(doc, "presentacionPrincipalId"),
                activo = activo, diasAlertaVencimiento = diasAlerta, unidadBase = unidadBase,
                permiteFraccionar = permiteFraccionar, creadoPorUid = creadoPorUid, creadoEnMillis = creadoEnMillis,
                codigosSecundarios = codigosSecundarios, etiquetaPendienteReimpresion = etiquetaPendiente,
                etiquetaPendienteDetalle = etiquetaDetalle, etiquetaPendientePresentacionId = etiquetaPresId,
                etiquetaPendientePrecio = etiquetaPrecio, etiquetasPendientesLista = etiquetasPendientesLista,
                etiquetasImpresasPreviamente = impresasPreviamente
            ).apply {
                presentacionConteoId = docString(doc, "presentacionConteoId")
                // Prioridad de venta (contrato del futuro POS) + auditoría de quién decidió.
                lotePrioritarioId = docString(doc, "lotePrioritarioId")
                lotePrioritarioPor = docString(doc, "lotePrioritarioPor")
                lotePrioritarioPorRol = docString(doc, "lotePrioritarioPorRol")
                etiquetasImpresasPorPresentacion = etiquetasImpresasMap
                fefoAutomatico = docBoolean(doc, "fefoAutomatico", true)
                configuracionAutomatica = docBoolean(doc, "configuracionAutomatica", true)
                configuracionAutoAplicadaMs = (doc.get("configuracionAutoAplicadaMs") as? Number)?.toLong() ?: 0L
                proximaRevisionAutomaticaMs =
                    (doc.get("proximaRevisionAutomaticaMs") as? Number)?.toLong() ?: 0L
                demandaDiariaFisica = docDouble(doc, "demandaDiariaFisica")
                tiempoReposicionDias = (doc.get("tiempoReposicionDias") as? Number)?.toInt() ?: 0
                cicloCompraDias = (doc.get("cicloCompraDias") as? Number)?.toInt() ?: 0
                reposicionActualizadaMs = (doc.get("reposicionActualizadaMs") as? Number)?.toLong() ?: 0L
            }
        } catch (e: Exception) {
            Log.e("ProductoParser", "Error mapeando Molde ${doc.id}: ${e.message}")
            null
        }
    }

    // ---------- Parser canónico a PharmProduct (usado por la lista principal) ----------
    fun parseToPharm(doc: DocumentSnapshot): PharmProduct? {
        if (!doc.exists()) return null
        return try {
            val id = doc.id
            val nombre = docString(doc, "nombre")
            val principioActivo = docString(doc, "principioActivo")
            val codigoBarras = docString(doc, "codigoBarras", "codigo")
            val categoria = docString(doc, "categoriaNombre", "categoriaPrincipal")
            val empaque = docString(doc, "empaque")
            // Envase y dosis son datos distintos: el envase se muestra en la
            // presentación y la dosis es la concentración real del medicamento.
            val medida = envaseDesdeFicha(doc)
            val dosis = dosisDesdeFicha(doc)
            val requiereReceta = docBoolean(doc, "requiereReceta", false)
            val esRefrigerado = docBoolean(doc, "esRefrigerado", false) || (docString(doc, "temperaturaAlmacenamiento").contains("REFRIG", ignoreCase = true))
            val precioCompra = docDouble(doc, "precioCompra", "costoCompra", "costoUnitario", "costo")
            val ubicacion = docString(doc, "ubicacion")
            val activoPharm = docBoolean(doc, "activo", true)
            val permiteFraccionarPharm = docBoolean(doc, "permiteFraccionar", false) || docBoolean(doc, "esFraccionable", false)
            val estadoPharm = docString(doc, "estado").ifBlank { if (activoPharm) "ACTIVO" else "INACTIVO" }

            val lotesMap = parsearLotesActivos(doc)

            // REGLA LOTE AGOTADO: vacío honesto, sin LOTE-BASE inventado (R12).
            // Si la farmacia no tiene lotes registrados, se respeta el vacío honesto.

            val lotesList = lotesMap.values.toList()

            val diasAlertaPharm = (doc.getLong("diasAlertaVencimiento")?.toInt()
                ?: (doc.get("diasAlertaVencimiento") as? Number)?.toInt() ?: AlertaVencimiento.DIAS_AVISO_DEFECTO)
                .takeIf { it in 1..AlertaVencimiento.DIAS_AVISO_MAXIMO } ?: AlertaVencimiento.DIAS_AVISO_DEFECTO

            var stockVendibleLotes = 0.0
            var stockBloqueadoLotes = 0.0
            var stockPorRetirarLotes = 0.0
            var stockFechaIlegibleLotes = 0.0
            var hayLoteVendiblePorVencer = false

            lotesList.forEach { lote ->
                val cantDisp = lote.cantidad.coerceAtLeast(0.0)
                val cantBloq = lote.cantidadBloqueada.coerceAtLeast(0.0)
                val cantTotalLote = cantDisp + cantBloq
                if (cantTotalLote > 0.0) {
                    val estadoLote = FechaVencimientoHelper.clasificarLote(lote.vencimiento, diasAlertaPharm)
                    // Solo la mercadería vendible y no retirada cuenta como stock de venta:
                    // una muestra o un lote retirado se ven en su lote, nunca como
                    // existencia que la caja pueda cobrar.
                    val esVendibleLote = !lote.noValorizado && !lote.retiroLoteActivo
                    when (estadoLote) {
                        EstadoVencimientoLote.VENCIDO -> {
                            stockPorRetirarLotes += cantTotalLote
                        }
                        EstadoVencimientoLote.FECHA_ILEGIBLE, EstadoVencimientoLote.SIN_FECHA -> {
                            if (lote.retiroLoteActivo) {
                                stockBloqueadoLotes += cantTotalLote
                            } else {
                                stockFechaIlegibleLotes += cantTotalLote
                            }
                        }
                        EstadoVencimientoLote.POR_VENCER -> {
                            if (lote.retiroLoteActivo) {
                                stockBloqueadoLotes += cantTotalLote
                            } else {
                                if (cantDisp > 0.0 && esVendibleLote) {
                                    stockVendibleLotes += cantDisp
                                    hayLoteVendiblePorVencer = true
                                }
                                if (cantBloq > 0.0) stockBloqueadoLotes += cantBloq
                            }
                        }
                        EstadoVencimientoLote.VIGENTE -> {
                            if (lote.retiroLoteActivo) {
                                stockBloqueadoLotes += cantTotalLote
                            } else {
                                if (cantDisp > 0.0 && esVendibleLote) stockVendibleLotes += cantDisp
                                if (cantBloq > 0.0) stockBloqueadoLotes += cantBloq
                            }
                        }
                    }
                }
            }

            val stockDoc = docDouble(doc, "stock", "totalStock").coerceAtLeast(0.0)
            val stockDisponible = if (lotesList.isNotEmpty()) stockVendibleLotes else stockDoc
            val stockBloqueado = stockBloqueadoLotes
            val stockPorRetirar = stockPorRetirarLotes
            val stockFechaIlegible = stockFechaIlegibleLotes

            // La fecha de la lista corresponde a mercadería vendible. Si solo
            // hay muestras o lotes retirados, se muestra su vencimiento como referencia física.
            val lotesParaVencimiento = lotesList
                .filter { !it.noValorizado && !it.retiroLoteActivo }
                .ifEmpty { lotesList }
            val loteMasProximo = lotesParaVencimiento.filter { it.cantidad > 0.0 && !it.retiroLoteActivo && FechaVencimientoHelper.clasificarLote(it.vencimiento, diasAlertaPharm) != EstadoVencimientoLote.VENCIDO }
                .minByOrNull { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
                ?: lotesParaVencimiento.filter { it.cantidad > 0.0 && !it.retiroLoteActivo }
                    .minByOrNull { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
            val vencimientoDoc = docString(doc, "vencimientoMasCercano", "fechaVencimiento").trim()
            val vencimientoCalculado = loteMasProximo?.vencimiento?.ifBlank { "—" } ?: if (vencimientoDoc.isNotBlank()) vencimientoDoc else "—"

            val expiryTimestampRaw = if (vencimientoCalculado != "—") FechaVencimientoHelper.timestampDeVencimiento(vencimientoCalculado) else 0L
            val expiryTimestamp = if (vencimientoCalculado != "—" && vencimientoCalculado.isNotBlank() && expiryTimestampRaw == 0L) 0L else expiryTimestampRaw
            val stockMinimo = docDouble(doc, "stockMinimoBase", "stockMinimo")

            val stockFisico = stockDisponible.coerceAtLeast(0.0)
            val stockInt = Math.round(stockFisico).toInt().coerceAtLeast(0)
            val empaqueDisplay = empaque.ifBlank { "unidades" }
            val contentFactor = doc.get("contenido")?.toString()?.toDoubleOrNull() ?: 0.0
            val contenidoUnidadDisp = docString(doc, "contenidoUnidad")
            // La lectura real se calcula más abajo, cuando ya se conocen las
            // presentaciones declaradas (Caja ×100, Blíster ×10, Tableta).

            val stockBloqueadoInt = stockBloqueado.toInt().coerceAtLeast(0)
            val stockMinimoInt = stockMinimo.toInt()
            val hayCuarentena = stockBloqueadoInt > 0

            val precioPrincipal = docDouble(doc, "precioVenta", "precio")
            val presentacionesResumen: List<PresentacionResumen> = run {
                val arr = (doc.get("presentaciones") as? List<*>)?.mapNotNull { item ->
                    if (item !is Map<*, *>) return@mapNotNull null
                    val pId = (item["presentacionId"] as? String).orEmpty()
                    val pNom = (item["nombre"] as? String).orEmpty()
                    val pPre = (item["precioventa"] as? Number)?.toDouble() ?: 0.0
                    val pCant = (item["cantidad"] as? Number)?.toDouble() ?: 1.0
                    val pUnidad = (item["unidadMedida"] as? String).orEmpty().trim()
                    val pPadre = (item["presentacionPadreId"] as? String).orEmpty()
                    val pSoloConteo = item["esSoloConteo"] as? Boolean ?: false
                    if (pId.isBlank() && pNom.isBlank()) null
                    else PresentacionResumen(
                        id = pId,
                        nombre = pNom,
                        precio = pPre,
                        unidades = pCant.coerceAtLeast(0.0).toInt(),
                        unidadMedida = pUnidad,
                        presentacionPadreId = pPadre,
                        esSoloConteo = pSoloConteo
                    )
                } ?: emptyList()
                if (arr.isEmpty()) {
                    listOf(
                        PresentacionResumen(
                            id = "PRES_PRINCIPAL",
                            nombre = empaque.ifBlank { "Unidad" },
                            precio = precioPrincipal,
                            unidades = 1
                        )
                    )
                } else arr
            }
            val presentacionPrincipalIdPharm = docString(doc, "presentacionPrincipalId")
            val presentacionConteoIdPharm = docString(doc, "presentacionConteoId")
            // Lectura real de la existencia: usa la cadena de conteo resuelta
            // por JerarquiaEmpaques para hablar el mismo idioma que Ajustar conteo.
            val jerarquiaPharm = JerarquiaEmpaques.resolver(
                presentaciones = presentacionesResumen.map { res ->
                    PresentacionProducto(
                        presentacionId = res.id,
                        nombre = res.nombre,
                        empaque = res.nombre.replace(Regex("\\s*[xX]\\s*\\d+.*$"), "").trim(),
                        cantidad = res.unidades.toDouble(),
                        unidadMedida = res.unidadMedida,
                        precioventa = res.precio,
                        presentacionPadreId = res.presentacionPadreId,
                        esSoloConteo = res.esSoloConteo
                    )
                },
                contenidoMaestro = if (contentFactor > 0.0) PerfilUnidades.aUnidadBase(contentFactor, contenidoUnidadDisp) else 1.0,
                unidadMaestra = contenidoUnidadDisp,
                empaqueMaestro = empaqueDisplay,
                raizId = presentacionPrincipalIdPharm,
                formaFarmaceutica = docString(doc, "formaFarmaceutica"),
                permiteFraccionar = permiteFraccionarPharm,
                presentacionConteoId = presentacionConteoIdPharm
            )
            val extrasConteoPharm = when {
                jerarquiaPharm.presentacionConteoId.isNotBlank() ->
                    presentacionesResumen.filter { it.id == jerarquiaPharm.presentacionConteoId }
                jerarquiaPharm.raizId == JerarquiaEmpaques.ID_RAIZ_PRODUCTO ->
                    presentacionesResumen
                else -> emptyList()
            }
            val stockHumanReadable = FormatoCantidadInventario.formatear(
                cantidad = stockFisico,
                empaque = empaqueDisplay,
                contenido = contentFactor,
                unidadContenido = contenidoUnidadDisp,
                presentacionesExtra = extrasConteoPharm
                    .filter { it.nombre.isNotBlank() && it.unidades > 0 }
                    .map {
                        it.nombre.replace(Regex("\\s*[xX]\\s*\\d+.*$"), "").trim() to
                            it.unidades.toDouble()
                    }
            )
            val status = when {                hayCuarentena && stockFisico <= 0.001 && stockPorRetirar <= 0.001 -> "En cuarentena"
                stockFisico <= 0.001 && stockInt <= 0 -> "Agotado"
                hayLoteVendiblePorVencer -> "Por vencer"
                precioPrincipal <= 0.0 -> "Sin precio"
                // Solo es "bajo" si está estrictamente debajo. En el mínimo
                // exacto el producto sigue disponible y toca reponer.
                stockMinimoInt > 0 &&
                    stockFisico < stockMinimoInt.toDouble() - 0.001 -> "Stock bajo"
                else -> "Disponible"
            }

            val presentacionFormateada = when {
                empaque.isNotBlank() && medida.isNotBlank() -> "$empaque · $medida"
                empaque.isNotBlank() -> empaque
                medida.isNotBlank() -> medida
                else -> "—"
            }
            val codigosSecundarios = (doc.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
            val consumo30Dias = RotacionStockHelper.sumarConsumoVentana(
                mapaConsumo = doc.get(RotacionStockHelper.CAMPO_CONSUMO_POR_DIA) as? Map<*, *>,
                ahoraMs = HoraServidor.ahoraMs()
            )
            val unidadReal = docString(doc, "contenidoUnidad", "unidadBase").ifBlank { "unidades" }

            val creadoEnMillisPharm = try {
                (doc.getTimestamp("creadoEn") ?: doc.getTimestamp("creadoEl") ?: doc.getTimestamp("actualizadoEn") ?: doc.getTimestamp("actualizadoEl"))?.toDate()?.time
                    ?: (doc.getLong("creadoEnMillis") ?: (doc.get("creadoEnMillis") as? Number)?.toLong() ?: 0L)
            } catch (e: Exception) {
                android.util.Log.w("ProductoParser", "creadoEn parse falló en Pharm", e); 0L
            }

            val (provIdPharm, provNombrePharm) = leerProveedorProducto(doc)
            val costosPresentacion = (doc.get("costosCompraPresentacion") as? Map<*, *>)
                ?.mapNotNull { (clave, valor) ->
                    val key = (clave as? String)?.trim().orEmpty()
                    val m = valor as? Map<*, *> ?: return@mapNotNull null
                    val costo = (m["costo"] as? Number)?.toDouble() ?: 0.0
                    if (key.isBlank() || costo <= 0.0) return@mapNotNull null
                    key to CostoCompraPresentacion(
                        costo = costo,
                        fechaMs = (m["fechaMs"] as? Number)?.toLong() ?: 0L,
                        fechaLegible = (m["fechaLegible"] as? String).orEmpty(),
                        proveedorNombre = (m["proveedorNombre"] as? String).orEmpty()
                    )
                }
                ?.toMap()
                ?: emptyMap()
            // Valor contable real: cada lote aporta sus unidades por SU costo.
            // Antes se multiplicaba todo el stock por el último costo de compra,
            // lo que inflaba el valor cuando convivían lotes con costos distintos.
            val valorInventario = if (lotesList.isNotEmpty()) {
                ValorInventarioHelper.valorDeLotes(lotesList)
            } else {
                CostoRealLote.redondearMoneda(stockFisico * precioCompra)
            }

            PharmProduct(
                id = id, name = nombre, presentation = presentacionFormateada,
                laboratorio = docString(doc, "laboratorio"),
                principiosActivos = parsearPrincipiosActivos(doc, principioActivo, dosis),
                inventoryVisualSummary = listOfNotNull(
                    principioActivo.ifBlank { null },
                    empaque.ifBlank { null },
                    if (hayCuarentena) "$stockBloqueadoInt en cuarentena" else null
                ).joinToString("  ·  "),
                stockHumanReadable = stockHumanReadable, stockBaseReadable = "$stockInt",
                minStockHumanReadable = "$stockMinimoInt ${empaqueDisplay.let { if (stockMinimoInt == 1) it else if (it.endsWith("s", ignoreCase = true)) it else "${it}s" }}",
                nearestLoteNumero = loteMasProximo?.numero ?: "",
                lotes = lotesList,
                code = codigoBarras,
                category = categoria, categories = listOf(categoria), empaque = empaque,
                stock = stockInt, stockBloqueado = stockBloqueadoInt, stockFisico = stockFisico, stockPorRetirar = stockPorRetirar, stockFechaIlegible = stockFechaIlegible, minStock = stockMinimoInt,
                demandaDiariaFisica = docDouble(doc, "demandaDiariaFisica"),
                tiempoReposicionDias = (doc.get("tiempoReposicionDias") as? Number)?.toInt() ?: 0,
                cicloCompraDias = (doc.get("cicloCompraDias") as? Number)?.toInt() ?: 0,
                reposicionActualizadaMs = (doc.get("reposicionActualizadaMs") as? Number)?.toLong() ?: 0L,
                expiryDate = vencimientoCalculado,
                expiryTimestamp = expiryTimestamp,
                status = status, purchasePrice = precioCompra, salePrice = precioPrincipal, totalValue = valorInventario,
                clasificacionControl = docString(doc, "clasificacionControl").ifBlank {
                    if (requiereReceta) "RECETA_MEDICA" else "VENTA_LIBRE"
                },
                requiereRefrigeracion = esRefrigerado, controlReceta = requiereReceta,
                ubicacion = ubicacion, concentration = dosis,
                content = doc.get("contenido")?.toString()?.ifBlank { null } ?: medida,
                contentUnit = docString(doc, "contenidoUnidad").ifBlank { unidadReal },
                createdAtTimestamp = creadoEnMillisPharm,
                secondaryCodes = codigosSecundarios,
                consumo30Dias = consumo30Dias,
                activo = activoPharm,
                permiteFraccionar = permiteFraccionarPharm,
                estado = estadoPharm,
                proveedor = provNombrePharm,
                proveedorId = provIdPharm,
                presentaciones = presentacionesResumen,
                presentacionConteoId = presentacionConteoIdPharm,
                costosCompraPresentacion = costosPresentacion,
                diasAlertaVencimiento = diasAlertaPharm
            )
        } catch (e: Exception) {
            Log.e("ProductoParser", "Error mapeando Pharm ${doc.id}: ${e.message}")
            null
        }
    }

    /**
     * Lee la lista de principios activos de la ficha.
     *
     * Las fichas nuevas traen `principiosActivos`; las viejas solo el texto
     * único. Si no hay lista, se construye un componente con el principio y la
     * concentración heredados, para no perder el dato al editar.
     *
     * @param doc Documento del producto.
     * @param nombreFallback Principio único de fichas viejas.
     * @param concentracionFallback Concentración de ese principio.
     * @return Lista de componentes; nunca inventa nombres vacíos.
     */
    private fun parsearPrincipiosActivos(
        doc: com.google.firebase.firestore.DocumentSnapshot,
        nombreFallback: String,
        concentracionFallback: String
    ): List<com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto> {
        val lista = (doc.get("principiosActivos") as? List<*>)?.mapNotNull { item ->
            if (item !is Map<*, *>) return@mapNotNull null
            val nombre = item["nombre"]?.toString()?.trim().orEmpty()
            if (nombre.isBlank()) return@mapNotNull null
            com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto(
                principioId = item["principioId"]?.toString()?.trim().orEmpty(),
                nombre = nombre,
                concentracion = item["concentracion"]?.toString()?.trim().orEmpty(),
                principal = item["principal"] as? Boolean ?: false
            )
        }.orEmpty()
        if (lista.isNotEmpty()) return lista
        if (nombreFallback.isBlank()) return emptyList()
        return listOf(
            com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto(
                nombre = nombreFallback.trim(),
                concentracion = concentracionFallback.trim(),
                principal = true
            )
        )
    }
}
