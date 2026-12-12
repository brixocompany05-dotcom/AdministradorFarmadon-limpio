package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoMaestroContrato
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction

/**
 * Nacimiento y enlace de la cédula maestra dentro de la MISMA transacción de
 * la ficha de sede (R25).
 *
 * La cédula es la dueña de la identidad. Si ya existe una cédula para el mismo
 * código o la misma identidad —aunque viva en otra sede—, esta operación NO
 * crea otra: enlaza la ficha nueva a la cédula existente y devuelve su
 * identidad canónica para que la ficha de sede nazca con los mismos datos.
 */
object ProductoMaestroTransaccion {

    /**
     * Resultado de asegurar la cédula.
     *
     * @param masterId Cédula que gobierna la identidad.
     * @param identidad Identidad canónica que debe quedar en la ficha de sede.
     * @param codigoPrimario Código principal de la cédula, ya limpio.
     * @param precios Precios de venta compartidos por presentación.
     * @param precioPrincipal Precio de la presentación principal.
     */
    data class Resultado(
        val masterId: String,
        val identidad: Map<String, Any>,
        val codigoPrimario: String,
        val precios: Map<String, Double>,
        val precioPrincipal: Double
    )

    /**
     * Asegura la cédula maestra y sus candados antes de escribir la ficha hija.
     *
     * Debe llamarse cuando ya se hicieron todas las lecturas de la transacción
     * y antes de la primera escritura de la ficha de sede. Hace sus propias
     * lecturas y recién después escribe la cédula y los candados.
     *
     * @param tx Transacción en curso.
     * @param db Firestore.
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede donde nace la ficha hija.
     * @param productoId Documento de la ficha hija.
     * @param ficha Ficha completa que se va a guardar en la sede.
     * @param actorEmail Correo de quien crea la ficha, para el rastro del precio.
     * @param actorNombre Nombre visible de quien crea la ficha.
     * @param sedeNombre Nombre visible de la sede que crea la ficha.
     * @return Cédula, identidad canónica y código principal.
     */
    fun asegurarEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        productoId: String,
        ficha: Map<String, Any?>,
        actorEmail: String = "",
        actorNombre: String = "",
        sedeNombre: String = ""
    ): Resultado {
        val identidadOriginal = ProductoMaestroContrato.identidadDesdeFicha(ficha)
        val clave = ProductoMaestroContrato.claveIdentidad(ficha)
        val codigo = ProductoMaestroContrato.codigoPrincipal(ficha)

        var masterId = productoId
        val identidadRef = if (clave.isNotBlank()) {
            FarmadonPaths.productosMaestrosIdentidad(db, clienteId).document(clave)
        } else null
        val codigoRef = if (codigo.isNotBlank()) {
            FarmadonPaths.productosMaestrosCodigos(db, clienteId).document(codigo)
        } else null

        // Todas las lecturas primero.
        val identidadLock = identidadRef?.let { tx.get(it) }
        val codigoLock = codigoRef?.let { tx.get(it) }
        val masterDeIdentidad = identidadLock
            ?.takeIf { it.exists() }
            ?.getString("productoMaestroId")
            .orEmpty()
        val masterDeCodigo = codigoLock
            ?.takeIf { it.exists() }
            ?.getString("productoMaestroId")
            .orEmpty()
        if (masterDeIdentidad.isNotBlank()) masterId = masterDeIdentidad
        if (masterDeCodigo.isNotBlank()) {
            if (masterDeIdentidad.isNotBlank() && masterDeCodigo != masterDeIdentidad) {
                throw IllegalArgumentException(
                    "El código de barras '$codigo' ya pertenece a otro producto de la farmacia."
                )
            }
            if (masterId == productoId) masterId = masterDeCodigo
        }

        val masterRef = FarmadonPaths.productoMaestro(db, clienteId, masterId)
        val masterSnap: DocumentSnapshot = tx.get(masterRef)
        val identidad = if (masterSnap.exists()) {
            ProductoMaestroContrato.identidadDesdeFicha(masterSnap.data.orEmpty())
        } else {
            identidadOriginal
        }

        // El precio de venta es parte de la regla heredada: la cédula lo
        // conserva y todas las sedes lo comparten. Si la cédula es vieja y no
        // tenía precios, adopta los de la ficha que la está creando/enlazando.
        val preciosOriginales = ProductoMaestroContrato.preciosDesdeFicha(ficha)
        val preciosMaestro = if (masterSnap.exists()) {
            leerPrecios(masterSnap.get("preciosPresentaciones"))
        } else {
            mutableMapOf()
        }
        val precios = if (preciosMaestro.isNotEmpty()) preciosMaestro else preciosOriginales
        val precioPrincipal = ProductoMaestroContrato.precioPrincipal(
            ficha = if (masterSnap.exists()) masterSnap.data.orEmpty() else ficha,
            precios = precios
        )

        val codigoPrimario = ProductoMaestroContrato.codigoPrincipal(identidad)
        val sedes = if (masterSnap.exists()) leerSedes(masterSnap.get("sedes")) else mutableMapOf()
        sedes[sucursalId] = productoId

        // Si el código escrito es un alias nuevo de una cédula existente, se
        // conserva como código secundario para que la pistola lo encuentre.
        val identidadFinal = identidad.toMutableMap()
        if (codigo.isNotBlank() && codigo != codigoPrimario) {
            val secundarios = ProductoMaestroContrato.codigosSecundarios(identidad)
                .toMutableSet()
                .apply { add(codigo) }
                .toList()
            identidadFinal["codigosSecundarios"] = secundarios
        }

        // Rastro compartido: solo se mueve cuando el precio de la cédula
        // cambia de verdad. Crear la cédula con su primer precio también
        // cuenta como cambio (antes valía 0.00).
        val precioAnterior = if (masterSnap.exists()) {
            (masterSnap.get("precioVenta") as? Number)?.toDouble() ?: 0.0
        } else {
            0.0
        }
        val precioCambio = kotlin.math.abs(precioPrincipal - precioAnterior) > 0.001
        val ahora = FieldValue.serverTimestamp()
        val rastroPrecio: Map<String, Any> = if (precioCambio) {
            mapOf(
                "precioAnterior" to precioAnterior,
                "precioActualizadoPor" to actorNombre.ifBlank { actorEmail }.ifBlank { "Sin registrar" },
                "precioActualizadoPorEmail" to actorEmail,
                "precioActualizadoEn" to ahora,
                "precioActualizadoEnMs" to HoraServidor.ahoraMs(),
                "precioActualizadoDesdeSede" to sucursalId,
                "precioActualizadoDesdeSedeNombre" to sedeNombre
            )
        } else {
            emptyMap()
        }
        if (masterSnap.exists()) {
            val actualizacion = mutableMapOf<String, Any>(
                "id" to masterId,
                "clienteId" to clienteId,
                "sedes" to sedes,
                "preciosPresentaciones" to precios,
                "precioVenta" to precioPrincipal,
                "actualizadoEn" to ahora
            )
            actualizacion.putAll(rastroPrecio)
            identidadFinal["codigosSecundarios"]?.let { actualizacion["codigosSecundarios"] = it }
            tx.set(masterRef, actualizacion, SetOptions.merge())
        } else {
            tx.set(
                masterRef,
                identidadFinal + mapOf(
                    "id" to masterId,
                    "clienteId" to clienteId,
                    "sedes" to sedes,
                    "preciosPresentaciones" to precios,
                    "precioVenta" to precioPrincipal,
                    "archivadoGlobal" to false,
                    "creadoEn" to ahora,
                    "actualizadoEn" to ahora
                ) + rastroPrecio
            )
        }

        if (identidadRef != null && identidadLock?.exists() != true) {
            tx.set(
                identidadRef,
                mapOf(
                    "productoMaestroId" to masterId,
                    "nombre" to identidadFinal["nombre"]?.toString().orEmpty(),
                    "actualizadoEn" to ahora
                )
            )
        }
        if (codigoRef != null && codigoLock?.exists() != true) {
            tx.set(
                codigoRef,
                mapOf(
                    "productoMaestroId" to masterId,
                    "nombre" to identidadFinal["nombre"]?.toString().orEmpty(),
                    "actualizadoEn" to ahora
                )
            )
        }

        return Resultado(
            masterId = masterId,
            identidad = identidadFinal,
            codigoPrimario = codigoPrimario,
            precios = precios,
            precioPrincipal = precioPrincipal
        )
    }

    /**
     * Resultado de propagar un precio dentro de una transacción.
     *
     * @param masterId Cédula que gobierna el producto.
     * @param sedes Cantidad real de sedes con ficha existente que comparten el precio.
     */
    data class ResultadoPropagacionPrecio(
        val masterId: String,
        val sedes: Int
    )

    /**
     * Refleja el precio y las presentaciones de una ficha editada en la cédula
     * y en las fichas hermanas, DENTRO de la misma transacción que guarda la
     * ficha local (R25/R26).
     *
     * No toca stock, lotes, costo, mínimo, ubicación ni proveedor. Solo lee la
     * cédula y las fichas hermanas y escribe la identidad/precio compartidos.
     * Si algo falla, la transacción completa se revierte: no queda una sede
     * con el precio nuevo y la cédula con el viejo.
     *
     * La cantidad de sedes se calcula contando solo las fichas que existen de
     * verdad: la sede editada más las hermanas que respondieron. Una entrada
     * vieja del mapa `sedes` no infla el número.
     *
     * @param tx Transacción en curso.
     * @param db Firestore.
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede de la ficha editada.
     * @param productoId Ficha editada.
     * @param fichaNueva Ficha completa que quedará en la sede (snapshot + cambios).
     * @param actorEmail Correo de quien cambia el precio.
     * @param actorNombre Nombre visible de quien cambia el precio.
     * @param sedeNombre Nombre visible de la sede que cambia el precio.
     * @return Cédula y cantidad real de sedes con ficha existente.
     */
    fun propagarPrecioEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        productoId: String,
        fichaNueva: Map<String, Any>,
        actorEmail: String = "",
        actorNombre: String = "",
        sedeNombre: String = ""
    ): ResultadoPropagacionPrecio {
        val identidad = ProductoMaestroContrato.identidadDesdeFicha(fichaNueva)
        val precios = ProductoMaestroContrato.preciosDesdeFicha(fichaNueva)
        val principalId = identidad["presentacionPrincipalId"]?.toString().orEmpty()
        val precioPrincipal = ProductoMaestroContrato.precioPrincipal(identidad, precios)
        val masterId = fichaNueva["productoMaestroId"]?.toString()
            ?.takeIf { it.isNotBlank() } ?: productoId
        val masterRef = FarmadonPaths.productoMaestro(db, clienteId, masterId)
        val masterSnap = tx.get(masterRef)
        val sedesActuales = if (masterSnap.exists()) {
            leerSedes(masterSnap.get("sedes"))
        } else {
            mutableMapOf()
        }
        val candidatas = LinkedHashMap(sedesActuales)
        candidatas[sucursalId] = productoId
        val sedesFinales = linkedMapOf<String, String>()

        // Todas las lecturas primero: la transacción exige leer antes de escribir.
        val hermanas = mutableListOf<Triple<String, String, DocumentSnapshot>>()
        for ((sedeId, hijaId) in candidatas) {
            if (sedeId == sucursalId && hijaId == productoId) {
                sedesFinales[sedeId] = hijaId
                continue
            }
            val ref = FarmadonPaths.inventario(db, clienteId, sedeId).document(hijaId)
            val snap = tx.get(ref)
            if (!snap.exists()) continue
            hermanas.add(Triple(sedeId, hijaId, snap))
            sedesFinales[sedeId] = hijaId
        }
        sedesFinales[sucursalId] = productoId

        // Escrituras de las hermanas: solo identidad, presentaciones y precio.
        for ((sedeId, hijaId, snap) in hermanas) {
            val presentaciones = ProductoMaestroContrato.fusionarPresentacionesConPrecios(
                crudoSede = snap.get("presentaciones"),
                crudoMaestro = identidad["presentaciones"],
                precios = precios
            )
            val updates = identidad.toMutableMap().apply {
                this["presentaciones"] = presentaciones
                this["productoMaestroId"] = masterId
            }
            val updatesConPrecios = ProductoMaestroContrato.aplicarPrecios(
                ficha = updates,
                precios = precios,
                principalId = principalId
            )
            tx.set(
                FarmadonPaths.inventario(db, clienteId, sedeId).document(hijaId),
                updatesConPrecios,
                SetOptions.merge()
            )
        }

        // Rastro compartido: el precio anterior sale de la MISMA lectura
        // transaccional de la cédula, así un cambio simultáneo no lo deja viejo.
        val precioAnterior = if (masterSnap.exists()) {
            (masterSnap.get("precioVenta") as? Number)?.toDouble() ?: 0.0
        } else {
            0.0
        }
        val precioCambio = kotlin.math.abs(precioPrincipal - precioAnterior) > 0.001
        val ahora = FieldValue.serverTimestamp()
        val maestro = identidad.toMutableMap().apply {
            this["id"] = masterId
            this["clienteId"] = clienteId
            this["sedes"] = sedesFinales
            this["preciosPresentaciones"] = precios
            this["precioVenta"] = precioPrincipal
            this["actualizadoEn"] = ahora
            if (precioCambio) {
                this["precioAnterior"] = precioAnterior
                this["precioActualizadoPor"] = actorNombre.ifBlank { actorEmail }.ifBlank { "Sin registrar" }
                this["precioActualizadoPorEmail"] = actorEmail
                this["precioActualizadoEn"] = ahora
                this["precioActualizadoEnMs"] = HoraServidor.ahoraMs()
                this["precioActualizadoDesdeSede"] = sucursalId
                this["precioActualizadoDesdeSedeNombre"] = sedeNombre
            }
        }
        if (!masterSnap.exists()) {
            maestro["archivadoGlobal"] = false
            maestro["creadoEn"] = ahora
        }
        tx.set(masterRef, maestro, SetOptions.merge())
        return ResultadoPropagacionPrecio(masterId, sedesFinales.size)
    }

    /**
     * Quita una sede de la cédula maestra cuando su ficha hija se elimina
     * definitivamente, DENTRO de la misma transacción del borrado (R25/R26).
     *
     * Solo quita la entrada si la cédula apunta exactamente a esa ficha. Si la
     * cédula ya apunta a otra ficha de la misma sede, no la toca. La cédula
     * conserva su identidad y precio para futuras importaciones; el conteo de
     * sedes baja en el mismo instante en que la ficha desaparece, así el banner
     * de las otras sedes no queda con un número viejo.
     *
     * @param tx Transacción en curso.
     * @param db Firestore.
     * @param clienteId Farmacia dueña.
     * @param sucursalId Sede cuya ficha se elimina.
     * @param productoId Ficha que se elimina.
     * @param maestroId Cédula que gobierna la ficha (vacía = no hay cédula).
     * @return Verdadero si la cédula existía y se actualizó.
     */
    fun quitarSedeEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        productoId: String,
        maestroId: String
    ): Boolean {
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank() || maestroId.isBlank()) {
            return false
        }
        val masterRef = FarmadonPaths.productoMaestro(db, clienteId, maestroId)
        val masterSnap = tx.get(masterRef)
        if (!masterSnap.exists()) return false
        val sedes = leerSedes(masterSnap.get("sedes"))
        if (sedes[sucursalId] != productoId) return false
        sedes.remove(sucursalId)
        tx.set(
            masterRef,
            mapOf(
                "sedes" to sedes,
                "actualizadoEn" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )
        return true
    }

    /** Convierte el mapa `preciosPresentaciones` en un mapa seguro. */
    private fun leerPrecios(crudo: Any?): MutableMap<String, Double> {
        val mapa = crudo as? Map<*, *> ?: return mutableMapOf()
        val salida = mutableMapOf<String, Double>()
        for ((llave, valor) in mapa) {
            val id = llave?.toString()?.trim().orEmpty()
            val precio = (valor as? Number)?.toDouble() ?: continue
            if (id.isNotBlank()) salida[id] = precio.coerceAtLeast(0.0)
        }
        return salida
    }

    /** Convierte el mapa `sedes` de Firestore en un mapa seguro de IDs. */
    private fun leerSedes(crudo: Any?): MutableMap<String, String> {
        val mapa = crudo as? Map<*, *> ?: return mutableMapOf()
        val salida = mutableMapOf<String, String>()
        for ((llave, valor) in mapa) {
            val sede = llave?.toString()?.trim().orEmpty()
            val hija = valor?.toString()?.trim().orEmpty()
            if (sede.isNotBlank() && hija.isNotBlank()) salida[sede] = hija
        }
        return salida
    }
}
