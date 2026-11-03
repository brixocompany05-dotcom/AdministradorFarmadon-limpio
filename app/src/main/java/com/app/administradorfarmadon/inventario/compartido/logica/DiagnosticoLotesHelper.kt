package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura

/**
 * Diagnóstico y clasificación de lotes existentes (Fase 0).
 *
 * Clasifica lotes según su origen y entradas:
 * 1. Solo mercancía comprada.
 * 2. Solo mercancía no comprada (muestras, donaciones, sobrantes).
 * 3. Mezcla de mercancía comprada y no comprada.
 *
 * Detecta lotes donde una muestra redujo el costo a cero y evalúa si es posible
 * recuperar el costo original desde entradas[] respetando:
 * - No modificar automáticamente lotes mezclados (requieren confirmación manual).
 * - No inventar costos, proveedores ni facturas.
 */
object DiagnosticoLotesHelper {

    enum class ClasificacionLote {
        SOLO_COMPRADA,
        SOLO_NO_COMPRADA,
        MEZCLA_COMPRADA_Y_NO_COMPRADA
    }

    enum class ResolucionLote {
        CORREGIBLE_AUTOMATICO,
        REQUIERE_CONFIRMACION_MANUAL,
        INFORMACION_INSUFICIENTE,
        SIN_ACCION_REQUERIDA
    }

    data class DiagnosticoLote(
        val loteNumero: String,
        val clasificacion: ClasificacionLote,
        val resolucion: ResolucionLote,
        val costoActualUnitario: Double,
        val costoRecuperableUnitario: Double?,
        val muestraRedujoCostoACero: Boolean,
        val motivoDiagnostico: String
    )

    data class ResumenDiagnostico(
        val totalLotes: Int,
        val lotesCorregiblesAutomaticamente: List<DiagnosticoLote>,
        val lotesRequierenConfirmacionManual: List<DiagnosticoLote>,
        val lotesInformacionInsuficiente: List<DiagnosticoLote>,
        val lotesSinAccion: List<DiagnosticoLote>
    )

    private fun esTipoNoComercial(tipo: String): Boolean {
        val t = tipo.trim().uppercase()
        return t.contains("MUESTRA") || t.contains("DONACION") || t.contains("SOBRANTE")
    }

    fun diagnosticarLote(loteData: Map<String, Any?>): DiagnosticoLote {
        val num = (loteData["numero"] as? String)?.trim().orEmpty()
        val costoUnitActual = (loteData["costoUnitario"] as? Number)?.toDouble()
            ?: (loteData["costoCompraUnitario"] as? Number)?.toDouble()
            ?: 0.0
        val costoTotalActual = (loteData["costoCompra"] as? Number)?.toDouble()
            ?: (loteData["costoTotal"] as? Number)?.toDouble()
            ?: 0.0

        val origen = (loteData["origen"] as? String)?.trim().orEmpty()
        val facturaLote = ProductoParser.leerFacturaLote(loteData)
        val esFormal = ProductoParser.esFacturaFormal(facturaLote)

        @Suppress("UNCHECKED_CAST")
        val entradas = (loteData["entradas"] as? List<Map<String, Any?>>) ?: emptyList()

        var tieneEntradasComerciales = false
        var tieneEntradasNoComerciales = false
        val costosComerciales = mutableListOf<Double>()
        var cantidadComercialTotal = 0.0
        var costoComercialPonderadoAcum = 0.0

        for (e in entradas) {
            val tipoEntrada = (e["tipo"] as? String)?.trim().orEmpty()
            val factEntrada = (e["factura"] as? String)?.trim().orEmpty()
            val cantEntrada = (e["cantidad"] as? Number)?.toDouble() ?: 0.0
            val costoUnitEntrada = (e["costoUnitario"] as? Number)?.toDouble() ?: 0.0

            if (esTipoNoComercial(tipoEntrada)) {
                tieneEntradasNoComerciales = true
            } else if (factEntrada.isNotBlank() && factEntrada != "AJUSTE" || tipoEntrada.isBlank() || tipoEntrada.startsWith("RECEPCION") || tipoEntrada.startsWith("COMPRA")) {
                tieneEntradasComerciales = true
                if (costoUnitEntrada > 0.0) {
                    costosComerciales.add(costoUnitEntrada)
                    if (cantEntrada > 0.0) {
                        cantidadComercialTotal += cantEntrada
                        costoComercialPonderadoAcum += cantEntrada * costoUnitEntrada
                    }
                }
            }
        }

        // Si no tiene entradas registradas, inferir de origen y factura del lote
        if (entradas.isEmpty()) {
            if (esTipoNoComercial(origen)) {
                tieneEntradasNoComerciales = true
            } else if (esFormal || facturaLote.isNotBlank()) {
                tieneEntradasComerciales = true
            }
        }

        val clasificacion = when {
            tieneEntradasComerciales && tieneEntradasNoComerciales -> ClasificacionLote.MEZCLA_COMPRADA_Y_NO_COMPRADA
            tieneEntradasNoComerciales -> ClasificacionLote.SOLO_NO_COMPRADA
            else -> ClasificacionLote.SOLO_COMPRADA
        }

        val muestraRedujoCostoACero = (tieneEntradasComerciales && tieneEntradasNoComerciales && costoUnitActual <= 0.0001 && costosComerciales.isNotEmpty()) ||
            (!tieneEntradasNoComerciales && esTipoNoComercial(origen) && costoUnitActual <= 0.0001 && costosComerciales.isNotEmpty())

        val costoRecuperable = if (costosComerciales.isNotEmpty()) {
            if (cantidadComercialTotal > 0.0) {
                CalculoFinancieroFactura.redondear2(costoComercialPonderadoAcum / cantidadComercialTotal)
            } else {
                CalculoFinancieroFactura.redondear2(costosComerciales.first())
            }
        } else null

        val (resolucion, motivo) = when {
            // Caso 1: Lote puro comprado con costo correcto o sin muestra
            clasificacion == ClasificacionLote.SOLO_COMPRADA && costoUnitActual > 0.0 -> {
                Pair(ResolucionLote.SIN_ACCION_REQUERIDA, "Lote comercial con costo válido.")
            }
            // Caso 2: Lote puro de muestra con costo 0 (es la regla de negocio)
            clasificacion == ClasificacionLote.SOLO_NO_COMPRADA && costoUnitActual <= 0.0 -> {
                Pair(ResolucionLote.SIN_ACCION_REQUERIDA, "Lote no comercial (muestra/donación/sobrante) con costo cero.")
            }
            // Caso 3: Lote mezclado donde una muestra redujo el costo a cero -> No modificar automáticamente lotes mezclados
            clasificacion == ClasificacionLote.MEZCLA_COMPRADA_Y_NO_COMPRADA -> {
                if (muestraRedujoCostoACero) {
                    Pair(
                        ResolucionLote.REQUIERE_CONFIRMACION_MANUAL,
                        "Lote con mezcla de compra y muestra donde el costo fue puesto a cero. Requiere confirmación manual para no corromper la mezcla."
                    )
                } else {
                    Pair(
                        ResolucionLote.REQUIERE_CONFIRMACION_MANUAL,
                        "Lote mezclado con compras y entradas no comerciales. Requiere separación o confirmación manual."
                    )
                }
            }
            // Caso 4: Lote comprado cuyo costo quedó en cero, con entradas comerciales registradas con costo conocido
            clasificacion == ClasificacionLote.SOLO_COMPRADA && costoUnitActual <= 0.0 && (costoRecuperable ?: 0.0) > 0.0 -> {
                Pair(
                    ResolucionLote.CORREGIBLE_AUTOMATICO,
                    "Lote comprado con costo en cero, pero con entradas comerciales que contienen el costo histórico (${costoRecuperable})."
                )
            }
            // Caso 5: Lote con costo cero sin información suficiente en entradas ni factura
            costoUnitActual <= 0.0 && (costoRecuperable == null || costoRecuperable <= 0.0) -> {
                Pair(
                    ResolucionLote.INFORMACION_INSUFICIENTE,
                    "Lote sin costo registrado y sin entradas con información de costo. No se puede inventar un costo."
                )
            }
            else -> Pair(ResolucionLote.SIN_ACCION_REQUERIDA, "Lote analizado sin anomalías detectadas.")
        }

        return DiagnosticoLote(
            loteNumero = num,
            clasificacion = clasificacion,
            resolucion = resolucion,
            costoActualUnitario = costoUnitActual,
            costoRecuperableUnitario = costoRecuperable,
            muestraRedujoCostoACero = muestraRedujoCostoACero,
            motivoDiagnostico = motivo
        )
    }

    fun diagnosticarLotes(lotes: Map<String, Any?>): ResumenDiagnostico {
        val lista = mutableListOf<DiagnosticoLote>()
        for ((_, v) in lotes) {
            if (v is Map<*, *>) {
                @Suppress("UNCHECKED_CAST")
                lista.add(diagnosticarLote(v as Map<String, Any?>))
            }
        }

        val corregibles = lista.filter { it.resolucion == ResolucionLote.CORREGIBLE_AUTOMATICO }
        val manuales = lista.filter { it.resolucion == ResolucionLote.REQUIERE_CONFIRMACION_MANUAL }
        val insuficientes = lista.filter { it.resolucion == ResolucionLote.INFORMACION_INSUFICIENTE }
        val sinAccion = lista.filter { it.resolucion == ResolucionLote.SIN_ACCION_REQUERIDA }

        return ResumenDiagnostico(
            totalLotes = lista.size,
            lotesCorregiblesAutomaticamente = corregibles,
            lotesRequierenConfirmacionManual = manuales,
            lotesInformacionInsuficiente = insuficientes,
            lotesSinAccion = sinAccion
        )
    }
}
