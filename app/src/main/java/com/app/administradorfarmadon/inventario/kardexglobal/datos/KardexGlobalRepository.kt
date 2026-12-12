package com.app.administradorfarmadon.inventario.kardexglobal.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.CategoriaKardex
import com.app.administradorfarmadon.inventario.kardexglobal.modelo.MovimientoKardexGlobal
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Resultado paginado de una lectura del Kardex global en Firestore (R34).
 */
data class PaginaKardexGlobal(
    val movimientos: List<MovimientoKardexGlobal>,
    val ultimoDocumento: DocumentSnapshot?,
    val hayMas: Boolean
)

/**
 * Repositorio de solo lectura para consultar el Kardex global de la sucursal
 * de forma paginada sin mantener escuchas permanentes (R8, R34).
 */
class KardexGlobalRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Lee una página de movimientos ordenados del más reciente al más antiguo.
     *
     * @param farmaciaId Identificador de la farmacia.
     * @param sucursalId Identificador de la sucursal.
     * @param desdeMs Marca mínima de tiempo en milisegundos, o null para sin límite.
     * @param cursor Documento anterior para paginar, o null para la primera página.
     * @param limite Tamaño de página.
     * @param productosPorId Mapa de productos de la sede para completar códigos/nombres.
     */
    suspend fun obtenerPagina(
        farmaciaId: String,
        sucursalId: String,
        desdeMs: Long?,
        cursor: DocumentSnapshot?,
        limite: Long = 80L,
        productosPorId: Map<String, PharmProduct> = emptyMap()
    ): PaginaKardexGlobal {
        var query: Query = FarmadonPaths.movimientos(db, farmaciaId, sucursalId)
            .orderBy("fechaMs", Query.Direction.DESCENDING)

        if (desdeMs != null && desdeMs > 0L) {
            query = query.whereGreaterThanOrEqualTo("fechaMs", desdeMs)
        }
        if (cursor != null) {
            query = query.startAfter(cursor)
        }

        val snap = query.limit(limite + 1L).get().await()
        val docs = snap.documents
        val hayMas = docs.size > limite.toInt()
        val paginaDocs = if (hayMas) docs.take(limite.toInt()) else docs
        val lista = paginaDocs.mapNotNull { doc ->
            mapearDocumento(doc, productosPorId)
        }

        return PaginaKardexGlobal(
            movimientos = lista,
            ultimoDocumento = paginaDocs.lastOrNull(),
            hayMas = hayMas
        )
    }

    private fun mapearDocumento(
        doc: DocumentSnapshot,
        productosPorId: Map<String, PharmProduct>
    ): MovimientoKardexGlobal? {
        val productoId = doc.getString("productoId").orEmpty()
        val prod = productosPorId[productoId]
        val tipo = doc.getString("tipo").orEmpty()

        val cantComercial = doc.getDouble("cantidadComercial")
        val cantidad = if (cantComercial != null && cantComercial != 0.0) {
            cantComercial
        } else {
            doc.getDouble("cantidad") ?: doc.getDouble("cantidadTotal") ?: 0.0
        }

        val empaque = doc.getString("empaqueComercial")?.takeIf { it.isNotBlank() }
            ?: doc.getString("empaque")
            ?: prod?.empaque
            ?: ""

        val fechaRaw = doc.get("fecha")
        val createdAtRaw = doc.get("createdAt")
        val ts = (fechaRaw as? Timestamp) ?: (createdAtRaw as? Timestamp)
        val fechaMs = doc.getLong("fechaMs")
            ?: ts?.toDate()?.time
            ?: (fechaRaw as? Number)?.toLong()
            ?: 0L

        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaTexto = if (fechaMs > 0L) sdf.format(Date(fechaMs)) else "Sin fecha"

        val nombreUsuario = doc.getString("usuarioNombre")?.takeIf { it.isNotBlank() }
            ?: doc.getString("usuarioEmail")?.substringBefore("@").orEmpty().ifBlank { "Sistema" }

        val productoNombre = doc.getString("productoNombre")?.takeIf { it.isNotBlank() }
            ?: prod?.name
            ?: "Producto"

        val codigoProducto = doc.getString("codigoProducto")?.takeIf { it.isNotBlank() }
            ?: prod?.code
            ?: ""

        val lote = doc.getString("loteNumero") ?: doc.getString("lote") ?: ""
        val vencimiento = doc.getString("vencimiento").orEmpty()
        val factura = doc.getString("facturaNumero").orEmpty()
        val referencia = doc.getString("referenciaNumero").orEmpty().ifBlank {
            if (!factura.equals("AJUSTE", ignoreCase = true) && !factura.equals("INVENTARIO", ignoreCase = true)) {
                factura
            } else {
                ""
            }
        }
        val motivo = doc.getString("motivo").orEmpty()
        val stockAnterior = (doc.get("stockAnterior") as? Number)?.toDouble()
        val stockResultante = (doc.get("stockResultante") as? Number)?.toDouble()
            ?: (doc.get("stockNuevo") as? Number)?.toDouble()
        val cantidadTotal = (doc.get("cantidadTotal") as? Number)?.toDouble()

        // El signo real del movimiento no vive en `cantidad` (que es la
        // cantidad comercial positiva): vive en `cantidadTotal`, o en la
        // diferencia de saldos de los registros anteriores al contrato.
        val esEgreso = when {
            cantidadTotal != null && kotlin.math.abs(cantidadTotal) > 0.0001 -> cantidadTotal < 0.0
            stockAnterior != null && stockResultante != null ->
                stockResultante < stockAnterior - 0.0001
            tipo.trim().uppercase(Locale.US).startsWith("SALIDA") -> true
            else -> cantidad < 0.0
        }

        val (categoria, etiqueta) = clasificarMovimiento(tipo)

        return MovimientoKardexGlobal(
            id = doc.id,
            productoId = productoId,
            productoNombre = productoNombre,
            codigoProducto = codigoProducto,
            tipo = tipo,
            categoria = categoria,
            etiquetaTipo = etiqueta,
            cantidad = cantidad,
            esEgreso = esEgreso,
            empaque = empaque,
            stockAnterior = stockAnterior,
            stockResultante = stockResultante,
            loteNumero = lote,
            vencimiento = vencimiento,
            referencia = referencia,
            motivo = motivo,
            usuarioNombre = nombreUsuario,
            fechaMs = fechaMs,
            fechaTexto = fechaTexto
        )
    }

    /**
     * Traduce el tipo técnico a la categoría y etiqueta visibles.
     *
     * Los ajustes se resuelven primero: "INVENTARIO" contiene la cadena
     * "VENTA" y un faltante de conteo no puede leerse como una venta.
     */
    private fun clasificarMovimiento(tipoRaw: String): Pair<CategoriaKardex, String> {
        val t = tipoRaw.trim().uppercase(Locale.US)
        return when {
            t.contains("TRASLADO") -> {
                val etiq = if (t.contains("ENTRADA") || t.contains("RECEP")) "Traslado (+)" else "Traslado (-)"
                CategoriaKardex.TRASLADOS to etiq
            }
            t == "ENTRADA_AJUSTE_CANJE" -> CategoriaKardex.ENTRADAS to "Canje / Reposición (+)"
            t == "ENTRADA_AJUSTE_SOBRANTE" -> CategoriaKardex.AJUSTES to "Ajuste (+) Sobrante"
            t == "ENTRADA_AJUSTE_INVENTARIO_INICIAL" -> CategoriaKardex.AJUSTES to "Inventario inicial (+)"
            t.contains("VENC") -> CategoriaKardex.AJUSTES to "Merma por vencimiento (-)"
            t.contains("MERMA") || t.contains("DAN") -> CategoriaKardex.AJUSTES to "Merma / Daño (-)"
            t.startsWith("SALIDA_AJUSTE_") -> {
                val etiq = when {
                    t.contains("ERROR_INVENTARIO") -> "Ajuste de Conteo (-)"
                    t.contains("ROTURA") -> "Salida por Rotura (-)"
                    t.contains("PERDIDA") -> "Ajuste (-) Pérdida"
                    else -> "Ajuste de inventario (-)"
                }
                CategoriaKardex.AJUSTES to etiq
            }
            t.contains("AJUSTE") -> CategoriaKardex.AJUSTES to "Ajuste de inventario"
            t == "VENTA" || t == "VENTA_POS" || t == "SALIDA_VENTA" || t == "SALIDA" ->
                CategoriaKardex.SALIDAS to "Venta"
            t == "ENTRADA" || t.startsWith("ENTRADA_COMPRA") || t == "REABASTECIMIENTO" ->
                CategoriaKardex.ENTRADAS to "Compra"
            t.contains("DEVOLUCION") -> {
                val etiq = if (t.startsWith("ENTRADA")) "Devolución (+)" else "Devolución (-)"
                val cat = if (t.startsWith("ENTRADA")) CategoriaKardex.ENTRADAS else CategoriaKardex.SALIDAS
                cat to etiq
            }
            t.contains("CREACION") -> CategoriaKardex.ENTRADAS to "Alta de producto"
            else -> CategoriaKardex.AJUSTES to tipoRaw.replace('_', ' ').lowercase(Locale.getDefault())
                .replaceFirstChar { it.uppercase() }
        }
    }
}
