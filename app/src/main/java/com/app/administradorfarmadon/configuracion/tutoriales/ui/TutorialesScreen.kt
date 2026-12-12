package com.app.administradorfarmadon.configuracion.tutoriales.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.app.administradorfarmadon.configuracion.tutoriales.logica.TutorialesViewModel
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.HeaderTutoriales
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.PanelDetalleTutorial
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.RielTutorialesVertical
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.SelectorTutorialesHorizontal
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.HelpCircle

/**
 * Pantalla del Centro de Tutoriales en Video (Tablet Horizontal Apple + M3E).
 *
 * Diseño limpio y sin exceso de cajas: cabecera con píldora de avance,
 * riel liviano a la izquierda (29%) y reproductor de video animado realista a la derecha (71%).
 */
@Composable
fun TutorialesScreen(
    onVolver: () -> Unit,
    onIrARuta: (String) -> Unit,
    permisosModulos: Map<String, Boolean> = emptyMap(),
    viewModel: TutorialesViewModel = viewModel()
) {
    LaunchedEffect(permisosModulos) {
        viewModel.actualizarPermisosModulos(permisosModulos)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler { onVolver() }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .widthIn(max = 1220.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HeaderTutoriales(onVolver = onVolver)

            when {
                uiState.cargando -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CargaApple(
                                color = EstiloApple.acento,
                                strokeWidth = 2.6.dp,
                                size = 26.dp
                            )
                            Text(
                                text = "Preparando los tutoriales de tu plan…",
                                color = EstiloApple.textoSecundario,
                                fontSize = 13.5.sp
                            )
                        }
                    }
                }

                uiState.error != null -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AvisoApple(
                            icono = FeatherIcons.AlertCircle,
                            colorIcono = EstiloApple.rojo,
                            titulo = "No pudimos cargar las guías",
                            texto = uiState.error.orEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Surface(
                            onClick = { viewModel.recargar() },
                            shape = CircleShape,
                            color = EstiloApple.acento
                        ) {
                            Text(
                                text = "Reintentar",
                                color = Color.White,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                else -> {
                    val listaVisible = uiState.tutorialesFiltrados
                    val seleccionado = uiState.tutorialSeleccionado

                    if (isWide) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            if (listaVisible.isEmpty()) {
                                EstadoVacioTutoriales(modifier = Modifier.weight(0.29f))
                            } else {
                                RielTutorialesVertical(
                                    tutoriales = listaVisible,
                                    selectedId = seleccionado?.definicion?.id,
                                    onSeleccionar = { viewModel.seleccionarTutorial(it) },
                                    modifier = Modifier.weight(0.29f)
                                )
                            }

                            if (seleccionado != null) {
                                Surface(
                                    color = EstiloApple.fondoTarjeta,
                                    shape = RoundedCornerShape(20.dp),
                                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier.weight(0.71f)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .verticalScroll(rememberScrollState())
                                            .padding(20.dp)
                                    ) {
                                        PanelDetalleTutorial(
                                            tutorial = seleccionado,
                                            onIrARuta = onIrARuta
                                        )
                                    }
                                }
                            } else {
                                EstadoVacioTutoriales(modifier = Modifier.weight(0.71f))
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            if (listaVisible.isEmpty()) {
                                EstadoVacioTutoriales(modifier = Modifier.fillMaxWidth())
                            } else {
                                SelectorTutorialesHorizontal(
                                    tutoriales = listaVisible,
                                    selectedId = seleccionado?.definicion?.id,
                                    onSeleccionar = { viewModel.seleccionarTutorial(it) }
                                )

                                if (seleccionado != null) {
                                    Surface(
                                        color = EstiloApple.fondoTarjeta,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp)
                                        ) {
                                            PanelDetalleTutorial(
                                                tutorial = seleccionado,
                                                onIrARuta = onIrARuta
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EstadoVacioTutoriales(modifier: Modifier = Modifier) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = FeatherIcons.HelpCircle,
                contentDescription = null,
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = "No encontramos guías con ese filtro",
                color = EstiloApple.textoTitulo,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Prueba limpiando la búsqueda o desactivando el filtro de pendientes.",
                color = EstiloApple.textoSecundario,
                fontSize = 13.sp
            )
        }
    }
}
