package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.CategoriaTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.TutorialResuelto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import compose.icons.FeatherIcons
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.ChevronRight

/**
 * Riel izquierdo limpio y ligero: títulos cortos de 1 línea con insignia Apple
 * y punto sutil de estado (cero ruido de minutaje repetido en cada fila).
 */
@Composable
fun RielTutorialesVertical(
    tutoriales: List<TutorialResuelto>,
    selectedId: String?,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val grupos = tutoriales
        .groupBy { it.definicion.categoria }
        .entries
        .sortedBy { it.key.orden }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            grupos.forEachIndexed { grupoIdx, (categoria, items) ->
                if (grupoIdx > 0) {
                    LineaFina(modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
                }

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    CabeceraCategoriaRiel(categoria = categoria)

                    items.forEach { item ->
                        FilaTutorialRiel(
                            item = item,
                            seleccionado = item.definicion.id == selectedId,
                            onClick = { onSeleccionar(item.definicion.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CabeceraCategoriaRiel(categoria: CategoriaTutorial) {
    Text(
        text = categoria.titulo.uppercase(),
        style = EstiloApple.tituloGrupo,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    )
}

@Composable
private fun FilaTutorialRiel(
    item: TutorialResuelto,
    seleccionado: Boolean,
    onClick: () -> Unit
) {
    val fondoFila = if (seleccionado) {
        EstiloApple.fondoPista
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(fondoFila)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        InsigniaTutorialApple(
            icono = item.definicion.icono,
            colorSemantico = item.definicion.colorInsignia,
            tamano = 32.dp,
            radio = 9.dp,
            activo = seleccionado
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = item.definicion.titulo,
                color = EstiloApple.textoTitulo,
                fontSize = 13.5.sp,
                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            item.estadoVivo?.let { vivo ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (vivo.completado) {
                        Icon(
                            imageVector = FeatherIcons.CheckCircle,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = vivo.etiquetaBadge,
                            color = EstiloApple.verde,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.ambar)
                        )
                        Text(
                            text = vivo.etiquetaBadge,
                            color = EstiloApple.ambar,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (seleccionado) {
            Icon(
                imageVector = FeatherIcons.ChevronRight,
                contentDescription = null,
                tint = EstiloApple.textoSecundario,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Selector compacto horizontal en píldoras para ventanas estrechas.
 */
@Composable
fun SelectorTutorialesHorizontal(
    tutoriales: List<TutorialResuelto>,
    selectedId: String?,
    onSeleccionar: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        tutoriales.forEach { item ->
            val activo = item.definicion.id == selectedId
            Surface(
                onClick = { onSeleccionar(item.definicion.id) },
                shape = CircleShape,
                color = if (activo) EstiloApple.acento else EstiloApple.fondoTarjeta,
                border = BorderStroke(
                    0.6.dp,
                    if (activo) EstiloApple.acento else EstiloApple.bordeTarjeta
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item.estadoVivo?.completado == true) {
                        Icon(
                            imageVector = FeatherIcons.CheckCircle,
                            contentDescription = null,
                            tint = if (activo) Color.White else EstiloApple.verde,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(
                        text = item.definicion.titulo,
                        color = if (activo) Color.White else EstiloApple.textoTitulo,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
