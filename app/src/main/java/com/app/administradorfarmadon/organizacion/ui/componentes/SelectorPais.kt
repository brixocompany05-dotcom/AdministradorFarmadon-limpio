package com.app.administradorfarmadon.organizacion.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDDialogoContenedor
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDSelectorProfesional
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.organizacion.datos.PaisInfo

/** Bandera del país como emoji Unicode nativo (sin imágenes ni librerías). */
@Composable
fun BanderaPais(pais: PaisInfo, modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = 30.dp, height = 20.dp)
            .background(TokensFarmadon.colores.superficieElevada, RoundedCornerShape(4.dp))
            .border(0.8.dp, TokensFarmadon.colores.cardBorde, RoundedCornerShape(4.dp))
    ) {
        Text(
            text = pais.banderaEmoji,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Componente "llave en mano" que utiliza el Selector Profesional para mostrar el país.
 */
@Composable
fun SelectorPaisProfesional(
    paisIso: String,
    onPaisSeleccionado: (PaisInfo) -> Unit,
    habilitado: Boolean = true,
    error: String? = null,
    advertencia: String? = null,
    esObligatorio: Boolean = false
) {
    var mostrarDialogo by remember { mutableStateOf(value = false) }
    val paisActual = remember(paisIso) { CatalogoPaises.porIso(paisIso) }

    FDSelectorProfesional(
        etiqueta = "País de Operación",
        valor = paisActual?.nombre ?: "Seleccionar país...",
        onClick = { mostrarDialogo = true },
        habilitado = habilitado,
        iconoInicio = Icons.Default.Public,
        esObligatorio = esObligatorio,
        error = error,
        advertencia = advertencia,
        contenidoValor = if (paisActual != null) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BanderaPais(paisActual)
                    Text(
                        text = paisActual.nombre,
                        style = TokensFarmadon.tipografia.cuerpo.copy(fontWeight = FontWeight.Bold),
                        color = TokensFarmadon.colores.botonPrimarioFondo
                    )
                }
            }
        } else null
    )

    DialogoSeleccionPais(
        visible = mostrarDialogo,
        onSeleccionar = onPaisSeleccionado,
        onDismiss = { mostrarDialogo = false }
    )
}

/**
 * Diálogo de selección de país para Tablet SaaS —” catálogo propio de BRIXO
 * (7 países operativos), sin contexto ni librerías externas.
 *
 * Es una hoja flotante de iOS: velo suave detrás, tarjeta con borde de pelo y
 * buscador "inset" gris. Las filas van separadas por líneas de pelo, como la
 * lista agrupada de Ajustes.
 */
@Composable
fun DialogoSeleccionPais(
    visible: Boolean,
    onSeleccionar: (PaisInfo) -> Unit,
    onDismiss: () -> Unit
) {
    if (!visible) return
    var filtroInterno by remember { mutableStateOf("") }
    val catalogo = remember { CatalogoPaises.todos() }

    FDDialogoContenedor(
        titulo = "Seleccionar país",
        subtitulo = "Elige el país donde opera tu farmacia: define moneda, teléfono y documento.",
        onDismiss = onDismiss,
        iconoCabecera = Icons.Default.Public,
        anchoMaximo = 560.dp
    ) {
        // Regla "Bloquear Teclado": este diálogo tampoco abre el teclado si está activada.
        AplicarBloqueoTecladoVentana()

        BuscadorApple(
            texto = filtroInterno,
            onTextoCambiado = { filtroInterno = it },
            marcador = "Buscar por nombre o código ISO..."
        )

        Spacer(Modifier.height(14.dp))

        val lista = remember(filtroInterno) {
            catalogo.filter {
                it.nombre.contains(filtroInterno.trim(), ignoreCase = true) ||
                        it.iso.contains(filtroInterno.trim(), ignoreCase = true)
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items(lista, key = { it.iso }) { pais ->
                Column {
                    LineaFina()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSeleccionar(pais)
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BanderaPais(pais)
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pais.nombre,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pais.documentoNombre} · ${pais.prefijoTel}",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        InsigniaCapsula(
                            texto = "${pais.monedaIso} ${pais.simboloMoneda}",
                            color = EstiloApple.grafito
                        )
                    }
                }
            }

            if (lista.isEmpty()) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No se encontraron países que coincidan con \"$filtroInterno\"",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
