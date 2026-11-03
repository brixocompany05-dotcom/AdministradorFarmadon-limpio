package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Validaciones previas al ingreso: todo lo que se puede decidir sin tocar
 * Firestore. Puro y determinista (el reloj entra por parámetro): con prueba.
 * Devuelve el mensaje del primer freno, o null si puede seguir a la puerta.
 */
internal object ValidadorPrevioIngreso {

    fun validar(
        numFacturaLimpio: String,
        fechaEmisionPapel: String,
        itemsConIngreso: List<ItemRecepcionEntrega>,
        montoPagadoEnRecepcion: Double,
        pagosRecepcion: List<PagoDetalle>,
        saldoAFavorUsado: Double,
        ahoraMs: Long
    ): String? {
        if (fechaEmisionPapel.trim().isNotBlank()) {
            val fechaPapelLimpia = fechaEmisionPapel.trim()
            try {
                val sdfVerif = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                    isLenient = false
                    timeZone = ZonaComercial.horaria()
                }
                val datePapel = sdfVerif.parse(fechaPapelLimpia)
                val msPapel = datePapel?.time ?: 0L
                val calHoyLima = Calendar.getInstance(ZonaComercial.horaria()).apply {
                    timeInMillis = ahoraMs
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                val finDeHoyMs = calHoyLima.timeInMillis
                if (msPapel > finDeHoyMs) {
                    return "La fecha de emisión del documento ($fechaPapelLimpia) no puede ser posterior a la fecha de hoy."
                }
            } catch (e: Exception) {
                return "La fecha de emisión '$fechaPapelLimpia' debe tener formato válido dd/MM/yyyy."
            }
        }
        if (itemsConIngreso.isEmpty()) {
            return "No llegaron unidades en esta recepción. Si nada llegó, CANCELA o DESCARTA la orden; no se puede asentar un ingreso vacío."
        }
        val esSinPapel = numFacturaLimpio.isBlank() || numFacturaLimpio == "S/C" || numFacturaLimpio.startsWith("S/C") || numFacturaLimpio.startsWith("SIN-FACT") || numFacturaLimpio.startsWith("SC-")
        val hayDineroSinFactura = montoPagadoEnRecepcion > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS || pagosRecepcion.isNotEmpty() || saldoAFavorUsado > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
        if (esSinPapel && hayDineroSinFactura) {
            return "Ingreso sin comprobante no puede tener pagos registrados ni saldo a favor. Registra el número de factura para pagar o deja el pago en 0.00."
        }
        // El regalo solo acompaña una compra YA recibida. Si el pedido no ha recibido
        // nada, un ingreso solo de REG no tiene sentido (¿regalo de qué?). La regla
        // completa (¿hay recibido?) se revalida dentro de la transacción con el saldo fresco.
        for (item in itemsConIngreso) {
            if (item.loteNumero.trim().isBlank()) return "El lote para '${item.productoNombre}' es obligatorio."
            if (item.cantidadComprada < 0 || item.bonificacionGratis < 0) return "Las cantidades de '${item.productoNombre}' no pueden ser negativas."
            if (!item.costoUnitarioReal.isFinite() || !item.costoTotalReal.isFinite()) return "El costo de '${item.productoNombre}' no es un número válido."
            if (item.cantidadComprada > 0 && item.costoUnitarioReal <= 0.0) return "El producto '${item.productoNombre}' necesita un costo unitario real mayor a 0. Mercadería sin costo no se asienta."
            // El total real es explícito (lo digitado por factura): NO se valida
            // contra cantidadTotal × costoUnitario porque el unitario se diluye
            // con regalo y presentación. Solo se exige coherencia mínima.
            if (item.cantidadComprada > 0 && item.costoTotalReal <= 0.0) return "El producto '${item.productoNombre}' necesita un costo total real mayor a 0."
            val rawVenc = item.vencimiento.trim()
            if (rawVenc.isBlank()) return "La fecha de vencimiento para '${item.productoNombre}' es obligatoria (formato MM/AAAA)."
            val vtoNorm = FechaVencimientoHelper.normalizar(rawVenc)
                ?: return "La fecha de vencimiento \"$rawVenc\" del lote ${item.loteNumero.trim().uppercase()} no es válida.\nUsa el formato mes/año, por ejemplo 05/2028."
            val dias = FechaVencimientoHelper.diasHastaVencer(vtoNorm)
                ?: return "La fecha de vencimiento '$rawVenc' para '${item.productoNombre}' no es válida."
            if (dias <= 0) return "La fecha de vencimiento '${item.vencimiento}' para '${item.productoNombre}' ya está vencida."
        }

        // Blindaje contra error humano y duplicidad de lotes (R1, R9):
        // Ningún lote físico puede asignarse a más de un producto en la misma recepción.
        val lotesPorProducto = mutableMapOf<String, String>()
        for (item in itemsConIngreso) {
            val numLote = item.loteNumero.trim().uppercase()
            val prodPrevio = lotesPorProducto[numLote]
            if (prodPrevio != null && prodPrevio != item.productoNombre) {
                return "Conflicto de lote: El lote '$numLote' está repetido entre '$prodPrevio' y '${item.productoNombre}'. Cada producto debe tener su propio lote físico."
            }
            lotesPorProducto[numLote] = item.productoNombre
        }
        return null
    }
}