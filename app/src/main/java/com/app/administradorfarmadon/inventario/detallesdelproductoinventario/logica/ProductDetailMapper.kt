package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import androidx.compose.ui.graphics.Color
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object ProductDetailMapper {

    private val dbFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.US)

    /**
     * Diccionario 100% libre de tecnicismos para el personal de la farmacia.
     * Convierte códigos internos de base de datos a lenguaje claro y cotidiano.
     */
    fun formatearTipoMovimiento(tipo: String): String {
        val t = tipo.trim().uppercase()
        return when {
            // Ventas
            t == "SALIDA_VENTA" || t == "VENTA" || t == "VENTA_POS" -> "Venta en Mostrador"
            t == "ANULACION_VENTA" || t == "ANULACION" || t == "ENTRADA_ANULACION" -> "Anulación de Venta"
            t == "ENTRADA_DEVOLUCION" || t == "DEVOLUCION_CLIENTE" -> "Devolución de Cliente"

            // Compras e Ingresos
            t == "ENTRADA_COMPRA" -> "Ingreso por Compra"
            t == "INGRESO_INICIAL" || t == "INVENTARIO_INICIAL" -> "Ingreso Inicial de Stock"
            t == "REABASTECIMIENTO" -> "Reabastecimiento"
            t == "CREACION_PRODUCTO" -> "Creación de Producto"
            t == "ENTRADA_CANJE_PROVEEDOR" -> "Ingreso por Canje"
            t == "EGRESO_ANULACION_FACTURA" || t == "ANULACION_FACTURA_SIN_DEVOLUCION" -> "Anulación de Compra"

            // Cuarentena / Bloqueo
            t == "BLOQUEO_CUARENTENA_LOTE" -> "Congelado en Cuarentena"
            t == "DESBLOQUEO_LOTE" -> "Liberado para Venta"
            t == "CORRECCION_VENCIMIENTO" -> "Corrección de Vencimiento"
            t == "ANULACION_ENTRADA" -> "Anulación de Ingreso"

            // Mermas, Bajas y Proveedor
            t == "SALIDA_AJUSTE_MERMA" || t == "MERMA_DESCARTE" -> "Salida por Merma / Daño"
            t == "BAJA_LOTE" -> "Baja de Lote"
            t == "SALIDA_DEVOLUCION_PROVEEDOR" -> "Devolución a Proveedor"
            t == "SALIDA_CANJE_PROVEEDOR" -> "Salida por Canje"

            // Ajustes de Conteo / Inventario
            t.startsWith("ENTRADA_AJUSTE_") -> when (t.removePrefix("ENTRADA_AJUSTE_")) {
                "SOBRANTE" -> "Ajuste (+) Sobrante"
                "DONACION" -> "Ingreso por Donación"
                "MUESTRA" -> "Ingreso por Muestra"
                else -> "Ajuste de Conteo (+)"
            }
            t.startsWith("SALIDA_AJUSTE_") -> when (t.removePrefix("SALIDA_AJUSTE_")) {
                "FALTANTE" -> "Ajuste (-) Faltante"
                "VENCIMIENTO" -> "Salida por Vencimiento"
                "ROTURA" -> "Salida por Rotura"
                "MERMA" -> "Salida por Merma / Daño"
                else -> "Ajuste de Conteo (-)"
            }
            t == "AJUSTE_POSITIVO" -> "Ajuste de Conteo (+)"
            t == "AJUSTE_NEGATIVO" -> "Ajuste de Conteo (-)"
            t == "AJUSTE_PRECIOS_PRESENTACIONES" -> "Ajuste de Precios"
            t == "DISPENSACION" -> "Dispensación"

            else -> t.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    fun formatearClasificacion(raw: String): String = when (raw.uppercase()) {
        "VENTA_LIBRE"        -> "Venta libre"
        "CONTROLADO"         -> "Controlado"
        "RECETA_MEDICA"      -> "Receta médica"
        "REFRIGERADO"        -> "Refrigerado"
        else                 -> raw.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
    }

    fun formatearTemperatura(code: String): String =
        com.app.administradorfarmadon.inventario.compartido.modelo.CondicionTemperatura.etiqueta(code)

    fun diasHastaVencer(vencimiento: String): Int? = FechaVencimientoHelper.diasHastaVencer(vencimiento)

    fun esLotePrioritario(lote: LoteProducto, prioridadId: String): Boolean {
        val id = prioridadId.trim()
        return id.isNotBlank() && (lote.loteId.equals(id, true) || lote.numero.equals(id, true))
    }

    /**
     * Resuelve el lote que actualmente se consume en caja (POS) según prioridad manual o FEFO.
     * Solo un lote con stock vendible (cantidad > 0) puede ser el lote en consumo activo.
     */
    fun resolverLoteEnConsumo(
        lotes: Collection<LoteProducto>,
        prioridadId: String,
        fefoAutomatico: Boolean = (prioridadId.trim().isBlank())
    ): LoteProducto? {
        val id = if (fefoAutomatico) "" else prioridadId.trim()
        val vendibles = lotes.filter {
            it.cantidad > 0.001 &&
                FechaVencimientoHelper.clasificarLote(it.vencimiento) != com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote.VENCIDO
        }.sortedBy { diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
        val elegido = if (id.isNotBlank()) {
            vendibles.firstOrNull { it.loteId.equals(id, true) || it.numero.equals(id, true) }
        } else null
        return elegido ?: vendibles.firstOrNull()
    }

    /**
     * El lote en consumo activo (sea por prioridad manual asignada o por FEFO automático)
     * se posiciona SIEMPRE de primero en la tabla para que el usuario identifique de inmediato
     * qué lote está saliendo en caja (POS). Los demás lotes vendibles le siguen ordenados por FEFO,
     * seguidos de los lotes en cuarentena y finalmente los agotados o vencidos.
     */
    fun ordenarLotesParaConsumo(
        lotes: Collection<LoteProducto>,
        prioridadId: String,
        fefoAutomatico: Boolean = (prioridadId.trim().isBlank())
    ): List<LoteProducto> {
        val loteEnConsumo = resolverLoteEnConsumo(lotes, prioridadId, fefoAutomatico)
        return lotes.sortedWith(
            compareByDescending<LoteProducto> { it == loteEnConsumo }
                .thenByDescending {
                    it.cantidad > 0.001 &&
                        FechaVencimientoHelper.clasificarLote(it.vencimiento) != com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote.VENCIDO
                }
                .thenByDescending { it.cantidadBloqueada > 0.001 }
                .thenBy { diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
        )
    }

    fun colorVencimiento(dias: Int?): Color = when {
        dias == null      -> FDColors.TextSecondary
        dias < 0          -> FDColors.Error
        dias <= 30        -> FDColors.Warning
        dias <= AlertaVencimiento.DIAS_AVISO_DEFECTO -> FDColors.Warning.copy(alpha = 0.7f)
        else              -> FDColors.TextPrimary // Neutro, no verde — antes Success
    }

    fun resolverFactorContenedor(p: MoldeProductos): Double =
        UnidadVentaHelper.factorContenido(p.contenido, p.presentaciones)

    fun formatoSinDecimalesInnecesarios(value: Double): String {
        return if (kotlin.math.abs(value - value.toInt()) < 0.0001) value.toInt().toString()
        else String.format(Locale.US, "%.2f", value)
    }

    fun resumenStockVisual(p: MoldeProductos, totalStock: Double): String {
        val singular = p.inventarioPerfilUnidadSingular.ifBlank { p.unidadVisualInventario.ifBlank { "unidad" } }
        val plural = p.inventarioPerfilUnidadPlural.ifBlank {
            if (singular.endsWith("s", ignoreCase = true)) singular else "${singular}s"
        }
        val factor = resolverFactorContenedor(p)
        val contenedores = (totalStock / factor).coerceAtLeast(0.0)
        val unidadContenida = p.inventarioPerfilUnidadContenido.ifBlank { p.unidadBase.ifBlank { "unidades" } }
        val nombreContenedor = if (kotlin.math.abs(contenedores - 1.0) < 0.0001) singular else plural
        val totalBase = formatoSinDecimalesInnecesarios(totalStock)
        val totalCont = formatoSinDecimalesInnecesarios(contenedores)
        return "$totalCont $nombreContenedor ($totalBase $unidadContenida)"
    }

    fun contenidoPorUnidadSufijo(p: MoldeProductos): String? {
        val contenido = p.inventarioPerfilContenidoPorUnidad.trim()
        val unidad = p.inventarioPerfilUnidadContenido.trim()
        if (contenido.isBlank() || unidad.isBlank()) return null
        val valor = contenido.replace(",", ".").toDoubleOrNull() ?: return null
        return "(${formatoSinDecimalesInnecesarios(valor)} $unidad c/u)"
    }

    fun resumenStockMinimoVisual(p: MoldeProductos): String {
        val minimoBase = p.stockMinimoBase
        if (minimoBase <= 0.0) return "No configurado"

        val singular = p.inventarioPerfilUnidadSingular.trim()
        val plural = p.inventarioPerfilUnidadPlural.trim().ifBlank {
            if (singular.endsWith("s", ignoreCase = true)) singular else "${singular}s"
        }
        val factor = resolverFactorContenedor(p)

        if (singular.isNotBlank() && factor > 0.0) {
            val unidades = minimoBase / factor
            val nombre = if (kotlin.math.abs(unidades - 1.0) < 0.0001) singular else plural
            return "${formatoSinDecimalesInnecesarios(unidades)} $nombre"
        }

        val unidadBase = p.unidadBase.ifBlank { p.inventarioPerfilUnidadContenido.ifBlank { "base" } }
        return "${formatoSinDecimalesInnecesarios(minimoBase)} $unidadBase"
    }

    fun formatRelativeDate(dateString: String): String {
        return try {
            val epochMs = parseFechaEpochMillis(dateString)
            if (epochMs <= 0L) return dateString
            val date = java.time.Instant.ofEpochMilli(epochMs)
                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
            val now = java.time.Instant.ofEpochMilli(com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs())
                .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
            val daysBetween = ChronoUnit.DAYS.between(date.toLocalDate(), now.toLocalDate())

            val timeStr = date.format(timeFormatter).lowercase()

            when (daysBetween.toInt()) {
                0 -> "Hoy, $timeStr"
                1 -> "Ayer, $timeStr"
                else -> date.format(fullDateFormatter).lowercase()
            }
        } catch (e: Exception) {
            dateString
        }
    }

    fun parseFechaEpochMillis(dateString: String): Long {
        if (dateString.isBlank()) return 0L
        val trimmed = dateString.trim()
        trimmed.toLongOrNull()?.let { if (it > 0L) return it }

        val formatters = listOf(
            dbFormatter,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"),
            DateTimeFormatter.ISO_DATE_TIME,
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
        )
        for (fmt in formatters) {
            try {
                return java.time.LocalDateTime.parse(trimmed, fmt)
                    .atZone(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } catch (_: Exception) {}
        }
        val dateOnlyFormatters = listOf(
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy")
        )
        for (fmt in dateOnlyFormatters) {
            try {
                return java.time.LocalDate.parse(trimmed, fmt)
                    .atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            } catch (_: Exception) {}
        }
        return 0L
    }
}
