package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.DatosIdentidad
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Reparación única de la identidad del catálogo, aislada por SEDE:
 *  - Escribe `identidadClave`/`identidadFuzzy` en las fichas que no lo tengan
 *    (los productos nuevos ya nacen con ellos).
 *  - Reconstruye los candados atómicos `idn-` que falten, sin pisar al dueño
 *    legítimo cuando dos fichas comparten la misma identidad (eso se reporta).
 *  - Libera candados fantasma (su dueño ya no existe) e índices legacy muertos.
 * No inventa datos: solo indexa lo que ya existe. Idempotente: correrla de
 * nuevo no cambia nada de lo que ya está bien.
 */
class ReparacionIdentidadRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {

    data class ConflictoIdentidad(
        val nombreA: String,
        val nombreB: String
    )

    data class ReporteReparacion(
        val totalProductos: Int,
        val reparados: Int,
        val yaEstabanBien: Int,
        val omitidos: Int,
        val indicesCreados: Int,
        val fantasmasLiberados: Int,
        val conflictos: List<ConflictoIdentidad>,
        // Si la marca de sede reparada no se pudo guardar, se dice con verdad:
        // los próximos guardados harán la verificación completa (más lecturas).
        val marcaNoGuardada: Boolean = false
    )

    private data class Ficha(
        val id: String,
        val nombre: String,
        val clave: String,
        val fuzzy: List<String>,
        val camposOk: Boolean
    )

    /**
     * Ficha tal como se leyó, solo con los campos que usa la reparación.
     *
     * La lectura por páginas guarda esto (texto corto) en vez de retener el
     * documento completo de la nube: la memoria queda acotada aunque la sede
     * tenga miles de productos.
     */
    private data class FichaCruda(
        val id: String,
        val nombre: String?,
        val laboratorio: String?,
        val empaque: String?,
        val contenido: String?,
        val contenidoUnidad: String?,
        val unidadBase: String?,
        val medidaConcentracion: String?,
        val concentracion: String?,
        val concentracionUnidad: String?,
        val concentracionFarmaceutica: String?,
        val formaFarmaceutica: String?,
        val tipoProducto: String?,
        val condicionComercial: String?,
        val identidadClave: String?,
        val identidadFuzzyTiene: Boolean
    )

    /**
     * Índice tal como se leyó, solo con los campos que usa la reparación.
     */
    private data class IndiceCrudo(
        val id: String,
        val clave: String?,
        val productoId: String?
    )

    private sealed class Op {
        /** Escribe identidad en la ficha (solo si la ficha sigue viva). */
        data class Ficha(val datos: Map<String, Any>) : Op()
        /** Crea o toma el candado (solo si está libre o es del mismo dueño). */
        data class Indice(val datos: Map<String, Any>, val duenio: String) : Op()
        /** Borra candado fantasma o legacy (solo si sigue muerto). */
        object Borrar : Op()
    }

    private val LOTE_ESCRITURA = 350

    /**
     * Lee las fichas de la sede por páginas, con conteo exacto.
     *
     * Cada página trae como máximo [TAMANO_PAGINA_LECTURA_REPARACION] fichas y
     * solo guarda los campos que usa la reparación ([FichaCruda]): ninguna
     * página se salta, así el total del reporte es exacto.
     *
     * @param clienteId Farmacia dueña de la sede.
     * @param sucursalId Sede que se lee.
     * @return Las fichas crudas de toda la sede, en orden de lectura.
     */
    private suspend fun leerFichasPaginadas(
        clienteId: String,
        sucursalId: String
    ): List<FichaCruda> {
        val inventarioCol = FarmadonPaths.inventario(db, clienteId, sucursalId)
        val crudas = ArrayList<FichaCruda>()
        var ultimo: DocumentSnapshot? = null
        while (true) {
            var consulta = inventarioCol.limit(TAMANO_PAGINA_LECTURA_REPARACION.toLong())
            val cursor = ultimo
            if (cursor != null) consulta = consulta.startAfter(cursor)
            val pagina = consulta.get().await()
            if (pagina.isEmpty) break
            pagina.documents.forEach { doc ->
                crudas.add(
                    FichaCruda(
                        id = doc.id,
                        nombre = doc.getString("nombre"),
                        laboratorio = doc.getString("laboratorio"),
                        empaque = doc.getString("empaque"),
                        contenido = doc.getString("contenido"),
                        contenidoUnidad = doc.getString("contenidoUnidad"),
                        unidadBase = doc.getString("unidadBase"),
                        medidaConcentracion = doc.getString("medidaConcentracion"),
                        concentracion = doc.getString("concentracion"),
                        concentracionUnidad = doc.getString("concentracionUnidad"),
                        concentracionFarmaceutica = doc.getString("concentracionFarmaceutica"),
                        formaFarmaceutica = doc.getString("formaFarmaceutica"),
                        tipoProducto = doc.getString("tipoProducto"),
                        condicionComercial = doc.getString("condicionComercial"),
                        identidadClave = doc.getString("identidadClave"),
                        identidadFuzzyTiene = (doc.get("identidadFuzzy") as? List<*>)?.isNotEmpty() == true
                    )
                )
            }
            ultimo = pagina.documents.last()
            if (pagina.size() < TAMANO_PAGINA_LECTURA_REPARACION) break
        }
        return crudas
    }

    /**
     * Lee los índices de la sede por páginas, sin saltar ninguno.
     *
     * Cada página trae como máximo [TAMANO_PAGINA_LECTURA_REPARACION] índices y
     * solo guarda los campos que usa la reparación ([IndiceCrudo]).
     *
     * @param clienteId Farmacia dueña de la sede.
     * @param sucursalId Sede que se lee.
     * @return Los índices crudos de toda la sede, en orden de lectura.
     */
    private suspend fun leerIndicesPaginados(
        clienteId: String,
        sucursalId: String
    ): List<IndiceCrudo> {
        val indicesCol = FarmadonPaths.indicesFichas(db, clienteId, sucursalId)
        val crudos = ArrayList<IndiceCrudo>()
        var ultimo: DocumentSnapshot? = null
        while (true) {
            var consulta = indicesCol.limit(TAMANO_PAGINA_LECTURA_REPARACION.toLong())
            val cursor = ultimo
            if (cursor != null) consulta = consulta.startAfter(cursor)
            val pagina = consulta.get().await()
            if (pagina.isEmpty) break
            pagina.documents.forEach { doc ->
                crudos.add(
                    IndiceCrudo(
                        id = doc.id,
                        clave = doc.getString("clave"),
                        productoId = doc.getString("productoId")
                    )
                )
            }
            ultimo = pagina.documents.last()
            if (pagina.size() < TAMANO_PAGINA_LECTURA_REPARACION) break
        }
        return crudos
    }

    /**
     * Repara la identidad del catálogo de la sede, leyendo por páginas.
     *
     * Lee fichas e índices por páginas acotadas ([TAMANO_PAGINA_LECTURA_REPARACION]):
     * la memoria queda acotada aunque la sede tenga miles de productos, y el
     * conteo del reporte sigue siendo exacto porque se acumula página por
     * página. El avance se reporta con el total real una vez leído todo.
     *
     * @param clienteId Farmacia dueña de la sede.
     * @param sucursalId Sede que se verifica.
     * @param onProgreso Avance (hechos, total) durante el análisis.
     * @return Reporte con conteos exactos de lo aplicado de verdad.
     */
    suspend fun reparar(
        clienteId: String,
        sucursalId: String,
        onProgreso: (hechos: Int, total: Int) -> Unit = { _, _ -> }
    ): ReporteReparacion {
        require(clienteId.isNotBlank() && sucursalId.isNotBlank()) {
            "Sesión no válida: falta la farmacia o la sede."
        }

        val fichasCrudas = leerFichasPaginadas(clienteId, sucursalId)
        val indicesCrudos = leerIndicesPaginados(clienteId, sucursalId)
        val indicesCrudosPorId = indicesCrudos.associateBy { it.id }
        val idsVivos = fichasCrudas.map { it.id }.toSet()

        // ── 1. Identidad real de cada ficha viva ────────────────────
        val fichas = ArrayList<Ficha>(fichasCrudas.size)
        var omitidos = 0
        val total = fichasCrudas.size
        for ((i, cruda) in fichasCrudas.withIndex()) {
            val nombre = cruda.nombre?.trim().orEmpty()
            val laboratorio = cruda.laboratorio?.trim().orEmpty()
            val empaque = cruda.empaque?.trim().orEmpty()
            val contenido = cruda.contenido?.trim().orEmpty()
            val unidad = (cruda.contenidoUnidad ?: cruda.unidadBase)?.trim().orEmpty()
            val medida = (cruda.medidaConcentracion ?: cruda.concentracion)?.trim().orEmpty()
            val huella = huellaFichaReparacion(
                nombre = nombre,
                laboratorio = laboratorio,
                empaque = empaque,
                contenido = contenido,
                unidad = unidad,
                medida = medida,
                identidadClaveActual = cruda.identidadClave,
                fuzzyYaTiene = cruda.identidadFuzzyTiene,
                dosis = CatalogoFarmaceutico.dosisDesdeFicha(
                    concentracion = cruda.concentracion.orEmpty(),
                    unidad = cruda.concentracionUnidad.orEmpty(),
                    legacy = cruda.concentracionFarmaceutica.orEmpty(),
                    envase = medida
                ),
                formaFarmaceutica = cruda.formaFarmaceutica.orEmpty(),
                tipoProducto = cruda.tipoProducto.orEmpty(),
                condicionComercial = cruda.condicionComercial.orEmpty()
            )
            if (huella == null) {
                omitidos++
                onProgreso(i + 1, total)
                continue
            }
            fichas.add(Ficha(cruda.id, nombre, huella.clave, huella.fuzzy, huella.camposOk))
            onProgreso(i + 1, total)
        }

        // ── 2. Dueño elegido por clave (respeta el candado vivo) ────
        val vivasPorClave = fichas.groupBy { it.clave }
        val duenioIndicePorClave = HashMap<String, String>()
        for (d in indicesCrudos) {
            val clave = d.clave?.takeIf { it.isNotBlank() } ?: continue
            val pid = d.productoId?.takeIf { it.isNotBlank() } ?: continue
            duenioIndicePorClave.putIfAbsent(clave, pid)
        }
        val duenioElegidoPorClave = HashMap<String, String>()
        for ((clave, lista) in vivasPorClave) {
            val actual = duenioIndicePorClave[clave]
            val elegido = if (actual != null && lista.any { it.id == actual }) actual else lista.first().id
            duenioElegidoPorClave[clave] = elegido
        }

        // ── 3. Operaciones: fichas, índices y limpieza ──────────────
        val ops = LinkedHashMap<String, Pair<DocumentReference, Op>>()

        fun planificar(ref: DocumentReference, op: Op) {
            ops[ref.path] = ref to op
        }

        // Primero la limpieza (los sets posteriores mandan si toca el mismo doc).
        val indicesCol = FarmadonPaths.indicesFichas(db, clienteId, sucursalId)
        for (d in indicesCrudos) {
            val esIdentidad = d.id.startsWith("idn-")
            val duenio = d.productoId?.takeIf { it.isNotBlank() }
            val vivo = duenio != null && duenio in idsVivos
            val debeBorrar = if (esIdentidad) !vivo else true // legacy: nadie lo usa ya
            if (debeBorrar) {
                planificar(indicesCol.document(d.id), Op.Borrar)
            }
        }

        for (f in fichas) {
            val esDuenio = duenioElegidoPorClave[f.clave] == f.id
            val indiceRef = IdentidadProductoHelper.indiceIdentidadRef(db, clienteId, sucursalId, f.clave)
            val indiceCrudo = indicesCrudosPorId[indiceRef.id]
            val indiceOk = indiceCrudo?.productoId == f.id

            if (!f.camposOk) {
                planificar(
                    FarmadonPaths.inventario(db, clienteId, sucursalId).document(f.id),
                    Op.Ficha(
                        mapOf(
                            "identidadClave" to f.clave,
                            "identidadFuzzy" to f.fuzzy
                        )
                    )
                )
            }
            if (esDuenio && !indiceOk) {
                planificar(
                    indiceRef,
                    Op.Indice(
                        IdentidadProductoHelper.mapaIndiceIdentidad(f.clave, f.id, f.nombre),
                        duenio = f.id
                    )
                )
            }
        }

        // ── 4. Conflictos: dos fichas vivas con la misma identidad ──
        val conflictos = mutableListOf<ConflictoIdentidad>()
        for ((_, lista) in vivasPorClave) {
            if (lista.size > 1) {
                val primera = lista.first()
                lista.drop(1).forEach { otra ->
                    conflictos += ConflictoIdentidad(
                        nombreA = primera.nombre,
                        nombreB = otra.nombre
                    )
                }
            }
        }

        // ── 5. Escribir por lotes verificados (nada a ciegas) ────
        // Cada lote se confirma contra el estado fresco dentro de su propio
        // candado: lo que cambió desde la lectura (ficha borrada, candado
        // reclamado por otro vivo) se salta en vez de pisarse. Si un lote
        // falla, lo anterior sigue válido y reintentar termina el resto
        // (idempotente); la marca final no se escribe, así nadie cree que
        // terminó. Los conteos salen de lo aplicado de verdad, no del plan.
        data class LoteAplicado(
            val fichas: Set<String>,
            val saltadas: Set<String>,
            val indices: Int,
            val borrados: Int
        )
        val fichasReparadas = mutableSetOf<String>()
        val fichasSaltadas = mutableSetOf<String>()
        var indicesCreados = 0
        var fantasmasLiberados = 0
        val operaciones = ops.values.toList()
        operaciones.chunked(LOTE_ESCRITURA).forEach { lote ->
            val aplicado = db.runTransaction { tx ->
                val fichas = mutableSetOf<String>()
                val saltadas = mutableSetOf<String>()
                var indices = 0
                var borrados = 0
                for ((ref, op) in lote) {
                    when (op) {
                        is Op.Ficha -> {
                            val fresco = tx.get(ref)
                            val claveFresca = fresco.getString("identidadClave")
                            val fuzzyFresco = (fresco.get("identidadFuzzy") as? List<*>)?.isNotEmpty() == true
                            val clavePlaneada = op.datos["identidadClave"] as? String ?: ""
                            if (!debeEscribirFicha(fresco.exists(), claveFresca, fuzzyFresco, clavePlaneada)) {
                                saltadas.add(ref.id)
                                continue
                            }
                            tx.set(ref, op.datos, com.google.firebase.firestore.SetOptions.merge())
                            fichas.add(ref.id)
                        }
                        is Op.Indice -> {
                            val fresco = tx.get(ref)
                            val duenioFresco = fresco.getString("productoId")?.takeIf { it.isNotBlank() }
                            // Solo se pregunta si el dueño vive cuando otro reclama el candado.
                            val duenioVivo = if (fresco.exists() && duenioFresco != null && duenioFresco != op.duenio) {
                                tx.get(
                                    FarmadonPaths.inventario(db, clienteId, sucursalId).document(duenioFresco)
                                ).exists()
                            } else true
                            if (!debeTomarIndice(fresco.exists(), duenioFresco, op.duenio, duenioVivo)) {
                                saltadas.add(op.duenio)
                                continue
                            }
                            tx.set(ref, op.datos, com.google.firebase.firestore.SetOptions.merge())
                            fichas.add(op.duenio)
                            indices++
                        }
                        Op.Borrar -> {
                            val fresco = tx.get(ref)
                            val esIdentidad = ref.id.startsWith("idn-")
                            val duenio = fresco.getString("productoId")?.takeIf { it.isNotBlank() }
                            val duenioVivo = if (esIdentidad && fresco.exists() && duenio != null) {
                                tx.get(
                                    FarmadonPaths.inventario(db, clienteId, sucursalId).document(duenio)
                                ).exists()
                            } else false
                            if (!debeBorrarIndice(esIdentidad, fresco.exists(), duenio, duenioVivo)) continue
                            tx.delete(ref)
                            borrados++
                        }
                    }
                }
                LoteAplicado(fichas, saltadas, indices, borrados)
            }.await()
            fichasReparadas.addAll(aplicado.fichas)
            fichasSaltadas.addAll(aplicado.saltadas)
            indicesCreados += aplicado.indices
            fantasmasLiberados += aplicado.borrados
        }
        val soloSaltadas = fichasSaltadas - fichasReparadas

        // Marca de sede reparada: habilita saltar la red de presentación en los
        // guardados (las fichas ya tienen huella). Si no se puede guardar, se
        // reporta: nunca se miente sobre el estado del mantenimiento.
        val marcaOk = try {
            FarmadonPaths.marcaIdentidadSede(db, clienteId, sucursalId).set(
                mapOf(
                    "identidadReparadaVersion" to 1L,
                    "identidadReparadaEn" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            true
        } catch (e: Exception) {
            false
        }

        return ReporteReparacion(
            totalProductos = total,
            reparados = fichasReparadas.size,
            yaEstabanBien = fichas.size - fichasReparadas.size - soloSaltadas.size,
            omitidos = omitidos + soloSaltadas.size,
            indicesCreados = indicesCreados,
            fantasmasLiberados = fantasmasLiberados,
            conflictos = conflictos,
            marcaNoGuardada = !marcaOk
        )
    }

    companion object {
        /**
         * Fichas o índices por página al leer la sede para repararla.
         *
         * Cada página está acotada en memoria y ninguna se salta: el total del
         * reporte es exacto aunque la sede tenga miles de productos.
         */
        const val TAMANO_PAGINA_LECTURA_REPARACION = 500

        /**
         * Huella de identidad calculada para una ficha.
         *
         * @param clave Clave canónica de la ficha.
         * @param fuzzy Huella de búsqueda difusa del nombre.
         * @param camposOk Verdadero cuando la ficha ya trae la huella bien.
         */
        data class HuellaFichaCalculada(
            val clave: String,
            val fuzzy: List<String>,
            val camposOk: Boolean
        )

        /**
         * Calcula la huella de identidad de una ficha (pura, con pruebas).
         *
         * Dueña única del cálculo (R25): la usa la reparación al analizar cada
         * ficha leída por páginas. Sin nombre no hay huella (la ficha se omite,
         * igual que antes). La ficha ya está bien solo cuando trae esta misma
         * clave y huella de búsqueda.
         *
         * @param nombre Nombre ya limpio.
         * @param empaque Empaque ya limpio.
         * @param contenido Contenido ya limpio.
         * @param unidad Unidad ya limpia.
         * @param medida Medida ya limpia.
         * @param identidadClaveActual Clave que trae la ficha (o null).
         * @param fuzzyYaTiene Verdadero cuando trae huella de búsqueda.
         * @return La huella calculada, o null cuando no hay nombre.
         */
        fun huellaFichaReparacion(
            nombre: String,
            empaque: String,
            contenido: String,
            unidad: String,
            medida: String,
            identidadClaveActual: String?,
            fuzzyYaTiene: Boolean,
            laboratorio: String = "",
            dosis: String = "",
            formaFarmaceutica: String = "",
            tipoProducto: String = "",
            condicionComercial: String = ""
        ): HuellaFichaCalculada? {
            if (nombre.isBlank()) return null
            val clave = IdentidadProductoHelper.claveIdentidad(
                DatosIdentidad(
                    nombre = nombre, empaque = empaque, contenido = contenido, unidad = unidad,
                    medida = medida, laboratorio = laboratorio, dosis = dosis,
                    formaFarmaceutica = formaFarmaceutica, tipoProducto = tipoProducto,
                    condicionComercial = condicionComercial
                )
            )
            val fuzzy = IdentidadProductoHelper.clavesFuzzy(nombre)
            return HuellaFichaCalculada(
                clave = clave,
                fuzzy = fuzzy,
                camposOk = identidadClaveActual == clave && fuzzyYaTiene
            )
        }

        /**
         * Decide si se escribe identidad en la ficha (pura, con pruebas).
         *
         * Solo cuando la ficha sigue viva y le falta la huella. Jamás resucita
         * una ficha borrada ni pisa una que otro terminal ya dejó bien.
         *
         * @param existe La ficha sigue viva en la nube.
         * @param claveFresca Clave que tiene ahora (o null).
         * @param fuzzyCompleto Ya tiene huella de búsqueda.
         * @param clavePlaneada Clave que se planeó escribir.
         * @return true si se escribe, false si se salta.
         */
        fun debeEscribirFicha(
            existe: Boolean,
            claveFresca: String?,
            fuzzyCompleto: Boolean,
            clavePlaneada: String
        ): Boolean {
            if (!existe) return false
            if (claveFresca == clavePlaneada && fuzzyCompleto) return false
            return true
        }

        /**
         * Decide si se toma el candado de identidad (pura, con pruebas).
         *
         * Solo cuando está libre, es del mismo dueño o el dueño anterior murió.
         * Jamás pisa el candado vivo de otro producto.
         *
         * @param existe El candado existe en la nube.
         * @param duenioFresco Dueño actual (o null).
         * @param duenioPlaneado Dueño que se planeó dejar.
         * @param duenioFrescoVivo El dueño actual sigue vivo (solo se usa si difiere).
         * @return true si se escribe, false si se salta.
         */
        fun debeTomarIndice(
            existe: Boolean,
            duenioFresco: String?,
            duenioPlaneado: String,
            duenioFrescoVivo: Boolean
        ): Boolean {
            if (!existe) return true
            if (duenioFresco.isNullOrBlank() || duenioFresco == duenioPlaneado) return true
            return !duenioFrescoVivo
        }

        /**
         * Decide si se borra un índice (pura, con pruebas).
         *
         * Los legacy se borran siempre (nadie los usa); los de identidad solo
         * cuando no tienen dueño vivo. Jamás borra el candado de un vivo.
         *
         * @param esIdentidad Es candado de identidad (idn-).
         * @param existe El índice existe en la nube.
         * @param duenio Dueño actual (o null).
         * @param duenioVivo El dueño sigue vivo (solo se usa en identidad con dueño).
         * @return true si se borra, false si se salta.
         */
        fun debeBorrarIndice(
            esIdentidad: Boolean,
            existe: Boolean,
            duenio: String?,
            duenioVivo: Boolean
        ): Boolean {
            if (!existe) return false
            if (!esIdentidad) return true
            if (duenio.isNullOrBlank()) return true
            return !duenioVivo
        }
    }
}
