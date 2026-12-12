package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.util.Date

/**
 * Padre de la ficha y reservas de proveedor (R25).
 *
 * Registrar, editar, archivar y reactivar nacen aquí: misma ficha, mismas
 * reservas de nombre y documento. Si mañana cambia una llave, cambia una sola
 * vez y alcanza a todos los hijos. Puro JVM: se prueba con tests unitarios.
 */
object ProveedorContrato {

    /** Acción del historial de estado: la ficha quedó archivada. */
    const val ACCION_ARCHIVADO: String = "ARCHIVADO"

    /** Acción del historial de estado: la ficha volvió a estar activa. */
    const val ACCION_REACTIVADO: String = "REACTIVADO"

    /**
     * Historial append-only de los cambios de estado de la ficha (F4).
     *
     * Cada archivado y cada reactivación agregan su entrada con quién, cuándo y
     * qué pasó. A diferencia de `desactivadoElMs`/`desactivadoPorEmail` (que
     * solo reflejan el estado vigente), este arreglo nunca se borra: la baja de
     * marzo sigue visible después de reactivar en mayo y archivar de nuevo en julio.
     */
    const val CAMPO_HISTORIAL_ESTADO: String = "historialEstado"

    /**
     * Qué decidió la persona sobre los productos al archivar.
     *
     * Queda escrita en la ficha para que un reintento del mismo intento pueda
     * terminarse sin reescribir quién archivó primero, mientras que una decisión
     * distinta tomada en otra terminal se rechaza como conflicto (R26).
     */
    enum class ModoBaja {
        CONSERVAR,
        TRANSFERIR,
        DESVINCULAR
    }

    /**
     * Llave canónica de nombre de proveedor (una sola dueña, F1).
     *
     * La usan la ficha, la reserva `proveedores_nombres` y los caminos legados
     * que solo identifican al proveedor por su nombre (pedidos y borradores
     * antiguos). Todos comparan exactamente igual: espacios colapsados, las
     * barras que Firestore prohíbe en un ID convertidas en guion y mayúsculas.
     *
     * @param nombre Nombre escrito por la persona, con o sin espacios sobrantes.
     * @return Llave estable de búsqueda.
     */
    fun llaveNombre(nombre: String): String = nombre.trim()
        .replace("/", "-")
        .replace(Regex("\\s+"), " ")
        .uppercase()

    /**
     * Llaves de la ficha local (hija) al nacer.
     *
     * La ficha de la sucursal solo guarda operación y dinero. La identidad
     * (nombre, RUC, contacto, teléfono, email y dirección) vive únicamente en
     * la ficha maestra de la farmacia (R25).
     */
    val LLAVES_FICHA_LOCAL_CREACION: List<String> = listOf(
        "maestroId",
        "montoMinimoPedido",
        "saldoAFavor",
        "historialSaldoAFavor",
        "activo",
        "actualizadoEl"
    )

    /** Llaves de la baja, en orden. */
    val LLAVES_BAJA: List<String> = listOf(
        "activo",
        "desactivadoElMs",
        "desactivadoPorEmail",
        "bajaModo",
        "bajaDestinoId",
        "bajaOperacionId",
        "bajaTotalProductos",
        CAMPO_HISTORIAL_ESTADO,
        "actualizadoEl"
    )

    /** Llaves de la reactivación, en orden. */
    val LLAVES_REACTIVAR: List<String> = listOf(
        "activo",
        "desactivadoElMs",
        "desactivadoPorEmail",
        "bajaModo",
        "bajaDestinoId",
        "bajaOperacionId",
        "bajaTotalProductos",
        CAMPO_HISTORIAL_ESTADO,
        "actualizadoEl"
    )

    /**
     * Ficha local (hija) al nacer: solo operación, saldo en cero y estado activo.
     *
     * @param provId Identificador de la ficha maestra; es el mismo ID de la hija.
     * @param montoMinimo Mínimo de pedido propio de esta sede.
     * @return Mapa listo para set.
     */
    fun fichaLocalCreacion(provId: String, montoMinimo: Double): Map<String, Any> = mapOf(
        "maestroId" to provId,
        "montoMinimoPedido" to montoMinimo,
        "saldoAFavor" to 0.0,
        "historialSaldoAFavor" to emptyList<Any>(),
        "activo" to true,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Ficha local al editar: solo viaja el mínimo de pedido si la persona lo cambió.
     * El saldo, el historial y el estado local nunca se tocan aquí.
     *
     * @param provId Identificador de la ficha maestra.
     * @param montoMinimo Mínimo escrito en el formulario.
     * @param fotoOriginal Foto con la que se abrió el formulario.
     * @return Mapa parcial listo para set con merge.
     */
    fun fichaLocalEdicionParcial(
        provId: String,
        montoMinimo: Double,
        fotoOriginal: Map<String, Any?>?
    ): Map<String, Any> {
        val cambios = mutableMapOf<String, Any>(
            "maestroId" to provId,
            "actualizadoEl" to FieldValue.serverTimestamp()
        )
        val minimoOriginal = fotoOriginal?.get("montoMinimoPedido")
        if (fotoOriginal == null || !esSinCambioRespectoALaFoto(minimoOriginal, montoMinimo)) {
            cambios["montoMinimoPedido"] = montoMinimo
        }
        return cambios
    }

    /**
     * Compara un dato de la ficha sin importar su tipo de origen:
     * Firestore devuelve el mismo número como Long o Double, y el resto como texto.
     */
    private fun sonElMismoDato(actual: Any, nuevo: Any): Boolean = when {
        actual is Number && nuevo is Number -> actual.toDouble() == nuevo.toDouble()
        else -> actual.toString().trim() == nuevo.toString().trim()
    }

    /**
     * Foto fiel de los campos editables del formulario tal como la vio la persona
     * al abrirlo. Es la base para guardar solo lo realmente cambiado (R26).
     *
     * Incluye la identidad compartida y el mínimo de pedido local; cada escritura
     * toma de aquí solo las llaves que le pertenecen.
     */
    fun fotoEditableFormulario(proveedor: Proveedor): Map<String, Any?> = mapOf(
        "nombre" to proveedor.nombre.trim(),
        "idFiscal" to proveedor.idFiscal.trim(),
        "contacto" to proveedor.contacto.trim(),
        "telefono" to proveedor.telefono.trim(),
        "email" to proveedor.email.trim(),
        "direccion" to proveedor.direccion.trim(),
        "montoMinimoPedido" to proveedor.montoMinimoPedido
    )

    /** ¿El valor quedó igual a la foto? Tolerante a nulos y a tipos de número distintos. */
    private fun esSinCambioRespectoALaFoto(original: Any?, nuevo: Any?): Boolean =
        sonElMismoDato(original ?: "", nuevo ?: "")

    /**
     * Reserva única de nombre (una sola dueña para crear y editar).
     *
     * @param proveedorId Id del proveedor dueño.
     * @param momento Marca de tiempo con el reloj del servidor (un solo reloj, F2).
     * @param esCreacion true usa "creadoEl", false usa "actualizadoEl".
     * @return Mapa listo para set.
     */
    fun reservaNombre(
        proveedorId: String,
        momento: Any,
        esCreacion: Boolean
    ): Map<String, Any> = if (esCreacion) {
        mapOf("proveedorId" to proveedorId, "creadoEl" to momento)
    } else {
        mapOf("proveedorId" to proveedorId, "actualizadoEl" to momento)
    }

    /**
     * Reserva única de documento fiscal (una sola dueña para crear y editar).
     *
     * @param proveedorId Id del proveedor dueño.
     * @param nombre Nombre para el mensaje de rebote.
     * @param momento Marca de tiempo con el reloj del servidor (un solo reloj, F2).
     * @param esCreacion true usa "creadoEl", false usa "actualizadoEl".
     * @return Mapa listo para set.
     */
    fun reservaRuc(
        proveedorId: String,
        nombre: String,
        momento: Any,
        esCreacion: Boolean
    ): Map<String, Any> = if (esCreacion) {
        mapOf("proveedorId" to proveedorId, "nombre" to nombre, "creadoEl" to momento)
    } else {
        mapOf("proveedorId" to proveedorId, "nombre" to nombre, "actualizadoEl" to momento)
    }

    /**
     * Entrada del historial de estado (F4): quién, cuándo y qué pasó.
     *
     * La fecha se construye con el mismo instante que la baja (un solo reloj, F2):
     * dentro de un arreglo no se puede usar el centinela del servidor, así que se
     * guarda una fecha real ya corregida por la hora oficial.
     *
     * @param accion [ACCION_ARCHIVADO] o [ACCION_REACTIVADO].
     * @param usuarioEmail Correo de quien hizo el cambio.
     * @param ahoraMs Instante real del cambio.
     * @param modo Decisión sobre los productos (vacío al reactivar).
     * @param destinoId Proveedor destino de una transferencia (vacío si no aplica).
     * @return Mapa listo para arrayUnion.
     */
    fun entradaHistorialEstado(
        accion: String,
        usuarioEmail: String,
        ahoraMs: Long,
        modo: String = "",
        destinoId: String = ""
    ): Map<String, Any> = mapOf(
        "accion" to accion,
        "usuarioEmail" to usuarioEmail.trim(),
        "fecha" to Timestamp(Date(ahoraMs)),
        "modo" to modo,
        "destinoId" to destinoId.trim()
    )

    /**
     * Baja: archiva sin destruir nada contable y deja su entrada en el historial.
     *
     * La firma (`bajaModo`, `bajaDestinoId`, `bajaOperacionId`, `bajaTotalProductos`)
     * describe el intento original completo. Un reintento que termina de mover
     * productos la reutiliza para no reescribir quién archivó primero ni partir la
     * auditoría en operaciones sin relación (F4, R26).
     *
     * @param modo Decisión tomada sobre los productos.
     * @param destinoId Proveedor destino cuando se transfieren productos.
     * @param operacionId Huella estable del intento original (vacía si no movió productos).
     * @param totalProductos Total real de productos del intento original.
     * @param ahoraMs Momento de la baja (reloj oficial).
     * @param usuarioEmail Quien archiva.
     * @return Mapa listo para update.
     */
    fun fichaBaja(
        modo: ModoBaja,
        destinoId: String,
        operacionId: String,
        totalProductos: Int,
        ahoraMs: Long,
        usuarioEmail: String
    ): Map<String, Any> = mapOf(
        "activo" to false,
        "desactivadoElMs" to ahoraMs,
        "desactivadoPorEmail" to usuarioEmail,
        "bajaModo" to modo.name,
        "bajaDestinoId" to destinoId.trim(),
        "bajaOperacionId" to operacionId.trim(),
        "bajaTotalProductos" to totalProductos,
        CAMPO_HISTORIAL_ESTADO to FieldValue.arrayUnion(
            entradaHistorialEstado(
                accion = ACCION_ARCHIVADO,
                usuarioEmail = usuarioEmail,
                ahoraMs = ahoraMs,
                modo = modo.name,
                destinoId = destinoId
            )
        ),
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Reactivación: vuelve a activo, limpia el espejo de la baja vigente y
     * agrega su propia entrada al historial (la baja anterior no se borra, F4).
     *
     * @param ahoraMs Momento de la reactivación (reloj oficial).
     * @param usuarioEmail Quien reactiva.
     * @return Mapa listo para update.
     */
    fun fichaReactivar(ahoraMs: Long, usuarioEmail: String): Map<String, Any> = mapOf(
        "activo" to true,
        "desactivadoElMs" to 0L,
        "desactivadoPorEmail" to "",
        "bajaModo" to FieldValue.delete(),
        "bajaDestinoId" to FieldValue.delete(),
        "bajaOperacionId" to FieldValue.delete(),
        "bajaTotalProductos" to FieldValue.delete(),
        CAMPO_HISTORIAL_ESTADO to FieldValue.arrayUnion(
            entradaHistorialEstado(
                accion = ACCION_REACTIVADO,
                usuarioEmail = usuarioEmail,
                ahoraMs = ahoraMs
            )
        ),
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    // ── AGENDA MAESTRA POR FARMACIA (R25) ────────────────────────────────────

    /** Campos editables de la identidad compartida; el mínimo de pedido es local. */
    private val LLAVES_EDITABLES_IDENTIDAD = listOf(
        "nombre", "idFiscal", "contacto", "telefono", "email", "direccion"
    )

    /** Ficha base de la identidad compartida (sin dinero ni estado local). */
    private fun baseFichaMaestra(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String
    ): MutableMap<String, Any> = mutableMapOf(
        "id" to provId,
        "nombre" to nomLimpio,
        "nombreKey" to nomKey,
        "idFiscal" to rucLimpio,
        "contacto" to contacto,
        "telefono" to telefono,
        "email" to email,
        "direccion" to direccion,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Entrada de una sede dentro del mapa `sedes` de la identidad maestra.
     *
     * @param sedeNombre Nombre visible de la sede.
     * @param activo true si la sede puede seguir pidiendo a este proveedor.
     * @return Mapa anidado listo para merge.
     */
    fun entradaSede(sedeNombre: String, activo: Boolean): Map<String, Any> = mapOf(
        "nombre" to sedeNombre.trim(),
        "activo" to activo,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Identidad maestra al registrarla por primera vez.
     *
     * @param sedeId Sede donde nace la ficha.
     * @param sedeNombre Nombre visible de esa sede.
     * @return Mapa completo listo para set con merge.
     */
    @Suppress("LongParameterList")
    fun fichaMaestraCreacion(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        sedeId: String,
        sedeNombre: String
    ): Map<String, Any> = baseFichaMaestra(
        provId, nomLimpio, nomKey, rucLimpio, contacto, telefono, email, direccion
    ).apply {
        put("activo", true)
        put("sedes", mapOf(sedeId.trim() to entradaSede(sedeNombre, true)))
        put("creadoEl", FieldValue.serverTimestamp())
    }

    /**
     * Identidad maestra al editarla: viajan SOLO los campos que la persona cambió.
     *
     * El mínimo de pedido, el saldo y el historial no son parte de la identidad
     * y nunca se escriben aquí.
     *
     * @param fichaOriginal Foto con la que se abrió el formulario; null = completa.
     * @return Mapa parcial (o completo) listo para set con merge.
     */
    @Suppress("LongParameterList")
    fun fichaMaestraEdicionParcial(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        fichaOriginal: Map<String, Any?>?
    ): Map<String, Any> {
        val completa = baseFichaMaestra(
            provId, nomLimpio, nomKey, rucLimpio, contacto, telefono, email, direccion
        )
        val foto = fichaOriginal ?: return completa
        val editadas = LLAVES_EDITABLES_IDENTIDAD.filter { clave ->
            !esSinCambioRespectoALaFoto(foto[clave], completa[clave])
        }.toSet()
        return completa.filterKeys { it == "id" || it == "actualizadoEl" || it in editadas }
            .toMutableMap()
            .apply {
                if ("nombre" in editadas) put("nombreKey", nomKey)
            }
    }

    /**
     * Pausa la identidad en UNA sede y, si era la última, la archiva para toda
     * la farmacia. Las demás sedes conservan su propia ficha y su dinero.
     *
     * @param sedeId Sede que deja de usar al proveedor.
     * @param sedeNombre Nombre visible de esa sede.
     * @param quedanOtrasSedes true si otra sede sigue activa.
     * @return Mapa listo para set con merge.
     */
    fun fichaMaestraBajaEnSede(
        sedeId: String,
        sedeNombre: String,
        quedanOtrasSedes: Boolean,
        ahoraMs: Long,
        usuarioEmail: String
    ): Map<String, Any> {
        val cambios = mutableMapOf<String, Any>(
            "sedes" to mapOf(sedeId.trim() to entradaSede(sedeNombre, false)),
            "actualizadoEl" to FieldValue.serverTimestamp()
        )
        if (!quedanOtrasSedes) {
            cambios["activo"] = false
            cambios["archivadoElMs"] = ahoraMs
            cambios["archivadoPorEmail"] = usuarioEmail.trim()
        }
        return cambios
    }

    /**
     * Reactiva la identidad en una sede y, con ella, la agenda global.
     *
     * @param sedeId Sede que vuelve a usar al proveedor.
     * @param sedeNombre Nombre visible de esa sede.
     * @return Mapa listo para set con merge.
     */
    fun fichaMaestraReactivarEnSede(
        sedeId: String,
        sedeNombre: String
    ): Map<String, Any> = mapOf(
        "activo" to true,
        "archivadoElMs" to FieldValue.delete(),
        "archivadoPorEmail" to FieldValue.delete(),
        "sedes" to mapOf(sedeId.trim() to entradaSede(sedeNombre, true)),
        "actualizadoEl" to FieldValue.serverTimestamp()
    )
}
