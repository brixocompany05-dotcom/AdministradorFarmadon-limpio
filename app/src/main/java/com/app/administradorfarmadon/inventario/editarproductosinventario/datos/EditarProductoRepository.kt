package com.app.administradorfarmadon.inventario.editarproductosinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProductoMaestroRepository
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockFisicoTotalUnidades
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.requiereRecetaSegunClasificacion
import com.app.administradorfarmadon.inventario.compartido.logica.resolverClasificacionControl
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarContrato
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.ProductoFichaSnapshot
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Repositorio de Edición de Producto en Cloud Firestore (Enterprise SaaS).
 * Garantiza aislamiento estricto por cliente, transacciones atómicas y compatibilidad 100% de esquema.
 * Blindaje anti-carrera vía índice atómico de códigos.
 */
data class DatosProductoEdicion(
    val producto: MoldeProductos,
    val tieneHistorialFisico: Boolean,
    val stockFisico: Double,
    val versionEdicion: Long = 0L,
    /**
     * Condición comercial guardada en el documento (COMERCIAL/GENERICO).
     * Viaja aparte porque [MoldeProductos] no la lleva: sin ella, abrir y
     * guardar una edición la vaciaba en la ficha.
     */
    val condicionComercial: String = "",
    val clasificacionControl: String = ""
)

/**
 * Ficha vigente que otro guardó mientras esta persona editaba.
 *
 * Lleva solo los campos de la operación de edición (la misma forma que el
 * formulario) más la versión vigente, para que quien recibe el conflicto
 * actualice su pantalla con la verdad sin adivinar nada.
 *
 * @param fichaActual Valores vigentes de la ficha en el servidor.
 * @param versionActual Versión vigente de la ficha en el servidor.
 */
data class EstadoActualEdicion(
    val fichaActual: ProductoFichaSnapshot,
    val versionActual: Long
)

/**
 * Lee la versión de ficha guardada, tolerando fichas antiguas.
 *
 * Las fichas creadas antes del control de concurrencia no traen la llave:
 * valen 0, igual que una ficha recién nacida. Cualquier valor no numérico
 * también vale 0 en vez de romper la lectura.
 *
 * @param valorCrudo Valor crudo de la llave en el documento (puede faltar).
 * @return Versión guardada, o 0 si falta o no es número.
 */
internal fun versionFichaDe(valorCrudo: Any?): Long =
    (valorCrudo as? Number)?.toLong() ?: 0L

/**
 * Decide si otro cambió la ficha desde que esta persona la abrió.
 *
 * La comparación ocurre dentro de la transacción final, contra la versión
 * vigente del servidor: si difiere de la que la persona abrió, su copia
 * está vieja y guardar pisaría el cambio ajeno.
 *
 * @param versionEsperada Versión que la persona abrió para editar.
 * @param versionActual Versión vigente en el servidor ahora mismo.
 * @return Verdadero si otro guardó en el medio y hay que rechazar.
 */
internal fun hayConflictoEdicion(versionEsperada: Long, versionActual: Long): Boolean =
    versionEsperada != versionActual

/**
 * Aviso honesto del conflicto de edición, en palabras de persona.
 *
 * Explica qué pasó sin inventar quién lo hizo, aclara que lo de esta
 * persona no se guardó y dice el siguiente paso. Reutiliza la forma única
 * de aviso ([TraductorErroresHumanos.AvisoHumano]).
 *
 * @param estado Estado vigente que ganó (el que guardó primero).
 * @return Aviso listo para mostrar.
 */
internal fun avisoConflictoEdicion(estado: EstadoActualEdicion): TraductorErroresHumanos.AvisoHumano {
    val nombreVigente = estado.fichaActual.nombre.trim()
    val detalleNombre = if (nombreVigente.isNotBlank()) " (ahora dice '$nombreVigente')" else ""
    return TraductorErroresHumanos.AvisoHumano(
        causa = "Otra persona o terminal guardó esta ficha mientras la editabas$detalleNombre. " +
            "Tus cambios no se guardaron para no borrar los suyos.",
        siguientePaso = "Revisa la ficha actualizada y vuelve a escribir tus cambios."
    )
}

/**
 * Conflicto de edición: otro guardó la ficha primero.
 *
 * No es un error de fierros: la transacción se aborta a propósito para no
 * pisar el cambio ajeno. Lleva el estado vigente para que la pantalla se
 * actualice con la verdad.
 *
 * @param estadoActual Estado vigente que ganó (el que guardó primero).
 */
class ConflictoEdicionException(
    val estadoActual: EstadoActualEdicion
) : Exception(avisoConflictoEdicion(estadoActual).texto())

/**
 * Resuelve la sede de la sesión para editar, sin inventar ninguna (dueña única, R25).
 *
 * Es el único lugar que decide con qué sede se lee y se guarda la edición: si
 * falta la farmacia o la sede de la sesión, devuelve el fallo honesto (causa +
 * siguiente paso) para que la operación se detenga antes de tocar la nube. Nunca
 * devuelve una sede inventada: "principal" solo vale si la sesión la trae guardada.
 *
 * @param clienteId Farmacia pedida por quien llama.
 * @param clienteSesion Farmacia de la sesión activa.
 * @param sucursalTest Sede de prueba (solo pruebas; null en producción).
 * @param sucursalGuardada Sede guardada en la sesión.
 * @return La sede de sesión, o el fallo honesto si falta contexto.
 */
internal fun resolverSedeSesionEdicion(
    clienteId: String,
    clienteSesion: String,
    sucursalTest: String?,
    sucursalGuardada: String
): Result<String> {
    if (clienteSesion.isBlank()) {
        return Result.failure(IllegalStateException(TraductorErroresHumanos.sesionNoValida().texto()))
    }
    if (clienteId != clienteSesion) {
        return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
    }
    val sede = sucursalTest ?: sucursalGuardada
    if (sede.isBlank()) {
        return Result.failure(IllegalStateException(TraductorErroresHumanos.sesionNoValida().texto()))
    }
    return Result.success(sede)
}

class EditarProductoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "EditarProductoRepo"
    }

    /**
     * Carga la ficha de un producto para editarla.
     *
     * Valida la sesión (farmacia y sede) antes de tocar la nube: sin contexto no
     * lee nada y devuelve el error honesto con su siguiente paso. La sede usada es
     * la de la sesión, nunca una inventada.
     *
     * @param clienteId Farmacia que pide la ficha.
     * @param productoId Producto a cargar.
     * @return La ficha con su historial, stock y versión de edición, o el fallo honesto.
     */
    suspend fun cargarProducto(clienteId: String, productoId: String): Result<DatosProductoEdicion> {
        return try {
            if (clienteId.isBlank() || productoId.isBlank()) {
                return Result.failure(IllegalArgumentException("Identificador de farmacia o producto no válido."))
            }
            // R1: sin farmacia/sede de sesión no se lee nada (cero sede inventada).
            val sedeSesion = resolverSedeSesionEdicion(
                clienteId = clienteId,
                clienteSesion = SessionManager.clienteIdGarantizado,
                sucursalTest = SessionManager.testSucursalId,
                sucursalGuardada = SessionManager.sucursalId
            ).getOrElse { return Result.failure(it) }

            val doc = FarmadonPaths.inventario(db, clienteId, sedeSesion).document(productoId)
                .get()
                .await()

            if (!doc.exists()) {
                return Result.failure(IllegalStateException("El producto no existe en el inventario de esta farmacia."))
            }

            val producto = ProductoParser.parseToMolde(doc)
                ?: return Result.failure(IllegalStateException("No se pudo leer el producto."))

            val stockDoc = (doc.get("stock") as? Number)?.toDouble() ?: (doc.get("totalStock") as? Number)?.toDouble() ?: 0.0
            // Existencias y lotes reales: eso sí congela la identidad.
            val stockYLotes = stockDoc > 0.001 ||
                producto.stockDisponibleFisico > 0.0 ||
                producto.stockFisicoTotalUnidades > 0.0 ||
                producto.lotes.isNotEmpty()
            val selloActividad = doc.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD) == true

            // El alta del producto NO es historia: nace con un movimiento de
            // creación de cantidad cero. Solo ventas, compras, ajustes o stock
            // real congelan la identidad (R13). Sin existencias se mira el
            // Kardex; si lo único que hay es el alta, se retira el sello viejo
            // que dejó la ficha bloqueada desde el día uno.
            var tieneHistorialFisico = stockYLotes || selloActividad
            if (!stockYLotes) {
                val tipos = tiposDeMovimiento(clienteId, sedeSesion, productoId)
                tieneHistorialFisico = when {
                    // No se pudo comprobar: se respeta el sello, nunca se abre de más.
                    tipos == null -> selloActividad
                    ActividadProductoHelper.hayActividadReal(tipos) -> {
                        if (!selloActividad) sellarActividad(clienteId, sedeSesion, productoId)
                        true
                    }
                    // Sin movimientos no hay prueba de lo contrario: se respeta el sello.
                    tipos.isEmpty() -> selloActividad
                    else -> {
                        if (selloActividad) limpiarSelloActividad(clienteId, sedeSesion, productoId)
                        false
                    }
                }
            }

            val stockReal = maxOf(stockDoc, producto.stockDisponibleFisico, producto.stockFisicoTotalUnidades)
            val versionEdicion = versionFichaDe(doc.get(EditarContrato.CAMPO_FICHA_VERSION))
            val condicionComercialDoc = CatalogoFarmaceutico
                .normalizarCondicionComercial(doc.getString("condicionComercial").orEmpty())
            val clasificacionControlDoc = doc.getString("clasificacionControl").orEmpty().trim().uppercase()

            Result.success(
                DatosProductoEdicion(
                    producto = producto,
                    tieneHistorialFisico = tieneHistorialFisico,
                    stockFisico = stockReal,
                    versionEdicion = versionEdicion,
                    condicionComercial = condicionComercialDoc,
                    clasificacionControl = clasificacionControlDoc
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error cargando producto: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lee los tipos de los movimientos del producto.
     *
     * Se piden con tope: el alta es un solo documento y cualquier actividad real
     * del producto aparece en la misma página. Devuelve `null` cuando no se pudo
     * consultar, para que quien decide respete el sello en vez de abrir de más.
     *
     * @param clienteId Farmacia del producto.
     * @param sucursalId Sede honesta de la sesión.
     * @param productoId Producto consultado.
     * @return Tipos de movimiento leídos, o null si falló la lectura.
     */
    private suspend fun tiposDeMovimiento(
        clienteId: String,
        sucursalId: String,
        productoId: String
    ): List<String>? = try {
        FarmadonPaths.movimientos(db, clienteId, sucursalId)
            .whereEqualTo("productoId", productoId)
            .limit(20)
            .get()
            .await()
            .documents
            .map { it.getString("tipo").orEmpty() }
    } catch (e: Exception) {
        Log.w(TAG, "No se pudieron leer los movimientos de $productoId: ${e.message}")
        null
    }

    /**
     * Sella la marca de actividad cuando hay historia de verdad.
     *
     * Un fallo se registra y no rompe la carga: la próxima apertura lo reintenta.
     *
     * @param clienteId Farmacia del producto.
     * @param sucursalId Sede de la sesión.
     * @param productoId Producto con actividad comprobada.
     */
    private suspend fun sellarActividad(clienteId: String, sucursalId: String, productoId: String) {
        try {
            FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)
                .update(ActividadProductoHelper.marcaActividadMap())
                .await()
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo sellar la marca de actividad en $productoId: ${e.message}")
        }
    }

    /**
     * Retira el sello que dejó el alta cuando se comprobó que no hubo actividad.
     *
     * Corrige la ficha que quedó congelada solo por su movimiento de creación,
     * para que su identidad se pueda editar desde el primer día.
     *
     * @param clienteId Farmacia del producto.
     * @param sucursalId Sede de la sesión.
     * @param productoId Producto sin actividad real.
     */
    private suspend fun limpiarSelloActividad(clienteId: String, sucursalId: String, productoId: String) {
        try {
            FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)
                .update(ActividadProductoHelper.mapaSinActividad())
                .await()
            Log.d(TAG, "Sello de actividad retirado en $productoId: su única historia es el alta")
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo retirar el sello de actividad en $productoId: ${e.message}")
        }
    }

    /**
     * Busca si un código ya pertenece a OTRO producto (feedback rápido fuera de transacción).
     *
     * Aviso previo para la pantalla; el blindaje real está en la transacción del
     * guardado. Usa la sede honesta de la sesión: sin contexto lanza el error
     * honesto en vez de consultar una sede inventada.
     *
     * @param clienteId Farmacia donde buscar.
     * @param codigoBarras Código a verificar.
     * @param currentProductoId Producto actual (se excluye del resultado).
     * @return El dueño del código, o null si está libre o falta la farmacia.
     */
    suspend fun buscarProductoPorCodigoBarras(clienteId: String, codigoBarras: String, currentProductoId: String): Pair<String, String>? {
        if (clienteId.isBlank()) return null
        val sedeSesion = resolverSedeSesionEdicion(
            clienteId = clienteId,
            clienteSesion = SessionManager.clienteIdGarantizado,
            sucursalTest = SessionManager.testSucursalId,
            sucursalGuardada = SessionManager.sucursalId
        ).getOrThrow()
        return CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoBarras, currentProductoId, sedeSesion)
    }

    /**
     * Guarda los cambios de la ficha del producto en una sola transacción.
     *
     * Valida la sesión (farmacia y sede) antes de tocar la nube: sin contexto no
     * lee ni escribe nada y devuelve el error honesto con su siguiente paso. La
     * sede de la edición es la de la sesión, nunca una inventada.
     *
     * @param clienteId Farmacia que guarda.
     * @param productoId Producto a actualizar.
     * @param nombre Nombre comercial.
     * @param principioActivo Principio activo (vacío en generales).
     * @param tipoProducto Tipo crudo del formulario.
     * @param categoriaNombre Categoría solicitada.
     * @param proveedorId Proveedor habitual (opcional).
     * @param proveedorNombre Nombre del proveedor (opcional).
     * @param empaque Envase del producto.
     * @param contenido Cantidad del contenido (envase).
     * @param contenidoUnidad Unidad de medida del contenido (envase).
     * @param concentracionFarmaceutica Dosis escrita por la persona ("500 mg").
     * @param codigoBarras Código de barras (vacío conserva o genera).
     * @param requiereReceta Si exige receta médica.
     * @param esRefrigerado Si exige refrigeración.
     * @param permiteFraccionar Si se vende fraccionado.
     * @param permitirParecido Si la persona confirmó el aviso de parecido.
     * @param versionEsperada Versión que la persona abrió (si otro guardó en el
     * medio, se rechaza con la ficha vigente sin pisar nada).
     * @param onFase Avisa cada paso verificado del guardado.
     * @return Éxito vacío, o el fallo honesto.
     */
    suspend fun guardarEdicionProducto(
        clienteId: String,
        productoId: String,
        nombre: String,
        principioActivo: String,
        laboratorio: String = "",
        principiosActivos: List<com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto> = emptyList(),
        concentracionFarmaceutica: String,
        formaFarmaceutica: String,
        registroSanitario: String,
        condicionComercial: String,
        clasificacionControl: String = "",
        tipoProducto: String,
        categoriaNombre: String,
        proveedorId: String = "",
        proveedorNombre: String = "",
        empaque: String,
        contenido: String = "",
        contenidoUnidad: String = "",
        codigoBarras: String,
        requiereReceta: Boolean,
        esRefrigerado: Boolean,
        permiteFraccionar: Boolean,
        permitirParecido: Boolean = false,
        requiereRevisionCategoria: Boolean = false,
        versionEsperada: Long,
        onFase: (FaseVerificacion) -> Unit = {}
    ): Result<Unit> {
        return try {
            if (clienteId.isBlank() || productoId.isBlank()) {
                return Result.failure(IllegalArgumentException("Datos de sesión no válidos."))
            }
            // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid
            // de auth. Sin farmacia/sede de sesión no se lee ni se escribe nada.
            val sedeSesion = resolverSedeSesionEdicion(
                clienteId = clienteId,
                clienteSesion = SessionManager.clienteIdGarantizado,
                sucursalTest = SessionManager.testSucursalId,
                sucursalGuardada = SessionManager.sucursalId
            ).getOrElse { return Result.failure(it) }
            if (nombre.isBlank()) {
                return Result.failure(IllegalArgumentException("El nombre del producto no puede estar vacío."))
            }
            val esGeneral = tipoProducto.trim().equals("GENERAL", ignoreCase = true)
            val principioActivoFinal = if (esGeneral) "" else principioActivo.trim()
            val laboratorioFinal = laboratorio.trim()
            val concentracionFarmaceuticaFinal = if (esGeneral) "" else concentracionFarmaceutica.trim()
            // La condición comercial es del medicamento: un general no la
            // arrastra. Se normaliza al valor canónico de catálogo.
            val condicionComercialFinal = if (esGeneral) {
                ""
            } else {
                CatalogoFarmaceutico.normalizarCondicionComercial(condicionComercial)
            }
            // La dosis real se separa en valor y unidad de catálogo. El envase
            // (contenido + unidad) nunca entra aquí: son dos datos distintos.
            val (dosisValorFinal, dosisUnidadDetectada) = if (esGeneral) {
                "" to ""
            } else {
                CatalogoFarmaceutico.separarDosis(concentracionFarmaceuticaFinal)
            }
            val dosisUnidadFinal = if (esGeneral) {
                ""
            } else {
                CatalogoFarmaceutico.normalizarUnidadConcentracion(dosisUnidadDetectada)
            }
            if (!esGeneral && concentracionFarmaceuticaFinal.isNotBlank() &&
                !CatalogoFarmaceutico.esDosisValida(dosisValorFinal, dosisUnidadFinal)
            ) {
                return Result.failure(
                    IllegalArgumentException(
                        "Escribe la concentración del medicamento con su unidad (por ejemplo, 500 mg)."
                    )
                )
            }
            val formaFarmaceuticaFinal = if (esGeneral) "" else formaFarmaceutica.trim()
            val registroSanitarioFinal = if (esGeneral) "" else registroSanitario.trim()

            onFase(FaseVerificacion.FICHA)

            val catSolicitada = categoriaNombre.trim()
            val empFinal = empaque.trim()
            val cantVal = contenido.trim()
            val unidadVal = contenidoUnidad.trim()
            // Espejo legacy del envase: se deriva solo del contenido, jamás de
            // la dosis. Los lectores viejos siguen viendo "30 Tab".
            val medidaEnvase = listOf(cantVal, unidadVal)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            if (permiteFraccionar && empFinal.isNotBlank() && CatalogoEmpaques.esEmpaqueIndivisible(empFinal)) {
                return Result.failure(IllegalArgumentException("'$empFinal' es un envase indivisible: no se puede vender fraccionado. Cambia a Caja, Blíster o Frasco si vendes en fracciones."))
            }
            val slugVal = nombre.trim().lowercase().replace("\\s+".toRegex(), "-")

            // CONTRATO DE EDICIÓN: categoría, envase, contenido y unidad son obligatorios.
            // Se valida ANTES de cualquier escritura (categoría y transacción final),
            // igual que en Crear.
            if (categoriaNombre.trim().isBlank()) {
                return Result.failure(IllegalArgumentException("Elige la categoría del producto (es obligatoria)."))
            }
            if (empFinal.isBlank()) {
                return Result.failure(IllegalArgumentException("Elige el envase (empaque) del producto."))
            }
            if (cantVal.isBlank()) {
                return Result.failure(IllegalArgumentException("Indica el contenido (cantidad) del producto."))
            }
            if (unidadVal.isBlank()) {
                return Result.failure(IllegalArgumentException("Elige la unidad de medida del producto."))
            }

            // GEMELOS JAMÁS (raíz): candidatos por red difusa determinística
            // (cualquier typo de 1-2 letras) + presentación exacta para fichas
            // viejas. Solo la clave exacta bloquea; los typos preguntan con la
            // verdad a la vista; presentación distinta jamás se toca.
            onFase(FaseVerificacion.SIN_DUPLICADOS)
            // La falla de fierros (red) viaja intacta con su tipo y causa: el
            // catch final la devuelve y quien muestra traduce (ErrorNube).
            // Envolverla como negocio mentiría el tipo.
            val candidatosIdentidad = IdentidadProductoHelper.buscarCandidatosIdentidad(
                db = db,
                clienteId = clienteId,
                sucursalId = sedeSesion,
                nombre = nombre,
                empaque = empFinal,
                contenido = cantVal,
                unidad = unidadVal,
                medida = medidaEnvase,
                laboratorio = laboratorioFinal,
                excludeId = productoId,
                dosis = dosisValorFinal,
                dosisUnidad = dosisUnidadFinal,
                formaFarmaceutica = formaFarmaceuticaFinal,
                tipoProducto = if (esGeneral) "GENERAL" else "MEDICAMENTO"
            )
            val coincidenciaIdentidad = IdentidadProductoHelper.mejorCoincidencia(
                nombre = nombre, empaque = empFinal, contenido = cantVal,
                unidad = unidadVal, medida = medidaEnvase,
                laboratorio = laboratorioFinal,
                candidatos = candidatosIdentidad,
                dosis = dosisValorFinal,
                dosisUnidad = dosisUnidadFinal,
                formaFarmaceutica = formaFarmaceuticaFinal,
                tipoProducto = if (esGeneral) "GENERAL" else "MEDICAMENTO",
                condicionComercial = condicionComercialFinal
            )
            if (coincidenciaIdentidad != null) {
                if (IdentidadProductoHelper.esBloqueante(coincidenciaIdentidad.clase)) {
                    return Result.failure(
                        IllegalArgumentException(IdentidadProductoHelper.gemeloMensaje(coincidenciaIdentidad.similar))
                    )
                }
                if (!permitirParecido) {
                    return Result.failure(IdentidadParecidaException(coincidenciaIdentidad.similar))
                }
            }

            // Diccionario propio: la categoría se resuelve a su canónica (una por llave),
            // DENTRO de la transacción final junto a la ficha: si algo falla, no se
            // guarda nada y jamás queda una categoría huérfana.
            onFase(FaseVerificacion.CATEGORIA)

            // Sede única de la edición: el producto, sus índices y candados viven
            // en el mismo ámbito. Se pasa explícita a cada llamada (nada implícito).
            val sedeTx = sedeSesion
            val docRef = FarmadonPaths.inventario(db, clienteId, sedeTx).document(productoId)

            // El código es la identidad de la etiqueta: editar jamás deja el producto sin código.
            // Si se borra el campo, se conserva el anterior; si nunca tuvo código, se crea uno único.
            val docPrevio = docRef.get().await()
            val codPrevio = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(docPrevio))
            val codFinal = CodigoBarraHelper.limpiar(codigoBarras).ifBlank {
                if (codPrevio.isNotBlank()) codPrevio else CodigoBarraHelper.generarCodigoInternoUnico(db, clienteId, sedeTx)
            }
            // Longitud apta para el lector: se rechaza antes de tocar Firestore (R15).
            CodigoBarraHelper.problemaDeLongitud(codFinal)?.let {
                return Result.failure(IllegalArgumentException(it))
            }

            // Validación rápida fuera de transacción (UX) —” el blindaje real está dentro
            if (codFinal != codPrevio) {
                val codExistente = buscarProductoPorCodigoBarras(clienteId, codFinal, productoId)
                if (codExistente != null) {
                    return Result.failure(IllegalArgumentException("El código de barras '$codFinal' ya está asignado a '${codExistente.second}'."))
                }
            }

            // Actividad real previa: stock, lotes o movimientos que no sean el
            // alta inicial. Nacer no congela la identidad (R13).
            var tuvoActividadPrevia = ActividadProductoHelper.tieneActividad(
                tuvoActividad = docPrevio.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD),
                stock = (docPrevio.get("stock") as? Number)?.toDouble() ?: (docPrevio.get("totalStock") as? Number)?.toDouble() ?: 0.0,
                lotes = docPrevio.get("lotes") as? Map<*, *>
            )
            // Sin evidencia local, la historia se comprueba en el Kardex. Si esa
            // lectura falla, se marca como desconocida y la transacción NO deja
            // cambiar la presentación física: se falla cerrado, nunca abierto.
            var historialDesconocido = false
            if (!tuvoActividadPrevia) {
                val tipos = tiposDeMovimiento(clienteId, sedeTx, productoId)
                if (tipos == null) {
                    historialDesconocido = true
                } else if (ActividadProductoHelper.hayActividadReal(tipos)) {
                    tuvoActividadPrevia = true
                }
            }

            val actorUid = auth.currentUser?.uid.orEmpty()
            val actorEmail = auth.currentUser?.email.orEmpty()

            val clasificacionControlPrevia = if (esGeneral) {
                "VENTA_LIBRE"
            } else {
                CondicionVenta.desdeClave(clasificacionControl)?.clave
                    ?: resolverClasificacionControl(
                        esGeneral = false,
                        guardada = docPrevio.getString("clasificacionControl").orEmpty(),
                        requiereReceta = if (esGeneral) false else requiereReceta
                    )
            }
            val requiereRecetaPrevia = requiereRecetaSegunClasificacion(
                esGeneral = esGeneral,
                requiereReceta = if (esGeneral) false else requiereReceta,
                clasificacion = clasificacionControlPrevia
            )

            // Lo que ESTE intento quiere dejar escrito, con la misma forma con la que
            // se lee la ficha vigente: así un reintento cuyo guardado anterior sí
            // aterrizó se reconoce y no se culpa a "otra persona" (R9/R26).
            val fichaIntentada = ProductoFichaSnapshot(
                nombre = nombre.trim(),
                principioActivo = principioActivoFinal,
                laboratorio = laboratorioFinal,
                principiosActivos = principiosActivos,
                concentracionFarmaceutica = concentracionFarmaceuticaFinal,
                formaFarmaceutica = formaFarmaceuticaFinal,
                registroSanitario = registroSanitarioFinal,
                categoriaNombre = catSolicitada,
                proveedorId = proveedorId.trim(),
                proveedorNombre = proveedorNombre.trim(),
                empaque = empFinal,
                cantidadContenido = cantVal,
                unidadMedida = unidadVal,
                codigoBarras = CodigoBarraHelper.limpiar(codigoBarras),
                requiereReceta = requiereRecetaPrevia,
                esRefrigerado = if (esGeneral) false else esRefrigerado,
                permiteFraccionar = permiteFraccionar,
                condicionComercial = condicionComercialFinal,
                clasificacionControl = clasificacionControlPrevia
            )

            onFase(FaseVerificacion.GUARDANDO)

            db.runTransaction { tx ->
                val snapshot = tx.get(docRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("El producto fue eliminado o ya no existe.")
                }

                // Candado de concurrencia: si otro guardó esta ficha desde que
                // la persona la abrió, se rechaza con la ficha vigente y no se
                // escribe nada (la última NUNCA pisa a la primera en silencio).
                val versionActual = versionFichaDe(snapshot.get(EditarContrato.CAMPO_FICHA_VERSION))
                if (hayConflictoEdicion(versionEsperada, versionActual)) {
                    val fichaVigente = fichaActualDe(snapshot)
                    // Un parpadeo de red no puede acusar a un compañero: si la ficha
                    // vigente ya tiene EXACTAMENTE lo que este intento quería escribir,
                    // el guardado anterior sí entró y este es el mismo intento. Se
                    // responde éxito sin reescribir ni duplicar la auditoría.
                    if (EditarContrato.edicionYaAplicada(fichaIntentada, fichaVigente)) {
                        return@runTransaction Unit
                    }
                    throw ConflictoEdicionException(
                        EstadoActualEdicion(fichaVigente, versionActual)
                    )
                }
                // La dosis vigente se lee con la misma regla que los lectores:
                // canónica primero y texto libre legado como respaldo. Así una
                // ficha vieja no se compara contra un envase ni se pisa su dosis.
                val dosisGuardada = dosisDeFicha(snapshot)
                val fichaFarmaceuticaCambio = principioActivoFinal != snapshot.getString("principioActivo").orEmpty().trim() ||
                    CatalogoFarmaceutico.normalizarDosisTexto(concentracionFarmaceuticaFinal) !=
                    CatalogoFarmaceutico.normalizarDosisTexto(dosisGuardada) ||
                    formaFarmaceuticaFinal != snapshot.getString("formaFarmaceutica").orEmpty().trim()
                val tieneDatosFarmaceuticos = principioActivoFinal.isNotBlank() ||
                    concentracionFarmaceuticaFinal.isNotBlank() || formaFarmaceuticaFinal.isNotBlank()
                if (!esGeneral && fichaFarmaceuticaCambio && tieneDatosFarmaceuticos) {
                    require(principioActivoFinal.isNotBlank()) { "Indica el principio activo del medicamento." }
                    require(concentracionFarmaceuticaFinal.isNotBlank()) { "Indica la concentración farmacéutica del medicamento." }
                    require(CatalogoFarmaceutico.esDosisValida(dosisValorFinal, dosisUnidadFinal)) {
                        "Escribe la concentración del medicamento con su unidad (por ejemplo, 500 mg)."
                    }
                    require(formaFarmaceuticaFinal.isNotBlank()) { "Indica la forma farmacéutica del medicamento." }
                }
                val versionNueva = versionActual + 1

                // Categoría canónica dentro del mismo candado (cero huérfanas).
                // Solo se lee aquí; se escribe al final, después de la última
                // lectura, para respetar el orden lectura → escritura.
                val categoria = CategoriaRepository.resolverEnTransaccion(
                    tx, db, clienteId, catSolicitada
                )
                val catId = categoria.id
                val catFinal = categoria.nombre
                val etiquetasList = listOf(catFinal, empFinal, tipoProducto).filter { it.isNotBlank() }

                val codAnterior = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot))
                val codigosSecundariosActuales = (snapshot.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString() }?.toMutableList() ?: mutableListOf()
                val codNuevoLimpio = codFinal

                val nombreAnterior = snapshot.getString("nombre") ?: ""
                val laboratorioAnterior = snapshot.getString("laboratorio").orEmpty()
                val empaqueAnterior = snapshot.getString("empaque") ?: ""
                val contenidoAnterior = snapshot.getString("contenido").orEmpty().trim()
                val unidadAnterior = (snapshot.getString("contenidoUnidad")
                    ?: snapshot.getString("unidadBase")).orEmpty().trim()
                // Envase vigente: contenido + unidad manda. Solo las fichas muy
                // viejas caen al espejo o a la antigua `concentracion` (envase).
                val medidaAnterior = listOf(contenidoAnterior, unidadAnterior)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
                    .ifBlank { snapshot.getString("medidaConcentracion").orEmpty().trim() }
                    .ifBlank { snapshot.getString("concentracion").orEmpty().trim() }

                // La pareja ya guardada se conserva al editar: una ficha vieja
                // no queda atrapada por una regla nueva. Si la persona cambia
                // envase o unidad, se valida con la tabla física y la ficha
                // clínica exacta antes de escribir.
                val parFisicoHeredado = empaqueAnterior.equals(empFinal, ignoreCase = true) &&
                    (unidadAnterior.equals(unidadVal, ignoreCase = true) ||
                        medidaAnterior.equals(medidaEnvase, ignoreCase = true))
                if (!parFisicoHeredado) {
                    if (empFinal.isNotBlank() && unidadVal.isNotBlank() &&
                        !CatalogoEmpaques.combinaEnvaseYUnidad(empFinal, unidadVal)
                    ) {
                        val empaques = CatalogoEmpaques.obtenerEmpaquesPorUnidad(unidadVal)
                            .take(3)
                            .joinToString(", ")
                        throw IllegalArgumentException(
                            "Envase '$empFinal' no combina con unidad '$unidadVal'. Usa: $empaques para $unidadVal."
                        )
                    }
                    if (!esGeneral) {
                        CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                            formaFarmaceuticaFinal,
                            empFinal,
                            unidadVal
                        )?.let { throw IllegalArgumentException(it) }
                    }
                }

                // La llave vieja que se libera es la GUARDADA (la misma con la que
                // se selló el índice). Recalcularla podía dejar candados huérfanos
                // si la normalización cambió con el tiempo.
                val claveIdentidadAnterior = snapshot.getString("identidadClave")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: IdentidadProductoHelper.claveIdentidad(
                        nombreAnterior, empaqueAnterior, contenidoAnterior, unidadAnterior, medidaAnterior, laboratorioAnterior,
                        dosis = dosisDeFicha(snapshot),
                        formaFarmaceutica = snapshot.getString("formaFarmaceutica").orEmpty(),
                        tipoProducto = snapshot.getString("tipoProducto").orEmpty(),
                        condicionComercial = snapshot.getString("condicionComercial").orEmpty()
                    )
                val claveIdentidadNueva = IdentidadProductoHelper.claveIdentidad(
                    nombre, empFinal, cantVal, unidadVal, medidaEnvase, laboratorioFinal,
                    dosis = dosisValorFinal,
                    dosisUnidad = dosisUnidadFinal,
                    formaFarmaceutica = formaFarmaceuticaFinal,
                    tipoProducto = if (esGeneral) "GENERAL" else "MEDICAMENTO",
                    condicionComercial = condicionComercialFinal
                )

                // El candado viejo solo se libera si de verdad pertenece a este
                // producto. Borrar el índice de otro abriría la puerta a un
                // duplicado silencioso en datos legacy.
                var liberarClaveVieja = claveIdentidadAnterior != claveIdentidadNueva
                if (liberarClaveVieja) {
                    val refVieja = IdentidadProductoHelper.indiceIdentidadRef(db, clienteId, sedeTx, claveIdentidadAnterior)
                    val docVieja = tx.get(refVieja)
                    val duenoViejo = docVieja.getString("productoId").orEmpty()
                    liberarClaveVieja = !docVieja.exists() || duenoViejo == productoId
                }

                val principioActivoAnterior = snapshot.getString("principioActivo").orEmpty()

                // BLOQUEO DE IDENTIDAD FÍSICA Y COMERCIAL CON STOCK O HISTORIAL
                val stockActual = (snapshot.get("stock") as? Number)?.toDouble() ?: (snapshot.get("totalStock") as? Number)?.toDouble() ?: 0.0
                val lotesRaw = snapshot.get("lotes") as? Map<*, *>
                val tuvoActividadDoc = snapshot.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD)
                val tieneActividad = tuvoActividadPrevia || ActividadProductoHelper.tieneActividad(tuvoActividadDoc, stockActual, lotesRaw)

                // ¿Cambió la presentación física de verdad? Es la única puerta
                // que decide si se reescribe la presentación base, la
                // concentración o la unidad base. Un renombrado no toca nada
                // de eso: así no se pisa lo que Precios u otra pantalla ajustó
                // ni se altera el factor con el que el stock descuenta.
                val cambioFisico = ActividadProductoHelper.cambiaPresentacionFisica(
                    empaqueViejo = empaqueAnterior,
                    contenidoViejo = contenidoAnterior,
                    unidadVieja = unidadAnterior,
                    medidaVieja = medidaAnterior,
                    empaqueNuevo = empFinal,
                    contenidoNuevo = cantVal,
                    unidadNueva = unidadVal,
                    medidaNueva = medidaEnvase
                )

                // Con historia queda fija la PRESENTACIÓN FÍSICA, no el nombre:
                // un typo corregido no cambia lo que el stock significa, pero el
                // envase, el contenido y la unidad sí (kardex y lotes se leen
                // con ellos). Nombre y principio activo se pueden corregir.
                if (cambioFisico && historialDesconocido && !tieneActividad) {
                    // No se pudo leer el Kardex: sin esa prueba no se toca la
                    // presentación física. Se falla cerrado, nunca abierto.
                    throw IllegalStateException(
                        "No se pudo comprobar el historial de este producto. Revisa la conexión y vuelve a intentarlo."
                    )
                }
                if (tieneActividad && cambioFisico) {
                    throw IllegalArgumentException(
                        "Este producto ya tiene existencias o movimientos: su envase, contenido y unidad no se pueden cambiar porque el stock y la historia se leen con ellos. Sí puedes corregir el nombre y el principio activo. Si es otro producto, crea una ficha nueva."
                    )
                }

                if (tieneActividad || stockActual > 0.001) {
                    val (_, unitAnterior) = CatalogoEmpaques.separarContenidoYUnidad(medidaAnterior)
                    val perfilAnterior = PerfilUnidades.perfilDeUnidad(unitAnterior.ifBlank { empaqueAnterior })
                    val perfilNuevo = PerfilUnidades.perfilDeUnidad(unidadVal.ifBlank { empFinal })

                    if (perfilAnterior != perfilNuevo) {
                        throw IllegalArgumentException(
                            "Este producto ya tiene stock ($stockActual und) o historial de movimientos. " +
                            "No se puede cambiar el tipo de medida (${perfilAnterior.name.lowercase()} → ${perfilNuevo.name.lowercase()}). " +
                            "Agota el stock actual o crea una ficha nueva."
                        )
                    }
                }

                // INVARIANTE DEL FACTOR DE STOCK (misma regla que al guardar presentaciones):
                // ninguna presentación puede superar el contenido del envase. Si la edición
                // achica el contenido por debajo de una presentación existente, el factor de
                // conversión cambiaría de significado y el stock descontaría fracciones
                // fantasmas desde ese instante. Se bloquea con la verdad y el paso correcto.
                // El contenido nuevo se convierte a la misma unidad base que las
                // presentaciones (ml/g), para comparar en la misma unidad.
                val contenidoNuevoBase = cantVal.replace(',', '.').toDoubleOrNull()?.let { c ->
                    PerfilUnidades.aUnidadBase(c, unidadVal.ifBlank { empFinal })
                } ?: 0.0
                if (contenidoNuevoBase > 0.0) {
                    val principalIdTx = (snapshot.get("presentacionPrincipalId") as? String)?.takeIf { it.isNotBlank() } ?: productoId
                    val mayorOtraPresentacion = (snapshot.get("presentaciones") as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        ?.filter { (it["presentacionId"] as? String) != principalIdTx }
                        ?.maxOfOrNull { (it["cantidad"] as? Number)?.toDouble() ?: 0.0 } ?: 0.0
                    if (mayorOtraPresentacion > contenidoNuevoBase) {
                        throw IllegalArgumentException(
                            "El contenido nuevo ($contenidoNuevoBase) queda por debajo de la presentación existente de $mayorOtraPresentacion unidades. " +
                                "Primero ajusta o elimina esa presentación en la pestaña Precios del producto, y luego edita el contenido."
                        )
                    }
                }

                // BLINDAJE ATÓMICO: si cambia la identidad, verifica que la nueva no tenga dueño dentro del candado.
                // Un candado fantasma se guarda para borrarlo después de la última lectura.
                var indiceFantasma: DocumentReference? = null
                if (claveIdentidadNueva != claveIdentidadAnterior) {
                    indiceFantasma = IdentidadProductoHelper.verificarIdentidadUnicidadEnTransaccion(
                        tx, db, clienteId, sedeTx, claveIdentidadNueva, productoId
                    )
                }
                if (codNuevoLimpio.isNotBlank() && codNuevoLimpio != codAnterior) {
                    CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codNuevoLimpio, productoId, sedeTx)
                }

                val esRefrigeradoFinal = if (esGeneral) false else esRefrigerado
                val clasificacionGuardada = snapshot.getString("clasificacionControl").orEmpty()
                val clasificacionControlFinal = if (esGeneral) {
                    "VENTA_LIBRE"
                } else {
                    CondicionVenta.desdeClave(clasificacionControl)?.clave
                        ?: resolverClasificacionControl(
                            esGeneral = false,
                            guardada = clasificacionGuardada,
                            requiereReceta = if (esGeneral) false else requiereReceta
                        )
                }
                val requiereRecetaFinal = requiereRecetaSegunClasificacion(
                    esGeneral = esGeneral,
                    requiereReceta = if (esGeneral) false else requiereReceta,
                    clasificacion = clasificacionControlFinal
                )
                val temperaturaAlmacenamientoFinal = if (esRefrigeradoFinal) "REFRIGERACION" else "AMBIENTE"

                // Etiqueta buscadora coherente (misma que al nacer: nombre, principio activo, contenido, unidad, código)
                val nombreBuscadoEdit = nombre.trim().lowercase()
                val contenidoBuscadoEdit = cantVal.trim().lowercase()
                val unidadBuscadaEdit = unidadVal.trim().lowercase()
                val busquedaIndiceEdit = listOf(
                    nombreBuscadoEdit,
                    principioActivoFinal.lowercase(),
                    principiosActivos.joinToString(" ") { "${it.nombre} ${it.concentracion}" }.lowercase(),
                    laboratorioFinal.lowercase(),
                    CatalogoFarmaceutico.unirDosis(dosisValorFinal, dosisUnidadFinal).lowercase(),
                    formaFarmaceuticaFinal.lowercase(),
                    "$contenidoBuscadoEdit$unidadBuscadaEdit",
                    "$contenidoBuscadoEdit $unidadBuscadaEdit",
                    codNuevoLimpio.lowercase()
                ).filter { it.isNotBlank() }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
                val busquedaTokensEdit = BusquedaTokensHelper.generarTokens(busquedaIndiceEdit)

                // Cantidad base de la presentación en unidad base del perfil (ml/g),
                // exacta, sin truncar el decimal crudo.
                val cantBaseNumEdit = cantVal.replace(',', '.').toDoubleOrNull() ?: 0.0
                val cantidadBaseInt = if (cantBaseNumEdit > 0.0) PerfilUnidades.aUnidadBase(cantBaseNumEdit, unidadVal.ifBlank { empFinal }) else 0.0

                // Código anterior como alias: las etiquetas físicas impresas siguen cobrando en caja.
                // La lista mutada también alimenta el índice atómico más abajo: se conserva igual.
                val agregoAlias = codAnterior.isNotBlank() && codAnterior != codNuevoLimpio &&
                    !codigosSecundariosActuales.contains(codAnterior)
                if (agregoAlias) {
                    codigosSecundariosActuales.add(codAnterior)
                }
                val secundariosFinales: List<String>? = if (agregoAlias) codigosSecundariosActuales else null

                // Si ya se imprimieron etiquetas físicas, cambiar el código O el
                // nombre deja el estante desactualizado: se pide reimpresión con
                // su motivo, para que la persona sepa qué pasó.
                val yaSeImprimieronEtiquetasAntes = snapshot.get("etiquetaUltimaImpresionEn") != null ||
                        snapshot.getBoolean("etiquetasImpresasPreviamente") == true
                val cambioNombre = nombre.trim() != nombreAnterior.trim()
                // "Cambió el código" incluye estrenarlo: una ficha que nació sin código y
                // ahora recibe uno debe dejar su presentación base con ese código, o el
                // documento raíz y su etiqueta quedan diciendo cosas distintas.
                val codigoCambiado = codNuevoLimpio.isNotBlank() && codNuevoLimpio != codAnterior
                val marcarReimpresion = yaSeImprimieronEtiquetasAntes && (codigoCambiado || cambioNombre)
                val detalleReimpresion = when {
                    cambioNombre && codigoCambiado -> "Nombre y código actualizados"
                    cambioNombre -> "Nombre actualizado a ${nombre.trim()}"
                    codigoCambiado -> "Código actualizado a $codNuevoLimpio"
                    else -> null
                }

                // Identidad de la presentación base (dueña de su precio y su código).
                val principalId = (snapshot.get("presentacionPrincipalId") as? String)
                    ?.takeIf { it.isNotBlank() } ?: productoId
                val presRawList = (snapshot.get("presentaciones") as? List<*>) ?: emptyList<Any>()

                // La presentación base se toca si cambió su física (envase/contenido/
                // unidad) o su código. Un renombrado, o cambiar categoría/proveedor,
                // no la toca: así no se pisa el precio ni el contenido que Precios
                // pudo haber ajustado.
                val presentacionesFinal: List<Map<String, Any>>? =
                    if (!cambioFisico && !codigoCambiado) {
                        null
                    } else {
                    // Nombre de la presentación base: sale de la MISMA regla del
                    // alta (envase x contenido), nunca del nombre comercial.
                    val nombrePresentacionBase = CrearContrato.presentacionNacimiento(
                        empaque = empFinal,
                        contenido = cantVal,
                        unidad = unidadVal
                    ).nombre
                    // La cantidad ya viene en unidad base (ml/g), así que la unidad
                    // de la presentación es la base del perfil, igual que en el alta.
                    val unidadBasePresentacion = PerfilUnidades.unidadBaseDe(unidadVal, empFinal)
                    // Si la ficha vieja no tenía presentaciones, la base hereda el
                    // precio raíz: jamás nace con precio cero.
                    val precioRaiz = (snapshot.get("precioVenta") as? Number)?.toDouble()
                        ?: (snapshot.get("precio") as? Number)?.toDouble()
                        ?: 0.0
                    EditarContrato.sincronizarPresentaciones(
                        presRaw = presRawList,
                        productoId = productoId,
                        principalId = principalId,
                        nombrePresentacion = nombrePresentacionBase,
                        empaque = empFinal,
                        cantidadBase = cantidadBaseInt,
                        unidadMedida = unidadBasePresentacion,
                        codAnterior = codAnterior,
                        codNuevo = codNuevoLimpio,
                        precioBase = precioRaiz,
                        sincronizarFisica = cambioFisico
                    )
                }

                // Las categorías se fusionan con las que ya tenía la ficha: editar
                // no debe colapsar una ficha que pertenece a varias góndolas. La
                // llave de unión ignora mayúsculas y tildes: "Créme" y "Crema"
                // son la misma góndola y no coexisten en la lista.
                val categoriasPrevias = (snapshot.get("categoriasLista") as? List<*>)
                    ?.mapNotNull { it?.toString()?.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val categoriasListaFinal = (categoriasPrevias + catFinal)
                    .distinctBy {
                        IdentidadProductoHelper.sinTildes(it).lowercase().replace(Regex("\\s+"), " ").trim()
                    }

                // Ficha y auditoría nacen del Padre con los valores ya resueltos.
                val paquete = EditarContrato.paqueteEdicion(
                    productoId = productoId,
                    nombre = nombre.trim(),
                    slug = slugVal,
                    principioActivo = principioActivoFinal,
                    laboratorio = laboratorioFinal,
                    principiosActivos = principiosActivos.map {
                        mapOf(
                            "principioId" to it.principioId,
                            "nombre" to it.nombre,
                            "concentracion" to it.concentracion,
                            "principal" to it.principal
                        )
                    },
                    // La dosis se escribe siempre en su pareja canónica; el
                    // espejo del envase lo deriva el Padre desde el contenido.
                    concentracion = dosisValorFinal,
                    concentracionUnidad = dosisUnidadFinal,
                    formaFarmaceutica = formaFarmaceuticaFinal,
                    registroSanitario = registroSanitarioFinal,
                    tipoProductoMapeado = if (esGeneral) "GENERAL" else "MEDICAMENTO",
                    tipoProductoCrudo = tipoProducto,
                    catId = catId,
                    catFinal = catFinal,
                    etiquetas = etiquetasList,
                    proveedorId = proveedorId.trim(),
                    proveedorNombre = proveedorNombre.trim(),
                    empaque = empFinal,
                    contenido = cantVal,
                    contenidoUnidad = unidadVal,
                    // La unidad base se conserva si la física no cambió.
                    unidadBase = if (cambioFisico) PerfilUnidades.unidadBaseDe(unidadVal, empFinal) else null,
                    codLimpio = codNuevoLimpio,
                    requiereReceta = requiereRecetaFinal,
                    esRefrigerado = esRefrigeradoFinal,
                    temperatura = temperaturaAlmacenamientoFinal,
                    clasificacionControl = clasificacionControlFinal,
                    condicionComercial = condicionComercialFinal,
                    permiteFraccionar = permiteFraccionar,
                    busquedaIndice = busquedaIndiceEdit,
                    busquedaTokens = busquedaTokensEdit,
                    identidadClave = claveIdentidadNueva,
                    identidadFuzzy = IdentidadProductoHelper.clavesFuzzy(nombre),
                    versionFicha = versionNueva,
                    actorUid = actorUid,
                    actorEmail = actorEmail,
                    codigosSecundarios = secundariosFinales,
                    sellarActividad = tieneActividad,
                    marcarReimpresion = marcarReimpresion,
                    principalId = principalId,
                    presentacionesFinal = presentacionesFinal,
                    categoriasLista = categoriasListaFinal,
                    detalleReimpresion = detalleReimpresion,
                    nombreAnterior = nombreAnterior.takeIf { it.trim() != nombre.trim() },
                    principioActivoAnterior = principioActivoAnterior.takeIf { it.trim() != principioActivoFinal.trim() }
                )
                val updates = paquete.ficha

                // Códigos de cada presentación (etiqueta física): dos verificaciones.
                // 1. Global por sede: ningún código puede pertenecer a OTRO producto.
                for (pres in presentacionesFinal.orEmpty()) {
                    val codigo = CodigoBarraHelper.limpiar((pres["codigoBarras"] as? String).orEmpty())
                    if (codigo.isNotBlank() && codigo != codAnterior) {
                        CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codigo, productoId, sedeTx)
                    }
                }
                // 2. Regla única de etiqueta (la misma que al crear e imprimir):
                // ninguna presentación puede quedar con el MISMO código final que otra
                // (el que se imprime): la pistola cobraría siempre la primera. Se verifica
                // sobre el estado final que va a quedar guardado.
                val conflictoCodigos = CodigoEtiquetaRegla.conflictoDeUnicidad(
                    baseCodigo = CodigoBarraHelper.limpiar(codNuevoLimpio),
                    presentaciones = presentacionesFinal.orEmpty().map { datos ->
                        PresentacionProducto(
                            presentacionId = (datos["presentacionId"] as? String).orEmpty(),
                            nombre = (datos["nombre"] as? String).orEmpty(),
                            empaque = (datos["empaque"] as? String).orEmpty(),
                            cantidad = (datos["cantidad"] as? Number)?.toDouble() ?: 0.0,
                            unidadMedida = (datos["unidadMedida"] as? String).orEmpty(),
                            precioventa = (datos["precioventa"] as? Number)?.toDouble() ?: 0.0,
                            codigoBarras = (datos["codigoBarras"] as? String).orEmpty(),
                            presentacionPadreId = (datos["presentacionPadreId"] as? String).orEmpty(),
                            esSoloConteo = datos["esSoloConteo"] as? Boolean ?: false
                        )
                    },
                    exigirCodigo = false
                )
                if (conflictoCodigos != null) {
                    throw IllegalArgumentException(conflictoCodigos)
                }

                // Ya no quedan lecturas en la transacción: recién ahora se
                // escribe la categoría y se limpia el candado fantasma.
                CategoriaRepository.escribirCategoriaEnTransaccion(tx, db, clienteId, categoria)
                indiceFantasma?.let { tx.delete(it) }

                // Mantener índice atómico de códigos sincronizado con los cambios del formulario.
                // 1. Si el código base cambió: el anterior queda como alias global (sus etiquetas
                //    impresas siguen cobrando este producto).
                // 2. Códigos de presentaciones nuevas o cambiadas: se crean/actualizan sus índices.
                // 3. Los alias históricos (codigosSecundarios) jamás se borran.
                //
                // Dos terminales editando a la vez: la primera que confirma se queda con el
                // código; la segunda recibe el aviso honesto y conserva lo que escribió.
                if (codAnterior.isNotBlank() && codAnterior != codNuevoLimpio) {
                    val aliasAnteriores = (snapshot.get("codigosSecundarios") as? List<*>)
                        ?.mapNotNull { it?.toString() }
                        ?.map { CodigoBarraHelper.limpiar(it) }
                        ?.filter { it.isNotBlank() }
                        ?: emptyList()
                    if (codAnterior !in codigosSecundariosActuales && codAnterior !in aliasAnteriores) {
                        CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codAnterior, productoId, nombre.trim(), sedeTx)
                    }
                }

                for (pres in presentacionesFinal.orEmpty()) {
                    val codigo = CodigoBarraHelper.limpiar((pres["codigoBarras"] as? String).orEmpty())
                    if (codigo.isBlank() || codigo == codAnterior) continue
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codigo, productoId, nombre.trim(), sedeTx)
                }

                if (codNuevoLimpio.isNotBlank() && codNuevoLimpio != codAnterior) {
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codNuevoLimpio, productoId, nombre.trim(), sedeTx)
                }

                tx.update(docRef, updates)

                // Identidad sincronizada (gemelos jamás): libera la clave vieja si cambió
                // y registra la nueva (crea aunque el producto sea viejo y no tuviera índice).
                IdentidadProductoHelper.actualizarIndiceIdentidadEnTransaccion(
                    tx, db, clienteId, sedeTx,
                    claveIdentidadAnterior, claveIdentidadNueva, productoId, nombre.trim(),
                    liberarClaveVieja = liberarClaveVieja
                )

                // Rastro de auditoría en el libro de la tienda (nace del Padre).
                val auditRef = FarmadonPaths.auditoria(db, clienteId, sedeTx).document()
                tx.set(auditRef, paquete.auditoria)
            }.await()

            // La ficha local ya quedó guardada. Ahora la identidad se refleja
            // en la cédula maestra y en las fichas de las demás sedes, en un
            // solo lote atómico. El stock, el costo y el proveedor de cada
            // sede no se tocan.
            val propagacion = ProductoMaestroRepository()
                .propagarIdentidad(
                    clienteId = clienteId,
                    sucursalId = sedeTx,
                    productoId = productoId,
                    actorEmail = actorEmail,
                    actorNombre = SessionManager.nombreUsuario.ifBlank { actorEmail },
                    sedeNombre = SessionManager.sucursalNombre,
                    permiteFraccionarFinal = permiteFraccionar
                )
            if (propagacion.isFailure) {
                val causa = propagacion.exceptionOrNull()?.message ?: "error desconocido"
                val hayOtras = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                    .hayOtrasSedesOperativas(farmaciaId = clienteId)
                val msg = if (hayOtras) {
                    "La ficha se guardó en esta sede, pero no se pudo sincronizar con la cédula maestra y las demás sedes: $causa. Reintenta desde la ficha."
                } else {
                    "La ficha se guardó, pero quedó pendiente actualizar el respaldo del catálogo ($causa). Reintenta desde la ficha."
                }
                return Result.failure(
                    IllegalStateException(msg, propagacion.exceptionOrNull())
                )
            }

            Log.d(TAG, "Producto actualizado exitosamente: $productoId")
            // El producto ya quedó guardado. Alimentar los catálogos globales es
            // best-effort: si falla, la ficha del cliente no se revierte.
            runCatching {
                com.app.administradorfarmadon.inventario.compartido.datos.CategoriaGlobalRepository()
                    .crearSiNoExiste(categoriaNombre, requiereRevisionCategoria)
            }.onFailure {
                Log.w(TAG, "Catálogo global de categorías no actualizado: ${it.message}")
            }
            if (laboratorioFinal.isNotBlank()) {
                runCatching {
                    com.app.administradorfarmadon.inventario.compartido.datos.LaboratorioGlobalRepository()
                        .crearSiNoExiste(laboratorioFinal)
                }.onFailure {
                    Log.w(TAG, "Laboratorio global no actualizado ($laboratorioFinal): ${it.message}")
                }
            }
            if (!esGeneral) {
                principiosActivos.forEach { principio ->
                    if (principio.nombre.isNotBlank()) {
                        runCatching {
                            com.app.administradorfarmadon.inventario.compartido.datos.PrincipioActivoGlobalRepository()
                                .crearSiNoExiste(principio.nombre)
                        }.onFailure {
                            Log.w(TAG, "Principio global no actualizado (${principio.nombre}): ${it.message}")
                        }
                    }
                }
            }
            Result.success(Unit)
        } catch (e: IdentidadParecidaException) {
            Result.failure(e)
        } catch (e: ConflictoEdicionException) {
            Result.failure(e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // La nube puede envolver lo lanzado dentro de la transacción: se
            // desenvuelve el conflicto para que llegue con su tipo y su estado
            // vigente, sin pasar por el registro de errores (no es un fierro roto).
            val conflictoEnvuelto = e.cause as? ConflictoEdicionException
            if (conflictoEnvuelto != null) {
                return Result.failure(conflictoEnvuelto)
            }
            Log.e(TAG, "Error editando producto: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lee la ficha vigente del documento, solo con campos de la edición.
     *
     * Usa la misma forma del formulario para que el conflicto viaje con la
     * verdad actual sin adivinar nada. Los campos que faltan valen vacío o
     * apagado, igual que un formulario sin tocar.
     *
     * @param snapshot Documento vigente leído dentro de la transacción.
     * @return Ficha vigente con los campos de la operación.
     */
    private fun fichaActualDe(snapshot: DocumentSnapshot): ProductoFichaSnapshot {
        val temperatura = snapshot.getString("temperaturaAlmacenamiento").orEmpty()
        return ProductoFichaSnapshot(
            nombre = snapshot.getString("nombre").orEmpty(),
            principioActivo = snapshot.getString("principioActivo").orEmpty(),
            laboratorio = snapshot.getString("laboratorio").orEmpty(),
            principiosActivos = parsearPrincipiosParaEdicion(snapshot),
            concentracionFarmaceutica = dosisDeFicha(snapshot),
            formaFarmaceutica = snapshot.getString("formaFarmaceutica").orEmpty(),
            registroSanitario = snapshot.getString("registroSanitario").orEmpty(),
            categoriaNombre = snapshot.getString("categoriaNombre").orEmpty(),
            proveedorId = snapshot.getString("proveedorId").orEmpty(),
            proveedorNombre = snapshot.getString("proveedorNombre").orEmpty(),
            empaque = snapshot.getString("empaque").orEmpty(),
            cantidadContenido = snapshot.getString("contenido").orEmpty(),
            unidadMedida = snapshot.getString("contenidoUnidad").orEmpty(),
            codigoBarras = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot)),
            requiereReceta = snapshot.getBoolean("requiereReceta") == true,
            esRefrigerado = temperatura.contains("REFRIG", ignoreCase = true),
            permiteFraccionar = snapshot.getBoolean("permiteFraccionar") == true,
            condicionComercial = CatalogoFarmaceutico
                .normalizarCondicionComercial(snapshot.getString("condicionComercial").orEmpty()),
            clasificacionControl = snapshot.getString("clasificacionControl").orEmpty().trim().uppercase()
        )
    }

    /**
     * Lista de principios de la ficha vigente; reconstruye el primero único de
     * las fichas viejas para que la comparación de conflicto no invente una
     * diferencia.
     */
    private fun parsearPrincipiosParaEdicion(
        snapshot: DocumentSnapshot
    ): List<com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto> {
        val lista = (snapshot.get("principiosActivos") as? List<*>)?.mapNotNull { item ->
            if (item !is Map<*, *>) return@mapNotNull null
            val nombre = item["nombre"]?.toString()?.trim().orEmpty()
            if (nombre.isBlank()) return@mapNotNull null
            com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto(
                principioId = item["principioId"]?.toString()?.trim().orEmpty(),
                nombre = nombre,
                concentracion = item["concentracion"]?.toString()?.trim().orEmpty(),
                principal = item["principal"] as? Boolean ?: false
            )
        }.orEmpty()
        if (lista.isNotEmpty()) return lista
        val nombre = snapshot.getString("principioActivo").orEmpty().trim()
        if (nombre.isBlank()) return emptyList()
        return listOf(
            com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto(
                nombre = nombre,
                concentracion = dosisDeFicha(snapshot),
                principal = true
            )
        )
    }

    /**
     * Lee la dosis vigente de una ficha con la misma regla que los lectores.
     *
     * Prefiere la pareja canónica (`concentracion` + `concentracionUnidad`) y
     * usa `concentracionFarmaceutica` solo como legado de fichas viejas. El
     * envase (`medidaConcentracion`) jamás se devuelve como dosis: si la
     * pareja canónica coincide con el envase, es una ficha v1 y la dosis queda
     * vacía hasta que la persona la complete.
     *
     * @param snapshot Documento del producto.
     * @return Dosis legible, o vacío si la ficha no tiene un dato verificable.
     */
    private fun dosisDeFicha(snapshot: DocumentSnapshot): String {
        if (snapshot.getString("tipoProducto").orEmpty().equals("GENERAL", ignoreCase = true)) {
            return ""
        }
        return CatalogoFarmaceutico.dosisDesdeFicha(
            concentracion = snapshot.getString("concentracion").orEmpty(),
            unidad = snapshot.getString("concentracionUnidad").orEmpty(),
            legacy = snapshot.getString("concentracionFarmaceutica").orEmpty(),
            envase = envaseDeFicha(snapshot)
        ).trim()
    }

    /**
     * Lee el envase guardado, separado de la dosis.
     *
     * Manda `contenido` + `contenidoUnidad`; las fichas viejas caen al espejo
     * `medidaConcentracion` y, si tampoco existe, a `concentracion` (que en v1
     * era el envase). Nunca devuelve la dosis como envase.
     *
     * @param snapshot Documento del producto.
     * @return Espejo del envase ("100 Tab"), o vacío si no hay dato.
     */
    private fun envaseDeFicha(snapshot: DocumentSnapshot): String {
        val contenido = snapshot.get("contenido")?.toString()?.trim().orEmpty()
        val unidad = snapshot.getString("contenidoUnidad").orEmpty().trim()
        if (contenido.isNotBlank() || unidad.isNotBlank()) {
            return listOf(contenido, unidad).filter { it.isNotBlank() }.joinToString(" ")
        }
        return snapshot.getString("medidaConcentracion").orEmpty().trim()
            .ifBlank { snapshot.getString("concentracion").orEmpty().trim() }
    }
}
