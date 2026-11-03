package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuarioValidador
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioPasoAccesoPermisos
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioPasoIdentidad
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioPasoSeguridad
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioResumenLiquidacion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * Panel Maestro de Gestión de Personal con el aspecto de iOS.
 *
 * Una tarjeta blanca (negra carbón en modo oscuro) partida en dos: a la
 * izquierda el asistente de tres secciones (Identidad, Acceso y Seguridad) y
 * a la derecha la ficha del colaborador con lo que falta para poder guardar.
 *
 * @param onDescartarError Avisa que la persona ya vio el error general del formulario.
 * @param onPestanaSugeridaConsumida Avisa que la UI ya saltó a la pestaña sugerida.
 */
@Composable
fun UsuarioFormularioPanel(
    state: UsuariosUiState,
    onFieldChanged: (String, String) -> Unit,
    onRolSelected: (String, String) -> Unit,
    onSucursalSelected: (String, String) -> Unit,
    onAccesoChanged: (Boolean) -> Unit,
    onPermisoModuloChanged: (String, Boolean) -> Unit = { _, _ -> },
    onToggleTodosPermisos: (Boolean) -> Unit = {},
    onReintentarHerramientas: () -> Unit = {},
    onGuardar: () -> Unit,
    onDescartarError: () -> Unit,
    onPestanaSugeridaConsumida: () -> Unit,
    onSolicitarSuspender: () -> Unit,
    onSolicitarEliminar: () -> Unit,
    onEnviarRestablecimiento: () -> Unit,
    onDominioSeleccionado: (String) -> Unit,
    onCerrarPanel: () -> Unit,
    onPestanaSelected: (Int) -> Unit = {},
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    val pestanaActiva = state.pestanaActiva
    val scrollState = rememberScrollState()

    // Salto de un solo uso: al fallar el guardado, lleva sola a la primera
    // pestaña con pendiente y consume la sugerencia.
    LaunchedEffect(state.pestanaSugerida) {
        val destino = state.pestanaSugerida
        if (destino != null) {
            onPestanaSelected(destino)
            onPestanaSugeridaConsumida()
        }
    }

    val nombreMostrar = if (state.esModoCreacion) state.formNombre.ifBlank { "Nuevo Colaborador" } else state.formNombre
    val esRecontratacion = !state.esModoCreacion && state.usuarioSeleccionado?.dadoDeBaja == true
    val partes = nombreMostrar.trim().split(" ").filter { it.isNotBlank() }
    val iniciales = when {
        partes.size >= 2 -> "${partes[0].take(1)}${partes[1].take(1)}".uppercase()
        partes.isNotEmpty() -> partes[0].take(2).uppercase()
        else -> "US"
    }
    val tieneErroresActivos = state.formErrores.any { it.value.isNotBlank() }
    val esPropioFormulario = !state.esModoCreacion && state.usuarioSeleccionado?.id == state.usuarioActualUid
    val puedeGuardar = if (state.esModoCreacion) {
        !state.guardando &&
            state.haySalidaParaGuardar &&
            state.formNombre.isNotBlank() &&
            state.formDni.isNotBlank() &&
            state.formTelefono.isNotBlank() &&
            state.formEmail.isNotBlank() &&
            state.formPassword.isNotBlank() &&
            !tieneErroresActivos
    } else {
        !state.guardando && state.haySalidaParaGuardar && (state.hayCambiosSinGuardar || esRecontratacion) && !tieneErroresActivos
    }

    val pendientes = UsuarioValidador.pendientesParaGuardar(state)

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // ── IZQUIERDA: asistente de secciones ──
            Column(
                modifier = Modifier
                    .weight(0.58f)
                    .fillMaxHeight()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // Cabecera del colaborador
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(
                                if (esRecontratacion) EstiloApple.verde else EstiloApple.indigo
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = iniciales,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (state.esModoCreacion) "Registrar colaborador" else nombreMostrar,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.3).sp
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (state.formAcceso) EstiloApple.verde else EstiloApple.rojo
                                    )
                            )
                            Text(
                                text = if (state.formAcceso) "Habilitado" else "Suspendido",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = if (state.formAcceso) FDColors.TextSecondary else EstiloApple.rojo
                            )
                            if (state.formRolNombre.isNotBlank()) {
                                Text(
                                    text = "· ${state.formRolNombre}",
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { onCerrarPanel() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (esRecontratacion) {
                    TarjetaModoRecontratacion()
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Secciones del asistente
                SegmentoAppleControl(
                    segmentos = listOf(
                        SegmentoApple(clave = "0", etiqueta = "Identidad"),
                        SegmentoApple(clave = "1", etiqueta = "Acceso"),
                        SegmentoApple(clave = "2", etiqueta = "Seguridad")
                    ),
                    seleccionado = pestanaActiva.toString(),
                    onSeleccion = { onPestanaSelected(it.toInt()) },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(14.dp))

                LineaFina()

                Spacer(modifier = Modifier.height(14.dp))

                // Contenido de la sección
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(scrollState)
                        .imePadding(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (pestanaActiva) {
                        0 -> UsuarioPasoIdentidad(
                            state = state,
                            onFieldChanged = onFieldChanged,
                            onDominioSeleccionado = onDominioSeleccionado,
                            s = s
                        )
                        1 -> UsuarioPasoAccesoPermisos(
                            state = state,
                            esPropioFormulario = esPropioFormulario,
                            onRolSelected = onRolSelected,
                            onSucursalSelected = onSucursalSelected,
                            onAccesoChanged = onAccesoChanged,
                            onSolicitarSuspender = onSolicitarSuspender,
                            onPermisoModuloChanged = onPermisoModuloChanged,
                            onToggleTodosPermisos = onToggleTodosPermisos,
                            s = s
                        )
                        2 -> UsuarioPasoSeguridad(
                            state = state,
                            esPropioFormulario = esPropioFormulario,
                            onFieldChanged = onFieldChanged,
                            onEnviarRestablecimiento = onEnviarRestablecimiento,
                            onSolicitarEliminar = onSolicitarEliminar,
                            s = s
                        )
                    }
                }
            }

            // Separador vertical
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(EstiloApple.separador)
            )

            // ── DERECHA: ficha y guardado ──
            UsuarioResumenLiquidacion(
                state = state,
                nombreMostrar = nombreMostrar,
                iniciales = iniciales,
                esRecontratacion = esRecontratacion,
                puedeGuardar = puedeGuardar,
                onGuardar = onGuardar,
                onDescartarError = onDescartarError,
                pendientes = pendientes,
                onIrAPestana = onPestanaSelected,
                onReintentarHerramientas = onReintentarHerramientas,
                s = s,
                modifier = Modifier.weight(0.42f)
            )
        }
    }
}

/**
 * Tarjeta fija que explica el modo recontratación dentro del formulario.
 *
 * Reemplaza al aviso fugaz: se queda visible mientras la ficha archivada
 * está abierta, para que el dueño lea con calma que al guardar se reactiva
 * la misma cuenta (mismo correo) y que la clave se repone desde Seguridad.
 */
@Composable
private fun TarjetaModoRecontratacion() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.verde.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Modo recontratación",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.verde
            )
            Text(
                text = "Estás reactivando una ficha archivada: al guardar vuelve con su mismo correo. " +
                    "Si no recuerda su clave, envíasela desde la pestaña Seguridad.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
