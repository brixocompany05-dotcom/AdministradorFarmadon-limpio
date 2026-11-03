package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino

/**
 * Panel de Directorio de Personal con el aspecto de iOS.
 *
 * Es una tarjeta blanca (negra carbón en modo oscuro) con borde de pelo:
 * buscador de iOS, avisos de error, lista de colaboradores separados por
 * líneas de pelo y, al pie, la acción de registrar a alguien nuevo.
 *
 * @param state Estado canónico del módulo.
 * @param onQueryChange Aviso al escribir en el buscador.
 * @param onReintentarCarga Aviso al reintentar la carga.
 * @param onUsuarioClick Aviso al elegir un colaborador.
 * @param onNuevoUsuarioClick Aviso al registrar un colaborador nuevo.
 * @param s Medidas adaptativas del tema.
 * @param listState Estado del scroll de la lista.
 * @param modifier Modificador del contenedor.
 * @param botonNuevoEnCabecera true si la acción de nuevo va arriba.
 */
@Composable
fun UsuariosDirectorioPanel(
    state: UsuariosUiState,
    onQueryChange: (String) -> Unit,
    onReintentarCarga: () -> Unit,
    onUsuarioClick: (UsuarioFarmacia) -> Unit,
    onNuevoUsuarioClick: () -> Unit,
    s: MedidaAdaptativa,
    listState: LazyListState,
    modifier: Modifier = Modifier,
    botonNuevoEnCabecera: Boolean = false
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cabecera del directorio
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Directorio de personal",
                    style = EstiloApple.tituloGrupo,
                    modifier = Modifier.weight(1f)
                )

                if (botonNuevoEnCabecera) {
                    BotonPastilla(
                        texto = "Nuevo",
                        onClick = onNuevoUsuarioClick,
                        icono = Icons.Default.PersonAdd,
                        principal = true,
                        habilitado = !state.esModoCreacion && !state.cargando
                    )
                }
            }

            // Buscador de iOS
            BuscadorApple(
                texto = state.busquedaQuery,
                onTextoCambiado = onQueryChange,
                marcador = "Buscar por nombre o DNI..."
            )

            // Aviso de error
            if (state.mensajeError != null && state.usuariosFiltrados.isEmpty() && !state.esModoCreacion) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            EstiloApple.rojo.copy(alpha = 0.10f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = EstiloApple.rojo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = state.mensajeError,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    BotonTexto(
                        texto = "Reintentar",
                        onClick = onReintentarCarga,
                        color = EstiloApple.rojo
                    )
                }
            }

            // Lista de colaboradores
            if (state.cargando) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = EstiloApple.acento, strokeWidth = 3.dp)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (state.esModoCreacion) {
                        item(key = "creacion_activa") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconoAjusteApple(
                                    icono = Icons.Default.PersonAdd,
                                    color = EstiloApple.acento
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Nuevo colaborador",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                        ),
                                        color = EstiloApple.acento
                                    )
                                    Text(
                                        text = "Completando registro...",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                            SeparadorFino()
                        }
                    }

                    if (state.usuariosFiltrados.isEmpty() && !state.esModoCreacion) {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (state.verDadasDeBaja) Icons.Default.Inventory2 else Icons.Default.Group,
                                    contentDescription = null,
                                    tint = EstiloApple.grisIcono,
                                    modifier = Modifier.size(30.dp)
                                )
                                val hayFiltro = state.busquedaQuery.isNotBlank() || state.filtroRol != null
                                Text(
                                    text = when {
                                        hayFiltro -> "Sin resultados para esa búsqueda"
                                        state.verDadasDeBaja -> "No hay colaboradores dados de baja"
                                        else -> "Sin colaboradores en esta lista"
                                    },
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary
                                )
                                if (state.busquedaQuery.isNotBlank()) {
                                    BotonTexto(
                                        texto = "Limpiar búsqueda",
                                        onClick = { onQueryChange("") }
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(state.usuariosFiltrados, key = { _, usuario -> usuario.id }) { indice, usuario ->
                            Column {
                                if (indice > 0) {
                                    SeparadorFino()
                                }
                                UsuarioItemCard(
                                    usuario = usuario,
                                    estaSeleccionado = !state.esModoCreacion && state.usuarioSeleccionado?.id == usuario.id,
                                    esUsuarioActual = state.usuarioActualUid == usuario.id,
                                    onClick = { onUsuarioClick(usuario) }
                                )
                            }
                        }
                    }
                }
            }

            // Acción de registro (modo amplio)
            if (!botonNuevoEnCabecera) {
                BotonPastilla(
                    texto = if (state.esModoCreacion) "Registrando..." else "Registrar nuevo colaborador",
                    onClick = onNuevoUsuarioClick,
                    icono = Icons.Default.PersonAdd,
                    principal = true,
                    habilitado = !state.esModoCreacion && !state.cargando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
