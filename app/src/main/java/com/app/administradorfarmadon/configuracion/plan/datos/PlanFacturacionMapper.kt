package com.app.administradorfarmadon.configuracion.plan.datos

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.configuracion.plan.logica.HistorialPagoRegistro
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.google.firebase.firestore.DocumentSnapshot
import java.util.Date

/**
 * Mapper puro para transformar documentos Firestore en modelos inmutables de Plan y Facturación.
 * Centraliza la extracción, conversiones numéricas y reglas de negocio congeladas en documentos.
 */
object PlanFacturacionMapper {

    fun construirDesdeSuscripcion(
        doc: DocumentSnapshot,
        sucursalesActivas: Int,
        features: List<String>,
        nombreEcosistema: String,
        precioEcosistema: Double,
        estadoFarmacia: String,
        monedaCodigo: String = "PEN",
        monedaSimbolo: String = "S/"
    ): PlanFacturacionInfo {
        val planId = doc.getString("planId") ?: ""
        val periodo = doc.getString("periodo") ?: "mensual"
        val esPrueba = doc.getBoolean("esPrueba") ?: false
        val diasPrueba = (doc.getLong("diasPruebaContratados") ?: 0L).toInt()
        val maxSucursales = (doc.getLong("maxSucursalesAlContratar") ?: 1L).toInt()
        val precioAlContratar = (doc.get("precioAlContratar") as? Number)?.toDouble() ?: 0.0
        val precioPagado = precioAlContratar
        val precioProximaRenovacion = (doc.get("precioProximaRenovacion") as? Number)?.toDouble()
        val saldoPendiente = (doc.get("saldoPendiente") as? Number)?.toDouble() ?: 0.0
        val pagosRealizados = (doc.getLong("pagosRealizados") ?: 0L).toInt()

        val fInicioDate = CalculadorSuscripcion.parsearFecha(doc.get("fechaInicio"))
        val fFinDate = CalculadorSuscripcion.parsearFecha(doc.get("fechaFin"))
        val fFinOriginalDate = CalculadorSuscripcion.parsearFecha(doc.get("fechaFinOriginal"))
        val ultimoPagoDate = CalculadorSuscripcion.parsearFecha(doc.get("ultimoPagoFecha"))

        val calculo = CalculadorSuscripcion.calcular(
            fechaInicio = fInicioDate,
            fechaFin = fFinDate,
            fechaFinOriginal = fFinOriginalDate,
            esPrueba = esPrueba,
            diasPruebaContratados = diasPrueba,
            periodo = periodo,
            beneficioTipo = doc.getString("beneficioTipo") ?: "",
            beneficioValor = (doc.getLong("beneficioValor") ?: 0L).toInt(),
            ahoraMs = HoraServidor.ahoraMs()
        )

        val estado = calculo.estado
        val enPrueba = calculo.esPrueba
        val tieneCortesia = calculo.esCortesia

        val diasRestantesTotal = calculo.diasRestantes

        val finPruebaMs = calculo.finPruebaMs
        val diasRestantesPrueba = if (enPrueba && finPruebaMs > calculo.ahoraMs) {
            ((finPruebaMs - calculo.ahoraMs) / (24 * 60 * 60 * 1000)).toInt()
        } else 0

        val beneficioMotivo = doc.getString("beneficioMotivo") ?: ""
        val beneficioFecha = CalculadorSuscripcion.formatearFecha(
            CalculadorSuscripcion.parsearFecha(doc.get("beneficioFechaOtorgamiento"))
        )
        val diasCortesiaFinal = if (tieneCortesia) calculo.beneficioValor else 0
        val motivoCortesiaFinal = if (tieneCortesia) beneficioMotivo else ""
        val fechaOtorgamientoFinal = if (tieneCortesia && beneficioFecha != "—") beneficioFecha else ""

        val fInicioMs = fInicioDate?.time ?: 0L
        val fFinMs = fFinDate?.time ?: 0L

        val estadoFinal = when {
            estadoFarmacia == "pausado" || estadoFarmacia == "pausada" -> "pausado"
            estadoFarmacia == "suspendido" || estadoFarmacia == "suspendida" -> "suspendido"
            else -> estado
        }

        return PlanFacturacionInfo(
            planId = planId,
            planNombre = nombreEcosistema,
            precioMensual = if (precioAlContratar > 0.0) precioAlContratar else precioEcosistema,
            precioProximaRenovacion = precioProximaRenovacion,
            periodo = periodo,
            maxSucursales = maxSucursales,
            sucursalesActivas = sucursalesActivas,
            features = features,
            estadoSuscripcion = estadoFinal,
            esPrueba = esPrueba,
            diasPruebaContratados = diasPrueba,
            fechaInicio = if (fInicioMs > 0L) CalculadorSuscripcion.formatearFecha(fInicioDate) else "",
            fechaFin = if (fFinMs > 0L) CalculadorSuscripcion.formatearFecha(fFinDate) else "",
            fechaInicioMs = fInicioMs,
            fechaFinMs = fFinMs,
            fechaFinOriginal = if (fFinOriginalDate != null) CalculadorSuscripcion.formatearFecha(fFinOriginalDate) else "",
            diasRestantesTotal = diasRestantesTotal,
            diasRestantesPrueba = diasRestantesPrueba,
            enPeriodoPrueba = enPrueba,
            fechaFinPrueba = if (finPruebaMs > 0L) CalculadorSuscripcion.formatearFecha(Date(finPruebaMs)) else "",
            pagosRealizados = pagosRealizados,
            ultimoPagoFecha = CalculadorSuscripcion.formatearFecha(ultimoPagoDate),
            precioPagado = precioPagado,
            saldoPendiente = saldoPendiente,
            tieneBeneficioCortesia = tieneCortesia,
            diasCortesia = diasCortesiaFinal,
            motivoCortesia = motivoCortesiaFinal,
            fechaOtorgamientoCortesia = fechaOtorgamientoFinal,
            monedaCodigo = monedaCodigo,
            monedaSimbolo = monedaSimbolo,
            sincronizadoServidor = !doc.metadata.hasPendingWrites()
        )
    }

    fun mapearHistorialAuditoria(documents: List<DocumentSnapshot>): List<HistorialPagoItem> {
        return documents.map { aDoc ->
            @Suppress("UNCHECKED_CAST")
            val meta = (aDoc.get("metadata") as? Map<String, Any>) ?: emptyMap()

            // Hecho propio de la farmacia (ticket como id). Un solo nombre por dato.
            val estadoHecho = aDoc.getString("estado")
            val esHechoFarmadon = estadoHecho != null

            val accion = when {
                esHechoFarmadon -> when (estadoHecho) {
                    HistorialPagoRegistro.EstadoPago.APROBADO -> "PAGO_APROBADO"
                    HistorialPagoRegistro.EstadoPago.RECHAZADO -> "PAGO_RECHAZADO"
                    HistorialPagoRegistro.EstadoPago.SUBSANADA -> "PAGO_SUBSANADO"
                    else -> "PAGO_REPORTADO"
                }
                else -> aDoc.getString("accion") ?: "PAGO_REGISTRADO"
            }

            // Monto: primero el campo claro del hecho; si no, los nombres históricos de BRIXO.
            val precio = (aDoc.get("monto") as? Number)?.toDouble()
                ?: (meta["precio"] as? Number)?.toDouble()
                ?: (meta["monto"] as? Number)?.toDouble()
                ?: (aDoc.get("precio") as? Number)?.toDouble()
                ?: 0.0

            val motivo = aDoc.getString("motivo") ?: (meta["motivo"] as? String ?: "")

            // Quien escribió: el actor del hecho, o el admin histórico de BRIXO.
            val actor = aDoc.getString("actor")
            val admin = when (actor) {
                HistorialPagoRegistro.Actor.FARMACIA -> aDoc.getString("detalle")?.takeIf { it.isNotBlank() }
                    ?: "Reportado por la farmacia"
                else -> aDoc.getString("adminEmail") ?: aDoc.getString("realizadoPor") ?: "BRIXO Central"
            }

            val fFinNue = aDoc.getString("fechaFinNueva") ?: ""
            val banco = aDoc.getString("banco") ?: (meta["banco"] as? String) ?: ""
            val numOp = aDoc.getString("numeroOperacion") ?: (meta["numeroOperacion"] as? String) ?: ""
            val compUrl = aDoc.getString("comprobanteUrl") ?: ""

            val fechaDate = CalculadorSuscripcion.parsearFecha(aDoc.get("fecha"))
            HistorialPagoItem(
                id = aDoc.id,
                fecha = CalculadorSuscripcion.formatearFecha(fechaDate),
                fechaMs = fechaDate?.time ?: 0L,
                accion = accion,
                concepto = CalculadorSuscripcion.traducirConcepto(accion),
                monto = precio,
                motivo = motivo,
                admin = admin,
                vigenciaHasta = CalculadorSuscripcion.formatearFecha(CalculadorSuscripcion.parsearFecha(fFinNue)),
                banco = banco,
                numeroOperacion = numOp,
                comprobanteUrl = compUrl
            )
        }
    }

    fun mapearHistorialFallback(doc: DocumentSnapshot): List<HistorialPagoItem> {
        @Suppress("UNCHECKED_CAST")
        val historial = (doc.get("historialCambios") as? List<Map<String, Any>>) ?: emptyList()
        return historial.mapIndexed { idx, h ->
            val rawMonto = (h["monto"] as? Number)?.toDouble()
                ?: (h["precio"] as? Number)?.toDouble()
                ?: (h["valorNuevo"] as? Number)?.toDouble()
                ?: (h["valorNuevo"] as? String)?.replace(Regex("[^0-9.]"), "")?.toDoubleOrNull()
                ?: 0.0

            val fechaDate = CalculadorSuscripcion.parsearFecha(h["fecha"])
            HistorialPagoItem(
                id = "hist_$idx",
                fecha = CalculadorSuscripcion.formatearFecha(fechaDate),
                fechaMs = fechaDate?.time ?: 0L,
                accion = h["accion"] as? String ?: "MOVIMIENTO",
                concepto = CalculadorSuscripcion.traducirConcepto(h["accion"] as? String),
                monto = rawMonto,
                motivo = h["motivo"] as? String ?: "",
                admin = h["admin"] as? String ?: "BRIXO Central"
            )
        }
    }

    /**
     * ¿Pertenece el movimiento al mes y año elegidos en el filtro?
     *
     * Se compara desde el milisegundo real, no partiendo el texto bonito de la
     * fecha (que no trae barras y dejaba el historial siempre vacío). Sin
     * fecha legible no se puede ubicar en un mes y no coincide.
     *
     * @param fechaMs Fecha real del movimiento en milisegundos.
     * @param mesBase0 Mes elegido (0 = enero, como Calendar).
     * @param ano Año elegido.
     * @return `true` si el movimiento cae en ese mes y año.
     */
    fun enMesPeriodo(fechaMs: Long, mesBase0: Int, ano: Int): Boolean {
        if (fechaMs <= 0L) return false
        val cal = java.util.Calendar.getInstance()
        cal.timeInMillis = fechaMs
        return cal.get(java.util.Calendar.MONTH) == mesBase0 &&
            cal.get(java.util.Calendar.YEAR) == ano
    }

    fun mapearCanalesPago(snap: DocumentSnapshot): BrixoCanalesPagoInfo {
        val razonSocial = snap.getString("razonSocial") ?: ""
        val ruc = snap.getString("ruc") ?: ""
        val whatsapp = snap.getString("whatsappCobranzas") ?: ""
        val email = snap.getString("emailCobranzas") ?: ""
        val mensajeWa = snap.getString("mensajePrellenadoWhatsapp")
            ?: "Hola BRIXO, adjunto comprobante de pago de mi farmacia."

        @Suppress("UNCHECKED_CAST")
        val cuentasRaw = snap.get("cuentas") as? List<Map<String, Any>> ?: emptyList()
        val metodosActivos = cuentasRaw
            .filterNot { (it["id"] as? String)?.contains("default", ignoreCase = true) == true }
            .filter { (it["activo"] as? Boolean) != false }
            .map { map ->
                MetodoPagoBrixoItem(
                    id = map["id"] as? String ?: "",
                    bancoNombre = map["bancoNombre"] as? String ?: "",
                    tipoCuenta = map["tipoCuenta"] as? String ?: "CORRIENTE",
                    moneda = map["moneda"] as? String ?: "PEN",
                    numeroCuenta = map["numeroCuenta"] as? String ?: "",
                    numeroCci = map["numeroCci"] as? String ?: "",
                    titular = map["titular"] as? String ?: razonSocial,
                    iconoKey = map["iconoKey"] as? String ?: ""
                )
            }

        return BrixoCanalesPagoInfo(
            razonSocial = razonSocial,
            ruc = ruc,
            whatsappCobranzas = whatsapp,
            emailCobranzas = email,
            mensajePrellenado = mensajeWa,
            metodosActivos = metodosActivos
        )
    }

    fun mapearCatalogoPlanes(documents: List<DocumentSnapshot>): List<PlanCatalogoItem> {
        return documents.mapNotNull { doc ->
            val nombre = doc.getString("nombre") ?: doc.getString("planNombre") ?: ""
            if (nombre.isBlank()) null
            else {
                val paisIsoCat = doc.getString("paisIso")?.uppercase()?.trim() ?: ""
                val (codigoCat, simboloCat) = CatalogoPaises.monedaDe(paisIsoCat)
                PlanCatalogoItem(
                    id = doc.id,
                    nombre = nombre,
                    precioMensual = (doc.get("precioMensual") as? Number)?.toDouble()
                        ?: (doc.get("precio") as? Number)?.toDouble() ?: 0.0,
                    maxSucursales = (doc.getLong("maxSucursales") ?: 1L).toInt(),
                    diasPrueba = (doc.getLong("diasPrueba") ?: 0L).toInt(),
                    descripcion = doc.getString("descripcion") ?: "",
                    esRecomendado = doc.getBoolean("esRecomendado") ?: false,
                    activo = doc.getBoolean("activo") ?: true,
                    paisIso = paisIsoCat,
                    monedaCodigo = codigoCat,
                    monedaSimbolo = simboloCat
                )
            }
        }.sortedBy { it.precioMensual }
    }

    fun mapearSolicitudPago(masReciente: DocumentSnapshot): SolicitudPagoInfo {
        val estado = masReciente.getString("estado") ?: "PENDIENTE"
        val banco = masReciente.getString("banco") ?: ""
        val monto = (masReciente.get("montoReportado") as? Number)?.toDouble() ?: 0.0
        val numOp = masReciente.getString("numeroOperacion") ?: ""
        val compUrl = masReciente.getString("comprobanteUrl") ?: ""
        val mensajeBrixo = masReciente.getString("mensajeBrixo")
            ?: masReciente.getString("motivoObservacion")
            ?: masReciente.getString("motivoRechazo") ?: ""
        val notaCliente = masReciente.getString("notaAclaratoria")
            ?: masReciente.getString("notaAclaratoriaCliente") ?: ""
        val fReporte = CalculadorSuscripcion.formatearFecha(
            CalculadorSuscripcion.parsearFecha(masReciente.get("createdAt"))
        )
        val fObs = CalculadorSuscripcion.formatearFecha(
            CalculadorSuscripcion.parsearFecha(masReciente.get("fechaObservacion") ?: masReciente.get("updatedAt"))
        )

        return SolicitudPagoInfo(
            id = masReciente.id,
            estado = estado,
            banco = banco,
            montoReportado = monto,
            numeroOperacion = numOp,
            comprobanteUrl = compUrl,
            mensajeBrixo = mensajeBrixo,
            notaAclaratoriaCliente = notaCliente,
            fechaReporte = fReporte,
            fechaObservacion = fObs
        )
    }
}
