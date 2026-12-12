package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import kotlin.math.roundToInt

enum class TipoProblemaLote {
    VENCIDO_CON_STOCK,
    EN_CUARENTENA,
    FEFO_DESALINEADO,
    RIESGO_SOBRANTE_PRONOSTICO,
    POR_VENCER
}

enum class AccionRecomendadaLote {
    LIBERAR_A_VENTA,
    DAR_DE_BAJA,
    DEVOLVER_PROVEEDOR,
    VENDER_PRIMERO,
    ABRIR_DETALLE
}

data class DiagnosticoLoteReal(
    val tipo: TipoProblemaLote,
    val accionRecomendada: AccionRecomendadaLote,
    val loteObjetivo: LoteProducto,
    val diasRestantes: Int?,
    val unidadesAfectadas: Double,
    val sobrantePronosticado: Double = 0.0,
    val ventas30Dias: Double = 0.0,
    val motivoRetencion: String,
    val tieneProveedor: Boolean,
    val esPrioritario: Boolean,
    val titularLocal: String,
    val detalleLocal: String,
    val preguntaAccionLocal: String
)

/**
 * Evalúa si existe algún problema real en los lotes activos del producto.
 * Devuelve null cuando todos los lotes están sanos para no ensuciar la vista.
 */
object MotorDiagnosticoLotes {

    private fun tieneProveedorReal(lote: LoteProducto): Boolean {
        val nom = lote.proveedorNombre.trim()
        val id = lote.proveedorId.trim()
        val nomEsReal = nom.isNotBlank() &&
            !nom.equals("sin proveedor", ignoreCase = true) &&
            !nom.equals("ninguno", ignoreCase = true) &&
            !nom.equals("n/a", ignoreCase = true)
        val idEsReal = id.isNotBlank() &&
            !id.equals("sin_proveedor", ignoreCase = true) &&
            !id.equals("sin proveedor", ignoreCase = true)
        return nomEsReal || idEsReal
    }

    fun evaluar(
        producto: MoldeProductos,
        movimientos: List<MovimientoInventario> = emptyList(),
        loteEnUso: LoteProducto? = null
    ): DiagnosticoLoteReal? {
        val activos = producto.lotes.values.filter {
            it.cantidad > 0.001 || it.cantidadBloqueada > 0.001
        }
        if (activos.isEmpty()) return null

        val unidadSing = producto.inventarioPerfilUnidadSingular
            .ifBlank { producto.empaque }
            .ifBlank { producto.unidadBase }
            .ifBlank { "unidad" }
            .trim()
            .lowercase()

        fun fmt(cant: Double): String {
            val n = cant.toInt()
            return if (kotlin.math.abs(cant - n) < 0.001) {
                val u = if (n == 1) unidadSing else FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()
                "$n $u"
            } else {
                FormatoCantidadInventario.formatear(cant, producto)
            }
        }

        // 1. Lotes ya vencidos con stock físico o bloqueado
        val vencido = activos
            .mapNotNull { lote ->
                val d = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                if (d != null && d < 0) lote to d else null
            }
            .minByOrNull { it.second }
        if (vencido != null) {
            val (lote, dias) = vencido
            val cant = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
            val nombre = lote.numero.ifBlank { "sin número" }
            val tieneProv = tieneProveedorReal(lote)
            val accion = if (tieneProv) AccionRecomendadaLote.DEVOLVER_PROVEEDOR else AccionRecomendadaLote.DAR_DE_BAJA
            return DiagnosticoLoteReal(
                tipo = TipoProblemaLote.VENCIDO_CON_STOCK,
                accionRecomendada = accion,
                loteObjetivo = lote,
                diasRestantes = dias,
                unidadesAfectadas = cant,
                motivoRetencion = lote.motivoBloqueo.trim(),
                tieneProveedor = tieneProv,
                esPrioritario = producto.lotePrioritarioId == lote.loteId,
                titularLocal = "El lote $nombre venció con ${fmt(cant)}.",
                detalleLocal = if (tieneProv) {
                    "Conviene devolverlo a ${lote.proveedorNombre.ifBlank { "su proveedor" }}."
                } else {
                    "Entró sin proveedor; conviene retirarlo del inventario."
                },
                preguntaAccionLocal = if (tieneProv) "¿Lo abro para devolución?" else "¿Lo doy de baja ahora?"
            )
        }

        // 2. Lotes retenidos en cuarentena
        val cuarentena = activos
            .filter { it.cantidadBloqueada > 0.001 }
            .maxByOrNull { it.cantidadBloqueada }
        if (cuarentena != null) {
            val nombre = cuarentena.numero.ifBlank { "sin número" }
            val motivo = cuarentena.motivoBloqueo.trim()
            val motivoUpper = motivo.uppercase()
            val tieneProv = tieneProveedorReal(cuarentena)
            val dias = ProductDetailMapper.diasHastaVencer(cuarentena.vencimiento)
            val esDanoORetiro = motivoUpper.contains("DAÑ") || motivoUpper.contains("DAN") ||
                motivoUpper.contains("ROT") || motivoUpper.contains("MERM") ||
                motivoUpper.contains("VENC") || motivoUpper.contains("DIGEMID") ||
                motivoUpper.contains("RETIRO") || motivoUpper.contains("MAL")

            val accion = when {
                esDanoORetiro && tieneProv -> AccionRecomendadaLote.DEVOLVER_PROVEEDOR
                esDanoORetiro -> AccionRecomendadaLote.DAR_DE_BAJA
                else -> AccionRecomendadaLote.LIBERAR_A_VENTA
            }

            val titular = when (accion) {
                AccionRecomendadaLote.LIBERAR_A_VENTA -> {
                    val venceTxt = dias?.let { " y vence en $it días" } ?: ""
                    "Conviene liberar ${fmt(cuarentena.cantidadBloqueada)} a venta."
                }
                AccionRecomendadaLote.DEVOLVER_PROVEEDOR ->
                    "Conviene devolver ${fmt(cuarentena.cantidadBloqueada)} al proveedor."
                else ->
                    "Conviene dar de baja ${fmt(cuarentena.cantidadBloqueada)} del lote $nombre."
            }
            val detalle = when (accion) {
                AccionRecomendadaLote.LIBERAR_A_VENTA -> {
                    val motivoTxt = if (motivo.isNotBlank()) "por $motivo" else "en reserva"
                    val venceTxt = dias?.let { " y vence en $it días" } ?: ""
                    "Está retenida $motivoTxt$venceTxt."
                }
                else -> if (motivo.isNotBlank()) "Motivo registrado: $motivo." else "No apto para mostrador."
            }

            return DiagnosticoLoteReal(
                tipo = TipoProblemaLote.EN_CUARENTENA,
                accionRecomendada = accion,
                loteObjetivo = cuarentena,
                diasRestantes = dias,
                unidadesAfectadas = cuarentena.cantidadBloqueada,
                motivoRetencion = motivo,
                tieneProveedor = tieneProv,
                esPrioritario = producto.lotePrioritarioId == cuarentena.loteId,
                titularLocal = titular,
                detalleLocal = detalle,
                preguntaAccionLocal = titular
            )
        }

        // 3. FEFO desalineado: hay un lote vendible que vence antes, pero no es el que sale primero
        val vendiblesConVenc = activos
            .filter { VendibilidadLote.esVendible(it, producto.precioCompra) }
            .mapNotNull { lote ->
                val d = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                if (d != null && d >= 0) lote to d else null
            }
        val primeroPorVencer = vendiblesConVenc.minByOrNull { it.second }
        if (primeroPorVencer != null && loteEnUso != null &&
            primeroPorVencer.first.claveIdentidad != loteEnUso.claveIdentidad
        ) {
            val (lotePrimero, diasPrimero) = primeroPorVencer
            val diasEnUso = ProductDetailMapper.diasHastaVencer(loteEnUso.vencimiento)
            if (diasEnUso == null || diasPrimero < diasEnUso) {
                val nombrePrimero = lotePrimero.numero.ifBlank { "sin número" }
                val nombreUso = loteEnUso.numero.ifBlank { "actual" }
                val tieneProv = tieneProveedorReal(lotePrimero)
                return DiagnosticoLoteReal(
                    tipo = TipoProblemaLote.FEFO_DESALINEADO,
                    accionRecomendada = AccionRecomendadaLote.VENDER_PRIMERO,
                    loteObjetivo = lotePrimero,
                    diasRestantes = diasPrimero,
                    unidadesAfectadas = lotePrimero.cantidad,
                    motivoRetencion = "",
                    tieneProveedor = tieneProv,
                    esPrioritario = false,
                    titularLocal = "El lote $nombrePrimero vence antes, pero hoy sale primero el $nombreUso.",
                    detalleLocal = "Vence en $diasPrimero días (${fmt(lotePrimero.cantidad)}); conviene ponerlo primero en caja.",
                    preguntaAccionLocal = "¿Quieres que ponga el lote $nombrePrimero a vender primero?"
                )
            }
        }

        // 4. Pronóstico real por velocidad de venta: detecta sobrante antes de vencer o lote estancado
        if (movimientos.isNotEmpty() || activos.any { ProductDetailMapper.diasHastaVencer(it.vencimiento) != null }) {
            val resumenAnalitica = AnaliticaRotacionHelper.calcular(producto, movimientos)
            val ventasMes = resumenAnalitica.totalConsumoFisico30Dias
            val proyeccionRiesgo = resumenAnalitica.lotesAnalizados.firstOrNull { proy ->
                val dias = proy.diasRestantes
                proy.stockVendible > 0.001 && dias != null && (
                    (proy.estado == EstadoProyeccionLote.RIESGO_SOBRANTE &&
                        dias in 1..120 &&
                        proy.unidadesSobrantesPorVencimiento >= 1.0) ||
                        (proy.estado == EstadoProyeccionLote.SIN_ROTACION_ESTANCADO && dias in 1..90)
                    )
            }
            if (proyeccionRiesgo != null) {
                val loteObj = activos.firstOrNull {
                    it.loteId == proyeccionRiesgo.loteId || it.numero == proyeccionRiesgo.numeroLote
                }
                if (loteObj != null) {
                    val nombre = loteObj.numero.ifBlank { "sin número" }
                    val esEnUso = loteEnUso?.claveIdentidad == loteObj.claveIdentidad
                    val esPrio = producto.lotePrioritarioId.isNotBlank() &&
                        producto.lotePrioritarioId == loteObj.loteId.ifBlank { loteObj.numero }
                    val tieneProv = tieneProveedorReal(loteObj)
                    val sobrante = proyeccionRiesgo.unidadesSobrantesPorVencimiento.coerceAtLeast(0.0)
                    val dias = proyeccionRiesgo.diasRestantes
                    val accion = if (!esEnUso && !esPrio) {
                        AccionRecomendadaLote.VENDER_PRIMERO
                    } else {
                        AccionRecomendadaLote.ABRIR_DETALLE
                    }
                    val titular = if (ventasMes <= 0.001) {
                        "El lote $nombre lleva 30 días sin ventas y vence en ${dias ?: 0} días."
                    } else {
                        "Al ritmo actual (${ventasMes.roundToInt()}/mes), sobrarán ~${fmt(sobrante)} del lote $nombre."
                    }
                    val detalle = if (accion == AccionRecomendadaLote.VENDER_PRIMERO) {
                        "Ponlo primero en cola de venta para no perder stock al vencer."
                    } else {
                        "Ya sale primero; conviene revisar precio o canje antes de que venza."
                    }
                    return DiagnosticoLoteReal(
                        tipo = TipoProblemaLote.RIESGO_SOBRANTE_PRONOSTICO,
                        accionRecomendada = accion,
                        loteObjetivo = loteObj,
                        diasRestantes = dias,
                        unidadesAfectadas = loteObj.cantidad,
                        sobrantePronosticado = sobrante,
                        ventas30Dias = ventasMes,
                        motivoRetencion = "",
                        tieneProveedor = tieneProv,
                        esPrioritario = esPrio,
                        titularLocal = titular,
                        detalleLocal = detalle,
                        preguntaAccionLocal = titular
                    )
                }
            }
        }

        // 5. Lotes próximos a vencer (<= alerta del producto o <= 30 días)
        val limiteAlerta = producto.diasAlertaVencimiento.coerceAtLeast(30)
        val porVencer = activos
            .mapNotNull { lote ->
                val d = ProductDetailMapper.diasHastaVencer(lote.vencimiento)
                if (d != null && d in 0..limiteAlerta && lote.cantidad > 0.001) lote to d else null
            }
            .minByOrNull { it.second }
        if (porVencer != null) {
            val (lote, dias) = porVencer
            val nombre = lote.numero.ifBlank { "sin número" }
            val cuando = if (dias == 0) "vence hoy" else "vence en $dias días"
            val esPrio = producto.lotePrioritarioId.isNotBlank() &&
                producto.lotePrioritarioId == lote.loteId.ifBlank { lote.numero }
            val tieneProv = tieneProveedorReal(lote)
            val accion = if (!esPrio) AccionRecomendadaLote.VENDER_PRIMERO else AccionRecomendadaLote.ABRIR_DETALLE
            return DiagnosticoLoteReal(
                tipo = TipoProblemaLote.POR_VENCER,
                accionRecomendada = accion,
                loteObjetivo = lote,
                diasRestantes = dias,
                unidadesAfectadas = lote.cantidad,
                motivoRetencion = lote.motivoBloqueo.trim(),
                tieneProveedor = tieneProv,
                esPrioritario = esPrio,
                titularLocal = if (esPrio) "El lote $nombre $cuando (ya sale primero)." else "Pon el lote $nombre primero para venderlo antes.",
                detalleLocal = "Quedan ${fmt(lote.cantidad)} y $cuando.",
                preguntaAccionLocal = "Quedan ${fmt(lote.cantidad)}."
            )
        }

        return null
    }
}
