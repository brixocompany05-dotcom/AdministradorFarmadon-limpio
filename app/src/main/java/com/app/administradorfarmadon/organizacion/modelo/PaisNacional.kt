package com.app.administradorfarmadon.organizacion.modelo

/**
 * Espejo de lectura de la ficha nacional publicada por BrixoPanel
 * (`compartido/ecosistema/paises/{ISO}`). Farmadon SOLO lee, y solo lo que
 * necesita para operar. Moneda e impuesto llegan por el snapshot congelado
 * al alta (SessionManager / venta), no por este espejo.
 *
 * Solo rige si [estadoPublicacion] == PUBLICADA. Sin doc publicado,
 * los flujos usan sus constantes legadas explícitas hasta migrar.
 */
data class PaisNacional(
    val iso: String = "",
    val estadoPublicacion: String = "",
    val zonaHorariaId: String = "",
    val documentos: List<DocumentoNacional> = emptyList(),
    val comprobantes: List<ComprobanteNacional> = emptyList(),
    val exigeDocDesde: Double = 0.0
) {
    fun publicado(): Boolean = estadoPublicacion == "PUBLICADA"

    companion object {
        const val USO_EMPRESA = "EMPRESA"

        const val CAP_NO_DISPONIBLE = "NO_DISPONIBLE"

        @Suppress("UNCHECKED_CAST")
        fun fromMap(id: String, map: Map<String, Any?>): PaisNacional {
            val docs = (map["documentos"] as? List<Map<String, Any?>>)?.mapNotNull { m ->
                try {
                    DocumentoNacional(
                        codigo = m["codigo"] as? String ?: "",
                        min = (m["min"] as? Number)?.toInt() ?: 0,
                        max = (m["max"] as? Number)?.toInt() ?: 0,
                        uso = m["uso"] as? String ?: "",
                        codigoSunat = m["codigoSunat"] as? String ?: ""
                    )
                } catch (_: Exception) { null }
            } ?: emptyList()
            val fac = map["facturacion"] as? Map<String, Any?>
            val comps = (map["comprobantes"] as? List<Map<String, Any?>>)?.mapNotNull { m ->
                try {
                    ComprobanteNacional(
                        codigo = m["codigo"] as? String ?: "",
                        nombre = m["nombre"] as? String ?: "",
                        disponible = m["disponible"] as? Boolean ?: false,
                        codigoSunat = m["codigoSunat"] as? String ?: "",
                        capacidad = m["capacidad"] as? String ?: ""
                    )
                } catch (_: Exception) { null }
            } ?: emptyList()
            return PaisNacional(
                iso = (map["iso"] as? String ?: id).uppercase().trim(),
                estadoPublicacion = map["estadoPublicacion"] as? String ?: "",
                zonaHorariaId = map["zonaHorariaId"] as? String ?: "",
                documentos = docs,
                comprobantes = comps,
                exigeDocDesde = (fac?.get("exigeDocDesde") as? Number)?.toDouble() ?: 0.0
            )
        }
    }
}

data class DocumentoNacional(
    val codigo: String = "",
    val min: Int = 0,
    val max: Int = 0,
    val uso: String = "",
    val codigoSunat: String = ""
)

data class ComprobanteNacional(
    val codigo: String = "",
    val nombre: String = "",
    val disponible: Boolean = false,
    val codigoSunat: String = "",
    val capacidad: String = ""
) {
    /**
     * BrixoPanel publica qué comprobantes existen (disponible).
     * Disponible rige, salvo NO_DISPONIBLE explícito.
     */
    fun emiteEnPos(): Boolean = disponible && capacidad != PaisNacional.CAP_NO_DISPONIBLE
}
