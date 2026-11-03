package com.app.administradorfarmadon.configuracion.usuarios.datos

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction

/**
 * Dueño único del formato de los candados de unicidad de colaboradores (F1).
 *
 * Cada DNI, correo y teléfono ocupado deja un candado en
 * `compartido/ecosistema/unicidad_usuarios` para que dos fichas no reclamen el
 * mismo identificador. Toda construcción de llaves y toda liberación pasa por
 * aquí: nadie inventa el formato en otro archivo.
 *
 * Regla BRIXO (14/10): al dar de baja, el DNI y el teléfono se liberan y
 * quedan disponibles; el correo sigue atado a la cuenta para recontratar.
 */
object UnicidadUsuarios {

    /**
     * Colección donde viven todos los candados de unicidad.
     *
     * @param db Acceso a la base de datos.
     * @return Referencia a `compartido/ecosistema/unicidad_usuarios`.
     */
    fun coleccion(db: FirebaseFirestore): CollectionReference =
        db.collection("compartido").document("ecosistema").collection("unicidad_usuarios")

    /**
     * Llave del candado de un DNI (solo dígitos; repetir la limpieza no cambia nada).
     *
     * @param valor DNI en cualquier formato.
     * @return Llave `dni_<digitos>`.
     */
    fun llaveDni(valor: String): String = "dni_" + valor.filter { it.isDigit() }

    /**
     * Llave del candado de un teléfono (solo dígitos; repetir la limpieza no cambia nada).
     *
     * @param valor Teléfono en cualquier formato.
     * @return Llave `telefono_<digitos>`.
     */
    fun llaveTelefono(valor: String): String = "telefono_" + valor.filter { it.isDigit() }

    /**
     * Llave del candado de un correo (sin espacios y en minúsculas).
     *
     * @param valor Correo en cualquier formato.
     * @return Llave `email_<correo>`.
     */
    fun llaveEmail(valor: String): String = "email_" + valor.trim().lowercase()

    /**
     * Contenido de un candado: quién lo tiene, de qué tipo es y de qué farmacia.
     *
     * @param uid Identidad que ocupa el identificador.
     * @param tipo Una de `dni`, `telefono` o `email`.
     * @param valor Identificador normalizado que queda ocupado.
     * @param clienteId Farmacia dueña de la ficha.
     * @return Mapa listo para guardar como candado.
     */
    fun payloadCandado(uid: String, tipo: String, valor: String, clienteId: String): Map<String, Any> =
        mapOf("uid" to uid, "tipo" to tipo, "valor" to valor, "clienteId" to clienteId)

    /**
     * Libera un candado solo si lo tiene la identidad indicada.
     *
     * Relee el candado dentro de la misma transacción: nunca borra el candado
     * de otro y repetir la liberación no hace daño (la segunda vez informa
     * que ya estaba libre).
     *
     * Orden obligatorio: llamar antes de la primera escritura de la
     * transacción, porque Firestore exige todas las lecturas primero. Para
     * liberar varios candados juntos, usar [liberarLoteSiSonMios].
     *
     * @param tx Transacción en curso.
     * @param db Acceso a la base de datos.
     * @param llave Llave del candado a liberar.
     * @param uid Identidad que debe ser dueña del candado.
     * @return `true` si se liberó; `false` si no existía o era de otro.
     */
    fun liberarSiEsMio(tx: Transaction, db: FirebaseFirestore, llave: String, uid: String): Boolean {
        val ref = coleccion(db).document(llave)
        val snap = tx.get(ref)
        if (!snap.exists()) return false
        if (snap.getString("uid") != uid) return false
        tx.delete(ref)
        return true
    }

    /**
     * Libera varios candados solo si los tiene la identidad indicada.
     *
     * Lee todos los candados primero y borra después, en ese orden estricto:
     * así se puede llamar en medio de una transacción con más lecturas antes
     * y más escrituras después sin que Firestore aborte por mezclar una
     * lectura después de una escritura. Nunca borra el candado de otro.
     *
     * @param tx Transacción en curso (sin escrituras previas).
     * @param db Acceso a la base de datos.
     * @param llaves Llaves de los candados a liberar.
     * @param uid Identidad que debe ser dueña de cada candado.
     * @return Llaves que sí se liberaron (existían y eran de esta identidad).
     */
    fun liberarLoteSiSonMios(
        tx: Transaction,
        db: FirebaseFirestore,
        llaves: List<String>,
        uid: String
    ): Set<String> {
        val col = coleccion(db)
        val fotos = llaves.distinct().associateWith { tx.get(col.document(it)) }
        val liberadas = mutableSetOf<String>()
        for ((llave, snap) in fotos) {
            if (!snap.exists()) continue
            if (snap.getString("uid") != uid) continue
            tx.delete(col.document(llave))
            liberadas += llave
        }
        return liberadas
    }
}
