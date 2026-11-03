package com.app.administradorfarmadon.inventario.compartido.ui.formulario

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Nota del campo de categoría, compartida por Crear y Editar Producto.
 *
 * Dueño único del texto: la categoría tiene tres situaciones y la persona
 * tiene que saber en cada una qué va a pasar con lo que escribió (se va a
 * vincular a la existente, se va a crear nueva, o es la primera de la
 * farmacia). El texto sale de aquí para que Crear y Editar digan exactamente
 * lo mismo.
 *
 * @param valor Categoría escrita en el campo.
 * @param Diccionario Categorías ya registradas en la farmacia.
 * @param aviso Aviso puntual que la pantalla tenga abierto (opcional).
 * @return Texto de la nota, o null si no hay nada que avisar.
 */
fun textoNotaCategoria(
    valor: String,
    diccionario: List<CategoriaProducto>,
    aviso: String? = null
): String? {
    if (!aviso.isNullOrBlank()) return aviso

    val llavesCandidatas = CatalogoEmpaques.llavesCandidatas(valor)
    val mismaLlave = if (llavesCandidatas.isEmpty()) {
        null
    } else {
        diccionario.firstOrNull { CatalogoEmpaques.llavesCandidatas(it.nombre).any { k -> k in llavesCandidatas } }
    }
    val esNuevaReal = valor.trim().isNotBlank() && mismaLlave == null
    val esVarianteOrtografica = valor.trim().isNotBlank() && mismaLlave != null &&
        !mismaLlave.nombre.equals(valor.trim(), ignoreCase = false)

    return when {
        esVarianteOrtografica -> "Se vinculará a la categoría existente: \"${mismaLlave.nombre}\""
        esNuevaReal -> if (diccionario.isEmpty()) {
            "Será tu primera categoría: se creará al guardar."
        } else {
            "Nueva: se creará \"${valor.trim()}\" al guardar."
        }
        diccionario.isEmpty() && valor.isBlank() ->
            "Escribe el nombre de tu categoría (ej. Analgésicos) y se registrará al guardar."
        else -> null
    }
}

/**
 * Dibuja la nota del campo de categoría bajo los campos.
 *
 * @param texto Texto de la nota (si hay).
 */
@Composable
fun NotaCategoriaProductoApple(texto: String?) {
    if (texto.isNullOrBlank()) return
    Spacer(modifier = Modifier.height(4.dp))
    androidx.compose.material3.Text(
        text = texto,
        style = FDType.Caption.copy(
            fontSize = 11.sp,
            color = FDColors.TextTertiary,
            fontWeight = FontWeight.Medium
        )
    )
}
