package com.app.administradorfarmadon.inventario.importarcatalogo.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CrearProductoRepository
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.EstadoProductoImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ImportarCatalogoContrato
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.PreviewImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ProductoImportable
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ProductoImportacionPreview
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ProgresoImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.ResultadoImportacion
import com.app.administradorfarmadon.inventario.importarcatalogo.logica.SedeCatalogoResumen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.coroutineContext

/**
 * Puerta canónica de la importación de catálogo entre sedes (R1, R25).
 *
 * Lee la ficha real de la sede de origen y la crea en la sede destino con el
 * mismo contrato que un producto nacido a mano. Nunca copia stock, lotes,
 * vencimientos, movimientos, costos, proveedor ni ubicación física: esos datos
 * se cargan a mano en la sede destino.
 */
class ImportarCatalogoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val creadorProductos: CrearProductoRepository = CrearProductoRepository(db, auth)
) {

    companion object {
        private const val TAG = "ImportarCatalogo"
    }

    /** Huella de la sede destino para detectar duplicados y choques de código. */
    private data class HuellaDestino(
        val porCodigo: MutableMap<String, String>,
        val identidades: MutableSet<String>
    )

    /**
     * Sedes hermanas de la farmacia con su conteo real de productos.
     *
     * La sede actual no se ofrece: no se importa a sí misma. La principal se
     * incluye aunque una farmacia antigua no tenga su documento de sede.
     *
     * @param clienteId Farmacia dueña.
     * @param sedeActual Sede donde se va a importar.
     * @return Sedes ordenadas con la principal primero.
     */
    suspend fun listarSedesOrigen(
        clienteId: String,
        sedeActual: String
    ): List<SedeCatalogoResumen> {
        if (clienteId.isBlank()) return emptyList()
        val documentos = FarmadonPaths.sucursales(db, clienteId)
            .get(Source.SERVER)
            .await()
            .documents
        val nombres = linkedMapOf<String, String>()
        if (sedeActual != "principal") nombres["principal"] = "Sede Principal"
        documentos.forEach { doc ->
            val nombre = doc.getString("nombre")?.trim().orEmpty().ifBlank { doc.id }
            nombres[doc.id] = nombre
        }

        return nombres.entries
            .filter { it.key != sedeActual }
            .map { (id, nombre) ->
                val inventario = FarmadonPaths.inventario(db, clienteId, id)
                val total = inventario.count()
                    .get(AggregateSource.SERVER)
                    .await()
                    .count
                    .toInt()
                val activos = inventario.whereEqualTo("activo", true)
                    .count()
                    .get(AggregateSource.SERVER)
                    .await()
                    .count
                    .toInt()
                SedeCatalogoResumen(
                    id = id,
                    nombre = nombre,
                    totalProductos = total,
                    activos = activos
                )
            }
            .sortedWith(compareBy({ it.id != "principal" }, { it.nombre.lowercase() }))
    }

    /**
     * Compara el catálogo de origen contra la sede destino antes de escribir.
     *
     * @param clienteId Farmacia dueña.
     * @param sedeOrigenId Sede que presta el catálogo.
     * @param sedeDestinoId Sede que recibe.
     * @return Conteos exactos y SOLO los productos nuevos que se pueden traer.
     */
    suspend fun previsualizar(
        clienteId: String,
        sedeOrigenId: String,
        sedeDestinoId: String
    ): PreviewImportacion {
        validarSedes(clienteId, sedeOrigenId, sedeDestinoId)
        val origen = leerCatalogo(clienteId, sedeOrigenId)
        val destino = leerCatalogo(clienteId, sedeDestinoId)
        val huella = construirHuella(destino)
        val nombreOrigen = nombreDeSede(clienteId, sedeOrigenId)

        var nuevos = 0
        var yaExisten = 0
        var conflictos = 0
        var pausados = 0
        var incompletos = 0
        val items = mutableListOf<ProductoImportacionPreview>()
        val avisos = mutableListOf<String>()
        val totalOrigen = origen.size

        origen.forEach { doc ->
            val producto = ImportarCatalogoContrato.desdeDocumento(doc) ?: run {
                incompletos++
                avisos += "Una ficha de origen no se pudo leer completa."
                return@forEach
            }
            val identidad = ImportarCatalogoContrato.claveIdentidad(producto)
            val estado = ImportarCatalogoContrato.estado(
                producto = producto,
                identidad = identidad,
                destinoPorCodigo = huella.porCodigo,
                identidadesDestino = huella.identidades
            )
            when (estado) {
                EstadoProductoImportacion.NUEVO -> {
                    nuevos++
                    // Solo los nuevos entran a la lista seleccionable. Los que
                    // ya existen no se muestran ni se pueden tocar.
                    items += ProductoImportacionPreview(
                        origenId = producto.id,
                        nombre = producto.nombre.ifBlank { "Producto sin nombre" },
                        presentacion = presentacionVisible(producto),
                        categoria = producto.categoriaNombre,
                        codigo = producto.codigoBarras,
                        laboratorio = producto.laboratorio,
                        precioVenta = producto.precioVenta,
                        estado = estado,
                        detalle = ""
                    )
                }
                EstadoProductoImportacion.YA_EXISTE -> yaExisten++
                EstadoProductoImportacion.CONFLICTO -> {
                    conflictos++
                    if (avisos.size < 8) {
                        val codigo = producto.codigoBarras.ifBlank { "sin código" }
                        avisos += "${producto.nombre} ($codigo): el código ya pertenece a otro producto."
                    }
                }
                EstadoProductoImportacion.PAUSADO -> pausados++
                EstadoProductoImportacion.INCOMPLETO -> {
                    incompletos++
                    if (avisos.size < 8) {
                        avisos += "${producto.nombre.ifBlank { "Una ficha" }}: no tiene nombre, categoría o envase."
                    }
                }
            }
        }

        return PreviewImportacion(
            sedeOrigenId = sedeOrigenId,
            sedeOrigenNombre = nombreOrigen,
            totalOrigen = totalOrigen,
            nuevos = nuevos,
            yaExisten = yaExisten,
            conflictos = conflictos,
            pausados = pausados,
            incompletos = incompletos,
            items = items,
            avisos = avisos,
            vistaParcial = false
        )
    }

    /**
     * Crea en la sede destino todas las fichas nuevas del catálogo de origen.
     *
     * Cada producto se crea con su propia transacción idempotente. Un producto
     * que choca o falla no detiene a los demás; el resultado dice exactamente
     * cuántos se crearon, cuántos ya existían y cuáles fallaron.
     *
     * @param clienteId Farmacia dueña.
     * @param sedeOrigenId Sede que presta el catálogo.
     * @param sedeOrigenNombre Nombre visible de esa sede.
     * @param sedeDestinoId Sede que recibe.
     * @param sedeDestinoNombre Nombre visible de la sede destino.
     * @param idsSeleccionados Productos elegidos por la persona.
     * @param debeDetener Parada segura entre productos (nunca a mitad de uno).
     * @param onProgreso Aviso de avance real.
     * @return Resultado final honesto.
     */
    suspend fun importar(
        clienteId: String,
        sedeOrigenId: String,
        sedeOrigenNombre: String,
        sedeDestinoId: String,
        sedeDestinoNombre: String,
        idsSeleccionados: Set<String>,
        debeDetener: () -> Boolean = { false },
        onProgreso: (ProgresoImportacion) -> Unit
    ): ResultadoImportacion {
        if (!PuertaDueno.puedeOperarDinero(SessionManager.rol)) {
            throw SecurityException(
                "Solo el dueño o un administrador pueden traer el catálogo de otra sede."
            )
        }
        if (clienteId.isBlank()) {
            throw IllegalArgumentException("No hay una farmacia válida para importar.")
        }
        if (sedeOrigenId.isBlank() || sedeDestinoId.isBlank()) {
            throw IllegalArgumentException("La sede de origen y la sede destino son obligatorias.")
        }
        if (sedeOrigenId == sedeDestinoId) {
            throw IllegalArgumentException("La sede de origen y la sede destino deben ser distintas.")
        }
        if (sedeDestinoId != SessionManager.sucursalIdEfectiva) {
            throw SecurityException(
                "La sede destino debe ser la sede activa. Cambia de sede y vuelve a intentarlo."
            )
        }
        validarSedes(clienteId, sedeOrigenId, sedeDestinoId)
        if (idsSeleccionados.isEmpty()) {
            return ResultadoImportacion(
                total = 0,
                creados = 0,
                omitidos = 0,
                fallidos = 0,
                detallesFallos = emptyList(),
                detallesOmitidos = emptyList(),
                detenido = false
            )
        }

        val origen = leerCatalogo(clienteId, sedeOrigenId)
        val destino = leerCatalogo(clienteId, sedeDestinoId)
        val huella = construirHuella(destino)
        val actorUid = auth.currentUser?.uid.orEmpty()
        val actorEmail = auth.currentUser?.email.orEmpty()
        val jobRef = FarmadonPaths.farmacia(db, clienteId)
            .collection("importaciones_catalogo")
            .document()
        registrarInicioJob(
            jobRef = jobRef,
            sedeOrigenId = sedeOrigenId,
            sedeOrigenNombre = sedeOrigenNombre,
            sedeDestinoId = sedeDestinoId,
            sedeDestinoNombre = sedeDestinoNombre,
            seleccionados = idsSeleccionados.size,
            actorUid = actorUid,
            actorEmail = actorEmail
        )

        var omitidos = 0
        val detallesOmitidos = mutableListOf<String>()
        val planes = mutableListOf<Pair<ProductoImportable, String>>()
        val documentosPorId = origen.associateBy { it.id }
        idsSeleccionados.forEach { id ->
            val doc = documentosPorId[id]
            if (doc == null) {
                omitidos++
                detallesOmitidos += "Un producto seleccionado ya no está en la sede de origen."
                return@forEach
            }
            val producto = ImportarCatalogoContrato.desdeDocumento(doc) ?: run {
                omitidos++
                detallesOmitidos += "Una ficha seleccionada ya no se puede leer."
                return@forEach
            }
            val identidad = ImportarCatalogoContrato.claveIdentidad(producto)
            val estado = ImportarCatalogoContrato.estado(
                producto = producto,
                identidad = identidad,
                destinoPorCodigo = huella.porCodigo,
                identidadesDestino = huella.identidades
            )
            if (estado != EstadoProductoImportacion.NUEVO) {
                omitidos++
                detallesOmitidos += "${producto.nombre}: ${motivoNoImportable(estado)}"
                return@forEach
            }
            planes += producto to identidad
        }

        var creados = 0
        var fallidos = 0
        var detenido = false
        val detallesFallos = mutableListOf<String>()
        onProgreso(ProgresoImportacion(0, planes.size, 0, omitidos, 0))

        for ((indice, plan) in planes.withIndex()) {
            if (debeDetener()) {
                detenido = true
                break
            }
            coroutineContext.ensureActive()
            val (producto, identidad) = plan
            val destinoId = "imp_${sedeOrigenId}_${producto.id}"
            try {
                val resultado = creadorProductos.guardarProductoIdempotente(
                    producto = ImportarCatalogoContrato.productoInventario(producto, clienteId),
                    sucursalId = sedeDestinoId,
                    permitirParecido = false,
                    idBorrador = destinoId,
                    configuracionImportacion = ImportarCatalogoContrato.configuracionImportacion(
                        producto = producto,
                        sedeOrigenId = sedeOrigenId,
                        sedeOrigenNombre = sedeOrigenNombre
                    )
                )
                if (resultado.yaExistia) {
                    omitidos++
                    detallesOmitidos += "${producto.nombre}: ya existe en esta sede."
                } else {
                    creados++
                    huella.identidades += identidad
                    ImportarCatalogoContrato.codigos(producto).forEach { codigo ->
                        huella.porCodigo.putIfAbsent(codigo, identidad)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: IdentidadParecidaException) {
                fallidos++
                detallesFallos += "${producto.nombre}: ${e.message ?: "Ya existe una ficha parecida."}"
            } catch (e: Exception) {
                fallidos++
                detallesFallos += "${producto.nombre}: ${e.message ?: "No se pudo crear."}"
                Log.w(TAG, "No se pudo importar ${producto.nombre}: ${e.message}", e)
            }
            onProgreso(
                ProgresoImportacion(
                    hechos = indice + 1,
                    total = planes.size,
                    creados = creados,
                    omitidos = omitidos,
                    fallidos = fallidos
                )
            )
            // Solo es una parada real si queda algún producto por procesar.
            if (indice + 1 < planes.size && debeDetener()) {
                detenido = true
                break
            }
        }

        val resultado = ResultadoImportacion(
            total = planes.size,
            creados = creados,
            omitidos = omitidos,
            fallidos = fallidos,
            detallesFallos = detallesFallos.take(10),
            detallesOmitidos = detallesOmitidos.take(10),
            detenido = detenido
        )
        registrarFinJob(jobRef, resultado)
        return resultado
    }

    private suspend fun validarSedes(
        clienteId: String,
        sedeOrigenId: String,
        sedeDestinoId: String
    ) {
        if (sedeOrigenId == sedeDestinoId) {
            throw IllegalArgumentException("La sede de origen y la sede destino deben ser distintas.")
        }
        if (sedeDestinoId == "principal") {
            val destino = FarmadonPaths.sucursal(db, clienteId, sedeDestinoId)
                .get(Source.SERVER)
                .await()
            if (destino.exists() && destino.getBoolean("activa") == false) {
                throw IllegalStateException(
                    "La Sede Principal está en mantenimiento. Reactívala antes de importar."
                )
            }
        } else {
            val destino = FarmadonPaths.sucursal(db, clienteId, sedeDestinoId)
                .get(Source.SERVER)
                .await()
            if (!destino.exists()) {
                throw IllegalStateException(
                    "La sede destino ya no existe. Actualiza la sesión y vuelve a intentarlo."
                )
            }
            if (destino.getBoolean("activa") == false) {
                throw IllegalStateException(
                    "La sede destino está en mantenimiento. Reactívala antes de importar."
                )
            }
        }
        if (sedeOrigenId != "principal") {
            val origen = FarmadonPaths.sucursal(db, clienteId, sedeOrigenId)
                .get(Source.SERVER)
                .await()
            if (!origen.exists()) {
                throw IllegalStateException(
                    "La sede de origen ya no existe. Elige otra sede para traer el catálogo."
                )
            }
        }
    }

    private suspend fun leerCatalogo(
        clienteId: String,
        sedeId: String
    ): List<DocumentSnapshot> =
        FarmadonPaths.inventario(db, clienteId, sedeId)
            .get(Source.SERVER)
            .await()
            .documents

    private suspend fun nombreDeSede(clienteId: String, sedeId: String): String {
        if (sedeId == "principal") {
            val doc = FarmadonPaths.sucursal(db, clienteId, sedeId)
                .get(Source.SERVER)
                .await()
            return doc.getString("nombre")?.trim().orEmpty().ifBlank { "Sede Principal" }
        }
        val doc = FarmadonPaths.sucursal(db, clienteId, sedeId)
            .get(Source.SERVER)
            .await()
        return doc.getString("nombre")?.trim().orEmpty().ifBlank { "Sede" }
    }

    private fun construirHuella(documentos: List<DocumentSnapshot>): HuellaDestino {
        val porCodigo = mutableMapOf<String, String>()
        val identidades = mutableSetOf<String>()
        documentos.forEach { doc ->
            val producto = ImportarCatalogoContrato.desdeDocumento(doc) ?: return@forEach
            val identidad = ImportarCatalogoContrato.claveIdentidad(producto)
            identidades += identidad
            ImportarCatalogoContrato.codigos(producto).forEach { codigo ->
                porCodigo.putIfAbsent(codigo, identidad)
            }
        }
        return HuellaDestino(porCodigo = porCodigo, identidades = identidades)
    }

    private fun presentacionVisible(producto: ProductoImportable): String {
        val principal = producto.presentaciones.firstOrNull {
            it.presentacionId == producto.presentacionPrincipalId
        } ?: producto.presentaciones.firstOrNull()
        val nombreGuardado = principal?.nombre?.trim().orEmpty()
        if (nombreGuardado.isNotBlank()) return nombreGuardado
        val empaque = principal?.empaque?.ifBlank { producto.empaque } ?: producto.empaque
        val cantidad = principal?.cantidad?.takeIf { it > 0.0 }
        val unidad = principal?.unidadMedida?.ifBlank { producto.contenidoUnidad } ?: producto.contenidoUnidad
        return buildList {
            if (empaque.isNotBlank()) add(empaque)
            if (cantidad != null) add(cantidadTexto(cantidad))
            if (unidad.isNotBlank()) add(unidad)
        }.joinToString(" · ")
    }

    private fun cantidadTexto(cantidad: Double): String =
        if (cantidad % 1.0 == 0.0) cantidad.toLong().toString()
        else java.math.BigDecimal.valueOf(cantidad).stripTrailingZeros().toPlainString()

    private fun motivoNoImportable(estado: EstadoProductoImportacion): String = when (estado) {
        EstadoProductoImportacion.YA_EXISTE -> "ya existe en esta sede."
        EstadoProductoImportacion.CONFLICTO -> "su código ya pertenece a otro producto."
        EstadoProductoImportacion.PAUSADO -> "está pausado en la sede de origen."
        EstadoProductoImportacion.INCOMPLETO -> "la ficha de origen está incompleta."
        EstadoProductoImportacion.NUEVO -> ""
    }

    private suspend fun registrarInicioJob(
        jobRef: com.google.firebase.firestore.DocumentReference,
        sedeOrigenId: String,
        sedeOrigenNombre: String,
        sedeDestinoId: String,
        sedeDestinoNombre: String,
        seleccionados: Int,
        actorUid: String,
        actorEmail: String
    ) {
        try {
            jobRef.set(
                mapOf(
                    "sedeOrigenId" to sedeOrigenId,
                    "sedeOrigenNombre" to sedeOrigenNombre,
                    "sedeDestinoId" to sedeDestinoId,
                    "sedeDestinoNombre" to sedeDestinoNombre,
                    "seleccionados" to seleccionados,
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "estado" to "EN_PROCESO",
                    "iniciadoEn" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo registrar el inicio de la importación: ${e.message}", e)
        }
    }

    private suspend fun registrarFinJob(
        jobRef: com.google.firebase.firestore.DocumentReference,
        resultado: ResultadoImportacion
    ) {
        try {
            val estado = when {
                resultado.detenido -> "DETENIDO"
                resultado.fallidos > 0 -> "PARCIAL"
                else -> "COMPLETADO"
            }
            jobRef.update(
                mapOf(
                    "estado" to estado,
                    "total" to resultado.total,
                    "creados" to resultado.creados,
                    "omitidos" to resultado.omitidos,
                    "fallidos" to resultado.fallidos,
                    "finalizadoEn" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo cerrar la auditoría de importación: ${e.message}", e)
        }
    }
}
