package com.app.administradorfarmadon.inventario.ajustesinventario.datos

import android.content.Context
import android.content.SharedPreferences

/**
 * Intento de ajuste sin respuesta definitiva que se conserva en el dispositivo.
 *
 * Guarda lo necesario para repetir EXACTAMENTE el mismo intento cuando la app
 * se cerró a mitad de camino: identidad, contenido y mensaje visibles (R9, R26).
 *
 * @param esSalida Verdadero para una salida (merma, pérdida), falso para una entrada.
 * @param idem Identidad única del intento; la nube la usa para reconocerlo y jamás duplicarlo.
 * @param farmaciaId,productoId,sucursalId Contexto exacto al que pertenece el intento.
 * @param mensajeError Aviso honesto que se vuelve a mostrar al reanudar.
 * @param loteNumero,cantidad,tipo,motivo Contenido de la salida o entrada.
 * @param vencimiento,costoUnitario Datos propios de la entrada (vacíos en la salida).
 */
internal data class IntentoAjustePersistido(
    val esSalida: Boolean,
    val idem: String,
    val farmaciaId: String,
    val productoId: String,
    val sucursalId: String,
    val mensajeError: String,
    val loteNumero: String,
    val cantidad: Double,
    val tipo: String,
    val motivo: String,
    val vencimiento: String = "",
    val costoUnitario: Double = 0.0
)

/**
 * Registro local de intentos de ajuste cuya respuesta quedó sin confirmar (R9, R26).
 *
 * La identidad de un intento no puede perderse si la app se cierra a mitad de
 * camino: al volver al producto, el reintento debe conservar la MISMA identidad
 * para que la nube reconozca la operación y jamás duplique stock, lotes o merma.
 * Cada intento se guarda por flujo (entrada o salida), farmacia, producto y sede,
 * y solo se elimina cuando la nube da una respuesta definitiva.
 *
 * Es memoria de stock compartido de la farmacia: no se borra al cerrar sesión a
 * propósito, porque la operación pudo haber descontado inventario real.
 */
internal object IntentoAjustePendienteStore {

    private const val PREFS_NAME = "farmadon_ajustes_pendientes"
    private const val CLAVE_INTENTOS = "intentos_v1"

    /** Separador de unidad: no aparece en textos de personas ni en identificadores reales. */
    private const val SEPARADOR = "\u001F"

    /** Cantidad de campos que viaja en cada intento codificado. */
    private const val CAMPOS = 12

    private var prefs: SharedPreferences? = null

    /** Deja listo el almacenamiento local (una sola vez, al arrancar el proceso). */
    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        }
    }

    /** Guarda (o reemplaza) el intento del mismo flujo, farmacia, producto y sede. */
    fun guardar(intento: IntentoAjustePersistido) {
        val p = prefs ?: return
        val vigentes = leerTodos(p).filterNot { mismaClave(it, intento) }.map { codificarIntento(it) }
        val nuevos = (vigentes + codificarIntento(intento)).toSet()
        // commit() y no apply(): la identidad debe quedar en disco antes de que
        // la app pueda cerrarse; el contenido es mínimo y el guardado ya está bloqueado.
        p.edit().putStringSet(CLAVE_INTENTOS, nuevos).commit()
    }

    /** Busca el intento sin confirmar de un flujo, farmacia, producto y sede. */
    fun buscar(
        esSalida: Boolean,
        farmaciaId: String,
        productoId: String,
        sucursalId: String
    ): IntentoAjustePersistido? =
        prefs?.let { p ->
            leerTodos(p).firstOrNull {
                it.esSalida == esSalida &&
                    it.farmaciaId == farmaciaId &&
                    it.productoId == productoId &&
                    it.sucursalId == sucursalId
            }
        }

    /** Elimina el intento de un flujo, farmacia, producto y sede (respuesta definitiva). */
    fun eliminar(
        esSalida: Boolean,
        farmaciaId: String,
        productoId: String,
        sucursalId: String
    ) {
        val p = prefs ?: return
        val restantes = leerTodos(p)
            .filterNot {
                it.esSalida == esSalida &&
                    it.farmaciaId == farmaciaId &&
                    it.productoId == productoId &&
                    it.sucursalId == sucursalId
            }
            .map { codificarIntento(it) }
        p.edit().putStringSet(CLAVE_INTENTOS, restantes.toSet()).commit()
    }

    private fun leerTodos(p: SharedPreferences): List<IntentoAjustePersistido> =
        p.getStringSet(CLAVE_INTENTOS, emptySet())
            ?.mapNotNull { decodificarIntento(it) }
            ?: emptyList()

    private fun mismaClave(a: IntentoAjustePersistido, b: IntentoAjustePersistido): Boolean =
        a.esSalida == b.esSalida &&
            a.farmaciaId == b.farmaciaId &&
            a.productoId == b.productoId &&
            a.sucursalId == b.sucursalId

    /**
     * Serializa un intento en una línea de campos separados por unidad.
     * Función pura para poder verificarla sin dispositivo.
     */
    internal fun codificarIntento(intento: IntentoAjustePersistido): String = listOf(
        if (intento.esSalida) "S" else "E",
        intento.idem,
        intento.farmaciaId,
        intento.productoId,
        intento.sucursalId,
        intento.mensajeError,
        intento.loteNumero,
        intento.cantidad.toString(),
        intento.tipo,
        intento.motivo,
        intento.vencimiento,
        intento.costoUnitario.toString()
    ).joinToString(SEPARADOR) { sanear(it) }

    /**
     * Reconstruye un intento guardado; devuelve nulo si la línea está dañada.
     * Función pura para poder verificarla sin dispositivo.
     */
    internal fun decodificarIntento(texto: String): IntentoAjustePersistido? {
        val partes = texto.split(SEPARADOR)
        if (partes.size != CAMPOS) return null
        if (partes[0] != "S" && partes[0] != "E") return null
        // Contexto e identidad completos: un intento sin dueño no puede reanudarse (R1).
        if (partes[1].isBlank() || partes[2].isBlank() || partes[3].isBlank() || partes[4].isBlank()) return null
        // Contenido mínimo del ajuste: sin lote, tipo ni motivo no hay operación real.
        if (partes[6].isBlank() || partes[8].isBlank() || partes[9].isBlank()) return null
        val cantidad = partes[7].toDoubleOrNull() ?: return null
        val costoUnitario = partes[11].toDoubleOrNull() ?: return null
        // Solo números reales y positivos: NaN, Infinity o negativos romperían el stock (R3).
        if (!cantidad.isFinite() || cantidad <= 0.0) return null
        if (!costoUnitario.isFinite() || costoUnitario < 0.0) return null
        // Una entrada siempre nace con vencimiento; sin fecha no se puede reconstruir.
        if (partes[0] == "E" && partes[10].isBlank()) return null
        return IntentoAjustePersistido(
            esSalida = partes[0] == "S",
            idem = partes[1],
            farmaciaId = partes[2],
            productoId = partes[3],
            sucursalId = partes[4],
            mensajeError = partes[5],
            loteNumero = partes[6],
            cantidad = cantidad,
            tipo = partes[8],
            motivo = partes[9],
            vencimiento = partes[10],
            costoUnitario = costoUnitario
        )
    }

    /** Evita que un texto con el separador interno parta el campo en dos. */
    private fun sanear(valor: String): String = valor.replace(SEPARADOR, " ")
}
