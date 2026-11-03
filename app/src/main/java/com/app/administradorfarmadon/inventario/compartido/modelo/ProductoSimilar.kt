package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.inventario.compartido.logica.DatosIdentidad

/**
 * Un producto que ya existe en el inventario y coincidió con lo que se está
 * registrando: mismo producto escrito distinto (bloqueo) o nombre muy parecido
 * con la misma presentación (aviso que confirma la persona). Se muestra tal
 * cual está guardado (nombre + presentación) para que la decisión sea con verdad.
 */
data class ProductoSimilar(
    val id: String = "",
    val nombre: String = "",
    /** Fabricante visible, para distinguir dos marcas con el mismo nombre/presentación. */
    val laboratorio: String = "",
    val empaque: String = "",
    val contenido: String = "",
    val unidad: String = "",
    val medida: String = "", // respaldo de productos viejos sin contenido/unidad
    /** Dosis médica ya canónica ("500 mg"); vacía en productos generales. */
    val dosis: String = "",
    val formaFarmaceutica: String = "",
    val tipoProducto: String = "",
    val condicionComercial: String = ""
) {
    /** Presentación visible tal como está guardada: "Botella · 1.5 L". */
    fun presentacionVisible(): String {
        val cantidad = contenido.ifBlank { medida }.trim()
        val unidadTxt = unidad.trim()
        val contenidoTxt = listOf(cantidad, unidadTxt).filter { it.isNotBlank() }.joinToString(" ")
        val partes = listOf(empaque.trim(), contenidoTxt).filter { it.isNotBlank() }
        return if (partes.isEmpty()) "Sin presentación" else partes.joinToString(" · ")
    }

    /** Nombre + presentación + laboratorio, para que el aviso no confunda dos marcas. */
    fun descripcionVisible(): String {
        val partes = listOf(nombre.trim(), presentacionVisible(), laboratorio.trim())
            .filter { it.isNotBlank() }
        return partes.joinToString(" · ")
    }

    /** Convierte este candidato a [DatosIdentidad]. */
    fun toDatosIdentidad(): DatosIdentidad = DatosIdentidad(
        nombre = nombre,
        empaque = empaque,
        contenido = contenido,
        unidad = unidad,
        medida = medida,
        laboratorio = laboratorio,
        dosis = dosis,
        formaFarmaceutica = formaFarmaceutica,
        tipoProducto = tipoProducto,
        condicionComercial = condicionComercial
    )
}
