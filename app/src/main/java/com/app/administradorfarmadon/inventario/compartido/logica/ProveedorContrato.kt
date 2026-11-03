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

    /** Llaves de la ficha en creación, en orden. */
    val LLAVES_FICHA_CREACION: List<String> = listOf(
        "id",
        "nombre",
        "nombreKey",
        "idFiscal",
        "contacto",
        "telefono",
        "email",
        "direccion",
        "montoMinimoPedido",
        "actualizadoEl",
        "activo"
    )

    /** Llaves de la ficha en edición, en orden (el saldo y el estado se conservan). */
    val LLAVES_FICHA_EDICION: List<String> = listOf(
        "id",
        "nombre",
        "nombreKey",
        "idFiscal",
        "contacto",
        "telefono",
        "email",
        "direccion",
        "montoMinimoPedido",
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

    private fun baseFicha(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double
    ): MutableMap<String, Any> = mutableMapOf(
        "id" to provId,
        "nombre" to nomLimpio,
        "nombreKey" to nomKey,
        "idFiscal" to rucLimpio,
        "contacto" to contacto,
        "telefono" to telefono,
        "email" to email,
        "direccion" to direccion,
        "montoMinimoPedido" to montoMinimo,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Ficha completa al registrar (nace activo).
     *
     * @return Mapa listo para set con merge.
     */
    @Suppress("LongParameterList")
    fun fichaCreacion(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double
    ): Map<String, Any> = baseFicha(
        provId, nomLimpio, nomKey, rucLimpio, contacto, telefono, email, direccion, montoMinimo
    ).apply { put("activo", true) }

    /**
     * Ficha al editar (saldo, historial y estado se conservan por merge).
     *
     * @return Mapa listo para set con merge.
     */
    @Suppress("LongParameterList")
    fun fichaEdicion(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double
    ): Map<String, Any> = baseFicha(
        provId, nomLimpio, nomKey, rucLimpio, contacto, telefono, email, direccion, montoMinimo
    )

    /** Llaves de negocio comparables para reconocer un reintento (el sello del servidor nunca se compara). */
    private val LLAVES_COMPARABLES_FICHA = listOf(
        "id", "nombre", "nombreKey", "idFiscal", "contacto", "telefono",
        "email", "direccion", "montoMinimoPedido", "activo"
    )

    /**
     * ¿Este documento ya contiene exactamente la ficha que se intentó guardar?
     *
     * Resuelve el corte de internet del trabajo diario: la persona toca *Guardar*,
     * el proveedor queda registrado, pero la respuesta se pierde y la app lo toma
     * como fallo. Al volver a tocar *Guardar*, este reconocedor devuelve éxito
     * honesto en lugar del falso "ya existe" —igual que un pago que se reintenta
     * y el sistema sabe que es el mismo intento—. Si cambia UN solo dato deja de
     * ser el mismo intento y quien llama debe rechazarlo con la verdad (R9, F10).
     *
     * @param actual Contenido que hoy tiene el documento en Firebase.
     * @param nueva Ficha que se intentó crear en este intento.
     * @return true solo cuando ambos mapas son la misma ficha de negocio.
     */
    fun esMismaFichaCreacion(actual: Map<String, Any?>?, nueva: Map<String, Any?>): Boolean {
        val contenidoActual = actual ?: return false
        return LLAVES_COMPARABLES_FICHA.all { clave ->
            val valorActual = contenidoActual[clave] ?: return false
            val valorNuevo = nueva[clave] ?: return false
            sonElMismoDato(valorActual, valorNuevo)
        }
    }

    /**
     * Compara un dato de la ficha sin importar su tipo de origen:
     * Firestore devuelve el mismo número como Long o Double, y el resto como texto.
     */
    private fun sonElMismoDato(actual: Any, nuevo: Any): Boolean = when {
        actual is Number && nuevo is Number -> actual.toDouble() == nuevo.toDouble()
        else -> actual.toString().trim() == nuevo.toString().trim()
    }

    /** Llaves que la persona puede editar en el formulario; el resto se conservan o derivan. */
    private val LLAVES_EDITABLES_FICHA = listOf(
        "nombre", "idFiscal", "contacto", "telefono", "email", "direccion", "montoMinimoPedido"
    )

    /**
     * Foto fiel de los campos editables de la ficha tal como la vio la persona al abrir
     * el formulario. Es la base para guardar solo lo realmente cambiado (R26).
     */
    fun fotoFichaEditable(proveedor: Proveedor): Map<String, Any?> = mapOf(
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
     * Ficha al editar con SOLO los campos que la persona realmente modificó respecto a
     * la foto con la que abrió el formulario (R26: el segundo guardado no aplasta al
     * primero). Los campos que nadie tocó no viajan: con `SetOptions.merge()` el
     * servidor conserva el valor vigente que otro compañero haya guardado mientras
     * la ficha estaba abierta. Si AMBOS cambiaron la misma llave, gana quien guarda
     * último en esa llave (edición simultánea del mismo campo, aviso aparte).
     *
     * @param fichaOriginal Foto con la que se abrió el formulario; null = sin foto, se envía la ficha completa (comportamiento anterior).
     * @return Mapa parcial listo para set con merge.
     */
    @Suppress("LongParameterList")
    fun fichaEdicionParcial(
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double,
        fichaOriginal: Map<String, Any?>?
    ): Map<String, Any> {
        val completa = fichaEdicion(
            provId, nomLimpio, nomKey, rucLimpio, contacto, telefono, email, direccion, montoMinimo
        )
        val foto = fichaOriginal ?: return completa
        val llavesEditadas = LLAVES_EDITABLES_FICHA.filter { clave ->
            !esSinCambioRespectoALaFoto(foto[clave], completa[clave])
        }.toSet()
        return completa.filterKeys { it == "id" || it == "actualizadoEl" || it in llavesEditadas }
            .toMutableMap()
            .apply {
                // La llave de búsqueda sigue al nombre: solo viaja si el nombre cambió.
                if ("nombre" in llavesEditadas) put("nombreKey", nomKey)
            }
    }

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
}
