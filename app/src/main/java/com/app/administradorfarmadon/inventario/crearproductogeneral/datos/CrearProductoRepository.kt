package com.app.administradorfarmadon.inventario.crearproductogeneral.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.resolverClasificacionControl
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearContrato
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.GuardasCrearProducto
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ValidadorFichaFarmaceutica
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/**
 * Resultado del nacimiento idempotente de un producto.
 *
 * @param id Identificador del producto (el mismo del borrador si ya existía).
 * @param nombreGuardado Nombre que quedó realmente guardado en la ficha.
 * @param yaExistia true si este borrador ya se había guardado antes; no se
 *                  volvió a escribir ni se duplicó nada.
 */
data class ResultadoCreacionProducto(
    val id: String,
    val nombreGuardado: String,
    val yaExistia: Boolean
)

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

    /**
     * Busca la MISMA ficha en las demás sedes del negocio (R3/R25).
     *
     * Cuando el dueño abre una sucursal nueva o recibe un medicamento que ya
     * vende en otra sede, esta búsqueda le ahorra teclearlo todo: encuentra la
     * ficha por código de barras en las sedes hermanas y devuelve solo su
     * identidad comercial (nombre, concentración, categoría, envase y
     * presentaciones). Nunca trae stock, lotes, precios ni movimientos: la
     * ficha nueva nace en cero en la sede actual.
     *
     * Solo mira dentro de la misma farmacia (R1). Las sedes se consultan en
     * paralelo y la primera que tiene la ficha responde, así la espera es de
     * una consulta y no de una por sede.
     *
     * @param clienteId Farmacia dueña del catálogo.
     * @param codigoBarras Código escaneado o escrito (se limpia aquí).
     * @param sucursalActual Sede en la que se está creando (no se busca en ella).
     * @return La ficha de la sede hermana, o null si ninguna la tiene.
     */
    suspend fun buscarFichaEnOtrasSucursales(
        clienteId: String,
        codigoBarras: String,
        sucursalActual: String = SessionManager.sucursalIdEfectiva
    ): ResultadoBusquedaOtraSede {
        val codLimpio = CodigoBarraHelper.limpiar(codigoBarras)
        if (clienteId.isBlank() || codLimpio.isBlank()) return ResultadoBusquedaOtraSede.NoExiste
        return try {
            val sedes = sedesHermanas(clienteId, sucursalActual)
            if (sedes.isEmpty()) return ResultadoBusquedaOtraSede.NoExiste
            var tuvoFallo = false
            var causaFallo = ""
            var fichaHallada: FichaHeredable? = null

            coroutineScope {
                val busquedas = sedes.map { (sedeId, nombre) ->
                    async {
                        try {
                            val encontrada = CodigoBarraHelper.buscarFichaPorCodigo(db, clienteId, codLimpio, "", sedeId)
                            val producto = encontrada?.let { ProductoParser.parseToMolde(it.documento) }
                            producto?.let { FichaHeredable.desde(it, sedeId, nombre) }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            tuvoFallo = true
                            causaFallo = e.message ?: "Error consultando sede $nombre"
                            null
                        }
                    }
                }
                val resultados = busquedas.awaitAll()
                fichaHallada = resultados.firstOrNull { it != null }
            }

            when {
                fichaHallada != null -> ResultadoBusquedaOtraSede.Encontrada(fichaHallada!!)
                tuvoFallo -> ResultadoBusquedaOtraSede.Fallo(causaFallo.ifBlank { "Revisa tu conexión a internet." })
                else -> ResultadoBusquedaOtraSede.NoExiste
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Búsqueda de la ficha en otras sedes no disponible: ${e.message}")
            ResultadoBusquedaOtraSede.Fallo("No pudimos buscar en otras sedes: revisa tu conexión a internet.")
        }
    }

    /**
     * Sedes del negocio distintas a la actual, con su nombre visible.
     *
     * La sede principal puede existir sin documento propio (farmacias
     * antiguas): se incluye igual para no dejar su catálogo sin mirar.
     *
     * @param clienteId Farmacia dueña del catálogo.
     * @param sucursalActual Sede donde se está creando.
     * @return Pares (sedeId, nombre visible).
     */
    private suspend fun sedesHermanas(
        clienteId: String,
        sucursalActual: String
    ): List<Pair<String, String>> {
        val documentos = FarmadonPaths.sucursales(db, clienteId).get().await().documents
        val nombres = linkedMapOf<String, String>()
        if (sucursalActual != "principal") nombres["principal"] = "Sede principal"
        documentos.forEach { doc ->
            val nombre = doc.getString("nombre")?.trim().orEmpty().ifBlank { doc.id }
            nombres[doc.id] = nombre
        }
        return nombres.entries
            .filter { it.key != sucursalActual }
            .map { it.key to it.value }
    }


    /**
     * Guarda un producto nuevo y devuelve solo su identificador.
     *
     * Se conserva para los flujos que no necesitan la identidad estable del
     * borrador (por ejemplo, la recepción de mercadería). El formulario de
     * creación usa [guardarProductoIdempotente] para que un reintento tras una
     * respuesta perdida no cree un producto duplicado.
     *
     * @param producto Ficha tal como la llenó la persona.
     * @param sucursalId Sede donde nace el producto.
     * @param permitirParecido true si la persona ya confirmó crear un parecido.
     * @param onFase Aviso de cada paso real del guardado para el checklist.
     * @return Identificador del producto creado.
     */
    suspend fun guardarProducto(
        producto: ProductoInventario,
        sucursalId: String = "",
        permitirParecido: Boolean = false,
        onFase: (FaseVerificacion) -> Unit = {}
    ): String = guardarProductoIdempotente(
        producto = producto,
        sucursalId = sucursalId,
        permitirParecido = permitirParecido,
        onFase = onFase
    ).id

    /**
     * Guarda un producto nuevo con una identidad de borrador estable.
     *
     * La ficha, la categoría, los índices, la auditoría y el kardex nacen en
     * una sola unidad atómica. Si la persona no escribió código, el sistema
     * inventa uno (FMD-…) y el candado atómico lo protege: en el rarísimo caso
     * de que ese código justo esté en uso, la respuesta es un mensaje honesto
     * que pide tocar Guardar otra vez, nunca un aviso de código ajeno.
     *
     * Idempotencia: si el mismo borrador ya se guardó (por ejemplo, se perdió
     * la respuesta de red), se devuelve la ficha existente sin volver a
     * escribir ni duplicar nada. Todas las lecturas de la transacción ocurren
     * antes de la primera escritura, como exige Firestore.
     *
     * @param producto Ficha tal como la llenó la persona.
     * @param sucursalId Sede donde nace el producto.
     * @param permitirParecido true si la persona ya confirmó crear un parecido.
     * @param idBorrador Identidad estable del formulario. Si viene vacía se
     *                    genera un documento nuevo (comportamiento anterior).
     * @param onFase Aviso de cada paso real del guardado para el checklist.
     * @return Producto creado o ya existente, con su nombre real.
     */
    suspend fun guardarProductoIdempotente(
        producto: ProductoInventario,
        sucursalId: String = "",
        permitirParecido: Boolean = false,
        idBorrador: String = "",
        onFase: (FaseVerificacion) -> Unit = {}
    ): ResultadoCreacionProducto {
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
        val uniTemp = producto.contenidoUnidad.trim()
        if (empFinal.isNotBlank() && uniTemp.isNotBlank() &&
            !CatalogoEmpaques.combinaEnvaseYUnidad(empFinal, uniTemp)
        ) {
            val fam = CatalogoEmpaques.detectarFamiliaFisica(empFinal, uniTemp)
            throw IllegalArgumentException("Envase '$empFinal' no combina con unidad '$uniTemp'. Usa: ${fam.empaquesCompatibles.take(3).joinToString(", ")} para $uniTemp.")
        }

        // Fraccionamiento: Cajas y Blísteres con más de 1 unidad contable SÍ pueden fraccionarse.
        // Los envases indivisibles, líquidos/cremas o envases de 1 sola unidad se bloquean.
        val cantVal = producto.contenido.trim()
        val unidadVal = producto.contenidoUnidad.trim()
        if (producto.permiteFraccionar && empFinal.isNotBlank() &&
            !CatalogoEmpaques.permiteFraccionarPresentacion(empFinal, unidadVal, cantVal)
        ) {
            if (CatalogoEmpaques.esEmpaqueIndivisible(empFinal)) {
                throw IllegalArgumentException("'$empFinal' es un envase indivisible: no se puede vender fraccionado por unidades sueltas. Cambia a Caja, Blíster o Frasco si vendes en fracciones.")
            } else {
                throw IllegalArgumentException("Solo se puede activar la venta fraccionada cuando el envase contiene más de 1 unidad contable (Tab, Cáp, Sob, Und o Par).")
            }
        }
        // Espejo legacy del envase: sale SOLO del contenido y su unidad, nunca
        // de la dosis. Es la medida que siguen leyendo los módulos viejos y la
        // que entra en la identidad física.
        val medidaEnvase = listOf(cantVal, unidadVal)
            .filter { it.isNotBlank() }
            .joinToString(" ")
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
        // Puerta canónica: el contenido debe ser numérico y mayor a cero, y la
        // unidad debe ser una unidad válida. No se confía en un solo llamador.
        val cantNum = cantVal.replace(',', '.').toDoubleOrNull()
            ?: throw IllegalArgumentException("El contenido debe ser un número mayor a cero.")
        if (cantNum <= 0.0) {
            throw IllegalArgumentException("El contenido debe ser mayor a cero.")
        }
        if (GuardasCrearProducto.contenidoSuperaTope(cantVal)) {
            throw IllegalArgumentException(GuardasCrearProducto.mensajeContenidoSuperaTope())
        }
        if (CatalogoEmpaques.normalizarUnidad(unidadVal).isBlank()) {
            throw IllegalArgumentException("La unidad de medida no es válida.")
        }
        CatalogoEmpaques.errorCantidadYUnidad(cantVal, unidadVal)?.let {
            throw IllegalArgumentException(it)
        }

        onFase(FaseVerificacion.SIN_DUPLICADOS)

        // Identidad estable del borrador: el mismo formulario apunta siempre al
        // mismo documento. Si se perdió la respuesta de un guardado anterior,
        // este documento ya existe y se devuelve sin duplicar.
        val inventarioRef = FarmadonPaths.inventario(db, clienteId, effectiveSucursalId)
        val nuevoDocRef = if (idBorrador.isNotBlank()) {
            inventarioRef.document(idBorrador)
        } else {
            inventarioRef.document()
        }
        val productoId = nuevoDocRef.id

        // Atajo honesto para reintentos: si este borrador ya se guardó, no se
        // vuelven a lanzar las búsquedas de duplicados ni se reescribe la ficha.
        // La transacción vuelve a comprobarlo para cerrar cualquier carrera.
        if (idBorrador.isNotBlank()) {
            val yaGuardado = try {
                nuevoDocRef.get().await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo comprobar si el borrador ya estaba guardado: ${e.message}", e)
                null
            }
            if (yaGuardado?.exists() == true) {
                val nombreGuardado = yaGuardado.getString("nombre")?.trim().orEmpty()
                    .ifBlank { producto.nombre.trim() }
                // Huella completa: la misma función se usa antes y dentro de la
                // transacción para que un reintento o una carrera entre terminales
                // nunca devuelva un documento viejo con datos distintos.
                val guardadoEmpaque = yaGuardado.getString("empaque")?.trim().orEmpty()
                val guardadoContenido = yaGuardado.getString("contenido")?.trim().orEmpty()
                val guardadoUnidad = yaGuardado.getString("contenidoUnidad")?.trim().orEmpty()
                val mismoDato = coincideHuellaProducto(
                    guardado = yaGuardado,
                    producto = producto,
                    empaque = empFinal,
                    contenido = cantVal,
                    unidad = unidadVal
                )
                if (!mismoDato) {
                    throw IllegalArgumentException(
                        "Este borrador ya se guardó con datos distintos ('$nombreGuardado — $guardadoEmpaque · $guardadoContenido $guardadoUnidad'). " +
                            "Revisa la ficha guardada o inicia un borrador nuevo."
                    )
                }
                Log.d(TAG, "Borrador ya guardado; se devuelve sin duplicar: $productoId")
                return ResultadoCreacionProducto(
                    id = productoId,
                    nombreGuardado = nombreGuardado,
                    yaExistia = true
                )
            }
        }

        // Validación rápida fuera de transacción (UX): el blindaje real está DENTRO de la transacción
        val codLimpioPrevio = CodigoBarraHelper.limpiar(producto.codigoBarras)
        if (codLimpioPrevio.isNotBlank()) {
            val existente = buscarProductoPorCodigoBarras(clienteId, producto.codigoBarras, effectiveSucursalId)
            if (existente != null && existente.first != productoId) {
                throw IllegalArgumentException("El código de barras '${producto.codigoBarras}' ya está asignado a '${existente.second}'.")
            }
        }

        val esGeneral = producto.tipoProducto.trim().equals("GENERAL", ignoreCase = true)
        val tipoProductoMapeado = if (esGeneral) "GENERAL" else "MEDICAMENTO"
        // La dosis real se valida y normaliza aquí, antes de tocar la nube: el
        // envase nunca entra como dosis y la unidad debe ser de catálogo.
        val dosisValorFinal = if (esGeneral) "" else CatalogoFarmaceutico.normalizarValorDosis(producto.concentracion)
        val dosisUnidadFinal = if (esGeneral) "" else CatalogoFarmaceutico.normalizarUnidadConcentracion(producto.concentracionUnidad)
        val dosisTextoFinal = if (esGeneral) "" else CatalogoFarmaceutico.unirDosis(dosisValorFinal, dosisUnidadFinal)
        val formaFarmaceuticaFinal = if (esGeneral) "" else producto.formaFarmaceutica.trim()
        val laboratorioFinal = if (esGeneral) "" else producto.laboratorio.trim()

        // GEMELOS JAMÁS (raíz): candidatos por red difusa determinística, que
        // encuentra cualquier typo de 1-2 letras sin importar dónde esté, más la
        // presentación exacta para fichas viejas sin claves difusas. La
        // comparación fina decide: solo la clave exacta bloquea; los typos
        // preguntan con la verdad a la vista; presentación distinta jamás se toca.
        val claveIdentidadNueva = IdentidadProductoHelper
            .claveIdentidad(
                producto.nombre, empFinal, cantVal, unidadVal, medidaEnvase, laboratorioFinal,
                dosis = dosisValorFinal, dosisUnidad = dosisUnidadFinal,
                formaFarmaceutica = formaFarmaceuticaFinal, tipoProducto = tipoProductoMapeado,
                condicionComercial = producto.condicionComercial
            )
        // La falla de fierros (red) viaja intacta con su tipo y causa: quien
        // muestra traduce (ErrorNube). Envolverla como negocio mentiría el tipo
        // y tragaría la cancelación.
        val candidatosIdentidad = IdentidadProductoHelper.buscarCandidatosIdentidad(
            db = db,
            clienteId = clienteId,
            sucursalId = effectiveSucursalId,
            nombre = producto.nombre,
            empaque = empFinal,
            contenido = cantVal,
            unidad = unidadVal,
            medida = medidaEnvase,
            laboratorio = laboratorioFinal,
            // El propio borrador no es un duplicado de sí mismo al reintentar.
            excludeId = productoId,
            dosis = dosisValorFinal,
            dosisUnidad = dosisUnidadFinal,
            formaFarmaceutica = formaFarmaceuticaFinal,
            tipoProducto = tipoProductoMapeado
        )
        val coincidenciaIdentidad = IdentidadProductoHelper.mejorCoincidencia(
            nombre = producto.nombre, empaque = empFinal, contenido = cantVal,
            unidad = unidadVal, medida = medidaEnvase,
            laboratorio = laboratorioFinal,
            candidatos = candidatosIdentidad,
            dosis = dosisValorFinal,
            dosisUnidad = dosisUnidadFinal,
            formaFarmaceutica = formaFarmaceuticaFinal,
            tipoProducto = tipoProductoMapeado,
            condicionComercial = producto.condicionComercial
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
        // Se resuelve DENTRO de la transacción final junto a la ficha: si algo
        // falla, no se guarda nada y jamás queda una categoría huérfana.
        // Idempotente (doc id = llave): dos terminales a la vez terminan con una sola.
        if (producto.categoriaNombre.trim().isBlank()) {
            throw IllegalArgumentException("Elige la categoría del producto (es obligatoria).")
        }

        // Código interno: si el usuario no escanea uno, el sistema crea un código único (FMD-…)
        // dentro de la transacción final.
        val codigoEscaneado = CodigoBarraHelper.limpiar(producto.codigoBarras)
        val fueCodigoAutoGenerado = codigoEscaneado.isBlank()
        if (!fueCodigoAutoGenerado) {
            CodigoBarraHelper.problemaDeLongitud(codigoEscaneado)?.let { throw IllegalArgumentException(it) }
        }
        val principioActivoFinal = if (esGeneral) "" else producto.principioActivo.trim()
        val registroSanitarioFinal = if (esGeneral) "" else producto.registroSanitario.trim()
        val requiereRecetaFinal = if (esGeneral) false else producto.requiereReceta
        val esRefrigeradoFinal = if (esGeneral) false else producto.esRefrigerado
        val clasificacionControlFinal = resolverClasificacionControl(
            esGeneral = esGeneral,
            guardada = producto.clasificacionControl,
            requiereReceta = requiereRecetaFinal
        )
        val tempAlmacenamientoFinal = if (esRefrigeradoFinal) "REFRIGERACION" else "AMBIENTE"

        // Validador de la ficha farmacéutica
        val erroresFicha = ValidadorFichaFarmaceutica.validar(
            esMedicamento = !esGeneral,
            principioActivo = principioActivoFinal,
            concentracion = dosisValorFinal,
            concentracionUnidad = dosisUnidadFinal,
            formaFarmaceutica = formaFarmaceuticaFinal,
            condicionComercial = producto.condicionComercial,
            clasificacionControl = producto.clasificacionControl,
            registroSanitario = registroSanitarioFinal,
            laboratorio = producto.laboratorio
        )
        if (!esGeneral) {
            // Coherencia clínica: la forma no puede contradecir el envase, la
            // unidad del contenido ni la unidad de la concentración.
            CatalogoFarmaceutico.errorFormaYEmpaque(formaFarmaceuticaFinal, empFinal)
                ?.let { throw IllegalArgumentException(it) }
            CatalogoFarmaceutico.errorFormaYUnidad(formaFarmaceuticaFinal, unidadVal)
                ?.let { throw IllegalArgumentException(it) }
            CatalogoFarmaceutico.errorFormaYConcentracion(formaFarmaceuticaFinal, dosisUnidadFinal)
                ?.let { throw IllegalArgumentException(it) }
        }
        if (erroresFicha.isNotEmpty()) {
            throw IllegalArgumentException(erroresFicha.first().mensaje)
        }

        onFase(FaseVerificacion.GUARDANDO)

        val resultado = db.runTransaction { tx ->
            // Cierre de idempotencia dentro del candado: si este mismo borrador
            // ya se guardó, se devuelve su nombre real sin reescribir nada.
            val borradorSnap = tx.get(nuevoDocRef)
            if (borradorSnap.exists()) {
                val nombreGuardadoTx = borradorSnap.getString("nombre")?.trim().orEmpty()
                    .ifBlank { producto.nombre.trim() }
                val guardadoEmpaqueTx = borradorSnap.getString("empaque")?.trim().orEmpty()
                val guardadoContenidoTx = borradorSnap.getString("contenido")?.trim().orEmpty()
                val guardadoUnidadTx = borradorSnap.getString("contenidoUnidad")?.trim().orEmpty()
                val mismoDatoTx = coincideHuellaProducto(
                    guardado = borradorSnap,
                    producto = producto,
                    empaque = empFinal,
                    contenido = cantVal,
                    unidad = unidadVal
                )
                if (!mismoDatoTx) {
                    throw IllegalArgumentException(
                        "Este borrador ya se guardó como '$nombreGuardadoTx — $guardadoEmpaqueTx · $guardadoContenidoTx $guardadoUnidadTx'. " +
                            "Revisa los datos guardados o inicia un borrador nuevo."
                    )
                }
                return@runTransaction ResultadoCreacionProducto(
                    id = productoId,
                    nombreGuardado = nombreGuardadoTx,
                    yaExistia = true
                )
            }

            // Primero TODAS las lecturas: código, categoría e identidad.
            val codLimpioFinal = if (fueCodigoAutoGenerado) {
                seleccionarCodigoAutoEnTransaccion(tx, db, clienteId, effectiveSucursalId)
            } else {
                codigoEscaneado
            }

            if (!fueCodigoAutoGenerado && codLimpioFinal.isNotBlank()) {
                CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codLimpioFinal, productoId, effectiveSucursalId)
            }

            val categoria = CategoriaRepository.resolverEnTransaccion(
                tx, db, clienteId, catSolicitada, producto.categoriaId.trim()
            )
            val catId = categoria.id
            val catFinal = categoria.nombre
            val etiquetasList = listOf(catFinal, empFinal, producto.tipoProducto).filter { it.isNotBlank() }

            // Etiqueta buscadora coherente: nombre + principio activo + contenido + unidad + código
            val nombreBuscado = producto.nombre.trim().lowercase()
            val contenidoBuscado = cantVal.trim().lowercase()
            val unidadBuscada = unidadVal.trim().lowercase()
            val busquedaIndice = listOf(
                nombreBuscado,
                principioActivoFinal.lowercase(),
                producto.principiosActivos.joinToString(" ") { "${it.nombre} ${it.concentracion}" }.lowercase(),
                laboratorioFinal.lowercase(),
                dosisTextoFinal.lowercase(),
                formaFarmaceuticaFinal.lowercase(),
                registroSanitarioFinal.lowercase(),
                "$contenidoBuscado$unidadBuscada",
                "$contenidoBuscado $unidadBuscada",
                codLimpioFinal.lowercase()
            ).filter { it.isNotBlank() }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            val busquedaTokens = BusquedaTokensHelper.generarTokens(busquedaIndice)

            val unidadBaseVal = PerfilUnidades.unidadBaseDe(unidadVal, empFinal)
            val ahoraMs = HoraServidor.ahoraMs()
            val paquete = CrearContrato.paqueteCreacion(
                productoId = productoId,
                clienteId = clienteId,
                sucursalId = effectiveSucursalId,
                nombre = producto.nombre.trim(),
                slug = slugVal,
                principioActivo = principioActivoFinal,
                laboratorio = laboratorioFinal,
                principiosActivos = producto.principiosActivos.map {
                    mapOf(
                        "principioId" to it.principioId,
                        "nombre" to it.nombre,
                        "concentracion" to it.concentracion,
                        "principal" to it.principal
                    )
                },
                codLimpio = codLimpioFinal,
                tipoProductoMapeado = tipoProductoMapeado,
                tipoProductoCrudo = producto.tipoProducto,
                catId = catId,
                catFinal = catFinal,
                etiquetas = etiquetasList,
                proveedorId = producto.proveedorId.trim(),
                proveedorNombre = producto.proveedorNombre.trim(),
                empaque = empFinal,
                contenido = cantVal,
                contenidoUnidad = unidadVal,
                concentracion = dosisValorFinal,
                concentracionUnidad = dosisUnidadFinal,
                formaFarmaceutica = formaFarmaceuticaFinal,
                registroSanitario = registroSanitarioFinal,
                requiereReceta = requiereRecetaFinal,
                esRefrigerado = esRefrigeradoFinal,
                temperatura = tempAlmacenamientoFinal,
                clasificacionControl = clasificacionControlFinal,
                condicionComercial = producto.condicionComercial,
                permiteFraccionar = producto.permiteFraccionar,
                unidadBase = unidadBaseVal,
                busquedaIndice = busquedaIndice,
                busquedaTokens = busquedaTokens,
                identidadClave = claveIdentidadNueva,
                identidadFuzzy = IdentidadProductoHelper.clavesFuzzy(producto.nombre),
                actorUid = actorUid,
                actorEmail = actorEmail,
                usuarioNombre = SessionManager.nombreUsuario
                    .ifBlank { actorEmail }
                    .ifBlank { actorUid },
                usuarioEmail = (actorEmail.ifBlank { SessionManager.email }),
                ahoraMs = ahoraMs
            )

            // Identidad: dos terminales creando el mismo producto → uno gana, el otro recibe la verdad.
            val indiceFantasma = IdentidadProductoHelper
                .verificarIdentidadUnicidadEnTransaccion(
                    tx, db, clienteId, effectiveSucursalId, claveIdentidadNueva, productoId
                )

            // Ya no quedan lecturas: recién ahora se escribe la categoría y se
            // limpia el candado fantasma, junto con la ficha y sus índices.
            CategoriaRepository.escribirCategoriaEnTransaccion(tx, db, clienteId, categoria)
            indiceFantasma?.let { tx.delete(it) }

            tx.set(nuevoDocRef, paquete.ficha)

            // Índices atómicos para futuras verificaciones sin carrera
            IdentidadProductoHelper
                .crearIndiceIdentidadEnTransaccion(
                    tx, db, clienteId, effectiveSucursalId, claveIdentidadNueva, productoId, producto.nombre.trim()
                )
            if (codLimpioFinal.isNotBlank()) {
                CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codLimpioFinal, productoId, producto.nombre.trim(), effectiveSucursalId)
            }

            val auditLocalRef = FarmadonPaths.auditoria(db, clienteId, effectiveSucursalId).document()

            tx.set(auditLocalRef, paquete.auditoria)

            val kardexRef = FarmadonPaths.movimientos(db, clienteId, effectiveSucursalId).document("creacion_$productoId")
            tx.set(kardexRef, paquete.kardex)

            ResultadoCreacionProducto(
                id = productoId,
                nombreGuardado = producto.nombre.trim(),
                yaExistia = false
            )
        }.await()

        Log.d(TAG, "Producto creado exitosamente con ID: $productoId en cliente: $clienteId sucursal: $effectiveSucursalId (yaExistia=${resultado.yaExistia})")
        return resultado
    }

    /**
     * Fija el precio de venta inicial del producto recién creado.
     *
     * Escribe SOLO el precio (ficha + presentación principal) y su rastro de
     * auditoría, en una sola transacción: no toca stock, lotes ni el resto de
     * la ficha. El alta no inventa precios; esta es la puerta que cierra el
     * paso cuando la persona decide fijarlo en ese momento.
     *
     * Primero gana: si otra terminal ya fijó un precio distinto, no se pisa y
     * se explica la causa real. Repetir el MISMO precio es idempotente (un
     * reintento tras perder la respuesta no se convierte en error).
     *
     * @param productoId Producto recién creado en la sede de la sesión.
     * @param precio Precio de venta mayor a cero, de la presentación creada.
     * @return Precio exacto que quedó guardado (redondeado a dos decimales).
     */
    suspend fun guardarPrecioInicial(productoId: String, precio: Double): Double {
        if (productoId.isBlank()) {
            throw IllegalStateException("No hay un producto guardado para fijarle el precio.")
        }
        // El dueño único del dinero redondea antes de escribir: lo que la
        // persona vio en el diálogo es exactamente lo que queda en la ficha.
        val precioRedondeado = MonedaHelper.redondearMoneda(precio)
        if (!precioRedondeado.isFinite() || precioRedondeado <= 0.0) {
            throw IllegalArgumentException("El precio de venta debe ser mayor a cero.")
        }
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            throw IllegalStateException("No tienes una farmacia asignada. Contacta a soporte.")
        }
        val sucursalId = SessionManager.sucursalIdEfectiva
        val actorUid = auth.currentUser?.uid.orEmpty()
        val actorEmail = auth.currentUser?.email.orEmpty()
        val productoRef = FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)

        return db.runTransaction { tx ->
            val snapshot = tx.get(productoRef)
            if (!snapshot.exists()) {
                throw IllegalStateException("El producto ya no existe en el inventario de esta sede.")
            }
            val clienteDoc = snapshot.getString("clienteId").orEmpty()
            if (clienteDoc.isNotBlank() && clienteDoc != clienteId) {
                throw SecurityException("Aislamiento entre farmacias: el producto no pertenece a tu farmacia.")
            }

            val principalId = snapshot.getString("presentacionPrincipalId").orEmpty().ifBlank { productoId }
            @Suppress("UNCHECKED_CAST")
            val presentaciones = (snapshot.get("presentaciones") as? List<Map<String, Any>>).orEmpty()
            val indicePrincipal = presentaciones.indexOfFirst { (it["presentacionId"] as? String) == principalId }
            // Sin la presentación base el precio no llegaría a la caja: se
            // escribiría un monto en la ficha que ninguna presentación cobra.
            // Es un defecto, no un caso normal: se corta con la causa real.
            if (indicePrincipal < 0) {
                throw IllegalStateException(
                    "La ficha no tiene su presentación base. Ábrela en el inventario para fijar el precio."
                )
            }
            val precioPrincipal = (presentaciones.getOrNull(indicePrincipal)?.get("precioventa") as? Number)
                ?.toDouble() ?: 0.0
            val precioActual = (snapshot.get("precioVenta") as? Number)?.toDouble() ?: 0.0

            if (precioActual > 0.0 || precioPrincipal > 0.0) {
                val existente = if (precioActual > 0.0) precioActual else precioPrincipal
                // El mismo intento que sí llegó: no es un conflicto.
                if (kotlin.math.abs(existente - precioRedondeado) < 0.001) return@runTransaction existente
                throw IllegalArgumentException(
                    "Este producto ya tiene un precio fijado. Cámbialo desde su ficha, en Precios."
                )
            }

            val actualizaciones = mutableMapOf<String, Any>(
                "precioVenta" to precioRedondeado,
                "actualizadoEn" to FieldValue.serverTimestamp(),
                "actualizadoEl" to FieldValue.serverTimestamp()
            )
            if (actorUid.isNotBlank()) actualizaciones["actualizadoPor"] = actorUid
            // El precio vive en la presentación creada; las demás (si otra
            // terminal las agregó) se conservan intactas.
            actualizaciones["presentaciones"] = presentaciones.mapIndexed { indice, presentacion ->
                if (indice == indicePrincipal) {
                    presentacion.toMutableMap().apply { put("precioventa", precioRedondeado) }
                } else {
                    presentacion
                }
            }
            tx.update(productoRef, actualizaciones)

            // Rastro con la MISMA forma que la auditoría del alta.
            val auditoriaRef = FarmadonPaths.auditoria(db, clienteId, sucursalId).document()
            tx.set(
                auditoriaRef,
                mapOf(
                    "evento" to "PRECIO_INICIAL_PRODUCTO",
                    "productoId" to productoId,
                    "productoNombre" to (snapshot.getString("nombre") ?: ""),
                    "presentacionId" to principalId,
                    "precio" to precioRedondeado,
                    "tipoProducto" to (snapshot.getString("tipoProducto") ?: ""),
                    "categoriaNombre" to (snapshot.getString("categoriaNombre") ?: ""),
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "fecha" to FieldValue.serverTimestamp()
                )
            )
            precioRedondeado
        }.await()
    }

    internal fun seleccionarCodigoAutoEnTransaccion(
        tx: com.google.firebase.firestore.Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        random: java.util.Random = java.util.Random()
    ): String {
        var candidatoLimpio = ""
        repeat(5) {
            val candidato = "FMD-${random.nextInt(900000) + 100000}"
            val ref = CodigoBarraHelper.indiceRef(db, clienteId, sucursalId, candidato)
            if (!tx.get(ref).exists()) {
                candidatoLimpio = candidato
                return candidatoLimpio
            }
        }
        if (candidatoLimpio.isBlank()) {
            val candidatoTiempo = "FMD-${System.currentTimeMillis().toString().takeLast(8)}"
            val refTiempo = CodigoBarraHelper.indiceRef(db, clienteId, sucursalId, candidatoTiempo)
            if (!tx.get(refTiempo).exists()) {
                candidatoLimpio = candidatoTiempo
            }
        }
        if (candidatoLimpio.isBlank()) {
            throw IllegalStateException("Defecto del sistema [DEF-FMD-001]: No se pudo asignar un código automático único para el producto. Contacta a soporte.")
        }
        return candidatoLimpio
    }

}

/**
 * Compara el código guardado con el que escribió la persona.
 *
 * Si la persona no escribió código, el sistema generó uno automático
 * (FMD-…) y ese código es el mismo borrador: un reintento debe aceptarlo.
 *
 * @param codigoGuardado Código real de la ficha ya guardada.
 * @param codigoEscrito Código que trae el formulario (puede estar vacío).
 * @return true si el código escrito está vacío o coincide con el guardado.
 */
internal fun codigoDeBorradorCoincide(
    codigoGuardado: String,
    codigoEscrito: String
): Boolean = codigoEscrito.isBlank() || codigoGuardado.equals(codigoEscrito, ignoreCase = true)

/**
 * Compara la huella completa de una ficha ya guardada con la ficha que se
 * está intentando guardar.
 *
 * Es la única dueña de la lista de campos de idempotencia: se usa en el
 * atajo previo y dentro de la transacción, para que una carrera entre dos
 * terminales no devuelva como éxito un documento con categoría, código,
 * principio activo, receta, refrigeración, fraccionamiento, clasificación,
 * tipo o condición comercial distintos.
 *
 * @param guardado Documento existente del borrador.
 * @param producto Ficha que se quiere guardar.
 * @param empaque Empaque normalizado del formulario.
 * @param contenido Contenido tal como se guarda.
 * @param unidad Unidad tal como se guarda.
 * @return true si todos los campos de negocio coinciden.
 */
private fun coincideHuellaProducto(
    guardado: DocumentSnapshot,
    producto: ProductoInventario,
    empaque: String,
    contenido: String,
    unidad: String
): Boolean {
    val esGeneral = producto.tipoProducto.trim().equals("GENERAL", ignoreCase = true)
    val principioEsperado = if (esGeneral) "" else producto.principioActivo.trim()
    val laboratorioEsperado = if (esGeneral) "" else producto.laboratorio.trim()
    val principiosEsperados = if (esGeneral) emptyList() else {
        producto.principiosActivos
            .filter { it.nombre.isNotBlank() }
            .map { "${it.nombre.trim().lowercase()}|${it.concentracion.trim().lowercase()}" }
            .sorted()
    }
    val principiosGuardados = if (esGeneral) emptyList() else {
        ((guardado.get("principiosActivos") as? List<*>)?.mapNotNull { item ->
            if (item !is Map<*, *>) return@mapNotNull null
            val n = item["nombre"]?.toString()?.trim()?.lowercase().orEmpty()
            val c = item["concentracion"]?.toString()?.trim()?.lowercase().orEmpty()
            if (n.isBlank()) null else "$n|$c"
        }.orEmpty()).sorted()
    }
    val medidaEsperada = listOf(contenido.trim(), unidad.trim())
        .filter { it.isNotBlank() }
        .joinToString(" ")
    val dosisEsperada = if (esGeneral) "" else CatalogoFarmaceutico.unirDosis(
        CatalogoFarmaceutico.normalizarValorDosis(producto.concentracion),
        CatalogoFarmaceutico.normalizarUnidadConcentracion(producto.concentracionUnidad)
    )
    val dosisGuardada = if (esGeneral) "" else CatalogoFarmaceutico.normalizarDosisTexto(
        CatalogoFarmaceutico.dosisDesdeFicha(
            concentracion = guardado.getString("concentracion").orEmpty(),
            unidad = guardado.getString("concentracionUnidad").orEmpty(),
            legacy = guardado.getString("concentracionFarmaceutica").orEmpty(),
            envase = medidaEsperada
        )
    )
    val formaFarmaceuticaEsperada = if (esGeneral) "" else producto.formaFarmaceutica.trim()
    val registroSanitarioEsperado = if (esGeneral) "" else producto.registroSanitario.trim()
    val condicionComercialEsperada = if (esGeneral) {
        ""
    } else {
        CatalogoFarmaceutico.normalizarCondicionComercial(producto.condicionComercial)
    }
    val recetaEsperada = if (esGeneral) false else producto.requiereReceta
    val refrigeradoEsperado = if (esGeneral) false else producto.esRefrigerado
    val clasificacionEsperada = resolverClasificacionControl(
        esGeneral = esGeneral,
        guardada = producto.clasificacionControl,
        requiereReceta = recetaEsperada
    )
    val tipoEsperado = if (esGeneral) "GENERAL" else "MEDICAMENTO"
    val codigoGuardado = (guardado.getString("codigoBarras") ?: guardado.getString("codigo"))
        ?.trim()
        .orEmpty()
    // La categoría se compara por id cuando la ficha lo trae (una categoría
    // renombrada conserva su id), por nombre canónico o por la llave del texto
    // escrito. Un reintento después de un renombre no debe convertirse en un
    // falso "datos distintos".
    val categoriaCoincide =
        (producto.categoriaId.isNotBlank() &&
            guardado.getString("categoriaId")?.trim().orEmpty() == producto.categoriaId.trim()) ||
            guardado.getString("categoriaNombre")?.trim().orEmpty()
                .equals(producto.categoriaNombre.trim(), ignoreCase = true) ||
            (guardado.getString("categoriaId")?.trim().orEmpty() in
                CatalogoEmpaques.llavesCandidatas(producto.categoriaNombre))

    return guardado.getString("nombre")?.trim().orEmpty()
        .equals(producto.nombre.trim(), ignoreCase = true) &&
        guardado.getString("empaque")?.trim().orEmpty()
            .equals(empaque.trim(), ignoreCase = true) &&
        guardado.getString("contenido")?.trim().orEmpty()
            .equals(contenido.trim(), ignoreCase = true) &&
        guardado.getString("contenidoUnidad")?.trim().orEmpty()
            .equals(unidad.trim(), ignoreCase = true) &&
        guardado.getString("principioActivo")?.trim().orEmpty()
            .equals(principioEsperado, ignoreCase = true) &&
        principiosGuardados == principiosEsperados &&
        guardado.getString("laboratorio")?.trim().orEmpty()
            .equals(laboratorioEsperado, ignoreCase = true) &&
        dosisGuardada == dosisEsperada &&
        guardado.getString("formaFarmaceutica")?.trim().orEmpty()
            .equals(formaFarmaceuticaEsperada, ignoreCase = true) &&
        guardado.getString("registroSanitario")?.trim().orEmpty()
            .equals(registroSanitarioEsperado, ignoreCase = true) &&
        (guardado.getString("condicionComercial")?.trim().orEmpty()
            .let { CatalogoFarmaceutico.normalizarCondicionComercial(it) }) == condicionComercialEsperada &&
        categoriaCoincide &&
        codigoDeBorradorCoincide(codigoGuardado, CodigoBarraHelper.limpiar(producto.codigoBarras)) &&
        guardado.getString("proveedorId")?.trim().orEmpty()
            .equals(producto.proveedorId.trim(), ignoreCase = true) &&
        guardado.getString("proveedorNombre")?.trim().orEmpty()
            .equals(producto.proveedorNombre.trim(), ignoreCase = true) &&
        guardado.getString("medidaConcentracion")?.trim().orEmpty()
            .equals(medidaEsperada, ignoreCase = true) &&
        (guardado.getBoolean("requiereReceta") ?: false) == recetaEsperada &&
        (guardado.getBoolean("esRefrigerado") ?: false) == refrigeradoEsperado &&
        (guardado.getBoolean("permiteFraccionar") ?: false) == producto.permiteFraccionar &&
        guardado.getString("clasificacionControl")?.trim().orEmpty()
            .equals(clasificacionEsperada, ignoreCase = true) &&
        guardado.getString("tipoProducto")?.trim().orEmpty()
            .equals(tipoEsperado, ignoreCase = true)
}


