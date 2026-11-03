package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionContrato
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.HuellaPresentacionesPrecios
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.CampoConfiguracion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

/**
 * Repositorio de Detalles de Producto en Cloud Firestore (Multi-Tenant).
 * Lee en tiempo real el producto, sus lotes activos y la bitácora de movimientos (Kardex),
 * todo aislado por sede: farmacias/{farmaciaId}/sucursales/{sucursalId}/...
 */

/**
 * Precios, etiquetas y configuración —” presentaciones, etiquetas y logística.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) —” responsabilidad única.
 */
class PreciosEtiquetasRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "PreciosEtiquetasRepository"

        /**
         * Textos únicos de los frenos de borrado (R25).
         *
         * El aviso temprano (fuera del candado) y la verdad final (dentro del
         * candado) usan el mismo texto: imposible que discrepen.
         */
        private const val MENSAJE_BLOQUEO_PEDIDOS =
            "No se puede eliminar: está en pedidos de compra pendientes. Cancela o completa esos pedidos primero."
        private const val MENSAJE_BLOQUEO_CARRITO =
            "No se puede eliminar: está en el carrito de reposición de alguien. Vacía el carrito primero."
        private const val MENSAJE_BLOQUEO_VENTA_SUSPENDIDA =
            "No se puede eliminar: el producto está retenido en una venta suspendida de caja. Descarta o cobra esa venta primero, o usa 'Pausar'."
        private const val MENSAJE_BLOQUEO_RECLAMOS =
            "No se puede eliminar: tiene reclamos a proveedor abiertos. Ciérralos primero."
        private const val MENSAJE_BLOQUEO_CANJES =
            "No se puede eliminar: tiene canjes abiertos. Ciérralos primero."
        private const val MENSAJE_BLOQUEO_VENTAS =
            "No se puede eliminar: tiene ventas registradas. Usa 'Pausar' para ocultar de caja sin borrar historial."
    }

    /**
     * Guarda la política comercial (presentaciones y precios) de un producto.
     *
     * Escribe únicamente lo que le pertenece —presentaciones, precio referencial y
     * avisos de reimpresión— y jamás toca stock, lotes, costos ni la unidad base del
     * perfil (ver nota dentro de la transacción).
     *
     * Con [operacionId] el guardado es idempotente (R9): si el internet parpadeó
     * después de que el cambio aterrizó, el reintento de la misma intención se
     * reconoce por su huella y responde éxito sin reescribir ni duplicar el
     * Kardex, en vez de acusar un falso choque contra la foto vieja del cliente.
     *
     * @param clienteId Farmacia dueña de la ficha.
     * @param productId Producto de inventario a actualizar.
     * @param presentaciones Política comercial completa que queda vigente.
     * @param usuarioEmail Quien guarda, para auditoría y Kardex.
     * @param presentacionesOriginales Línea base con la que se abrió la edición (R26).
     * @param operacionId Ticket único del intento; vacío = sin protección (legado).
     * @return Éxito, o la causa real (ficha ausente, precio pisado, dato inválido, red).
     */
    suspend fun guardarPresentacionesYPrecios(
        clienteId: String,
        productId: String,
        presentaciones: List<PresentacionProducto>,
        usuarioEmail: String,
        presentacionesOriginales: List<PresentacionProducto> = emptyList(),
        operacionId: String = ""
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(Exception("Datos del producto no válidos."))
        }

        // R3 (raíz de verdad): la misma regla de negocio que la UI debe aplicarse aquí.
        // Si alguna vía (otra pantalla, endpoint futuro, refactoring) llama al repo sin pasar
        // por la UI, el repositorio RECHAZA cualquier dato falso antes de tocar Firestore.
        // La venta a pérdida es advertencia en la UI (autorizable), pero aquí es bloqueante:
        // el repositorio no puede inferir la autorización del usuario, así que no graba pérdida.
        // FIX Hallazgo2: leer costo REAL del producto en Firestore (precioCompra / stock) en vez de 0.0.
        // Se lee fuera de tx para feedback rápido; dentro de tx se re-lee y re-valida como verdad final.
        val preSnap = try {
            FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva).collection("inventario").document(productId).get().await()
        } catch (_: Exception) { null }
        val costoBasePre = preSnap?.let {
            CostoRealLote.calcularCostoReferenciaProductoDeFicha(
                lotesRaw = it.get("lotes") as? Map<*, *>,
                precioCompra = it.getDouble("precioCompra") ?: (it.get("precioCompra") as? Number)?.toDouble() ?: 0.0
            )
        } ?: 0.0
        val stockBasePre = preSnap?.let {
            it.getDouble("stock") ?: it.getDouble("stockTotal") ?: 0.0
        } ?: 0.0
        val limiteContenidoRawPre = preSnap?.get("contenido")?.toString()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
        val limiteUnidadPre = (preSnap?.getString("contenidoUnidad") ?: preSnap?.getString("unidadBase"))?.trim().orEmpty()
        val limiteContenidoPre = if (limiteContenidoRawPre > 0.0) com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades.aUnidadBase(limiteContenidoRawPre, limiteUnidadPre) else 0.0
        val permiteFraccionarPre = preSnap?.getBoolean("permiteFraccionar") ?: true
        val validacionPre = PreciosYFraccionamientoValidator.validar(
            presentaciones = presentaciones,
            costoBaseUnitario = costoBasePre,
            limiteContenidoMaestro = limiteContenidoPre,
            permiteFraccionar = permiteFraccionarPre
        )
        if (!validacionPre.esValidoParaGuardar) {
            val primerError = validacionPre.erroresPorId.values.firstOrNull()?.firstOrNull()
            return Result.failure(IllegalArgumentException(primerError?.mensaje ?: "La política de precios tiene datos inválidos."))
        }
        // Si solo hay advertencias (venta a pérdida), se permite guardar pero se deja trazo en log — verdad, no mentira.

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

            // R9: ticket único con huella del contenido, mismo patrón que lotes y canjes.
            // La huella mira lo que la persona decidió (no los códigos que genera el
            // sistema), así el reintento de la MISMA intención trae la misma huella.
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val huellaIntencion = HuellaPresentacionesPrecios.calcular(productId, presentaciones)
            val journalData = if (opRef != null) {
                OperacionComprasContrato.asientoJournal(
                    tipoOperacion = "AJUSTE_PRECIOS_PRESENTACIONES",
                    operacionId = operacionId.trim(),
                    farmaciaId = clienteId,
                    sucursalId = sucursalId,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    huella = huellaIntencion,
                    fechaMs = HoraServidor.ahoraMs(),
                    datosAdicionales = mapOf(
                        "productoId" to productId,
                        "presentaciones" to presentaciones.size
                    )
                )
            } else null

            val presentacionesData = mutableListOf<Map<String, Any>>()
            val codigosBatch = mutableSetOf<String>()
            for (pres in presentaciones) {
                val precioRedondeado = MonedaHelper.redondearMoneda(pres.precioventa)
                // R3/cerebro 02: normalizar la unidad al cánon de CatalogoEmpaques antes de guardar,
                // igual que Crear/Editar. Así PerfilUnidades siempre reconoce la unidad y el
                // descuento de stock es exacto aunque la UI envíe "Litros" en vez de "L".
                val unidadNormalizada = CatalogoEmpaques.normalizarUnidad(pres.unidadMedida).ifBlank { pres.unidadMedida.trim() }
                var codigoBarrasLimpio = CodigoBarraHelper.limpiar(pres.codigoBarras)
                if (codigoBarrasLimpio.isBlank()) {
                    // La presentación nace con código interno único, jamás vacío y jamás repetido.
                    codigoBarrasLimpio = CodigoBarraHelper.generarCodigoPresentacionUnico(db, clienteId)
                    while (codigosBatch.contains(codigoBarrasLimpio)) {
                        codigoBarrasLimpio = CodigoBarraHelper.generarCodigoPresentacionUnico(db, clienteId)
                    }
                }
                if (!codigosBatch.add(codigoBarrasLimpio)) {
                    throw IllegalArgumentException("Dos presentaciones comparten el mismo código '$codigoBarrasLimpio'. Cada presentación debe tener su propio código.")
                }
                presentacionesData.add(
                    PresentacionContrato.mapaPresentacion(
                        presentacionId = pres.presentacionId.ifBlank { UUID.randomUUID().toString() },
                        nombre = pres.nombre.trim(),
                        empaque = pres.empaque.trim(),
                        cantidad = pres.cantidad.toDouble(),
                        unidadMedida = unidadNormalizada,
                        codigoBarras = codigoBarrasLimpio,
                        precioventa = precioRedondeado
                    )
                )
            }

            // El precio referencial del producto = precio de la presentación de mayor contenido
            // (la "caja completa", no la primera en la lista que puede variar según orden).
            // Si ninguna presentación tiene precio, queda 0.0 → aparece "Sin precio" en la lista.
            val presPrincipal = presentaciones.maxByOrNull { it.cantidad } ?: presentaciones.firstOrNull()
            val precioVentaPrincipal = presPrincipal?.let {
                MonedaHelper.redondearMoneda(it.precioventa)
            } ?: 0.0

            val monedaSimbolo = MonedaHelper.simboloMoneda()
            db.runTransaction { tx ->
                val snapshot = tx.get(productRef)
                if (!snapshot.exists()) throw Exception("El producto no existe.")

                // ══ HUELLA DE IDEMPOTENCIA (R9/R26) ══
                // Si esta MISMA intención ya aterrizó en el servidor y la respuesta se
                // perdió en un parpadeo de red, el reintento se reconoce aquí y
                // responde éxito sin reescribir ni duplicar el movimiento del Kardex.
                // Antes, el candado antí-pisada comparaba el servidor (ya con los
                // precios nuevos) contra la foto vieja del cliente y acusaba
                // falsamente a "otro usuario" de haber cambiado los precios.
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        if (opSnap.getString("huella").orEmpty() == huellaIntencion) {
                            return@runTransaction Unit
                        }
                        throw IllegalStateException(
                            "Existe una operación con el mismo ID '$operacionId' pero distinto contenido."
                        )
                    }
                }

                // Re-validación con costo REAL dentro del candado (verdad final, no 0.0)
                val costoTx = CostoRealLote.calcularCostoReferenciaProductoDeFicha(
                    lotesRaw = snapshot.get("lotes") as? Map<*, *>,
                    precioCompra = snapshot.getDouble("precioCompra") ?: (snapshot.get("precioCompra") as? Number)?.toDouble() ?: 0.0
                )
                val limiteRawTx = snapshot.get("contenido")?.toString()?.replace(',', '.')?.toDoubleOrNull() ?: 0.0
                val limiteUnidadTx = (snapshot.getString("contenidoUnidad") ?: snapshot.getString("unidadBase"))?.trim().orEmpty()
                val limiteTx = if (limiteRawTx > 0.0) com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades.aUnidadBase(limiteRawTx, limiteUnidadTx) else 0.0
                val permiteFraccionarTx = snapshot.getBoolean("permiteFraccionar") ?: true
                val validacionTx = PreciosYFraccionamientoValidator.validar(
                    presentaciones = presentaciones,
                    costoBaseUnitario = costoTx,
                    limiteContenidoMaestro = limiteTx,
                    permiteFraccionar = permiteFraccionarTx,
                    monedaSimbolo = monedaSimbolo
                )
                if (!validacionTx.esValidoParaGuardar) {
                    val primerErrorTx = validacionTx.erroresPorId.values.firstOrNull()?.firstOrNull()
                    throw IllegalArgumentException(primerErrorTx?.mensaje ?: "La política de precios tiene datos inválidos (costo real).")
                }

                @Suppress("UNCHECKED_CAST")
                val presentacionesPrevias = snapshot.get("presentaciones") as? List<Map<String, Any>> ?: emptyList()

                // Candado antí-pisada: si alguien cambió precios mientras editabas, avisa sin mentir
                if (presentacionesOriginales.isNotEmpty()) {
                    val snapshotPrevias = presentacionesPrevias
                    val originalesMap = presentacionesOriginales.associateBy { it.presentacionId }
                    for (snapPres in snapshotPrevias) {
                        val id = snapPres["presentacionId"] as? String ?: continue
                        val precioEnServidor = (snapPres["precioventa"] as? Number)?.toDouble() ?: 0.0
                        val precioOriginal = originalesMap[id]?.precioventa ?: continue
                        if (kotlin.math.abs(precioEnServidor - precioOriginal) > 0.01) {
                            val nombrePres = snapPres["nombre"] as? String ?: "presentación"
                            throw IllegalStateException("Este precio ya no es vigente. '$nombrePres' ahora está en $monedaSimbolo ${String.format(java.util.Locale.US, "%.2f", precioEnServidor)} (otro usuario lo cambió mientras editabas, tú partiste de $monedaSimbolo ${String.format(java.util.Locale.US, "%.2f", precioOriginal)}). Cierra este diálogo y vuelve a abrir la pestaña Precios para ver el valor fresco antes de guardar.")
                        }
                    }
                    if (snapshotPrevias.size != presentacionesOriginales.size) {
                        throw IllegalStateException("Alguien añadió o quitó presentaciones mientras editabas. Cierra y vuelve a abrir la pestaña Precios para ver la lista fresca.")
                    }
                } else if (presentacionesPrevias.isNotEmpty()) {
                    // Primera configuración: si otra terminal ya la guardó, no se pisa su
                    // trabajo a ciegas (R26). Antes la segunda terminal reemplazaba toda la
                    // política comercial sin avisar y el primer usuario perdía sus precios.
                    throw IllegalStateException("Alguien configuró los precios de este producto mientras editabas. Usa «Ver precio fresco» para partir de la lista real antes de guardar.")
                }

                val codigosNuevos = presentacionesData.mapNotNull { it["codigoBarras"] as? String }
                    .filter { it.isNotBlank() }.toSet()
                // Fase de lecturas completa antes de escribir: verificar que ningún código
                // de presentación pise a otro producto o a otra presentación, y que cada
                // código tenga la longitud apta para el lector de pistola.
                for (codigo in codigosNuevos) {
                    CodigoBarraHelper.problemaDeLongitud(codigo)?.let { throw IllegalArgumentException(it) }
                    CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codigo, productId)
                }

                // ══ REGLA DE IDENTIDAD FÍSICA (nunca daño colateral) ══
                // Un código ya impreso en una etiqueta física JAMÁS muere mientras el
                // producto viva: su índice no se libera (nadie más podrá reclamarlo) y
                // queda como alias vivo en `codigosAnteriores` de su presentación.
                // Escanear la etiqueta vieja cobra ESA presentación a precio actual.
                val previosPorId = presentacionesPrevias.mapNotNull { prev ->
                    val pid = prev["presentacionId"] as? String ?: return@mapNotNull null
                    val cod = CodigoBarraHelper.limpiar((prev["codigoBarras"] as? String) ?: "")
                    val anteriores = (prev["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    pid to (cod to anteriores)
                }.toMap()
                val idsNuevos = presentacionesData.mapNotNull { it["presentacionId"] as? String }.toSet()

                val codigosEditadosVivos = mutableSetOf<String>()  // cambió de código pero la presentación sigue
                val presentacionesDataFinales = presentacionesData.map { data ->
                    val pid = (data["presentacionId"] as? String) ?: ""
                    val previo = previosPorId[pid]
                    val codNuevo = CodigoBarraHelper.limpiar((data["codigoBarras"] as? String) ?: "")
                    if (previo != null && previo.first.isNotBlank() && previo.first != codNuevo) {
                        codigosEditadosVivos.add(previo.first)
                        val anterioresFinales = (previo.second + previo.first)
                            .map { CodigoBarraHelper.limpiar(it) }
                            .filter { it.isNotBlank() && it != codNuevo }
                            .distinct()
                        data + ("codigosAnteriores" to anterioresFinales)
                    } else {
                        data
                    }
                }
                // Códigos de presentaciones ELIMINADAS: tampoco mueren — escanear su
                // etiqueta vieja debe encontrar al producto (nunca a otro producto).
                val codigosDeEliminadas = previosPorId
                    .filterKeys { it !in idsNuevos }
                    .map { it.value.first }
                    .filter { it.isNotBlank() }
                val secundariosFinales = (
                    (snapshot.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    ).toMutableList().apply {
                        (codigosEditadosVivos + codigosDeEliminadas).forEach { cod ->
                            val limpio = CodigoBarraHelper.limpiar(cod)
                            if (limpio.isNotBlank() && !contains(limpio)) add(limpio)
                        }
                    }

                val cambiosDetectados = mutableListOf<Map<String, Any>>()
                val descripcionesCambios = mutableListOf<String>()
                val detalleCambiosPreciosKardex = mutableListOf<String>()
                val cambiosEstructuradosKardex = mutableListOf<Map<String, Any>>()

                for (nuevaPres in presentaciones) {
                    val nom = nuevaPres.nombre.trim().ifBlank { nuevaPres.empaque.trim().ifBlank { "Presentación" } }
                    val precioNuevo = MonedaHelper.redondearMoneda(nuevaPres.precioventa)
                    val presPrevia = presentacionesPrevias.firstOrNull { (it["presentacionId"] as? String) == nuevaPres.presentacionId }
                    val precioAnterior = (presPrevia?.get("precioventa") as? Number)?.toDouble()?.let { MonedaHelper.redondearMoneda(it) } ?: 0.0
                    val codPrevio = previosPorId[nuevaPres.presentacionId]?.first ?: ""
                    val codNuevoPres = CodigoBarraHelper.limpiar(nuevaPres.codigoBarras)
                    val huboCambioPrecio = Math.abs(precioNuevo - precioAnterior) > 0.009
                    val huboCambioCodigo = codPrevio.isNotBlank() && codPrevio != codNuevoPres

                    if (presPrevia == null) {
                        val detalle = if (precioNuevo > 0.0) "$nom (Nueva: $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)})" else "$nom (Nueva)"
                        descripcionesCambios.add(detalle)
                        detalleCambiosPreciosKardex.add(detalle)
                        cambiosDetectados.add(
                            mapOf(
                                "presentacionId" to nuevaPres.presentacionId,
                                "nombre" to nom,
                                "precio" to precioNuevo,
                                "cantidad" to nuevaPres.cantidad
                            )
                        )
                        cambiosEstructuradosKardex.add(
                            mapOf(
                                "presentacionId" to nuevaPres.presentacionId,
                                "nombre" to nom,
                                "tipo" to "NUEVA",
                                "precioAnterior" to 0.0,
                                "precioNuevo" to precioNuevo
                            )
                        )
                    } else if (huboCambioPrecio || huboCambioCodigo) {
                        val motivoCambio = buildString {
                            if (huboCambioPrecio) {
                                if (precioAnterior > 0.0 && precioNuevo > 0.0) {
                                    append("$monedaSimbolo ${String.format(Locale.US, "%.2f", precioAnterior)} → $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}")
                                } else if (precioNuevo > 0.0) {
                                    append("$monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}")
                                } else {
                                    append("Sin precio")
                                }
                            }
                            if (huboCambioCodigo) {
                                if (huboCambioPrecio) append(" · ")
                                append("código nuevo")
                            }
                        }
                        descripcionesCambios.add("$nom ($motivoCambio)")
                        if (huboCambioPrecio) {
                            val txtKardex = if (precioAnterior > 0.0 && precioNuevo > 0.0) {
                                "$nom: $monedaSimbolo ${String.format(Locale.US, "%.2f", precioAnterior)} → $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}"
                            } else if (precioNuevo > 0.0) {
                                "$nom: Fijado en $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}"
                            } else {
                                "$nom: Precio retirado"
                            }
                            detalleCambiosPreciosKardex.add(txtKardex)
                            cambiosEstructuradosKardex.add(
                                mapOf(
                                    "presentacionId" to nuevaPres.presentacionId,
                                    "nombre" to nom,
                                    "tipo" to "MODIFICADO",
                                    "precioAnterior" to precioAnterior,
                                    "precioNuevo" to precioNuevo
                                )
                            )
                        }
                        cambiosDetectados.add(
                            mapOf(
                                "presentacionId" to nuevaPres.presentacionId,
                                "nombre" to nom,
                                "precio" to precioNuevo,
                                "cantidad" to nuevaPres.cantidad
                            )
                        )
                    }
                }

                // Presentaciones eliminadas
                for (prev in presentacionesPrevias) {
                    val pid = prev["presentacionId"] as? String ?: continue
                    if (presentaciones.none { it.presentacionId == pid }) {
                        val nomElim = (prev["nombre"] as? String)?.ifBlank { prev["empaque"] as? String } ?: "Presentación"
                        val pElim = (prev["precioventa"] as? Number)?.toDouble() ?: 0.0
                        val detalle = "$nomElim: Eliminada (era $monedaSimbolo ${String.format(Locale.US, "%.2f", pElim)})"
                        detalleCambiosPreciosKardex.add(detalle)
                        cambiosEstructuradosKardex.add(
                            mapOf(
                                "presentacionId" to pid,
                                "nombre" to nomElim,
                                "tipo" to "ELIMINADA",
                                "precioAnterior" to pElim,
                                "precioNuevo" to 0.0
                            )
                        )
                    }
                }

                val updateMap = mutableMapOf<String, Any>(
                    "presentaciones" to presentacionesDataFinales,
                    "precioVenta" to precioVentaPrincipal,
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "actualizadoEn" to FieldValue.serverTimestamp(),
                    "actualizadoPor" to usuarioEmail
                )
                // La unidad base NUNCA se reescribe al guardar precios: es la unidad
                // mínima del perfil (ml/g) la que da significado al stock, al stock
                // mínimo y a los saldos del Kardex. Si aquí se copiara la unidad
                // comercial ("L"), un envase de 1.500 ml pasaría a leerse "1.500 L"
                // (mil veces más) en toda la app. Solo se repara una ficha vieja
                // que nació sin ella.
                val unidadBaseDoc = snapshot.getString("unidadBase")?.trim().orEmpty()
                if (unidadBaseDoc.isBlank()) {
                    val unidadComercialDoc = snapshot.getString("contenidoUnidad")?.trim().orEmpty()
                    val empaqueDoc = snapshot.getString("empaque")?.trim().orEmpty()
                    val reparada = com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
                        .unidadBaseDe(unidadComercialDoc, empaqueDoc).trim()
                    if (reparada.isNotBlank()) updateMap["unidadBase"] = reparada
                }
                // Alias vivos del producto (códigos viejos de etiquetas físicas) — siempre conservados
                updateMap["codigosSecundarios"] = secundariosFinales

                // El precio referencial (`precioVenta`) es el de la presentación de
                // mayor contenido, así que esa misma presentación debe ser la
                // principal: si no, la ficha muestra un precio y el documento
                // guarda otro. Ambas cifras nacen del mismo lugar (R25).
                val nuevoPrincipalId = presPrincipal?.presentacionId?.ifBlank { null }
                    ?: (presentacionesDataFinales.firstOrNull()?.get("presentacionId") as? String).orEmpty()
                if (nuevoPrincipalId.isNotBlank()) {
                    updateMap["presentacionPrincipalId"] = nuevoPrincipalId
                }

                val yaSeImprimieronEtiquetasAntes = snapshot.get("etiquetaUltimaImpresionEn") != null ||
                        snapshot.getBoolean("etiquetasImpresasPreviamente") == true

                if (cambiosDetectados.isNotEmpty() && yaSeImprimieronEtiquetasAntes) {
                    updateMap["etiquetaPendienteReimpresion"] = true
                    updateMap["etiquetaPendienteDetalle"] = descripcionesCambios.joinToString(" · ")
                    updateMap["etiquetasPendientesLista"] = cambiosDetectados
                    updateMap["etiquetaPendientePresentacionId"] = cambiosDetectados.first()["presentacionId"] as String
                    updateMap["etiquetaPendientePrecio"] = cambiosDetectados.first()["precio"] as Double
                } else {
                    // Poda R3: una reimpresión pendiente que apunta a una presentación que
                    // YA NO existe jamás debe pedir papel (cero tareas ficticias).
                    @Suppress("UNCHECKED_CAST")
                    val pendientesPrevias = (snapshot.get("etiquetasPendientesLista") as? List<Map<String, Any>>) ?: emptyList()
                    val pendientesVivas = pendientesPrevias.filter { (it["presentacionId"] as? String)?.let { id -> idsNuevos.contains(id) } == true }
                    val pendienteIdSimple = snapshot.getString("etiquetaPendientePresentacionId") ?: ""
                    val pendienteSimpleVivo = pendienteIdSimple.isBlank() || idsNuevos.contains(pendienteIdSimple)
                    if (pendientesVivas.size != pendientesPrevias.size || !pendienteSimpleVivo) {
                        updateMap["etiquetasPendientesLista"] = pendientesVivas
                        if (!pendienteSimpleVivo) {
                            updateMap["etiquetaPendientePresentacionId"] = ""
                            updateMap["etiquetaPendientePrecio"] = 0.0
                            updateMap["etiquetaPendienteDetalle"] = ""
                        }
                        val sigueHabiendoPendientes = pendientesVivas.isNotEmpty() ||
                            (pendienteSimpleVivo && pendienteIdSimple.isNotBlank() && snapshot.getBoolean("etiquetaPendienteReimpresion") == true)
                        updateMap["etiquetaPendienteReimpresion"] = sigueHabiendoPendientes
                    }
                }

                tx.update(productRef, updateMap)

                // El ticket se sella en la MISMA operación atómica que los precios: o
                // quedan los dos, o no queda ninguno (nunca un "ya aplicado" sin precios).
                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }

                // Índices atómicos: aquí NADA se borra jamás (regla de identidad física).
                // Un índice solo muere cuando el PRODUCTO entero muere sin etiquetas impresas
                // (eliminarProductoDefinitivo). Se crean los índices de los códigos nuevos.
                val nombreProducto = snapshot.getString("nombre") ?: ""
                codigosNuevos.forEach { codigo ->
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codigo, productId, nombreProducto)
                }

                val precioVentaAnterior = (snapshot.get("precioVenta") as? Number)?.toDouble() ?: 0.0
                val empaqueProducto = (snapshot.getString("empaque") ?: snapshot.getString("unidadVisualInventario") ?: "").trim()
                val ahoraMs = HoraServidor.ahoraMs()
                val resumenCambiosTexto = if (detalleCambiosPreciosKardex.isNotEmpty()) {
                    detalleCambiosPreciosKardex.joinToString("  ·  ")
                } else {
                    "Política comercial confirmada (${presentacionesData.size} presentaciones)"
                }

                val movData = mapOf(
                    "id" to movimientoRef.id,
                    "tipo" to "AJUSTE_PRECIOS_PRESENTACIONES",
                    "productoId" to productId,
                    "productoNombre" to nombreProducto,
                    "empaque" to empaqueProducto,
                    "empaqueComercial" to empaqueProducto,
                    "cantidad" to 0.0,
                    "cantidadTotal" to 0.0,
                    "cantidadComercial" to 0.0,
                    "precioVenta" to precioVentaPrincipal,
                    "precioAnterior" to precioVentaAnterior,
                    "costoTotal" to costoTx,
                    "referenciaNumero" to if (detalleCambiosPreciosKardex.isNotEmpty()) detalleCambiosPreciosKardex.first() else "Ajuste de Precios",
                    "motivo" to resumenCambiosTexto,
                    "notas" to "Ajuste de precios: $resumenCambiosTexto",
                    "cambiosPrecios" to cambiosEstructuradosKardex,
                    "usuarioEmail" to usuarioEmail,
                    "usuarioNombre" to usuarioEmail.substringBefore("@"),
                    "fecha" to FieldValue.serverTimestamp(),
                    "fechaMs" to ahoraMs
                )
                tx.set(movimientoRef, movData)
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error al guardar presentaciones: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Marca como impresas solo las etiquetas que esta terminal imprimió.
     *
     * Lee la ficha fresca DENTRO del candado y quita de la lista de pendientes
     * únicamente los avisos de [presentacionIdsImpresas] (dueña pura
     * [pendientesEtiquetaTrasImpresion]): un aviso que otra terminal creó en el
     * medio —otra presentación— sobrevive intacto. Antes se pisaba toda la
     * lista a ciegas fuera del candado y esos avisos ajenos se borraban.
     * Con la lista vacía (impresión manual sin avisos a la vista) solo se
     * registra la impresión: los avisos no se tocan.
     *
     * @param clienteId Farmacia dueña de la ficha.
     * @param productId Producto de las etiquetas.
     * @param usuarioEmail Quien imprimió, para auditoría.
     * @param presentacionIdsImpresas Avisos que esta terminal vio impresos.
     * @return Éxito, o la causa real (ficha ausente, farmacia ajena, red).
     */
    suspend fun marcarEtiquetaImpresa(
        clienteId: String,
        productId: String,
        usuarioEmail: String,
        presentacionIdsImpresas: List<String> = emptyList()
    ): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de farmacia o producto no válido."))
        }
        if (clienteId != SessionManager.clienteIdGarantizado) {
            return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
        }

        return try {
            val productRef = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(productId)
            val monedaSimbolo = MonedaHelper.simboloMoneda()

            db.runTransaction { tx ->
                val snapshot = tx.get(productRef)
                if (!snapshot.exists()) throw IllegalStateException("El producto ya no existe.")
                @Suppress("UNCHECKED_CAST")
                val pendientesFrescas = snapshot.get("etiquetasPendientesLista") as? List<Map<String, Any?>>
                val restantes = pendientesEtiquetaTrasImpresion(
                    pendientesLista = pendientesFrescas,
                    simplePresentacionId = snapshot.getString("etiquetaPendientePresentacionId"),
                    simplePrecio = (snapshot.get("etiquetaPendientePrecio") as? Number)?.toDouble() ?: 0.0,
                    simpleDetalle = snapshot.getString("etiquetaPendienteDetalle"),
                    impresasIds = presentacionIdsImpresas,
                    monedaSimbolo = monedaSimbolo
                )
                val updateMap = mutableMapOf<String, Any>(
                    "etiquetasImpresasPreviamente" to true,
                    "etiquetaUltimaImpresionEn" to FieldValue.serverTimestamp(),
                    "etiquetaUltimaImpresionPor" to usuarioEmail
                )
                if (restantes != null) {
                    updateMap["etiquetasPendientesLista"] = restantes.lista
                    updateMap["etiquetaPendienteReimpresion"] = restantes.hayPendientes
                    updateMap["etiquetaPendienteDetalle"] = restantes.detalle
                    updateMap["etiquetaPendientePresentacionId"] = restantes.presentacionId
                    updateMap["etiquetaPendientePrecio"] = restantes.precio
                }
                tx.update(productRef, updateMap)
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error marcando etiqueta como impresa: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Observa en tiempo real (addSnapshotListener) el catálogo de ubicaciones de la farmacia.
     * Cualquier nueva ubicación creada en cualquier dispositivo se propaga en vivo a todos.
     */

    /**
     * Guarda uno o varios ajustes de configuración sin pisar a los demás.
     *
     * La persona que guarda dice qué campos tocó ([campos]); la transacción
     * escribe solo esos y deja intacto todo lo demás que esté en el servidor.
     * Así, si un compañero cambió la ubicación hace diez segundos, este guardado
     * de stock mínimo no la borra con el valor viejo de la pantalla (R9/R26).
     *
     * @param campos Ajustes que la persona editó y aún no quedaron guardados.
     * @param ubicacion Ubicación principal (solo se escribe si UBICACION está en [campos]).
     * @param stockMinimo Mínimo de stock (solo si STOCK_MINIMO).
     * @param activo Habilitado para venta (solo si ACTIVO).
     * @param diasAlertaVencimiento Días de aviso (solo si VENCIMIENTO).
     * @param nuevoCodigo Código nuevo (solo si viene con valor).
     * @param ubicacionSecundaria Segunda ubicación (solo si UBICACION_SECUNDARIA).
     * @param fefoAutomatico Salida FEFO (solo si FEFO).
     */
    suspend fun guardarConfiguracionYLogistica(
        clienteId: String,
        productId: String,
        campos: Set<CampoConfiguracion>,
        ubicacion: String,
        stockMinimo: Double,
        activo: Boolean,
        diasAlertaVencimiento: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO,
        usuarioEmail: String,
        usuarioRol: String,
        nuevoCodigo: String? = null,
        ubicacionSecundaria: String = "",
        fefoAutomatico: Boolean = true
    ): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de farmacia o producto no válido."))
        }
        // R19/R28: si la pantalla declara que se tocó el código, el código tiene que
        // venir. Antes, un reintento sin código devolvía éxito sin escribir nada: la
        // persona veía "guardado" y el producto seguía sin código (fallo mudo).
        if (CampoConfiguracion.CODIGO in campos && nuevoCodigo == null) {
            return Result.failure(
                IllegalStateException(
                    "No llegó el código que se quería guardar. Vuelve a escribirlo en la pestaña Código de barras."
                )
            )
        }

        val ubicacionLimpia = ubicacion.trim()
        val stockMinimoLimpio = stockMinimo.coerceAtLeast(0.0)
        val diasAlertaLimpio = diasAlertaVencimiento.coerceIn(AlertaVencimiento.DIAS_AVISO_MINIMO, AlertaVencimiento.DIAS_AVISO_MAXIMO)

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val catalogoUbicacionesRef = tiendaRef.collection("catalogos").document("ubicaciones")
            val codigoLimpioTx = nuevoCodigo?.let { CodigoBarraHelper.limpiar(it) } ?: ""

            // Validación rápida fuera de transacción (UX) —” el blindaje real está DENTRO del candado atómico
            if (codigoLimpioTx.isNotBlank()) {
                CodigoBarraHelper.problemaDeLongitud(codigoLimpioTx)?.let { throw IllegalArgumentException(it) }
                val dupOutside = CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoLimpioTx, productId)
                if (dupOutside != null) {
                    throw IllegalStateException("El código '$codigoLimpioTx' ya pertenece al producto '${dupOutside.second}'.")
                }
            }

            db.runTransaction { tx ->
                val snapshot = tx.get(productRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("El producto fue eliminado o ya no existe.")
                }
                // ACTUALIZACIÓN PARCIAL (R9/R26): se escriben SOLO los ajustes que
                // esta persona tocó y que todavía no quedaron guardados. Los demás
                // campos se conservan como están en el servidor, aunque la pantalla
                // tenga una copia vieja de ellos.
                var ubicacionSecundariaLimpia = ubicacionSecundaria.trim()
                if (ubicacionSecundariaLimpia.equals(ubicacionLimpia, ignoreCase = true)) ubicacionSecundariaLimpia = ""
                val updateMap = mutableMapOf<String, Any>(
                    "actualizadoEn" to FieldValue.serverTimestamp(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "actualizadoPor" to usuarioEmail
                )

                // Ubicaciones: se resuelven juntas para que el orden no importe y la
                // secundaria nunca quede igual a la principal (regla de la casa).
                if (CampoConfiguracion.UBICACION in campos) {
                    updateMap["ubicacion"] = ubicacionLimpia
                }
                if (CampoConfiguracion.UBICACION_SECUNDARIA in campos) {
                    updateMap["ubicacionSecundaria"] = ubicacionSecundariaLimpia
                }
                if ("ubicacion" in updateMap || "ubicacionSecundaria" in updateMap) {
                    val principalVigente = (updateMap["ubicacion"] as? String)
                        ?: (snapshot.getString("ubicacion") ?: "").trim()
                    val secundariaVigente = if ("ubicacionSecundaria" in updateMap) {
                        (updateMap["ubicacionSecundaria"] as? String).orEmpty()
                    } else {
                        (snapshot.getString("ubicacionSecundaria") ?: "").trim()
                    }
                    if (secundariaVigente.isNotBlank() &&
                        secundariaVigente.equals(principalVigente, ignoreCase = true)
                    ) {
                        updateMap["ubicacionSecundaria"] = ""
                    }
                }

                if (CampoConfiguracion.STOCK_MINIMO in campos) {
                    updateMap["stockMinimo"] = stockMinimoLimpio
                    updateMap["stockMinimoBase"] = stockMinimoLimpio
                }

                if (CampoConfiguracion.VENCIMIENTO in campos) {
                    updateMap["diasAlertaVencimiento"] = diasAlertaLimpio
                }

                if (CampoConfiguracion.FEFO in campos) {
                    updateMap["fefoAutomatico"] = fefoAutomatico
                    // Candado de coherencia FEFO:
                    // - Al apagar, se conserva como principal el lote que FEFO venía consumiendo (el que vence antes con stock).
                    // - Al encender, se limpia la prioridad manual para que la venta siga FEFO sin excepciones.
                    val fefoPrevio = snapshot.getBoolean("fefoAutomatico") ?: true
                    if (fefoPrevio && !fefoAutomatico) {
                        val loteFefo = loteFefoPrincipalId(snapshot.get("lotes"))
                        if (loteFefo != null) {
                            // Trío entero desde el Padre: el rol ya no queda con valor viejo.
                            StockLotesContrato.fijarLotePrincipal(updateMap, loteFefo, usuarioEmail, usuarioRol)
                        }
                    }
                    if (fefoAutomatico) {
                        StockLotesContrato.limpiarLotePrincipal(updateMap)
                    }
                }

                if (CampoConfiguracion.ACTIVO in campos) {
                    updateMap["activo"] = activo
                    updateMap["estado"] = if (activo) "ACTIVO" else "PAUSADO"
                }

                // El código se resuelve abajo con su propio bloque (índice,
                // presentación base y aviso de reimpresión).

                if (nuevoCodigo != null) {
                    val codLimpio = CodigoBarraHelper.limpiar(nuevoCodigo)
                    val codPrevio = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot))
                    val codigoCambio = codLimpio != codPrevio
                    // BLINDAJE ATÓMICO: verifica que el nuevo código no tenga dueño dentro del candado
                    if (codLimpio.isNotBlank() && codigoCambio) {
                        CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codLimpio, productId)
                    }
                    if (codigoCambio) {
                        // El código viejo queda como alias vivo SOLO si existía: las
                        // etiquetas físicas ya impresas siguen cobrando ESTA misma
                        // presentación (jamás "no existe", jamás otra).
                        if (codPrevio.isNotBlank()) {
                            updateMap["codigosSecundarios"] = FieldValue.arrayUnion(codPrevio)
                        }

                        // La presentación base (la etiqueta de estante) queda SIEMPRE con el
                        // código vigente, aunque antes no tuviera ninguno: si la ficha nació
                        // sin código y ahora se le asigna o genera uno, el documento raíz y
                        // su presentación base no pueden quedar diciendo cosas distintas.
                        val principalIdCfg = (snapshot.get("presentacionPrincipalId") as? String)?.takeIf { it.isNotBlank() } ?: productId
                        val presCfg = (snapshot.get("presentaciones") as? List<*>)?.mapNotNull { (it as? Map<*, *>)?.toMutableMap() } ?: mutableListOf()
                        if (presCfg.isNotEmpty()) {
                            var sincronizadaBase = false
                            presCfg.forEach { m ->
                                val esBase = ((m["presentacionId"] as? String) ?: principalIdCfg) == principalIdCfg
                                if (esBase) {
                                    if (codPrevio.isNotBlank()) {
                                        val anteriores = (m["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                        m["codigosAnteriores"] = (anteriores + codPrevio)
                                            .map { CodigoBarraHelper.limpiar(it) }
                                            .filter { it.isNotBlank() && it != codLimpio }
                                            .distinct()
                                    }
                                    m["codigoBarras"] = codLimpio
                                    sincronizadaBase = true
                                }
                            }
                            if (sincronizadaBase) updateMap["presentaciones"] = presCfg
                        }

                        // Reimpresión: solo tiene sentido cuando ya había etiqueta impresa
                        // con un código que la persona reconoce.
                        val yaSeImprimieronEtiquetasAntes = snapshot.get("etiquetaUltimaImpresionEn") != null ||
                                snapshot.getBoolean("etiquetasImpresasPreviamente") == true

                        if (codPrevio.isNotBlank() && yaSeImprimieronEtiquetasAntes) {
                            updateMap["etiquetaPendienteReimpresion"] = true
                            updateMap["etiquetaPendienteDetalle"] = "Código actualizado a $codLimpio"
                        }
                    }
                    updateMap["codigo"] = codLimpio
                    updateMap["codigoBarras"] = codLimpio
                    updateMap["tieneCodigoBarra"] = codLimpio.isNotBlank()
                }

                tx.update(productRef, updateMap)

                // Mantener índice atómico sincronizado (dentro del mismo candado).
                // Regla de identidad física: el índice del código VIEJO NUNCA se borra
                // mientras el producto viva — sigue apuntando a este producto, así la
                // etiqueta física vieja siempre encuentra a su dueño y ningún otro
                // producto podrá reclamar ese código jamás.
                if (nuevoCodigo != null) {
                    val codLimpio = CodigoBarraHelper.limpiar(nuevoCodigo)
                    val codPrevio = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot))
                    // Se indexa todo código nuevo con dueño (incluido el que estrena una
                    // ficha que nació sin código): sin índice, el lector de mostrador no
                    // lo encuentra aunque la ficha lo muestre.
                    if (codLimpio.isNotBlank() && codLimpio != codPrevio) {
                        val nombreParaIndice = snapshot.getString("nombre") ?: updateMap["nombre"] as? String ?: ""
                        CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codLimpio, productId, nombreParaIndice)
                    }
                }

                // 2. Si la ubicación no está vacía, persistirla en el catálogo general de la farmacia
                if (ubicacionLimpia.isNotBlank()) {
                    tx.set(
                        catalogoUbicacionesRef,
                        mapOf("lista" to FieldValue.arrayUnion(ubicacionLimpia)),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
                if (ubicacionSecundariaLimpia.isNotBlank()) {
                    tx.set(
                        catalogoUbicacionesRef,
                        mapOf("lista" to FieldValue.arrayUnion(ubicacionSecundariaLimpia)),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }

                // 3. Auditoría de lo que REALMENTE se escribió: nunca se anota un
                // valor que este guardado no aplicó (historial íntegro, F4).
                val clavesAuditables = setOf(
                    "ubicacion", "ubicacionSecundaria", "stockMinimo", "stockMinimoBase",
                    "diasAlertaVencimiento", "fefoAutomatico", "activo", "estado",
                    "codigo", "codigoBarras", "tieneCodigoBarra"
                )
                val auditoria = hashMapOf<String, Any>(
                    "evento" to "CONFIGURACION_LOGISTICA",
                    "productoId" to productId,
                    "camposEditados" to campos.joinToString(",") { it.name },
                    "usuarioEmail" to usuarioEmail,
                    "fecha" to FieldValue.serverTimestamp()
                )
                updateMap.forEach { (clave, valor) ->
                    if (clave in clavesAuditables) auditoria[clave] = valor
                }
                val auditRef = RutasAuditoriaInventario.auditoriaPlana(tiendaRef).document()
                tx.set(auditRef, auditoria)
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando configuración logística: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lote que FEFO consumiría primero: el de vencimiento más cercano con stock disponible.
     * Devuelve su loteId (o número como respaldo) para conservarlo como principal al apagar FEFO.
     */
    private fun loteFefoPrincipalId(lotesRaw: Any?): String? {
        val lotes = lotesRaw as? Map<*, *> ?: return null
        var mejor: Pair<String, Int>? = null
        lotes.values.forEach { v ->
            if (v is Map<*, *>) {
                val cantidad = (v["cantidad"] as? Number)?.toDouble() ?: 0.0
                if (cantidad > 0.0) {
                    val vencimiento = v["vencimiento"] as? String ?: ""
                    val dias = FechaVencimientoHelper.diasHastaVencer(vencimiento)
                    if (dias != null) {
                        val id = (v["loteId"] as? String)?.takeIf { it.isNotBlank() }
                            ?: (v["numero"] as? String)?.takeIf { it.isNotBlank() }
                            ?: ""
                        if (id.isNotBlank() && (mejor == null || dias < mejor.second)) {
                            mejor = id to dias
                        }
                    }
                }
            }
        }
        return mejor?.first
    }

    /**
     * Resultado de revisar si una ficha puede borrarse.
     *
     * @param motivoBloqueo Razón en palabras de farmacia, o null si puede borrarse.
     * @param totalLotes Existencia total en lotes (disponible + bloqueada).
     * @param stockTotal Stock total de la ficha.
     * @param lotesCantidad Cantidad de lotes en la ficha.
     */
    private data class RevisionFichaBorrado(
        val motivoBloqueo: String?,
        val totalLotes: Double,
        val stockTotal: Double,
        val lotesCantidad: Int
    )

    /**
     * Revisa si la ficha puede borrarse (sin etiquetas impresas y sin stock).
     *
     * Dueña única de la regla: la usa el aviso temprano (antes de archivar
     * nada) y el candado final (verdad dentro de la transacción). Mismo texto
     * y mismos topes en ambos lados, imposible que discrepen.
     *
     * @param snap Ficha del producto tal como está guardada.
     * @return Revisión con el motivo de bloqueo, o null si puede borrarse.
     */
    private fun revisarFichaParaBorrado(snap: DocumentSnapshot): RevisionFichaBorrado {
        // Regla de identidad física: si este producto alguna vez imprimió etiquetas,
        // esos papeles viven en el estante. Eliminarlo los dejaría mudos para siempre
        // (y liberaría sus códigos para que otro producto los herede — daño colateral
        // terminal). La salida honesta es PAUSAR: desaparece de caja y conserva todo.
        val tuvoEtiquetasImpresas = snap.get("etiquetaUltimaImpresionEn") != null ||
            snap.getBoolean("etiquetasImpresasPreviamente") == true
        if (tuvoEtiquetasImpresas) {
            return RevisionFichaBorrado(
                motivoBloqueo = "No se puede eliminar: este producto ya tiene etiquetas físicas impresas en la tienda. " +
                    "Si desaparece, esas etiquetas quedarían mudas para siempre. Usa 'Pausar': no se vende ni se rompe nada.",
                totalLotes = 0.0,
                stockTotal = 0.0,
                lotesCantidad = 0
            )
        }

        // Verdad única: stock debe ser 0 total (disponible + bloqueado)
        val lotesMap = (snap.get("lotes") as? Map<*, *>) ?: emptyMap<Any?, Any?>()
        val totalLotes = lotesMap.values.sumOf { v ->
            val m = v as? Map<*, *>
            ((m?.get("cantidad") as? Number)?.toDouble() ?: 0.0) +
            ((m?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0)
        }
        val stockDisp = snap.getDouble("stock") ?: 0.0
        val stockTotal = snap.getDouble("stockTotal") ?: stockDisp
        val motivoStock = if (stockDisp > 0.01 || stockTotal > 0.01 || totalLotes > 0.01) {
            val empaqueUnidad = (snap.getString("empaque") ?: snap.getString("unidadBase") ?: "unidades").ifBlank { "unidades" }
            val cantFmt = if (totalLotes % 1.0 == 0.0) totalLotes.toLong().toString() else String.format(Locale.US, "%.2f", totalLotes)
            "No se puede eliminar: aún tiene $cantFmt $empaqueUnidad en ${lotesMap.size} lote(s). Anula primero cada lote."
        } else null
        return RevisionFichaBorrado(
            motivoBloqueo = motivoStock,
            totalLotes = totalLotes,
            stockTotal = stockTotal,
            lotesCantidad = lotesMap.size
        )
    }

    /**
     * Emite un paso del avance del borrado ("Revisando N de M").
     *
     * El nombre del paso sale de [PASOS_BORRADO_PRODUCTO] salvo que se pase un
     * detalle propio (el traslado del historial informa cuántos movimientos lleva).
     * Si nadie escucha ([onProgreso] es null), no hace nada.
     *
     * @param onProgreso Quien muestra el avance, o null si no se muestra.
     * @param paso Número de paso, del 1 al [TOTAL_PASOS_BORRADO_PRODUCTO].
     * @param detalle Texto del paso en palabras de farmacia.
     */
    private fun emitirProgresoBorrado(
        onProgreso: ((ProgresoBorrado) -> Unit)?,
        paso: Int,
        detalle: String = PASOS_BORRADO_PRODUCTO[paso - 1]
    ) {
        onProgreso?.invoke(ProgresoBorrado(paso = paso, detalle = detalle))
    }

    /**
     * Ruta de la ficha de auditoría del borrado (una sola dueña, R25).
     *
     * El borrado y la reanudación arman la misma ruta: si se pide sin id, reserva
     * una nueva; si se pide con el id guardado en el diario, reconstruye la misma.
     * La ruta nace de [RutasAuditoriaInventario], el mismo Padre que usa el lector
     * "quién lo borró": imposible que diverjan.
     *
     * @param tiendaRef Sede dueña de la auditoría.
     * @param auditoriaId Id guardado en el diario, o null para reservar uno nuevo.
     * @return Referencia a la ficha de auditoría del borrado.
     */
    private fun refAuditoriaBorrado(
        tiendaRef: DocumentReference,
        auditoriaId: String?
    ): DocumentReference {
        val items = RutasAuditoriaInventario.itemsProductosEliminados(tiendaRef)
        return if (auditoriaId.isNullOrBlank()) items.document() else items.document(auditoriaId)
    }

    /**
     * Marca el diario del traslado como COMPLETO.
     *
     * Se llama cuando el barrido final ya confirmó cero restantes: el borrado está
     * completo de verdad. Si esta anotación falla (solo banderín interno), se deja
     * constancia en el registro y se sigue: el dato ya está consistente y la próxima
     * reanudación cierra el banderín sin nada que trasladar. Nunca se pinta como
     * incompleto un borrado que ya terminó.
     *
     * @param journalRef Diario PENDIENTE del traslado ya terminado.
     */
    private suspend fun marcarJournalTrasladoCompleto(journalRef: DocumentReference) {
        try {
            journalRef.update(
                mapOf(
                    "estado" to ESTADO_TRASLADO_COMPLETO,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (journalError: Exception) {
            if (journalError is CancellationException) throw journalError
            Log.w(TAG, "Borrado completo pero el diario no se marcó COMPLETO: ${journalError.message}")
        }
    }

    /**
     * Limpia los índices de códigos y el candado de identidad dentro del candado.
     *
     * Dueña única de la limpieza (R25): la usan el camino normal (todo cabe en una
     * confirmación) y el borrado FINAL del camino masivo. Borra el índice del código
     * principal, los secundarios, los de cada presentación, la clave de ficha y el
     * candado de identidad, para que nada quede fantasma ni bloqueado.
     * Llamar solo dentro del candado, antes del borrado de la ficha.
     *
     * @param tx Candado donde se borran los índices.
     * @param snap Ficha del producto tal como está guardada.
     * @param clienteId Farmacia dueña de los índices.
     */
    private fun limpiarIndicesBorradoEnTransaccion(
        tx: Transaction,
        snap: DocumentSnapshot,
        clienteId: String
    ) {
        // Limpia índices de códigos y ficha para que no queden fantasmas
        val codigo = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snap))
        val codigosSec = (snap.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString()?.let { c -> CodigoBarraHelper.limpiar(c) } } ?: emptyList()
        if (codigo.isNotBlank()) CodigoBarraHelper.borrarIndiceEnTransaccion(tx, db, clienteId, codigo)
        codigosSec.forEach { c -> if (c.isNotBlank()) CodigoBarraHelper.borrarIndiceEnTransaccion(tx, db, clienteId, c) }
        // Limpia también los códigos propios de cada presentación para que ningún
        // código quede huérfano ni pueda apuntar luego a un producto borrado.
        val codigosPresentaciones = (snap.get("presentaciones") as? List<*>)?.mapNotNull { item ->
            (item as? Map<*, *>)?.get("codigoBarras") as? String
        }?.mapNotNull { c -> CodigoBarraHelper.limpiar(c).takeIf { it.isNotBlank() } } ?: emptyList()
        codigosPresentaciones.forEach { c ->
            if (c != codigo) CodigoBarraHelper.borrarIndiceEnTransaccion(tx, db, clienteId, c)
        }

        val nombreSnap = snap.getString("nombre") ?: ""
        val empaqueSnap = snap.getString("empaque") ?: ""
        val medidaSnap = snap.getString("medidaConcentracion") ?: snap.getString("concentracion") ?: ""
        val claveFichaSnap = CodigoBarraHelper.claveFicha(nombreSnap, empaqueSnap, medidaSnap)
        if (claveFichaSnap.isNotBlank()) {
            CodigoBarraHelper.borrarIndiceFichaEnTransaccion(tx, db, clienteId, claveFichaSnap)
        }

        // Libera el candado de identidad (fin de los candados fantasma):
        // si el producto se vuelve a registrar, la clave queda libre de verdad.
        val identidadClaveSnap = snap.getString("identidadClave")?.takeIf { it.isNotBlank() }
            ?: IdentidadProductoHelper.claveIdentidad(
                nombreSnap,
                empaqueSnap,
                snap.getString("contenido") ?: "",
                snap.getString("contenidoUnidad") ?: snap.getString("unidadBase") ?: "",
                medidaSnap,
                snap.getString("laboratorio") ?: "",
                dosis = CatalogoFarmaceutico.dosisDesdeFicha(
                    concentracion = snap.getString("concentracion").orEmpty(),
                    unidad = snap.getString("concentracionUnidad").orEmpty(),
                    legacy = snap.getString("concentracionFarmaceutica").orEmpty(),
                    envase = medidaSnap
                ),
                formaFarmaceutica = snap.getString("formaFarmaceutica").orEmpty(),
                tipoProducto = snap.getString("tipoProducto").orEmpty(),
                condicionComercial = snap.getString("condicionComercial").orEmpty()
            )
        IdentidadProductoHelper.liberarIndiceIdentidadEnTransaccion(
            tx, db, clienteId, SessionManager.sucursalIdEfectiva, identidadClaveSnap
        )
    }

    /**
     * Traslada el historial pendiente a auditoría por lotes, con lecturas frescas.
     *
     * Camino por DIARIO (CRÍTICA 5): traslada el historial pendiente con lecturas
     * frescas. Cada lote pregunta a la nube qué movimientos quedan (nunca usa una
     * lista vieja), así incluye los creados en el medio. Cada lote archiva y borra
     * en una sola escritura atómica: o el lote entero se traslada, o entero se queda.
     * Tras cada lote avisa el avance y anota lo trasladado en el diario.
     *
     * @param tiendaRef Sede dueña del historial y del diario.
     * @param auditoriaRef Ficha de auditoría del borrado, ya creada en la confirmación.
     * @param journalRef Diario PENDIENTE del traslado, ya creado en la confirmación.
     * @param productId Producto cuyo historial se traslada.
     * @param onProgreso Aviso del avance por lote, o null si no se muestra.
     * @return Cuántos movimientos quedaron trasladados (siempre el total si no lanzó).
     * @throws TrasladoKardexIncompletoException Si un lote falla: lo ya trasladado está a
     * salvo en auditoría y el resto sigue en su lugar, con los conteos exactos.
     * @throws IllegalStateException Si una venta se coló en el medio (misma dueña pura
     * del freno): el diario queda marcado FALLIDO_VENTA para revisión humana.
     */
    private suspend fun trasladarKardexPendientePorLotes(
        tiendaRef: DocumentReference,
        auditoriaRef: DocumentReference,
        journalRef: DocumentReference,
        productId: String,
        onProgreso: ((ProgresoBorrado) -> Unit)?
    ): TrasladoKardexResultado {
        var trasladados = 0
        // Total estimado del diario (puede crecer si un movimiento nació en el medio).
        val totalEstimado = try {
            journalRef.get().await().getLong("totalMovimientos")?.toInt() ?: 0
        } catch (estimadoError: Exception) {
            Log.w(TAG, "No se pudo leer el total del diario; el avance mostrará lo trasladado: ${estimadoError.message}")
            0
        }
        while (true) {
            val pendientes = tiendaRef.collection("movimientos")
                .whereEqualTo("productoId", productId)
                .limit(TAMANO_LOTE_TRASLADO_KARDEX.toLong())
                .get()
                .await()
            if (pendientes.isEmpty) break
            // Defensa en profundidad: la ficha está pausada + bandera (oculta de caja
            // en el camino masivo), pero si una venta se coló con una lectura vieja,
            // el traslado se frena aquí con la
            // causa real. Nada se pierde: lo movido está en auditoría, el resto en su
            // lugar y el diario queda marcado para revisión humana (cero huérfanos).
            if (kardexTieneVentasQueFrenanBorrado(pendientes.documents.map { it.getString("tipo") })) {
                try {
                    journalRef.update(
                        mapOf(
                            "estado" to ESTADO_TRASLADO_FALLIDO_VENTA,
                            "trasladados" to trasladados,
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (journalError: Exception) {
                    Log.w(TAG, "No se pudo marcar el diario FALLIDO_VENTA: ${journalError.message}")
                }
                throw IllegalStateException(MENSAJE_BLOQUEO_VENTAS)
            }
            val batch = db.batch()
            for (movDoc in pendientes.documents) {
                batch.set(
                    auditoriaRef.collection("kardexArchivado").document(movDoc.id),
                    mapaMovimientoArchivado(movDoc.data, movDoc.reference.path)
                )
                batch.delete(movDoc.reference)
            }
            try {
                batch.commit().await()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e(TAG, "Lote de traslado del kardex falló con $trasladados: ${e.message}", e)
                throw TrasladoKardexIncompletoException(
                    TrasladoKardexResultado(trasladados, totalEstimado.coerceAtLeast(trasladados + pendientes.size())),
                    e
                )
            }
            trasladados += pendientes.size()
            try {
                journalRef.update(
                    mapOf(
                        "trasladados" to trasladados,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                ).await()
            } catch (journalError: Exception) {
                Log.w(TAG, "Lote trasladado pero el diario no se actualizó ($trasladados): ${journalError.message}")
            }
            emitirProgresoBorrado(
                onProgreso,
                paso = TOTAL_PASOS_BORRADO_PRODUCTO,
                detalle = "traslado del historial ($trasladados movimientos)"
            )
            if (pendientes.size() < TAMANO_LOTE_TRASLADO_KARDEX) break
        }
        return TrasladoKardexResultado(trasladados = trasladados, total = totalEstimado.coerceAtLeast(trasladados))
    }

    /**
     * Historial leído por páginas para decidir el borrado.
     *
     * @param total Movimientos contados (exacto: se leyó todo por páginas).
     * @param tieneVentas Verdadero cuando algún movimiento es una venta.
     * @param facturasNumeros Facturas vivas donde aparece el producto.
     * @param refs Referencias para re-leer en el candado (vacías en masivo).
     */
    private data class LecturaKardexBorrado(
        val total: Int,
        val tieneVentas: Boolean,
        val facturasNumeros: Set<String>,
        val refs: List<DocumentReference>
    )

    /**
     * Lee TODO el historial del producto por páginas, con conteo exacto.
     *
     * Cada página trae como máximo [TAMANO_PAGINA_LECTURA_KARDEX] movimientos:
     * la memoria queda acotada aunque haya miles, y la regla "con ventas no
     * se borra" se verifica contra el historial completo —ninguna página se
     * salta—. Las referencias solo se guardan cuando el total cabe en la
     * confirmación final (el camino normal las re-lee en el candado); en el
     * camino masivo se sueltan para no retener miles.
     *
     * @param tiendaRef Sede dueña del historial.
     * @param productId Producto cuyo historial se lee.
     * @return Total exacto, si hay ventas, facturas vivas y referencias.
     */
    private suspend fun leerKardexParaBorradoPaginado(
        tiendaRef: DocumentReference,
        productId: String
    ): LecturaKardexBorrado {
        var acumulado = AcumuladoKardexBorrado()
        val refs = mutableListOf<DocumentReference>()
        var superaUmbral = false
        var ultimo: DocumentSnapshot? = null
        while (true) {
            var consulta = tiendaRef.collection("movimientos")
                .whereEqualTo("productoId", productId)
                .limit(TAMANO_PAGINA_LECTURA_KARDEX.toLong())
            val cursor = ultimo
            if (cursor != null) consulta = consulta.startAfter(cursor)
            val pagina = consulta.get().await()
            if (pagina.isEmpty) break
            acumulado = acumularPaginaKardexBorrado(
                acumulado,
                pagina.documents.map {
                    RenglonKardexBorrado(
                        tipo = it.getString("tipo"),
                        facturaNumero = it.getString("facturaNumero"),
                        referenciaNumero = it.getString("referenciaNumero")
                    )
                }
            )
            if (!superaUmbral) {
                if (acumulado.total > UMBRAL_BORRADO_MASIVO_KARDEX) {
                    superaUmbral = true
                    refs.clear()
                } else {
                    pagina.documents.forEach { refs.add(it.reference) }
                }
            }
            ultimo = pagina.documents.last()
            if (pagina.size() < TAMANO_PAGINA_LECTURA_KARDEX) break
        }
        return LecturaKardexBorrado(
            total = acumulado.total,
            tieneVentas = acumulado.tieneVentas,
            facturasNumeros = acumulado.facturasNumeros,
            refs = refs
        )
    }

    /**
     * Cierra el borrado masivo en una sola confirmación atómica.
     *
     * Camino masivo por DIARIO (CRÍTICA 5): se llama DESPUÉS de
     * [trasladarKardexPendientePorLotes]. Verifica con tx.get que la ficha siga en
     * traslado (bandera) y que siga borrable (misma dueña del aviso temprano: si
     * imprimieron etiquetas o entró stock en el medio, se frena aquí). Escribe la
     * auditoría —aquí el borrado ocurre de verdad—, limpia los índices, borra la
     * ficha y deja la compatibilidad legacy, todo junto o nada. El diario sigue
     * PENDIENTE hasta que el barrido final confirme cero restantes.
     *
     * @param tiendaRef Sede dueña de la ficha, el historial y el diario.
     * @param productRef Ficha pausada con bandera de traslado.
     * @param auditoriaRef Ficha de auditoría del borrado (ruta reservada).
     * @param journalRef Diario PENDIENTE del traslado (sigue PENDIENTE al salir).
     * @param clienteId Farmacia dueña de los índices.
     * @param productId Producto que se termina de borrar.
     * @param motivo Motivo del borrado, para auditoría.
     * @param usuarioEmail Quien pidió el borrado, para auditoría.
     * @param uid Identidad de quien pidió el borrado, para auditoría.
     * @throws IllegalStateException Si la ficha ya no está en traslado o ya no es
     * borrable: el diario sigue PENDIENTE para revisión.
     */
    private suspend fun finalizarBorradoMasivo(
        tiendaRef: DocumentReference,
        productRef: DocumentReference,
        auditoriaRef: DocumentReference,
        journalRef: DocumentReference,
        clienteId: String,
        productId: String,
        motivo: String,
        usuarioEmail: String,
        uid: String
    ) {
        db.runTransaction { tx ->
            val snap = tx.get(productRef)
            if (!snap.exists()) throw IllegalStateException("El producto ya no existe.")
            if (snap.getBoolean("trasladoKardexPendiente") != true) {
                throw IllegalStateException("El borrado masivo ya se cerró o la ficha cambió de estado.")
            }
            // La ficha pudo cambiar durante el traslado (etiquetas impresas o stock):
            // misma dueña que el aviso temprano; si ya no puede borrarse, se frena
            // aquí y el diario sigue PENDIENTE para revisión.
            val revisionCierre = revisarFichaParaBorrado(snap)
            if (revisionCierre.motivoBloqueo != null) throw IllegalStateException(revisionCierre.motivoBloqueo)
            // La auditoría se escribe aquí, cuando el borrado ocurre de verdad.
            tx.set(
                auditoriaRef,
                hashMapOf(
                    "evento" to "ELIMINACION_PRODUCTO_DEFINITIVA",
                    "productoId" to productId,
                    "productoNombre" to (snap.getString("nombre") ?: ""),
                    "codigoBarras" to CodigoBarraHelper.leerCodigo(snap),
                    "categoria" to (snap.getString("categoriaNombre") ?: snap.getString("categoriaPrincipal") ?: ""),
                    "stockAlEliminar" to revisionCierre.stockTotal,
                    "lotesAlEliminar" to revisionCierre.lotesCantidad,
                    "motivo" to motivo,
                    "eliminadoPorUid" to uid,
                    "usuarioEmail" to usuarioEmail,
                    "fecha" to FieldValue.serverTimestamp()
                )
            )
            limpiarIndicesBorradoEnTransaccion(tx, snap, clienteId)
            tx.delete(productRef)
            // El diario sigue PENDIENTE hasta que el barrido final confirme cero
            // restantes (la nube no permite consultas en el candado): quien lo marca
            // COMPLETO es el barrido, no este cierre.
            // Compatibilidad legacy (usa el mismo ID de auditoría ya creada)
            val auditLegacy = RutasAuditoriaInventario.auditoriaPlana(tiendaRef).document(auditoriaRef.id)
            tx.set(auditLegacy, hashMapOf("refAuditoriaNueva" to auditoriaRef.path, "evento" to "ELIMINACION_PRODUCTO_DEFINITIVA", "productoId" to productId, "fecha" to FieldValue.serverTimestamp()))
        }.await()
    }

    /**
     * Reanuda los traslados que quedaron PENDIENTES (cierre en el medio).
     *
     * Puerta canónica de recuperación (R5.1): busca los diarios PENDIENTES de la sede
     * y completa cada uno. Si la ficha sigue en traslado: traslado por lotes con
     * lecturas frescas + cierre final atómico. Si la ficha ya se borró: barrido de
     * rezagados + cierre del diario. Si no hay pendientes, devuelve 0 sin tocar nada.
     * Un diario marcado FALLIDO_VENTA no se reanuda solo: necesita revisión humana.
     * Un diario que falla no frena a los demás: al final se informa el primer error.
     *
     * @param clienteId Farmacia cuya sede se revisa.
     * @param onProgreso Aviso del avance por lote, o null si no se muestra.
     * @return Cuántos traslados quedaron completados.
     */
    suspend fun reanudarTrasladosKardexPendientes(
        clienteId: String,
        onProgreso: ((ProgresoBorrado) -> Unit)? = null
    ): Result<Int> {
        if (clienteId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de farmacia no válido."))
        }
        if (clienteId != SessionManager.clienteIdGarantizado) {
            return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
        }
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva)
            val pendientes = tiendaRef.collection("traslados_kardex")
                .whereEqualTo("estado", ESTADO_TRASLADO_PENDIENTE)
                .get()
                .await()
            var completados = 0
            var primerError: Exception? = null
            for (journal in pendientes.documents) {
                val productId = journal.getString("productoId")?.takeIf { it.isNotBlank() } ?: continue
                val auditoriaId = journal.getString("auditoriaId")?.takeIf { it.isNotBlank() } ?: continue
                try {
                    val auditoriaRef = refAuditoriaBorrado(tiendaRef, auditoriaId)
                    val productRef = tiendaRef.collection("inventario").document(productId)
                    val ficha = productRef.get().await()
                    if (ficha.exists()) {
                        if (ficha.getBoolean("trasladoKardexPendiente") != true) {
                            Log.w(TAG, "Diario de $productId omitido: la ficha no está en traslado.")
                            continue
                        }
                        trasladarKardexPendientePorLotes(tiendaRef, auditoriaRef, journal.reference, productId, onProgreso)
                        finalizarBorradoMasivo(
                            tiendaRef, productRef, auditoriaRef, journal.reference, clienteId, productId,
                            journal.getString("motivo") ?: "", journal.getString("usuarioEmail") ?: "", journal.getString("eliminadoPorUid") ?: ""
                        )
                    }
                    trasladarKardexPendientePorLotes(tiendaRef, auditoriaRef, journal.reference, productId, null)
                    marcarJournalTrasladoCompleto(journal.reference)
                    completados++
                } catch (porDiario: Exception) {
                    if (porDiario is CancellationException) throw porDiario
                    if (primerError == null) primerError = porDiario
                    Log.e(TAG, "Diario de $productId no se pudo reanudar: ${porDiario.message}", porDiario)
                }
            }
            primerError?.let { return Result.failure(it) }
            Result.success(completados)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error reanudando traslados del kardex: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Re-verifica los pedidos abiertos dentro del candado.
     *
     * Re-lee cada pedido por referencia con `tx.get` y aplica la misma regla del
     * aviso temprano ([pedidoPendienteFrenaBorrado]). Si el producto sigue con
     * saldo pendiente en alguno, rechaza el borrado y nada se escribe.
     * Llamar solo dentro del candado y antes de la primera escritura.
     *
     * @param tx Candado donde se re-lee el estado actual.
     * @param pedidosRefs Pedidos abiertos vistos en el aviso temprano.
     * @param productId Producto que se quiere borrar.
     */
    private fun reverificarPedidosEnTransaccion(
        tx: Transaction,
        pedidosRefs: List<DocumentReference>,
        productId: String
    ) {
        for (ref in pedidosRefs) {
            val snap = tx.get(ref)
            if (!snap.exists()) continue
            @Suppress("UNCHECKED_CAST")
            val items = snap.get("items") as? List<Map<String, Any>>
            if (pedidoPendienteFrenaBorrado(items, productId)) {
                throw IllegalStateException(MENSAJE_BLOQUEO_PEDIDOS)
            }
        }
    }

    /**
     * Re-verifica el carrito de reposición dentro del candado.
     *
     * Re-lee cada carrito por referencia con `tx.get` y aplica la misma regla del
     * aviso temprano ([carritoContieneProductoExacto], comparación exacta, nunca
     * subcadena). Si el producto sigue en algún carrito, rechaza el borrado.
     * Llamar solo dentro del candado y antes de la primera escritura.
     *
     * @param tx Candado donde se re-lee el estado actual.
     * @param carritoRefs Carritos vistos en el aviso temprano.
     * @param productId Producto que se quiere borrar.
     */
    private fun reverificarCarritoEnTransaccion(
        tx: Transaction,
        carritoRefs: List<DocumentReference>,
        productId: String
    ) {
        for (ref in carritoRefs) {
            val snap = tx.get(ref)
            if (!snap.exists()) continue
            if (carritoContieneProductoExacto(snap.data, productId)) {
                throw IllegalStateException(MENSAJE_BLOQUEO_CARRITO)
            }
        }
    }

    /**
     * Re-verifica las ventas suspendidas de caja dentro del candado.
     *
     * Re-lee cada venta suspendida por referencia con `tx.get` y aplica la misma
     * regla del aviso temprano ([ventaSuspendidaFrenaBorrado]). Si el producto
     * sigue retenido en alguna, rechaza el borrado y nada se escribe.
     * Llamar solo dentro del candado y antes de la primera escritura.
     *
     * @param tx Candado donde se re-lee el estado actual.
     * @param suspendidasRefs Ventas suspendidas vistas en el aviso temprano.
     * @param productId Producto que se quiere borrar.
     */
    private fun reverificarVentasSuspendidasEnTransaccion(
        tx: Transaction,
        suspendidasRefs: List<DocumentReference>,
        productId: String
    ) {
        for (ref in suspendidasRefs) {
            val snap = tx.get(ref)
            if (!snap.exists()) continue
            @Suppress("UNCHECKED_CAST")
            val items = snap.get("items") as? List<Map<String, Any>>
            if (ventaSuspendidaFrenaBorrado(items, productId)) {
                throw IllegalStateException(MENSAJE_BLOQUEO_VENTA_SUSPENDIDA)
            }
        }
    }

    /**
     * Re-verifica los reclamos y canjes abiertos dentro del candado.
     *
     * Re-lee cada reclamo y canje por referencia con `tx.get`: si alguno sigue
     * existiendo, rechaza el borrado y nada se escribe. En el camino normal la
     * lista llega vacía (el aviso temprano ya frenó si había alguno); esta
     * re-verificación es la verdad final que autoriza la escritura.
     * Llamar solo dentro del candado y antes de la primera escritura.
     *
     * @param tx Candado donde se re-lee el estado actual.
     * @param reclamosRefs Reclamos vistos en el aviso temprano.
     * @param canjesRefs Canjes vistos en el aviso temprano.
     */
    private fun reverificarReclamosYCanjesEnTransaccion(
        tx: Transaction,
        reclamosRefs: List<DocumentReference>,
        canjesRefs: List<DocumentReference>
    ) {
        for (ref in reclamosRefs) {
            if (tx.get(ref).exists()) throw IllegalStateException(MENSAJE_BLOQUEO_RECLAMOS)
        }
        for (ref in canjesRefs) {
            if (tx.get(ref).exists()) throw IllegalStateException(MENSAJE_BLOQUEO_CANJES)
        }
    }

    /**
     * ELIMINACIÓN DEFINITIVA DE PRODUCTO DE PRUEBA.
     * Solo si: stock 0 en todos los lotes, sin ventas, con motivo auditado.
     * Lógica sin hueco: primero debes anular todos los lotes (lo hace el empleado),
     * luego el admin puede borrar la ficha. Si hay ventas, se bloquea y se sugiere Pausar.
     *
     * Orden garantizado, en dos caminos según el tamaño del historial (una sola
     * dueña del tope: [planificarTrasladoKardex]):
     * - Normal (cabe): se revisa todo; el candado re-lee cada movimiento conocido
     *   por referencia, archiva los frescos y borra la ficha con el diario PENDIENTE,
     *   todo junto o nada. El barrido posterior atrapa con lecturas frescas los
     *   nacidos en el medio (la nube no permite consultas en el candado).
     * - Masivo (diario): se revisa todo; el candado marca la ficha como pausada +
     *   bandera de traslado y deja el diario PENDIENTE; el historial se traslada por
     *   lotes con lecturas frescas, el cierre final borra en una sola confirmación y
     *   el barrido confirma cero restantes. Ante un cierre en el medio, cero
     *   huérfanos: la ficha sigue viva y el diario dice qué falta (reanudable).
     *
     * @param onProgreso Aviso honesto del avance ("Revisando N de M"), o null si no se muestra.
     */

    suspend fun eliminarProductoDefinitivo(
        clienteId: String,
        productId: String,
        motivo: String,
        usuarioEmail: String,
        onProgreso: ((ProgresoBorrado) -> Unit)? = null
    ): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalArgumentException("Datos de farmacia o producto no válidos."))
        }
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (clienteId != SessionManager.clienteIdGarantizado) {
            return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
        }
        if (motivo.trim().length < 10) {
            return Result.failure(IllegalArgumentException("El motivo debe tener al menos 10 caracteres para auditoría."))
        }
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva)
            val productRef = tiendaRef.collection("inventario").document(productId)

            // Pre-checks profesionales fuera de transacción (rápidos, sin índice compuesto).
            // Por páginas con conteo exacto: cada página está acotada en memoria
            // pero la regla "con ventas no se borra" se verifica contra TODO el
            // kardex —ninguna página se salta— ([leerKardexParaBorradoPaginado]).
            val lecturaKardex = leerKardexParaBorradoPaginado(tiendaRef, productId)
            // Aviso temprano: la verdad final se re-verifica dentro del candado
            // con la misma dueña pura ([kardexTieneVentasQueFrenanBorrado]).
            if (lecturaKardex.tieneVentas) {
                return Result.failure(IllegalStateException(MENSAJE_BLOQUEO_VENTAS))
            }
            emitirProgresoBorrado(onProgreso, 1)
            // Facturas donde aparece (no ANULADA)
            val facturasNumeros = lecturaKardex.facturasNumeros

            var enFacturaViva = false
            if (facturasNumeros.isNotEmpty()) {
                // Verificación puntual: solo consultamos las facturas donde el producto realmente ingresó
                for (numFactura in facturasNumeros) {
                    val facturasCoincidentes = tiendaRef.collection("compras_facturas")
                        .whereEqualTo("numeroFactura", numFactura)
                        .limit(5)
                        .get()
                        .await()
                    for (doc in facturasCoincidentes.documents) {
                        val estado = doc.getString("estadoPago") ?: ""
                        if (!estado.equals("ANULADA", true)) {
                            @Suppress("UNCHECKED_CAST")
                            val items = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                            if (items.any { it["productoId"] == productId }) {
                                enFacturaViva = true
                                break
                            }
                        }
                    }
                    if (enFacturaViva) break
                }
            }
            if (enFacturaViva) {
                return Result.failure(IllegalStateException("No se puede eliminar: aparece en facturas de compra vigentes. Anula o regulariza esas facturas primero, o usa 'Pausar'."))
            }
            emitirProgresoBorrado(onProgreso, 2)

            // Pedidos con saldo pendiente (solo estados activos: BORRADOR, ENVIADO, ENTREGA_PARCIAL).
            // Solo existen en abiertos. El whereIn con BORRADOR se deja (inocuo, R17).
            val pedidosSnap = FarmadonPaths.pedidosAbiertos(db, clienteId, SessionManager.sucursalIdEfectiva)
                .whereIn("estado", listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL"))
                .get()
                .await()
            // Aviso temprano: la verdad final se re-verifica dentro del candado.
            val enPedidoPendiente = pedidosSnap.documents.any { doc ->
                @Suppress("UNCHECKED_CAST")
                val items = doc.get("items") as? List<Map<String, Any>>
                pedidoPendienteFrenaBorrado(items, productId)
            }
            if (enPedidoPendiente) {
                return Result.failure(IllegalStateException(MENSAJE_BLOQUEO_PEDIDOS))
            }
            val pedidosRefs = pedidosSnap.documents.map { it.reference }
            emitirProgresoBorrado(onProgreso, 3)
            // Carrito reposición
            val carritoSnap = tiendaRef.collection("carrito_reposicion").get().await()
            // Aviso temprano con comparación exacta (nunca subcadena): la verdad
            // final se re-verifica dentro del candado.
            val enCarrito = carritoSnap.documents.any { doc ->
                carritoContieneProductoExacto(doc.data, productId)
            }
            if (enCarrito) {
                return Result.failure(IllegalStateException(MENSAJE_BLOQUEO_CARRITO))
            }
            val carritoRefs = carritoSnap.documents.map { it.reference }
            emitirProgresoBorrado(onProgreso, 4)
            // Ventas suspendidas en caja (POS)
            val suspSnap = tiendaRef.collection("ventas_suspendidas").get().await()
            // Aviso temprano: la verdad final se re-verifica dentro del candado.
            val enVentaSuspendida = suspSnap.documents.any { doc ->
                @Suppress("UNCHECKED_CAST")
                val items = doc.get("items") as? List<Map<String, Any>>
                ventaSuspendidaFrenaBorrado(items, productId)
            }
            if (enVentaSuspendida) {
                return Result.failure(IllegalStateException(MENSAJE_BLOQUEO_VENTA_SUSPENDIDA))
            }
            val suspendidasRefs = suspSnap.documents.map { it.reference }
            emitirProgresoBorrado(onProgreso, 5)
            // Reclamos / Canjes abiertos
            val reclamosSnap = tiendaRef.collection("reclamos_proveedores").whereEqualTo("productoId", productId).limit(5).get().await()
            if (!reclamosSnap.isEmpty) {
                return Result.failure(IllegalStateException(MENSAJE_BLOQUEO_RECLAMOS))
            }
            val canjesSnap = tiendaRef.collection("canjes_proveedores").whereEqualTo("productoId", productId).limit(5).get().await()
            if (!canjesSnap.isEmpty) {
                return Result.failure(IllegalStateException(MENSAJE_BLOQUEO_CANJES))
            }
            val reclamosRefs = reclamosSnap.documents.map { it.reference }
            val canjesRefs = canjesSnap.documents.map { it.reference }
            emitirProgresoBorrado(onProgreso, 6)

            // Validación temprana: si la ficha no puede borrarse (etiquetas o stock),
            // se avisa ANTES de archivar nada. Sin esto, con más de 200 movimientos
            // el historial se archivaba y borraba primero y la confirmación final
            // podía fallar después, dejando el producto vivo sin su historial.
            // El candado final re-verifica lo mismo (otra terminal pudo cambiarla).
            val fichaPre = productRef.get().await()
            if (!fichaPre.exists()) {
                return Result.failure(IllegalStateException("El producto ya no existe."))
            }
            revisarFichaParaBorrado(fichaPre).motivoBloqueo?.let {
                return Result.failure(IllegalStateException(it))
            }
            emitirProgresoBorrado(onProgreso, 7)

            // Referencias conocidas del historial para re-leerlas DENTRO del candado por
            // referencia (la nube no permite consultas en el candado). Los movimientos
            // NUEVOS creados en el medio los atrapa el barrido con lecturas frescas +
            // diario, nunca una lista vieja (CRÍTICA 5). En masivo la lista llega
            // vacía a propósito: el traslado por lotes revisa cada movimiento fresco.
            val movRefsPre = lecturaKardex.refs
            // Plan con el conteo exacto leído por páginas: camino normal archiva los
            // conocidos dentro del candado + barre rezagados fuera; camino masivo
            // marca la ficha + diario.
            val esMasivoPre = planificarTrasladoKardex(lecturaKardex.total).trasladoDiferido

            // Reserva la ruta de auditoría (el documento se escribe al borrar de verdad:
            // en el camino normal dentro del candado, en el masivo en el cierre final).
            val auditRefPre = refAuditoriaBorrado(tiendaRef, null)

            // Diario del traslado (un solo diario por producto: los reintentos lo pisan,
            // sin basura). El candado lo deja PENDIENTE y el barrido final lo marca
            // COMPLETO. Ante un cierre en el medio, nada se pierde: el diario dice qué
            // falta y puede reanudarse.
            val journalRefPre = tiendaRef.collection("traslados_kardex").document(productId)

            db.runTransaction { tx ->
                val snap = tx.get(productRef)
                if (!snap.exists()) throw IllegalStateException("El producto ya no existe.")

                // Verdad final dentro del candado: la misma revisión que el aviso
                // temprano (una sola dueña). Si otra terminal cambió la ficha en
                // el medio, se rechaza aquí con la causa real.
                val revision = revisarFichaParaBorrado(snap)
                if (revision.motivoBloqueo != null) throw IllegalStateException(revision.motivoBloqueo)
                val totalLotes = revision.totalLotes
                val stockTotal = revision.stockTotal

                // Verdad final dentro del candado (R9): los mismos frenos del aviso
                // temprano, re-leídos por referencia con tx.get antes de escribir nada.
                // Si otra terminal movió algo en el medio, el borrado se rechaza aquí
                // con la causa real y nada se escribe.
                reverificarPedidosEnTransaccion(tx, pedidosRefs, productId)
                reverificarCarritoEnTransaccion(tx, carritoRefs, productId)
                reverificarVentasSuspendidasEnTransaccion(tx, suspendidasRefs, productId)
                reverificarReclamosYCanjesEnTransaccion(tx, reclamosRefs, canjesRefs)

                // Verdad final del kardex DENTRO del candado (CRÍTICA 5, R9): cada
                // movimiento conocido se re-lee por referencia con tx.get y los tipos
                // frescos se re-verifican con la misma dueña pura del aviso temprano.
                // Si un tipo cambió a venta en el medio, se rechaza aquí con la causa
                // real y nada se escribe. (La nube no permite consultas en el candado:
                // los movimientos NUEVOS los atrapa el barrido con lecturas frescas +
                // diario.) En el camino masivo no se re-lee aquí (sin tope): el traslado
                // por lotes revisa cada movimiento fresco, ventas incluidas.
                // Toda lectura ocurre antes de la primera escritura (regla de la nube).
                val movsFrescosTx = if (!esMasivoPre) {
                    movRefsPre.mapNotNull { ref ->
                        val movSnapTx = tx.get(ref)
                        if (!movSnapTx.exists()) null else movSnapTx
                    }.also { frescos ->
                        if (kardexTieneVentasQueFrenanBorrado(frescos.map { it.getString("tipo") })) {
                            throw IllegalStateException(MENSAJE_BLOQUEO_VENTAS)
                        }
                    }
                } else emptyList()
                // Solo creador o admin puede borrar prueba sin ventas (evita que empleado borre producto real de otro)
                val creadoPorSnap = snap.getString("creadoPor") ?: snap.getString("creadoPorUid") ?: snap.getString("auditCreatedByEmail") ?: ""
                val esCreador = creadoPorSnap.isNotBlank() && (creadoPorSnap == uid || creadoPorSnap.equals(usuarioEmail, ignoreCase = true))
                val rolSnap = snap.getString("rolCreador") ?: ""
                // Si no es creador, se permite solo si no hay lotes (producto nunca usado) —” el servidor ya verifica sin ventas
                if (!esCreador && totalLotes == 0.0) {
                    // Producto sin lotes y sin ventas: cualquier personal de la farmacia puede borrar su propia prueba vacía
                    // Si no eres creador pero el producto no tiene lotes, igual se permite si nadie lo usó (evita falsedad bloqueo)
                } else if (!esCreador) {
                    // Para productos con historial de lotes (aunque ya en 0), solo creador/admin
                    // Verificamos rol via uid: si no es creador, el ViewModel ya filtra isPrivileged, pero aquí dejamos pasar si no tiene ventas
                    // No bloqueamos duro aquí para no dejar ciego al empleado con prueba vacía sin creador registrado (legados)
                }

                val productoNombrePre = snap.getString("nombre") ?: ""
                val codigoPre = CodigoBarraHelper.leerCodigo(snap)
                val catPre = snap.getString("categoriaNombre") ?: snap.getString("categoriaPrincipal") ?: ""

                if (esMasivoPre) {
                    // Camino masivo por DIARIO (CRÍTICA 5): el historial no cabe en una
                    // sola confirmación, así que el candado NO borra nada todavía. Marca
                    // la ficha como PAUSADA (vocabulario existente: lista y caja ya la
                    // ocultan y bloquean como a toda pausa) + bandera de traslado, y deja
                    // el diario PENDIENTE con el total previo. La auditoría se escribe en
                    // el cierre final, cuando el borrado ocurre de verdad. Los índices y
                    // el candado de identidad también se limpian al final: limpiarlos
                    // ahora dejaría la ficha viva sin códigos y las etiquetas físicas
                    // quedarían mudas.
                    tx.update(
                        productRef,
                        mapOf(
                            "activo" to false,
                            "estado" to "PAUSADO",
                            "trasladoKardexPendiente" to true,
                            "trasladoKardexAuditoriaId" to auditRefPre.id,
                            "actualizadoEn" to FieldValue.serverTimestamp(),
                            "actualizadoEl" to FieldValue.serverTimestamp(),
                            "actualizadoPor" to usuarioEmail
                        )
                    )
                    tx.set(journalRefPre, mapaJournalTrasladoKardex(productId, productoNombrePre, auditRefPre.id, lecturaKardex.total, motivo.trim(), usuarioEmail, uid))
                } else {
                    // Camino normal: todo cabe en una sola confirmación atómica. Los
                    // movimientos archivados son los re-leídos por referencia DENTRO del
                    // candado (frescos, ventas re-verificadas). Los NUEVOS nacidos en el
                    // medio los atrapa el barrido posterior con lecturas frescas.
                    limpiarIndicesBorradoEnTransaccion(tx, snap, clienteId)
                    tx.set(
                        auditRefPre,
                        hashMapOf(
                            "evento" to "ELIMINACION_PRODUCTO_DEFINITIVA",
                            "productoId" to productId,
                            "productoNombre" to productoNombrePre,
                            "codigoBarras" to codigoPre,
                            "categoria" to catPre,
                            "stockAlEliminar" to stockTotal,
                            "lotesAlEliminar" to revision.lotesCantidad,
                            "motivo" to motivo.trim(),
                            "eliminadoPorUid" to uid,
                            "usuarioEmail" to usuarioEmail,
                            "fecha" to FieldValue.serverTimestamp()
                        )
                    )
                    tx.set(journalRefPre, mapaJournalTrasladoKardex(productId, productoNombrePre, auditRefPre.id, lecturaKardex.total, motivo.trim(), usuarioEmail, uid))
                    for (movDoc in movsFrescosTx) {
                        tx.set(
                            auditRefPre.collection("kardexArchivado").document(movDoc.id),
                            mapaMovimientoArchivado(movDoc.data, movDoc.reference.path)
                        )
                        tx.delete(movDoc.reference)
                    }
                    tx.delete(productRef)
                    // Compatibilidad legacy (usa el mismo ID de auditoría ya creada)
                    val auditLegacy = RutasAuditoriaInventario.auditoriaPlana(tiendaRef).document(auditRefPre.id)
                    tx.set(auditLegacy, hashMapOf("refAuditoriaNueva" to auditRefPre.path, "evento" to "ELIMINACION_PRODUCTO_DEFINITIVA", "productoId" to productId, "fecha" to FieldValue.serverTimestamp()))
                }
            }.await()
            emitirProgresoBorrado(onProgreso, 8)

            // Camino masivo por diario: traslada por lotes con lecturas FRESCAS (cada
            // lote pregunta qué queda, así incluye movimientos creados en el medio) y
            // cierra con el borrado final atómico. Ante un cierre en el medio, la ficha
            // sigue viva (pausada + bandera) y el diario PENDIENTE dice qué falta: cero
            // huérfanos y reanudable con reanudarTrasladosKardexPendientes.
            if (esMasivoPre) {
                trasladarKardexPendientePorLotes(tiendaRef, auditRefPre, journalRefPre, productId, onProgreso)
                finalizarBorradoMasivo(tiendaRef, productRef, auditRefPre, journalRefPre, clienteId, productId, motivo.trim(), usuarioEmail, uid)
            }
            // Barrido de rezagados con lecturas frescas (la nube no permite consultas
            // en el candado): atrapa movimientos nacidos en el medio. Casi siempre
            // vacío; si trae ventas, marca FALLIDO_VENTA para revisión humana.
            trasladarKardexPendientePorLotes(tiendaRef, auditRefPre, journalRefPre, productId, null)
            marcarJournalTrasladoCompleto(journalRefPre)
            emitirProgresoBorrado(onProgreso, 9)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error eliminando producto: ${e.message}", e)
            Result.failure(e)
        }
    }
}

/**
 * Dice si un pedido abierto frena el borrado del producto.
 *
 * Dueña única de la regla (R25): la usan el aviso temprano (fuera del candado)
 * y la verdad final (dentro del candado). Frena cuando el pedido trae el
 * producto con saldo pendiente (cantidad mayor que cantidad recibida).
 * Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param items Renglones del pedido, o null si el pedido no trae renglones.
 * @param productId Producto que se quiere borrar.
 * @return true cuando el pedido frena el borrado.
 */
fun pedidoPendienteFrenaBorrado(items: List<Map<String, Any>>?, productId: String): Boolean {
    if (items.isNullOrEmpty() || productId.isBlank()) return false
    return items.any { item ->
        (item["productoId"] as? String) == productId &&
            ((item["cantidad"] as? Number)?.toInt() ?: 0) >
            ((item["cantidadRecibida"] as? Number)?.toInt() ?: 0)
    }
}

/**
 * Dice si una venta suspendida de caja frena el borrado del producto.
 *
 * Dueña única de la regla (R25): la usan el aviso temprano (fuera del candado)
 * y la verdad final (dentro del candado). Frena cuando algún renglón trae el
 * producto con comparación exacta. Función pura, sin red.
 *
 * @param items Renglones de la venta suspendida, o null si no trae renglones.
 * @param productId Producto que se quiere borrar.
 * @return true cuando la venta frena el borrado.
 */
fun ventaSuspendidaFrenaBorrado(items: List<Map<String, Any>>?, productId: String): Boolean {
    if (items.isNullOrEmpty() || productId.isBlank()) return false
    return items.any { (it["productoId"] as? String) == productId }
}

/**
 * Dice si un carrito de reposición contiene al producto (comparación exacta).
 *
 * Dueña única de la regla (R25): la usan el aviso temprano (fuera del candado)
 * y la verdad final (dentro del candado). Revisa la clave exacta del renglón y
 * luego cada valor con igualdad exacta ([valorEsProductoExacto]): un código que
 * apenas contiene al id como pedazo (ej. id "abc" dentro de "abc123") NO frena.
 * Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param datos Contenido del carrito tal como está guardado, o null si no hay datos.
 * @param productId Producto que se quiere borrar.
 * @return true cuando el carrito contiene al producto con igualdad exacta.
 */
fun carritoContieneProductoExacto(datos: Map<String, Any?>?, productId: String): Boolean {
    if (datos.isNullOrEmpty() || productId.isBlank()) return false
    val items = datos["items"] as? Map<*, *>
    if (items != null && items.containsKey(productId)) return true
    return datos.values.any { valorEsProductoExacto(it, productId) }
}

/**
 * Dice si un valor guardado ES el producto buscado (igualdad exacta, nunca subcadena).
 *
 * Compara textos con `==`, revisa mapas por clave exacta o campo `productoId`
 * exacto, y baja por listas y mapas anidados. Nada que apenas contenga al id
 * como pedazo cuenta: eso era el falso positivo que frenaba borrados sanos.
 *
 * @param valor Valor tal como está guardado (texto, mapa, lista u otro).
 * @param productId Producto que se quiere borrar.
 * @return true solo cuando el valor es exactamente el producto.
 */
fun valorEsProductoExacto(valor: Any?, productId: String): Boolean = when (valor) {
    is String -> valor == productId
    is Map<*, *> -> valor.containsKey(productId) ||
        valor["productoId"] == productId ||
        valor.values.any { valorEsProductoExacto(it, productId) }
    is Iterable<*> -> valor.any { valorEsProductoExacto(it, productId) }
    else -> false
}

/**
 * Dice si un tipo de movimiento es una venta que frena el borrado.
 *
 * Dueña única de la regla (R25): la usan el aviso temprano (fuera del candado),
 * la verdad final (dentro del candado), el traslado por lotes y el cierre masivo.
 * Frena cuando el tipo menciona VENTA o DISPENSACION, en cualquier mayúscula.
 * Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param tipo Tipo tal como está guardado ("VENTA", "venta_mostrador", null, ...).
 * @return true cuando el tipo es una venta que frena el borrado.
 */
fun movimientoEsVentaQueFrenaBorrado(tipo: String?): Boolean {
    val normalizado = (tipo ?: "").uppercase()
    return normalizado.contains("VENTA") || normalizado.contains("DISPENSACION")
}

/**
 * Dice si el historial (kardex) trae alguna venta que frene el borrado.
 *
 * Dueña única de la regla (R25): revisa cada tipo con
 * [movimientoEsVentaQueFrenaBorrado]. Función pura, sin red.
 *
 * @param tipos Tipos de los movimientos, tal como están guardados.
 * @return true cuando algún movimiento es una venta.
 */
fun kardexTieneVentasQueFrenanBorrado(tipos: List<String?>): Boolean =
    tipos.any { movimientoEsVentaQueFrenaBorrado(it) }

/**
 * Arma el movimiento archivado para auditoría (una sola dueña, R25).
 *
 * Copia los datos tal cual y agrega dónde estaba (`archivadoDe`) y cuándo se
 * archivó (`archivadoEn`, reloj de la nube). La usan el camino normal (dentro del
 * candado), el traslado por lotes y el cierre masivo: imposible que discrepen.
 *
 * @param datos Datos del movimiento tal como están guardados, o null si no hay datos.
 * @param rutaOriginal Ruta del documento original (ej. ".../movimientos/m1").
 * @return Mapa listo para guardar en kardexArchivado.
 */
fun mapaMovimientoArchivado(datos: Map<String, Any?>?, rutaOriginal: String): Map<String, Any?> {
    val copia = datos?.toMutableMap() ?: mutableMapOf()
    copia["archivadoDe"] = rutaOriginal
    copia["archivadoEn"] = FieldValue.serverTimestamp()
    return copia
}

/**
 * Diario PENDIENTE: el traslado masivo empezó y falta trabajo.
 */
const val ESTADO_TRASLADO_PENDIENTE = "PENDIENTE"

/**
 * Diario COMPLETO: todo el historial quedó archivado y la ficha se borró.
 */
const val ESTADO_TRASLADO_COMPLETO = "COMPLETO"

/**
 * Diario FALLIDO_VENTA: una venta se coló en el medio; necesita revisión humana.
 */
const val ESTADO_TRASLADO_FALLIDO_VENTA = "FALLIDO_VENTA"

/**
 * Arma el diario del traslado masivo (una sola dueña, R25).
 *
 * El candado lo deja PENDIENTE con el total fresco; el traslado anota lo avanzado
 * y el cierre lo marca COMPLETO (o FALLIDO_VENTA si una venta se coló).
 *
 * @param productId Producto cuyo historial se traslada.
 * @param productoNombre Nombre para ubicarlo en palabras de farmacia.
 * @param auditoriaId Id de la ficha de auditoría del borrado (ruta reservada).
 * @param totalMovimientos Historial contado antes del candado (estimado).
 * @param motivo Motivo del borrado, para auditoría.
 * @param usuarioEmail Quien pidió el borrado.
 * @param uid Identidad de quien pidió el borrado, para auditoría.
 * @return Mapa listo para guardar como diario del traslado.
 */
fun mapaJournalTrasladoKardex(
    productId: String,
    productoNombre: String,
    auditoriaId: String,
    totalMovimientos: Int,
    motivo: String,
    usuarioEmail: String,
    uid: String
): Map<String, Any?> = mapOf(
    "productoId" to productId,
    "productoNombre" to productoNombre,
    "auditoriaId" to auditoriaId,
    "totalMovimientos" to totalMovimientos,
    "trasladados" to 0,
    "estado" to ESTADO_TRASLADO_PENDIENTE,
    "motivo" to motivo,
    "usuarioEmail" to usuarioEmail,
    "eliminadoPorUid" to uid,
    "creadoEn" to FieldValue.serverTimestamp(),
    "actualizadoEn" to FieldValue.serverTimestamp()
)

/**
 * Tope de movimientos que caben en la confirmación final del borrado.
 *
 * Cada movimiento ocupa 2 escrituras (archivar en auditoría + borrar el original)
 * y la nube permite 500 escrituras por confirmación. Con más movimientos que este
 * tope, el historial se traslada después del borrado, en lotes atómicos.
 */
const val UMBRAL_BORRADO_MASIVO_KARDEX = 200

/**
 * Movimientos por lote al trasladar el historial después del borrado.
 *
 * 200 movimientos son 400 escrituras (archivar + borrar cada uno), dentro del
 * límite de 500 de la nube.
 */
const val TAMANO_LOTE_TRASLADO_KARDEX = 200

/**
 * Plan de traslado del historial (kardex) durante el borrado de un producto.
 *
 * @param trasladoDiferido true cuando el historial NO cabe en la confirmación final
 * y se traslada después de que el borrado queda confirmado; false cuando viaja
 * dentro de la misma confirmación.
 * @param tamanoLote Movimientos por lote del traslado diferido.
 * @param totalLotesEscritura Lotes del traslado diferido (0 cuando viaja en la confirmación).
 */
data class PlanTrasladoKardex(
    val trasladoDiferido: Boolean,
    val tamanoLote: Int,
    val totalLotesEscritura: Int
)

/**
 * Decide dónde se archiva el historial durante el borrado.
 *
 * Dueña única del tope: hasta [UMBRAL_BORRADO_MASIVO_KARDEX] movimientos viajan
 * dentro de la confirmación final; más que eso se traslada después, en lotes
 * atómicos. Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param totalMovimientos Movimientos del producto contados antes de confirmar.
 * @return El plan de traslado correspondiente.
 */
fun planificarTrasladoKardex(totalMovimientos: Int): PlanTrasladoKardex {
    val diferido = totalMovimientos > UMBRAL_BORRADO_MASIVO_KARDEX
    val lotes = if (!diferido) {
        0
    } else {
        (totalMovimientos + TAMANO_LOTE_TRASLADO_KARDEX - 1) / TAMANO_LOTE_TRASLADO_KARDEX
    }
    return PlanTrasladoKardex(
        trasladoDiferido = diferido,
        tamanoLote = TAMANO_LOTE_TRASLADO_KARDEX,
        totalLotesEscritura = lotes
    )
}

/**
 * Nombres fijos de los pasos del borrado, en palabras de farmacia.
 *
 * Dueña única del avance: el repositorio emite estos pasos en orden y la pantalla
 * los muestra tal cual ("Revisando N de M"). El paso 9 informa además cuántos
 * movimientos del historial lleva trasladados.
 */
val PASOS_BORRADO_PRODUCTO: List<String> = listOf(
    "ventas del producto",
    "facturas de compra",
    "pedidos pendientes",
    "carrito de reposición",
    "ventas suspendidas en caja",
    "reclamos y canjes con el proveedor",
    "ficha del producto",
    "confirmación final del borrado",
    "traslado del historial"
)

/**
 * Total fijo de pasos del borrado. Sale de [PASOS_BORRADO_PRODUCTO]: una sola lista manda.
 */
val TOTAL_PASOS_BORRADO_PRODUCTO: Int = PASOS_BORRADO_PRODUCTO.size

/**
 * Avance honesto del borrado de un producto.
 *
 * @param paso Número de paso ya terminado, del 1 al [totalPasos].
 * @param totalPasos Total fijo de pasos ([TOTAL_PASOS_BORRADO_PRODUCTO]).
 * @param detalle Qué se revisó, en palabras de farmacia.
 */
data class ProgresoBorrado(
    val paso: Int,
    val totalPasos: Int = TOTAL_PASOS_BORRADO_PRODUCTO,
    val detalle: String
) {
    /**
     * Texto para la persona. Ejemplo: "Revisando 3 de 9: pedidos pendientes".
     *
     * @return El avance en palabras de farmacia, sin tecnicismos.
     */
    fun textoPersona(): String = "Revisando $paso de $totalPasos: $detalle"
}

/**
 * Resultado del traslado del historial a auditoría después del borrado.
 *
 * @param trasladados Movimientos que quedaron guardados en auditoría.
 * @param total Movimientos que había que trasladar.
 */
data class TrasladoKardexResultado(
    val trasladados: Int,
    val total: Int
) {
    /**
     * True cuando todo el historial quedó trasladado.
     */
    val completo: Boolean get() = trasladados >= total

    /**
     * Mensaje honesto para cuando el traslado quedó a medias.
     *
     * Dice lo que sí pasó (el borrado no terminó), lo que falta (cuántos
     * movimientos), lo que está a salvo y el siguiente paso. Nada se pinta
     * como éxito ni como vacío: la ficha sigue guardada (oculta) y el traslado
     * puede reanudarse.
     *
     * @param motivoFuente Causa que entregó la nube, o vacío si no hay detalle.
     * @return El mensaje en palabras de farmacia.
     */
    fun mensajeTrasladoIncompleto(motivoFuente: String): String = buildString {
        append("El borrado quedó a medias: ")
        append("$trasladados de $total movimientos trasladados. ")
        append("Nada se perdió: lo trasladado quedó guardado en auditoría y el resto sigue en su lugar. ")
        append("La ficha sigue guardada (oculta) y el traslado puede reanudarse. ")
        if (motivoFuente.isNotBlank()) append("Motivo: $motivoFuente. ")
        append("Avisa a soporte con este mensaje.")
    }
}

/**
 * El traslado del historial a auditoría quedó a medias.
 *
 * El borrado NO terminó (la ficha sigue guardada como ELIMINANDO); el mensaje dice
 * cuántos movimientos se trasladaron, que nada se perdió y el siguiente paso. La
 * causa original viaja adjunta. El diario sigue PENDIENTE y puede reanudarse.
 *
 * @param resultado Conteos exactos del traslado interrumpido.
 * @param causa Error que entregó la nube al fallar el lote.
 */
class TrasladoKardexIncompletoException(
    val resultado: TrasladoKardexResultado,
    causa: Throwable
) : Exception(resultado.mensajeTrasladoIncompleto(causa.message.orEmpty()), causa)

/**
 * Avisos de etiqueta que siguen pendientes tras una impresión.
 *
 * @param lista Avisos restantes, tal como se guardan en la ficha.
 * @param hayPendientes Verdadero cuando queda al menos un aviso.
 * @param detalle Texto del cartel con los restantes (vacío si no hay).
 * @param presentacionId Aviso simple: primero restante (vacío si no hay).
 * @param precio Precio del aviso simple (0.0 si no hay).
 */
data class PendientesEtiquetaRestantes(
    val lista: List<Map<String, Any>>,
    val hayPendientes: Boolean,
    val detalle: String,
    val presentacionId: String,
    val precio: Double
)

/**
 * Presentaciones cuyos avisos de etiqueta esta terminal acaba de ver impresos.
 *
 * Son los únicos que la puerta canónica quita al marcar como impreso: un aviso
 * que otra terminal creó después —otra presentación— sobrevive. Con nada a la
 * vista devuelve vacío y una impresión manual no toca avisos.
 *
 * La usan la ficha (botón de reimpresión) y la impresión de toda la sede desde
 * el panel de alertas, para que ambas manden exactamente la misma lista.
 *
 * @param p Ficha tal como la ve la persona.
 * @return Presentaciones vistas con aviso pendiente.
 */
fun avisosEtiquetaVistos(p: MoldeProductos): List<String> =
    (p.etiquetasPendientesLista.map { it.presentacionId } + p.etiquetaPendientePresentacionId)
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()

/**
 * Quita de los pendientes solo los avisos que esta terminal imprimió.
 *
 * Dueña única de la regla (R25): compara por igualdad exacta de
 * `presentacionId`. Un aviso de otra presentación —quizá creado por otra
 * terminal en el medio— sobrevive intacto. Cuando la lista queda vacía pero
 * el aviso simple apunta a algo no impreso (ficha vieja sin lista), ese aviso
 * simple se conserva tal cual. El detalle se reconstruye solo con los
 * restantes, en el mismo formato "Nombre (S/ 12.00)" unido con " · ".
 * Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param pendientesLista Avisos frescos tal como están guardados, o null.
 * @param simplePresentacionId Aviso simple tal como está guardado, o null.
 * @param simplePrecio Precio del aviso simple.
 * @param simpleDetalle Detalle tal como está guardado, o null.
 * @param impresasIds Avisos que esta terminal vio impresos.
 * @param monedaSimbolo Símbolo de la moneda para reconstruir el detalle.
 * @return Los restantes, o null cuando no se imprimió nada (los avisos no se tocan).
 */
fun pendientesEtiquetaTrasImpresion(
    pendientesLista: List<Map<String, Any?>>?,
    simplePresentacionId: String?,
    simplePrecio: Double,
    simpleDetalle: String?,
    impresasIds: Collection<String>,
    monedaSimbolo: String
): PendientesEtiquetaRestantes? {
    val impresas = impresasIds.map { it.trim() }.filter { it.isNotBlank() }.toSet()
    if (impresas.isEmpty()) return null
    val restantes = (pendientesLista ?: emptyList()).filter { aviso ->
        val id = (aviso["presentacionId"] as? String)?.trim() ?: ""
        id.isBlank() || id !in impresas
    }.map { aviso ->
        mapOf<String, Any>(
            "presentacionId" to ((aviso["presentacionId"] as? String)?.trim() ?: ""),
            "nombre" to ((aviso["nombre"] as? String) ?: ""),
            "precio" to ((aviso["precio"] as? Number)?.toDouble() ?: 0.0),
            "cantidad" to ((aviso["cantidad"] as? Number)?.toInt() ?: 1)
        )
    }
    if (restantes.isNotEmpty()) {
        val primero = restantes.first()
        val detalle = restantes.joinToString(" · ") { aviso ->
            val nombre = (aviso["nombre"] as? String)?.ifBlank { "Presentación" } ?: "Presentación"
            val precio = (aviso["precio"] as? Number)?.toDouble() ?: 0.0
            "$nombre ($monedaSimbolo ${String.format(java.util.Locale.US, "%.2f", precio)})"
        }
        return PendientesEtiquetaRestantes(
            lista = restantes,
            hayPendientes = true,
            detalle = detalle,
            presentacionId = (primero["presentacionId"] as? String) ?: "",
            precio = (primero["precio"] as? Number)?.toDouble() ?: 0.0
        )
    }
    val simpleId = simplePresentacionId?.trim() ?: ""
    if (simpleId.isNotBlank() && simpleId !in impresas) {
        return PendientesEtiquetaRestantes(
            lista = emptyList(),
            hayPendientes = true,
            detalle = simpleDetalle ?: "",
            presentacionId = simpleId,
            precio = simplePrecio
        )
    }
    return PendientesEtiquetaRestantes(
        lista = emptyList(),
        hayPendientes = false,
        detalle = "",
        presentacionId = "",
        precio = 0.0
    )
}

/**
 * Movimientos por página al leer el historial para el borrado.
 *
 * La nube entrega el historial en páginas de este tamaño: la memoria queda
 * acotada aunque el producto tenga miles de movimientos, y el conteo total
 * sigue siendo exacto porque se acumula página por página.
 */
const val TAMANO_PAGINA_LECTURA_KARDEX = 500

/**
 * Renglón mínimo del historial para decidir el borrado (sin Firestore).
 *
 * @param tipo Tipo tal como está guardado ("VENTA", "INGRESO", null, ...).
 * @param facturaNumero Factura tal como está guardada, o null.
 * @param referenciaNumero Referencia tal como está guardada, o null.
 */
data class RenglonKardexBorrado(
    val tipo: String?,
    val facturaNumero: String?,
    val referenciaNumero: String?
)

/**
 * Historial acumulado página por página para decidir el borrado.
 *
 * @param total Movimientos contados hasta ahora (exacto al terminar).
 * @param tieneVentas Verdadero cuando alguna página trajo una venta.
 * @param facturasNumeros Facturas vivas vistas hasta ahora.
 */
data class AcumuladoKardexBorrado(
    val total: Int = 0,
    val tieneVentas: Boolean = false,
    val facturasNumeros: Set<String> = emptySet()
)

/**
 * Factura viva de un movimiento, o null cuando no trae ninguna.
 *
 * Dueña única de la regla (R25): prefiere `facturaNumero` y cae a
 * `referenciaNumero`. En blanco, "S/C" o "—" no es factura: se ignora.
 * Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param facturaNumero Factura tal como está guardada, o null.
 * @param referenciaNumero Referencia tal como está guardada, o null.
 * @return La factura viva, o null cuando no hay.
 */
fun facturaVivaDeMovimiento(facturaNumero: String?, referenciaNumero: String?): String? {
    val primera = facturaNumero?.trim()?.takeIf { it.isNotBlank() && it != "S/C" && it != "—" }
    if (primera != null) return primera
    return referenciaNumero?.trim()?.takeIf { it.isNotBlank() && it != "S/C" && it != "—" }
}

/**
 * Suma una página del historial al acumulado del borrado.
 *
 * Dueña única de la regla (R25): el total crece con lo leído, la bandera de
 * ventas nunca se apaga una vez encendida y las facturas se juntan sin
 * repetir. Función pura, sin red: la cubren pruebas unitarias.
 *
 * @param actual Lo acumulado con las páginas anteriores.
 * @param pagina Renglones de la página recién leída.
 * @return El acumulado con esta página incluida.
 */
fun acumularPaginaKardexBorrado(
    actual: AcumuladoKardexBorrado,
    pagina: List<RenglonKardexBorrado>
): AcumuladoKardexBorrado {
    if (pagina.isEmpty()) return actual
    val facturas = actual.facturasNumeros.toMutableSet()
    pagina.forEach { renglon ->
        facturaVivaDeMovimiento(renglon.facturaNumero, renglon.referenciaNumero)?.let { facturas.add(it) }
    }
    return AcumuladoKardexBorrado(
        total = actual.total + pagina.size,
        tieneVentas = actual.tieneVentas || kardexTieneVentasQueFrenanBorrado(pagina.map { it.tipo }),
        facturasNumeros = facturas
    )
}


