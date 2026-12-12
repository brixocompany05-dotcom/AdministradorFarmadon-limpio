package com.app.administradorfarmadon.compras.datos.handlers

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.AjusteContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler interno especializado para AplicarSalidaAjuste (R1, R3, R5.1, R14).
 * Gobierna las salidas de stock por ajuste de inventario: merma, pérdida, vencimiento,
 * daño o error de inventario:
 * 1. Deduce la cantidad del lote seleccionado atómicamente.
 * 2. Si el lote queda en 0 sin cantidad bloqueada, lo elimina limpiamente del inventario
 *    y limpia el lotePrioritarioId si correspondía a este lote.
 * 3. Actualiza el stock del producto con el paquete único de stock (Padre).
 * 4. Registra el movimiento en el Kardex (movimientos) con tipo SALIDA_AJUSTE_<TIPO>.
 * 5. Registra el asiento atómico en operaciones_compras con huella SHA-256 para idempotencia.
 */
internal object SalidaAjusteHandler {

    private const val TAG = "SalidaAjusteHandler"

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.SalidaAjuste,
        huella: String
    ): ResultadoOperacionFinanciera {
        val loteLimpio = cmd.loteNumero.trim().uppercase()
        if (cmd.productId.isBlank() || loteLimpio.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El producto y el número de lote son obligatorios."),
                "El producto y el número de lote son obligatorios."
            )
        }
        if (cmd.cantidad <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La cantidad debe ser mayor a 0."),
                "La cantidad debe ser mayor a 0."
            )
        }
        if (cmd.motivo.trim().length < 5) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo debe tener al menos 5 caracteres."),
                "El motivo debe tener al menos 5 caracteres."
            )
        }

        val tipoAjusteRaw = cmd.tipo.trim().uppercase()
        val tipoAjuste = when (tipoAjusteRaw) {
            "MERMA" -> "MERMA"
            "PERDIDA", "PÉRDIDA" -> "PERDIDA"
            "ERROR_INVENTARIO" -> "ERROR_INVENTARIO"
            else -> ""
        }
        if (tipoAjuste.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Tipo de salida '$tipoAjusteRaw' no permitido por esta puerta. Solo se admite merma, pérdida o error de inventario."),
                "Tipo de salida no permitido: '$tipoAjusteRaw'. Las devoluciones y otros conceptos deben gestionarse por su propia puerta canónica."
            )
        }
        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val productRef = tiendaRef.collection("inventario").document(cmd.productId)
        val movRef = tiendaRef.collection("movimientos").document("idem_${cmd.operacionId}")

        val ahoraMs = HoraServidor.ahoraMs()
        val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))

        val journalData = AjusteContrato.journalSalida(
            operacionId = cmd.operacionId,
            tipoAjuste = tipoAjuste,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            productoId = cmd.productId,
            productoNombre = cmd.productoNombre,
            loteNumero = loteLimpio,
            cantidad = cmd.cantidad,
            motivo = cmd.motivo.trim(),
            huella = huella,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            usuarioRol = cmd.usuarioRol,
            ahoraMs = ahoraMs,
            fechaLegible = fechaLegible
        )

        return try {
            db.runTransaction { tx ->
                // 1. Idempotencia: Verificar si la operación ya fue asentada
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La salida por ajuste ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lectura del producto
                val productSnap = tx.get(productRef)
                if (!productSnap.exists()) {
                    throw IllegalStateException("El producto '${cmd.productoNombre}' no existe en inventario.")
                }

                @Suppress("UNCHECKED_CAST")
                val currentLotes = (productSnap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()

                val resLote = FechaVencimientoHelper.resolverLote(currentLotes, loteLimpio)
                    ?: throw IllegalArgumentException("El lote '$loteLimpio' ya no existe en inventario o se agotó en otra terminal.")
                val key = resLote.first
                val loteData = resLote.second
                val cantidadDisponible = ((loteData["cantidad"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                val cantidadBloqueada = ((loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                val totalFisicoLote = cantidadDisponible + cantidadBloqueada

                if (cmd.cantidad > totalFisicoLote + 0.001) {
                    throw IllegalArgumentException("Solo hay $totalFisicoLote unidades en el lote $loteLimpio ($cantidadDisponible disponibles + $cantidadBloqueada en cuarentena).")
                }

                // 2.1. Capturar costo unitario y fecha ANTES de mutar el lote (R3)
                val costoUnitarioLote = CostoRealLote.costoUnitario(loteData)
                val costoTotalSalida = CostoRealLote.monto(cmd.cantidad, costoUnitarioLote)

                val vencLoteActual = (loteData["vencimiento"] as? String)?.trim().orEmpty()
                val vencLoteNorm = FechaVencimientoHelper.normalizar(vencLoteActual)
                if (vencLoteActual.isBlank() || vencLoteNorm == null) {
                    throw IllegalArgumentException("El lote '$loteLimpio' no tiene una fecha de vencimiento válida (dato corrupto).")
                }

                // 2.2 Descuento atómico inteligente de disponible y cuarentena (SSOT / R25):
                // Si la salida es MERMA (rotura, daño o vencimiento), descarte sanitario o si no hay disponibles,
                // se descuenta primero del stock bloqueado en cuarentena para no sacrificar unidades vendibles sanas.
                // Si es PÉRDIDA o ERROR_INVENTARIO de anaquel, se descuenta primero del stock disponible.
                val esDescarteOMerma = cmd.tipo.equals("MERMA", ignoreCase = true) ||
                    cmd.motivo.contains("cuarentena", ignoreCase = true) ||
                    cmd.motivo.contains("descarte", ignoreCase = true) ||
                    cantidadDisponible < 0.001

                val nuevaCantidad: Double
                val nuevaCantidadBloqueada: Double

                if (esDescarteOMerma && cantidadBloqueada > 0.001) {
                    var resto = cmd.cantidad
                    val descBloq = minOf(cantidadBloqueada, resto)
                    val bloqFinal = (cantidadBloqueada - descBloq).coerceAtLeast(0.0)
                    resto -= descBloq

                    val descDisp = minOf(cantidadDisponible, resto)
                    val dispFinal = (cantidadDisponible - descDisp).coerceAtLeast(0.0)
                    nuevaCantidad = dispFinal
                    nuevaCantidadBloqueada = bloqFinal
                } else {
                    var resto = cmd.cantidad
                    val descDisp = minOf(cantidadDisponible, resto)
                    val dispFinal = (cantidadDisponible - descDisp).coerceAtLeast(0.0)
                    resto -= descDisp

                    val descBloq = minOf(cantidadBloqueada, resto)
                    val bloqFinal = (cantidadBloqueada - descBloq).coerceAtLeast(0.0)
                    nuevaCantidad = dispFinal
                    nuevaCantidadBloqueada = bloqFinal
                }
                val esCeroTotal = nuevaCantidad < 0.001 && nuevaCantidadBloqueada < 0.001

                // 2.2 Generar número correlativo atómico por sucursal MERMA-SUCURSAL-XXXX
                val mermasCol = tiendaRef.collection("mermas")
                val contadorRef = mermasCol.document("_contador")
                val contadorSnap = tx.get(contadorRef)
                val actualCorrelativo = if (contadorSnap.exists()) (contadorSnap.getLong("ultimoCorrelativo") ?: 0L) else 0L
                val nuevoCorrelativo = actualCorrelativo + 1L
                val sucursalLimpia = cmd.sucursalId.trim().uppercase().removePrefix("SUCURSAL_").replace(" ", "_").ifBlank { "CENTRAL" }
                val mermaNumero = String.format(Locale.US, "MERMA-%s-%04d", sucursalLimpia, nuevoCorrelativo)
                val mermaDocRef = mermasCol.document(mermaNumero)

                tx.set(contadorRef, AjusteContrato.contadorMerma(nuevoCorrelativo))

                // 2.3 Conservar el lote con estado RETIRADO si queda en 0 (no se elimina del mapa)
                AjusteContrato.aplicarRetiro(
                    lote = loteData,
                    nuevaCantidad = nuevaCantidad,
                    nuevaBloqueada = nuevaCantidadBloqueada,
                    esCeroTotal = esCeroTotal,
                    mermaNumero = mermaNumero,
                    ahoraMs = ahoraMs,
                    fechaLegible = fechaLegible,
                    motivo = cmd.motivo.trim()
                )
                currentLotes[key] = loteData

                // Paquete de stock único: misma cuenta que los demás caminos.
                val updatesProducto = StockLotesContrato.paqueteStock(currentLotes)
                val stockAnteriorKardex = productSnap.getDouble("stockTotal")
                    ?: productSnap.getDouble("stock")
                    ?: 0.0
                val stockResultanteKardex = (updatesProducto["stockTotal"] as? Number)?.toDouble()
                    ?: (updatesProducto["stock"] as? Number)?.toDouble()
                    ?: 0.0

                if (esCeroTotal) {
                    val principalActual = productSnap.getString("lotePrioritarioId") ?: ""
                    val loteIdData = (loteData["loteId"] as? String).orEmpty()
                    if (principalActual.isNotBlank() &&
                        (principalActual.equals(key, true) ||
                         principalActual.equals(loteIdData, true) ||
                         principalActual.equals(FechaVencimientoHelper.llaveLote(loteLimpio), true) ||
                         principalActual.equals(loteLimpio, true))
                    ) {
                        StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                    }
                }

                tx.update(productRef, updatesProducto)

                // 2.4 Documento oficial de merma por sucursal
                val mermaData = AjusteContrato.documentoMerma(
                    mermaNumero = mermaNumero,
                    farmaciaId = cmd.farmaciaId,
                    sucursalId = cmd.sucursalId,
                    productoId = cmd.productId,
                    productoNombre = cmd.productoNombre,
                    loteNumero = loteLimpio,
                    fechaVencimientoLote = vencLoteNorm,
                    cantidad = cmd.cantidad,
                    costoUnitario = costoUnitarioLote,
                    costoTotal = costoTotalSalida,
                    motivo = cmd.motivo.trim(),
                    subtipo = tipoAjuste,
                    usuarioEmail = cmd.usuarioEmail,
                    usuarioNombre = cmd.usuarioNombre,
                    usuarioRol = cmd.usuarioRol,
                    operacionId = cmd.operacionId,
                    huella = huella,
                    ahoraMs = ahoraMs,
                    fechaLegible = fechaLegible
                )
                tx.set(mermaDocRef, mermaData)

                // 3. Kardex de movimientos con costo capturado previamente
                val empaqueSalida = (productSnap.getString("empaque") ?: productSnap.getString("unidadVisualInventario") ?: "").trim()
                val tipoKardex = when (tipoAjuste) {
                    "MERMA" -> "SALIDA_AJUSTE_MERMA"
                    "PERDIDA" -> "SALIDA_AJUSTE_PERDIDA"
                    "ERROR_INVENTARIO" -> "SALIDA_AJUSTE_ERROR_INVENTARIO"
                    else -> "SALIDA_AJUSTE_$tipoAjuste"
                }

                val movimientoData = AjusteContrato.kardexSalida(
                    movId = movRef.id,
                    tipoKardex = tipoKardex,
                    tipoAjuste = tipoAjuste,
                    productoId = cmd.productId,
                    productoNombre = cmd.productoNombre,
                    empaque = empaqueSalida,
                    cantidad = cmd.cantidad,
                    costoUnitario = costoUnitarioLote,
                    costoTotal = costoTotalSalida,
                    loteNumero = loteLimpio,
                    vencimiento = vencLoteNorm,
                    mermaNumero = mermaNumero,
                    usuarioEmail = cmd.usuarioEmail,
                    usuarioNombre = cmd.usuarioNombre,
                    motivo = cmd.motivo.trim(),
                    ahoraMs = ahoraMs,
                    stockAnterior = stockAnteriorKardex,
                    stockResultante = stockResultanteKardex
                )
                tx.set(movRef, movimientoData)

                // 4. Asiento en operaciones_compras
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Salida por ajuste ($tipoAjuste) registrada con éxito.")
            }.await()
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando salida de ajuste (${cmd.productoNombre}): ${e.message}", e)
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al registrar la salida por ajuste.",
                mensajeFallbackReintentable = "Error de conexión al registrar la salida. Reintentando..."
            )
        }
    }
}
