package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick

/**
 * Icono que corresponde a cada caso de lista vacía.
 *
 * Cada pestaña celebra a su manera: stock al día, sin alertas de vencimiento
 * o sin pausados tienen icono propio; con filtros se muestra "sin resultados"
 * y sin nada, inventario vacío. La pantalla traduce cada valor a su dibujo con
 * [IconoVacio.imagen].
 */
enum class IconoVacio {
    /** Todo el stock está al día (pestaña Por reponer vacía). */
    TODO_AL_DIA,
    /** Cero alertas de vencimiento (pestaña Por vencer vacía). */
    SIN_ALERTAS,
    /** No hay productos pausados (pestaña Pausados vacía). */
    SIN_PAUSADOS,
    /** Los filtros no dieron resultados. */
    SIN_RESULTADOS,
    /** Aún no hay productos en esta sección. */
    VACIO
}

/**
 * Elige el icono correcto según el caso de vacío.
 *
 * Prioriza si hay filtros o búsqueda activa para informar que la búsqueda no arrojó resultados
 * en lugar de festejar estados falsos.
 *
 * @param hasFilters Si hay búsqueda o filtros activos.
 * @param tab Pestaña actual ("TODOS", "POR_REPONER", "POR_VENCER", "PAUSADOS").
 * @return Icono que corresponde al caso.
 */
fun iconoParaCaso(hasFilters: Boolean, tab: String): IconoVacio {
    return when {
        tab == "POR_REPONER" -> IconoVacio.TODO_AL_DIA
        tab == "POR_VENCER" -> IconoVacio.SIN_ALERTAS
        tab == "PAUSADOS" -> IconoVacio.SIN_PAUSADOS
        hasFilters -> IconoVacio.SIN_RESULTADOS
        else -> IconoVacio.VACIO
    }
}

/**
 * Dibuja el vector del icono elegido por [iconoParaCaso].
 *
 * @return Vector listo para el componente Icon.
 */
fun IconoVacio.imagen(): ImageVector {
    return when (this) {
        IconoVacio.TODO_AL_DIA -> Icons.Default.CheckCircle
        IconoVacio.SIN_ALERTAS -> Icons.Default.Event
        IconoVacio.SIN_PAUSADOS -> Icons.Default.PauseCircle
        IconoVacio.SIN_RESULTADOS -> Icons.Default.SearchOff
        IconoVacio.VACIO -> Icons.Default.Inventory2
    }
}

/**
 * Estado vacío de la tabla de inventario (tablet).
 *
 * Muestra título, explicación e icono según el caso ([iconoParaCaso]): cada
 * pestaña vacía festeja distinto y con filtros ofrece limpiarlos. Nada
 * pre-marcado: solo informa y propone un siguiente paso en Sentence Case.
 *
 * @param hasFilters Si hay búsqueda o filtros activos.
 * @param onClearFilters Aviso para limpiar filtros o ver todo.
 * @param s Medidas adaptativas de la pantalla.
 * @param tab Pestaña actual ("TODOS", "POR_REPONER", "POR_VENCER", "PAUSADOS").
 */
@Composable
fun EmptyInventarioState(
    hasFilters: Boolean,
    onClearFilters: () -> Unit,
    s: MedidaAdaptativa,
    tab: String = "TODOS"
) {
    val titulo = when {
        hasFilters -> "No se encontraron resultados"
        tab == "POR_REPONER" -> "Todo tu stock está al día"
        tab == "POR_VENCER" -> "Cero alertas de vencimiento"
        tab == "PAUSADOS" -> "No tienes productos pausados"
        else -> "Tu inventario está vacío"
    }

    val subtitulo = when {
        hasFilters -> "Intenta ajustar los términos de búsqueda o filtros\npara encontrar lo que buscas."
        tab == "POR_REPONER" -> "Ningún producto de tu farmacia está por debajo del stock mínimo ni se va a agotar con su ritmo de venta."
        tab == "POR_VENCER" -> "No tienes lotes ni medicamentos próximos a vencer según el plazo de alerta configurado."
        tab == "PAUSADOS" -> "Todos tus productos se encuentran activos y disponibles para venta."
        else -> "No hay productos registrados en esta sección.\nUsa el botón superior para agregar uno nuevo."
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 80.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Icono en círculo tinted, como los estados vacíos de iOS
        Box(
            modifier = Modifier
                .size(72.dp)
                .background(EstiloApple.fondoPista, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconoParaCaso(hasFilters, tab).imagen(),
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = EstiloApple.grisIcono
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = titulo,
            style = EstiloApple.tituloSeccion,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = subtitulo,
            style = EstiloApple.cuerpo.copy(color = FDColors.TextSecondary),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        if (hasFilters || tab != "TODOS") {
            BotonPastilla(
                texto = if (tab != "TODOS" && !hasFilters) "Ver todos los productos" else "Limpiar filtros",
                onClick = onClearFilters,
                principal = true
            )
        }
    }
}

/**
 * Estado de "la búsqueda no encontró nada" con salida inmediata para la pistola.
 *
 * Cuando lo escrito parece un código de barras que ninguna ficha de la sede
 * tiene, ofrece en un solo toque crear el producto con ese mismo código ya
 * escrito: la persona no vuelve a teclearlo ni a pistolearlo adentro. Si lo
 * escrito es una búsqueda normal ("vitamina b12"), solo informa y deja el
 * buscador listo para corregir, sin proponer fichas con nombres raros.
 *
 * @param consulta Lo que la persona escribió o pistoleó en el buscador.
 * @param codigoParaCrear Código listo para la ficha nueva, o null si la
 *        consulta no es un código de barras escaneable.
 * @param onCrearConCodigo Aviso con el código para abrir la ficha nueva.
 */
@Composable
fun SinResultadosBusqueda(
    consulta: String,
    codigoParaCrear: String?,
    onCrearConCodigo: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.SearchOff,
                contentDescription = null,
                tint = FDColors.TextTertiary,
                modifier = Modifier.size(36.dp)
            )

            Text(
                text = "Sin resultados para \"$consulta\"",
                color = FDColors.TextPrimary,
                style = FDType.Body,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )

            Text(
                text = if (codigoParaCrear != null) {
                    "Este código todavía no está registrado en tu farmacia."
                } else {
                    "Prueba con otro nombre"
                },
                color = FDColors.TextTertiary,
                style = FDType.Caption,
                textAlign = TextAlign.Center
            )

            if (codigoParaCrear != null) {
                Spacer(modifier = Modifier.height(8.dp))
                BotonPastilla(
                    texto = "Crear producto con código $codigoParaCrear",
                    onClick = { onCrearConCodigo(codigoParaCrear) },
                    principal = true
                )
            }
        }
    }
}
