package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference

/**
 * Dueña única de las rutas de auditoría del detalle de producto (R25).
 *
 * Dos rutas distintas con dos propósitos distintos, cada tramo nombrado una sola
 * vez aquí:
 * - Plana (`auditoria`): bitácora de eventos del producto vivo — prioridad de
 *   consumo del lote, configuración logística y punteros de compatibilidad del
 *   borrado. El nombre del tramo coincide con el de `FarmadonPaths.auditoria`,
 *   que ya usan crear, editar y proveedores; este Padre existe para los caminos
 *   que parten de la sede ya resuelta (`tiendaRef`) en vez de armarla de nuevo.
 * - Anidada (`auditorias/inventario/productos/listaeliminado/items`): fichas de
 *   productos eliminados. La escriben el borrado y su reanudación y la lee
 *   "quién lo borró": al nacer del mismo Padre es imposible que el lector busque
 *   en un lugar distinto al que escribió el borrado (cero huérfanos).
 *
 * Prohibido escribir estos tramos a mano en repositorios: todo uso pasa por aquí.
 */
object RutasAuditoriaInventario {

    /** Bitácora plana de eventos del producto vivo. */
    const val COLECCION_AUDITORIA_PLANA = "auditoria"

    /** Raíz de la auditoría estructurada por dominio. */
    const val COLECCION_AUDITORIAS = "auditorias"

    /** Dominio de inventario dentro de la auditoría estructurada. */
    const val DOC_AUDITORIA_INVENTARIO = "inventario"

    /** Productos dentro del dominio de inventario. */
    const val COLECCION_AUDITORIA_PRODUCTOS = "productos"

    /** Lista de productos eliminados dentro de la auditoría de productos. */
    const val DOC_AUDITORIA_LISTA_ELIMINADO = "listaeliminado"

    /** Fichas de borrado: cada documento es una eliminación auditada. */
    const val COLECCION_AUDITORIA_ITEMS = "items"

    /**
     * Bitácora plana de eventos del producto vivo.
     *
     * Guarda prioridad de consumo del lote, configuración logística y los
     * punteros de compatibilidad del borrado (`refAuditoriaNueva`).
     *
     * @param tienda Sede dueña de la bitácora.
     * @return Colección plana de auditoría de la sede.
     */
    fun auditoriaPlana(tienda: DocumentReference): CollectionReference =
        tienda.collection(COLECCION_AUDITORIA_PLANA)

    /**
     * Fichas de productos eliminados de la sede.
     *
     * La escriben el borrado definitivo y su reanudación; la lee "quién lo
     * borró". Ambas puntas usan esta función: lo escrito se encuentra.
     *
     * @param tienda Sede dueña de la auditoría.
     * @return Colección de fichas de borrado de la sede.
     */
    fun itemsProductosEliminados(tienda: DocumentReference): CollectionReference =
        tienda.collection(COLECCION_AUDITORIAS)
            .document(DOC_AUDITORIA_INVENTARIO)
            .collection(COLECCION_AUDITORIA_PRODUCTOS)
            .document(DOC_AUDITORIA_LISTA_ELIMINADO)
            .collection(COLECCION_AUDITORIA_ITEMS)
}
