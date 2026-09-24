package com.app.administradorfarmadon.inventario.compartido.logica

import java.text.Normalizer

/**
 * Helper para generación de tokens de búsqueda (Edge N-grams).
 * Genera prefijos desde la 1era letra para permitir búsquedas
 * instantáneas y parciales ("c", "co", "col", "cola") en Cloud Firestore.
 * Indexa de forma invariante tanto con tildes como sin tildes (ej. Ácido -> ácido y acido).
 */
object BusquedaTokensHelper {

    fun quitarAcentos(texto: String): String {
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
    }

    /**
     * Genera una lista de tokens de prefijos para indexar en busquedaTokens.
     * Ejemplo: "Coca Cola" -> ["c", "co", "coc", "coca", "col", "cola"]
     * Ejemplo con tildes: "Ácido" -> ["á", "áci", "ácid", "ácido", "a", "aci", "acid", "acido"]
     */
    fun generarTokens(texto: String): List<String> {
        if (texto.isBlank()) return emptyList()
        val palabras = texto.lowercase().trim()
            .split(Regex("[^a-zA-Z0-9áéíóúñÁÉÍÓÚÑ_-]+"))
            .filter { it.isNotBlank() }

        val tokens = mutableSetOf<String>()
        for (palabra in palabras) {
            var prefijo = ""
            for (char in palabra) {
                prefijo += char
                if (prefijo.length <= 30) {
                    tokens.add(prefijo)
                }
            }

            val palabraSinAcento = quitarAcentos(palabra)
            if (palabraSinAcento != palabra) {
                var prefijoSin = ""
                for (char in palabraSinAcento) {
                    prefijoSin += char
                    if (prefijoSin.length <= 30) {
                        tokens.add(prefijoSin)
                    }
                }
            }
        }
        return tokens.toList()
    }
}
