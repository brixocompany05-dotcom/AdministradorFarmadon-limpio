package com.app.administradorfarmadon.inventario.crearproductogeneral.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Repositorio Enterprise de Creación de Productos en Cloud Firestore.
 * Garantiza aislamiento estricto por cliente, transacciones atómicas y compatibilidad 100% de esquema.
 * Blindaje anti-carrera: el código de barras se verifica DENTRO de la transacción vía índice atómico.
 */
class CrearProductoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "CrearProductoRepo"
    }

    /**
     * Busca si un código ya existe en la farmacia (feedback rápido fuera de transacción).
     * Fuente única: CodigoBarraHelper.buscarDuplicadoOutside
     */
    suspend fun buscarProductoPorCodigoBarras(clienteId: String, codigoBarras: String, sucursalId: String = ""): Pair<String, String>? {
        val effectiveSucursalId = sucursalId.ifBlank { SessionManager.sucursalIdEfectiva }
        return CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoBarras, "", effectiveSucursalId)
    }

    suspend fun verificarCodigoBarrasExistente(clienteId: String, codigoBarras: String, sucursalId: String = ""): Boolean {
        return buscarProductoPorCodigoBarras(clienteId, codigoBarras, sucursalId) != null
    }

    suspend fun guardarProducto(
        producto: ProductoInventario,
        sucursalId: String = "",
        permitirParecido: Boolean = false,
        onFase: (FaseVerificacion) -> Unit = {}
    ): String {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), NO el uid de auth.
        // El uid de Firebase Auth (auth_xxx) es distinto al RUC por diseño; compararlos
        // como si fueran la misma entidad producía una falsa alarma de "sesión no coincide"
        // y bloqueaba a dueños legítimos al crear productos.
        val clienteIdSesion = SessionManager.clienteIdGarantizado
        if (clienteIdSesion.isBlank()) {
            throw IllegalStateException("No tienes una farmacia asignada. Tu cuenta aún no fue activada por BRIXO o hubo un error de sesión. Contacta a soporte.")
        }
        // El producto debe pertenecer a la farmacia de la sesión. Si viene sin clienteId
        // lo anclamos a la sesión; si viene con uno distinto, es un intento real de
        // escribir en otra farmacia y se bloquea (aislamiento verdadero, no maquillado).
        val clienteId = if (producto.clienteId.isBlank()) clienteIdSesion else producto.clienteId
        if (clienteId != clienteIdSesion) throw SecurityException("Aislamiento entre farmacias: el producto no pertenece a tu farmacia.")
        if (producto.nombre.isBlank()) throw IllegalArgumentException("El nombre del producto es obligatorio.")

        val actorUid = auth.currentUser?.uid.orEmpty()
        val actorEmail = auth.currentUser?.email.orEmpty()
        val effectiveSucursalId = sucursalId.ifBlank { SessionManager.sucursalIdEfectiva }

        onFase(FaseVerificacion.FICHA)

        val catSolicitada = producto.categoriaNombre.trim()
        val empFinal = producto.empaque.trim()
        // Blindaje de coherencia: envase + unidad deben pertenecer a la misma familia
        val uniTemp = producto.contenidoUnidad.ifBlank {
            val (_, u) = com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques.separarContenidoYUnidad(producto.medidaConcentracion)
            u
        }
        if (empFinal.isNotBlank() && uniTemp.isNotBlank()) {
            val fam = com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques.detectarFamiliaFisica(empFinal, uniTemp)
            val empOk2 = fam.empaquesCompatibles.any { it.equals(empFinal, ignoreCase = true) }
            val uniOk2 = fam.unidadesCompatibles.any { it.equals(uniTemp, ignoreCase = true) }
            if (!empOk2 || !uniOk2) {
                throw IllegalArgumentException("Envase '$empFinal' no combina con unidad '$uniTemp'. Usa: ${fam.empaquesCompatibles.take(3).joinToString(", ")} para $uniTemp.")
            }
        }
        // Fraccionamiento: Cajas y Blísteres SÍ pueden fraccionarse (venta por pastillas/blísteres).
        // Los envases indivisibles (Botellas, Tubos, Sprays, Goteros, Ampollas) se bloquean.
        if (producto.permiteFraccionar && empFinal.isNotBlank() && CatalogoEmpaques.esEmpaqueIndivisible(empFinal)) {
            throw IllegalArgumentException("'$empFinal' es un envase indivisible: no se puede vender fraccionado por unidades sueltas. Cambia a Caja, Blíster o Frasco si vendes en fracciones.")
        }
        val (cantFromConcentracion, unitFromConcentracion) = CatalogoEmpaques.separarContenidoYUnidad(producto.medidaConcentracion)
        val cantVal = producto.contenido.ifBlank { cantFromConcentracion }
        val unidadVal = producto.contenidoUnidad.ifBlank { unitFromConcentracion }
        val slugVal = producto.nombre.trim().lowercase().replace("\\s+".toRegex(), "-")

        // CONTRATO DE NACIMIENTO: envase, contenido y unidad son obligatorios.
        // Nunca debe nacer un producto con valores vacíos o "N/A" que contaminen otros módulos.
        // Se valida ANTES de cualquier escritura (categoría y transacción final).
        if (producto.empaque.trim().isBlank()) {
            throw IllegalArgumentException("Elige el envase (empaque) del producto.")
        }
        if (cantVal.isBlank()) {
            throw IllegalArgumentException("Indica el contenido (cantidad) del producto.")
        }
        if (unidadVal.isBlank()) {
            throw IllegalArgumentException("Elige la unidad de medida del producto.")
        }

        onFase(FaseVerificacion.SIN_DUPLICADOS)

        // Validación rápida fuera de transacción (UX) —” el blindaje real está DENTRO de la transacción
        val codLimpioPrevio = CodigoBarraHelper.limpiar(producto.codigoBarras)
        if (codLimpioPrevio.isNotBlank()) {
            val existente = buscarProductoPorCodigoBarras(clienteId, producto.codigoBarras, effectiveSucursalId)
            if (existente != null) {
                throw IllegalArgumentException("El código de barras '${producto.codigoBarras}' ya está asignado a '${existente.second}'.")
            }
        }

        // GEMELOS JAMÁS (raíz): candidatos por red difusa determinística, que
        // encuentra cualquier typo de 1-2 letras sin importar dónde esté, más la
        // presentación exacta para fichas viejas sin claves difusas. La
        // comparación fina decide: solo la clave exacta bloquea; los typos
        // preguntan con la verdad a la vista; presentación distinta jamás se toca.
        val claveIdentidadNueva = IdentidadProductoHelper
            .claveIdentidad(producto.nombre, empFinal, cantVal, unidadVal, producto.medidaConcentracion)
        val candidatosIdentidad = try {
            IdentidadProductoHelper.buscarCandidatosIdentidad(
                db = db,
                clienteId = clienteId,
                sucursalId = effectiveSucursalId,
                nombre = producto.nombre,
                empaque = empFinal,
                contenido = cantVal,
                unidad = unidadVal,
                medida = producto.medidaConcentracion
            )
        } catch (e: Exception) {
            throw IllegalArgumentException(
                e.message ?: "No se pudo verificar el inventario. Revisa tu conexión."
            )
        }
        val coincidenciaIdentidad = IdentidadProductoHelper.mejorCoincidencia(
            nombre = producto.nombre, empaque = empFinal, contenido = cantVal,
            unidad = unidadVal, medida = producto.medidaConcentracion,
            candidatos = candidatosIdentidad
        )
        if (coincidenciaIdentidad != null) {
            if (IdentidadProductoHelper.esBloqueante(coincidenciaIdentidad.clase)) {
                throw IllegalArgumentException(IdentidadProductoHelper.gemeloMensaje(coincidenciaIdentidad.similar))
            }
            if (!permitirParecido) {
                throw IdentidadParecidaException(coincidenciaIdentidad.similar)
            }
        }

        onFase(FaseVerificacion.CATEGORIA)

        // CONTRATO DE NACIMIENTO: la categoría es obligatoria y se resuelve a su
        // canónica (una por llave): "Cremas"/"cremas"/"Crema" caen a la misma.
        // Se hace DESPUÉS de validar ficha y duplicados: un producto rechazado
        // ya no deja una categoría huérfana. Transacción idempotente (doc id =
        // llave): dos terminales a la vez terminan con una sola categoría.
        if (producto.categoriaNombre.trim().isBlank()) {
            throw IllegalArgumentException("Elige la categoría del producto (es obligatoria).")
        }
        val (catId, catFinal) = try {
            db.runTransaction { tx ->
                com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
                    .resolverOCrearEnTransaccion(tx, db, clienteId, catSolicitada)
            }.await()
        } catch (e: Exception) {
            throw IllegalArgumentException(
                e.message ?: "No se pudo registrar la categoría. Revisa tu conexión."
            )
        }
        val etiquetasList = listOf(catFinal, empFinal, producto.tipoProducto).filter { it.isNotBlank() }

        val inventarioRef = FarmadonPaths.inventario(db, clienteId, effectiveSucursalId)

        val nuevoDocRef = inventarioRef.document()
        val productoId = nuevoDocRef.id
        // Código interno: si el usuario no escanea uno, el sistema crea un código único (FMD-…)
        // para que la etiqueta se pueda imprimir y el escáner encuentre el producto.
        val codLimpio = CodigoBarraHelper.limpiar(producto.codigoBarras).ifBlank {
            CodigoBarraHelper.generarCodigoInternoUnico(db, clienteId)
        }
        // Longitud apta para el lector: se rechaza antes de tocar Firestore (R15).
        CodigoBarraHelper.problemaDeLongitud(codLimpio)?.let { throw IllegalArgumentException(it) }
        val esGeneral = producto.tipoProducto.trim().equals("GENERAL", ignoreCase = true)
        val principioActivoFinal = if (esGeneral) "" else producto.principioActivo.trim()
        val requiereRecetaFinal = if (esGeneral) false else producto.requiereReceta
        val esRefrigeradoFinal = if (esGeneral) false else producto.esRefrigerado
        val clasificacionControlFinal = if (esGeneral) "VENTA_LIBRE" else if (requiereRecetaFinal) "CONTROLADO" else "VENTA_LIBRE"
        val tempAlmacenamientoFinal = if (esRefrigeradoFinal) "REFRIGERACION" else "AMBIENTE"

        // Etiqueta buscadora coherente: nombre + principio activo + contenido + unidad + código
        val nombreBuscado = producto.nombre.trim().lowercase()
        val contenidoBuscado = cantVal.trim().lowercase()
        val unidadBuscada = unidadVal.trim().lowercase()
        val busquedaIndice = listOf(
            nombreBuscado,
            principioActivoFinal.lowercase(),
            "$contenidoBuscado$unidadBuscada",
            "$contenidoBuscado $unidadBuscada",
            codLimpio.lowercase()
        ).filter { it.isNotBlank() }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
        val busquedaTokens = BusquedaTokensHelper.generarTokens(busquedaIndice)
        val cantBaseNum = (cantVal.replace(',', '.').toDoubleOrNull()?.toInt() ?: cantVal.toIntOrNull() ?: 1).coerceAtLeast(1)
        val nombrePresBase = if (cantBaseNum > 1 && empFinal.isNotBlank()) "$empFinal x $cantBaseNum" else empFinal.ifBlank { "Unidad" }

        // Payload 100% canónico, ordenado y compatible con todos los módulos de inventario, ventas y edición
        val payload = linkedMapOf<String, Any>(
            "id" to productoId,
            "indice" to productoId,
            "presentacionPrincipalId" to productoId,
            "clienteId" to clienteId,
            "farmaciaId" to clienteId,
            "sucursalId" to effectiveSucursalId,
            "nombre" to producto.nombre.trim(),
            "slug" to slugVal,
            "principioActivo" to principioActivoFinal,
            "codigo" to codLimpio,
            "codigoBarras" to codLimpio,
            "tieneCodigoBarra" to codLimpio.isNotBlank(),
            "codigosSecundarios" to emptyList<String>(),
            "tipoProducto" to if (esGeneral) "GENERAL" else "MEDICAMENTO",
            "categoriaId" to catId,
            "categoriaNombre" to catFinal,
            "categoriaPrincipal" to catFinal,
            "categoriasLista" to listOf(catFinal),
            "etiquetas" to etiquetasList,
            "proveedorId" to producto.proveedorId.trim(),
            "proveedorNombre" to producto.proveedorNombre.trim(),
            "proveedor" to producto.proveedorNombre.trim(),
            "proveedorBaseNombre" to producto.proveedorNombre.trim(),
            "empaque" to empFinal,
            "contenido" to cantVal,
            "contenidoUnidad" to unidadVal,
            "concentracion" to producto.medidaConcentracion.trim(),
            "concentracionUnidad" to unidadVal,
            "medidaConcentracion" to producto.medidaConcentracion.trim(),
            "unidadBase" to (if (unidadVal.isNotBlank()) unidadVal else empFinal),
            "unidadVisualInventario" to empFinal,
            "requiereReceta" to requiereRecetaFinal,
            "esRefrigerado" to esRefrigeradoFinal,
            "temperaturaAlmacenamiento" to tempAlmacenamientoFinal,
            "clasificacionControl" to clasificacionControlFinal,
            "sugerenciasEnvase" to CatalogoEmpaques.obtenerEmpaquesCompatibles(empFinal, unidadVal),
            "sugerenciasPerfil" to CatalogoEmpaques.obtenerUnidadesCompatibles(empFinal, unidadVal),
            "ubicacion" to "",
            "stock" to 0.0,
            "stockTotal" to 0.0,
            "stockMinimo" to 0.0,
            "stockMinimoBase" to 0.0,
            "vencimientoMasCercano" to "",
            "diasAlertaVencimiento" to 90,
            "fefoAutomatico" to true,
            "precioCompra" to 0.0,
            "activo" to true,
            "permiteFraccionar" to producto.permiteFraccionar,
            "estado" to "ACTIVO",
            // Presentación base por defecto (formato físico real: ej. Botella, o Caja x 100)
            "presentaciones" to listOf(
                mapOf(
                    "presentacionId" to productoId,
                    "nombre" to nombrePresBase,
                    "empaque" to empFinal,
                    "cantidad" to cantBaseNum,
                    "unidadMedida" to unidadVal.ifBlank { empFinal },
                    "codigoBarras" to codLimpio,
                    "precioventa" to 0.0
                )
            ),
            "busquedaIndice" to busquedaIndice,
            "busquedaTokens" to busquedaTokens,
            // Identidad canónica de la ficha: permite liberar el candado al
            // eliminar y reconstruir el índice sin recalcular desde campos rotos.
            "identidadClave" to claveIdentidadNueva,
            "identidadFuzzy" to IdentidadProductoHelper.clavesFuzzy(producto.nombre),
            "identidadVersion" to 1,
            "creadoEn" to FieldValue.serverTimestamp(),
            "creadoEl" to FieldValue.serverTimestamp(),
            "creadoPor" to actorUid,
            "actualizadoEn" to FieldValue.serverTimestamp()
        )

        onFase(FaseVerificacion.GUARDANDO)

        db.runTransaction { tx ->
            // Identidad: dos terminales creando el mismo producto (aunque lo
            // escriban distinto) → uno gana, el otro recibe la verdad.
            IdentidadProductoHelper
                .verificarIdentidadUnicidadEnTransaccion(
                    tx, db, clienteId, effectiveSucursalId, claveIdentidadNueva, productoId
                )

            // BLINDAJE ATÓMICO código de barras vía índice
            if (codLimpio.isNotBlank()) {
                CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codLimpio, productoId)
            }

            tx.set(nuevoDocRef, payload)

            // Índices atómicos para futuras verificaciones sin carrera
            IdentidadProductoHelper
                .crearIndiceIdentidadEnTransaccion(
                    tx, db, clienteId, effectiveSucursalId, claveIdentidadNueva, productoId, producto.nombre.trim()
                )
            if (codLimpio.isNotBlank()) {
                CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codLimpio, productoId, producto.nombre.trim())
            }

            val auditLocalRef = FarmadonPaths.auditoria(db, clienteId, effectiveSucursalId).document()

            tx.set(auditLocalRef, hashMapOf(
                "evento" to "CREACION_PRODUCTO",
                "productoId" to productoId,
                "productoNombre" to producto.nombre.trim(),
                "tipoProducto" to producto.tipoProducto,
                "categoriaNombre" to catFinal,
                "actorUid" to actorUid,
                "actorEmail" to actorEmail,
                "fecha" to FieldValue.serverTimestamp()
            ))

            val ahoraMs = HoraServidor.ahoraMs()
            val kardexRef = FarmadonPaths.movimientos(db, clienteId, effectiveSucursalId).document("creacion_$productoId")
            tx.set(kardexRef, mapOf(
                "id" to kardexRef.id,
                "tipo" to "CREACION_PRODUCTO",
                "productoId" to productoId,
                "productoNombre" to producto.nombre.trim(),
                "empaque" to empFinal,
                "empaqueComercial" to empFinal,
                "cantidad" to 0.0,
                "cantidadTotal" to 0.0,
                "cantidadComercial" to 0.0,
                "costoTotal" to 0.0,
                "referenciaNumero" to "Alta de Catálogo",
                "motivo" to "Creación de producto nuevo en catálogo",
                "notas" to "Registrado en categoría: $catFinal",
                "usuarioNombre" to SessionManager.nombreUsuario.ifBlank { "Administrador" },
                "usuarioEmail" to (actorEmail.ifBlank { SessionManager.email }),
                "origen" to "CREACION_PRODUCTO",
                "fecha" to FieldValue.serverTimestamp(),
                "fechaMs" to ahoraMs
            ))
        }.await()

        Log.d(TAG, "Producto creado exitosamente con ID: $productoId en cliente: $clienteId sucursal: $effectiveSucursalId")
        return productoId
    }

}
