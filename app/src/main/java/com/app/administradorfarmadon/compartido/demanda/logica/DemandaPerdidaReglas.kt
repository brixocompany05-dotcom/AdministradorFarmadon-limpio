package com.app.administradorfarmadon.compartido.demanda.logica

import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
import com.app.administradorfarmadon.compartido.demanda.modelo.EstadoDemandaPerdida
import com.app.administradorfarmadon.compartido.demanda.modelo.TipoDemandaPerdida
import java.text.Normalizer
import java.util.Locale

/**
 * Reglas puras JVM para agrupar, nombrar y priorizar demanda perdida en mostrador (POS → Compras).
 */
object DemandaPerdidaReglas {

    /**
     * Normaliza el texto buscado para agrupar variantes de escritura ("Abrilar  ",
     * "abrílar") bajo una misma clave por sede.
     */
    fun normalizarClaveTexto(texto: String): String {
        val limpio = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return limpio
    }

    /**
     * Genera un ID de documento determinístico en Firestore por sede:
     * - Si el producto existe en catálogo (`productoId` no vacío): `prod_<id>`.
     * - Si es texto libre sin catálogo: `txt_<slug>_<hash>` estable.
     */
    fun construirDocumentoId(productoId: String?, textoBuscado: String): String {
        val idLimpiado = productoId.orEmpty().trim().replace("/", "_")
        if (idLimpiado.isNotBlank()) {
            return "prod_$idLimpiado"
        }
        val clave = normalizarClaveTexto(textoBuscado)
        val slug = clave.replace(' ', '_').take(48).ifBlank { "sin_texto" }
        val hash = clave.hashCode().toUInt().toString(16)
        return "txt_${slug}_$hash"
    }

    /**
     * Da formato legible al texto buscado cuando la persona lo anotó en minúsculas,
     * conservando mayúsculas si ya las traía (ej. "jarabe abrilar" -> "Jarabe abrilar").
     */
    fun formatearNombreVisible(texto: String): String {
        val limpio = texto.replace(Regex("\\s+"), " ").trim().take(120)
        if (limpio.isBlank()) return ""
        val primera = limpio.first()
        return if (primera.isLowerCase()) {
            primera.titlecase(Locale.getDefault()) + limpio.substring(1)
        } else {
            limpio
        }
    }

    /**
     * Filtra únicamente ítems pendientes que pertenecen a [farmaciaId] y [sucursalId]
     * y los separa en:
     * 1) Productos existentes agotados (`PRODUCTO_AGOTADO`)
     * 2) Búsquedas de productos sin ficha (`NO_EN_CATALOGO`)
     * ambos ordenados de mayor demanda (`consultasCount`) a menor, desempatando por recencia.
     */
    fun clasificarParaReposicion(
        items: List<DemandaPerdidaItem>,
        farmaciaId: String,
        sucursalId: String
    ): Pair<List<DemandaPerdidaItem>, List<DemandaPerdidaItem>> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return emptyList<DemandaPerdidaItem>() to emptyList()
        }
        val comparador = compareByDescending<DemandaPerdidaItem> { it.consultasCount }
            .thenByDescending { it.ultimaConsultaMs }
            .thenBy { it.nombreVisible.lowercase(Locale.ROOT) }

        val vigentes = items
            .asSequence()
            .filter { item ->
                item.estado == EstadoDemandaPerdida.PENDIENTE.name &&
                    item.farmaciaId == farmaciaId &&
                    item.sucursalId == sucursalId &&
                    item.nombreVisible.isNotBlank()
            }
            .sortedWith(comparador)
            .toList()

        val agotados = vigentes.filter { it.tipo == TipoDemandaPerdida.PRODUCTO_AGOTADO.name && it.productoId.isNotBlank() }
        val sinFicha = vigentes.filter { it.tipo != TipoDemandaPerdida.PRODUCTO_AGOTADO.name || it.productoId.isBlank() }
        return agotados to sinFicha
    }
}
