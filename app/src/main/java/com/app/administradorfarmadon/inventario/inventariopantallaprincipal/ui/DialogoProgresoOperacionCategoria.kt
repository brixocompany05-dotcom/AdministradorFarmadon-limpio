package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CallMerge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.compartido.datos.MoverCategoriaRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.EstadoProgresoOperacion

/**
 * Diálogo modal empresarial de progreso para operaciones críticas de categorías (Renombrar y Fusionar).
 *
 * Diseñado bajo el estándar Apple HIG / Enterprise SaaS de Farmadon:
 * - **Blindaje contra cancelaciones accidentales (R9, R10):** Mientras la operación está en curso,
 *   el botón físico "Atrás" de Android y el toque fuera de la ventana están estrictamente bloqueados
 *   (`dismissOnBackPress = false`, `dismissOnClickOutside = false`, `BackHandler(enabled = true)`).
 * - **Transparencia total en vivo (R3, R14):** Muestra fase textual exacta (ej: "Consultando productos en todas
 *   las sucursales...", "Aplicando lote atómico todo-o-nada..."), barra animada fluida con porcentaje real
 *   y conteo "N de M productos".
 * - **Cero datos falsos (R11):** Si aún no se cuenta el total, se informa con honestidad.
 * - **Contraste puro AMOLED y respeto espacial (R18, F7):** Badges en squircle, tipografía jerarquizada,
 *   y pill de seguridad que garantiza la integridad multi-sucursal.
 *
 * @param estado Estado actual de la operación en curso o finalizada.
 * @param onCerrar Callback invocado al confirmar el éxito o cerrar tras un error.
 * @param onReintentar Callback opcional para volver a ejecutar si hubo una falla de red.
 */
@Composable
fun DialogoProgresoOperacionCategoria(
    estado: EstadoProgresoOperacion,
    onCerrar: () -> Unit,
    onReintentar: (() -> Unit)? = null
) {
    // Si la operación está en curso, interceptar el botón Atrás para no abortar escrituras atómicas
    BackHandler(enabled = estado.enCurso) {
        // Bloqueado deliberadamente para proteger la transacción en el servidor
    }

    Dialog(
        onDismissRequest = {
            if (!estado.enCurso) onCerrar()
        },
        properties = DialogProperties(
            dismissOnBackPress = !estado.enCurso,
            dismissOnClickOutside = !estado.enCurso,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = FDColors.Surface,
            border = BorderStroke(1.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(min = 400.dp, max = 500.dp)
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // ── 1. CABECERA: BADGE SQUIRCLE Y ESTADO ──
                CabeceraInsigniaEstado(estado = estado)

                // ── 2. TÍTULO Y CONTEXTO DE LA OPERACIÓN ──
                TituloYContextoOperacion(estado = estado)

                // ── 3. SECCIÓN DINÁMICA DE PROGRESO / RESOLUCIÓN ──
                if (estado.enCurso) {
                    SeccionProgresoEnVivo(progreso = estado.progreso)
                } else if (estado.exitoMensaje != null) {
                    SeccionExitoConfirmado(mensaje = estado.exitoMensaje)
                } else if (estado.errorMensaje != null) {
                    SeccionErrorDetallado(mensaje = estado.errorMensaje)
                }

                // ── 4. PILL DE GARANTÍA TODO-O-NADA ──
                PillGarantiaSeguridad(enCurso = estado.enCurso)

                // ── 5. ACCIONES INFERIORES ──
                AccionesPieProgreso(
                    estado = estado,
                    onCerrar = onCerrar,
                    onReintentar = onReintentar
                )
            }
        }
    }
}

/**
 * Insignia superior animada (Squircle 56dp) según el estado actual.
 */
@Composable
private fun CabeceraInsigniaEstado(estado: EstadoProgresoOperacion) {
    val transicionInfinita = rememberInfiniteTransition(label = "rotacionSync")
    val anguloRotacion by transicionInfinita.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "anguloSync"
    )

    val (colorFondo, colorBorde, colorIcono) = when {
        estado.exitoMensaje != null -> Triple(
            FDColors.Success.copy(alpha = 0.12f),
            FDColors.Success.copy(alpha = 0.35f),
            FDColors.Success
        )
        estado.errorMensaje != null -> Triple(
            FDColors.Error.copy(alpha = 0.12f),
            FDColors.Error.copy(alpha = 0.35f),
            FDColors.Error
        )
        else -> Triple(
            FDColors.Primary.copy(alpha = 0.12f),
            FDColors.Primary.copy(alpha = 0.35f),
            FDColors.Primary
        )
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorFondo,
        border = BorderStroke(1.dp, colorBorde),
        modifier = Modifier.size(56.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            when {
                estado.exitoMensaje != null -> {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = colorIcono,
                        modifier = Modifier.size(30.dp)
                    )
                }
                estado.errorMensaje != null -> {
                    Icon(
                        imageVector = Icons.Outlined.Warning,
                        contentDescription = null,
                        tint = colorIcono,
                        modifier = Modifier.size(28.dp)
                    )
                }
                estado.enCurso -> {
                    Icon(
                        imageVector = Icons.Outlined.Sync,
                        contentDescription = null,
                        tint = colorIcono,
                        modifier = Modifier
                            .size(28.dp)
                            .rotate(anguloRotacion)
                    )
                }
            }
        }
    }
}

/**
 * Título principal y tarjeta de contexto origen -> destino.
 */
@Composable
private fun TituloYContextoOperacion(estado: EstadoProgresoOperacion) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val tituloTexto = when {
            estado.exitoMensaje != null -> if (estado.esFusion) "Categorías fusionadas con éxito" else "Categoría renombrada con éxito"
            estado.errorMensaje != null -> "No se pudo completar la operación"
            estado.esFusion -> "Fusionando categorías..."
            else -> "Actualizando nombre de categoría..."
        }

        Text(
            text = tituloTexto,
            style = FDType.Heading2.copy(
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            ),
            color = when {
                estado.exitoMensaje != null -> FDColors.Success
                estado.errorMensaje != null -> FDColors.Error
                else -> FDColors.TextPrimary
            },
            textAlign = TextAlign.Center
        )

        // Tarjeta de contexto con origen y destino
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(0.5.dp, FDColors.Border)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (estado.esFusion) Icons.AutoMirrored.Outlined.CallMerge else Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "\"${estado.origenNombre}\"",
                    style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "→",
                    style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
                Text(
                    text = "\"${estado.destinoONuevoNombre}\"",
                    style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Indicadores animados de progreso en vivo, fase y porcentajes.
 */
@Composable
private fun SeccionProgresoEnVivo(progreso: MoverCategoriaRepository.Progreso) {
    val progresoAnimado by animateFloatAsState(
        targetValue = progreso.porcentaje,
        label = "animBarraProgreso"
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Fase actual reportada por el repositorio
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (progreso.fase.isNotBlank()) progreso.fase else "Preparando actualización de categorías...",
                style = FDType.Caption.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "${progreso.porcentajeInt}%",
                style = FDType.Caption.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                color = FDColors.Primary
            )
        }

        // Barra de progreso animada
        LinearProgressIndicator(
            progress = { progresoAnimado },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = FDColors.Primary,
            trackColor = FDColors.Primary.copy(alpha = 0.15f)
        )

        // Contador de productos y sucursales
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (progreso.total > 0) {
                    "${progreso.movidos} de ${progreso.total} productos procesados"
                } else {
                    "Consultando productos en catálogo..."
                },
                style = FDType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Normal),
                color = FDColors.TextTertiary
            )
            if (progreso.sucursalActual.isNotBlank()) {
                Text(
                    text = "Sucursal: ${progreso.sucursalActual}",
                    style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                    color = FDColors.TextTertiary
                )
            }
        }
    }
}

/**
 * Banner informativo de éxito al finalizar la operación sin errores.
 */
@Composable
private fun SeccionExitoConfirmado(mensaje: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FDColors.Success.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = mensaje,
                style = FDType.Body.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = "Todos los productos y catálogos de tu farmacia se encuentran 100% sincronizados.",
                style = FDType.Caption.copy(fontSize = 12.sp),
                color = FDColors.Success
            )
        }
    }
}

/**
 * Banner explicativo en caso de interrupción o error de red.
 */
@Composable
private fun SeccionErrorDetallado(mensaje: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = FDColors.Error.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.25f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = mensaje,
                style = FDType.Body.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 18.sp
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = "Tus datos no se han duplicado ni alterado. Puedes reintentar con total seguridad.",
                style = FDType.Caption.copy(fontSize = 11.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/**
 * Píldora de seguridad y garantía atómica todo-o-nada.
 */
@Composable
private fun PillGarantiaSeguridad(enCurso: Boolean) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = FDColors.SurfaceElevated,
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = FDColors.Primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (enCurso) {
                    "Operación 100% segura. Por favor no cierres la app ni apagues el dispositivo."
                } else {
                    "Garantía de seguridad: sin productos sueltos ni duplicados entre sucursales."
                },
                style = FDType.Caption.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}

/**
 * Acciones al pie del diálogo modal según el ciclo de vida de la operación.
 */
@Composable
private fun AccionesPieProgreso(
    estado: EstadoProgresoOperacion,
    onCerrar: () -> Unit,
    onReintentar: (() -> Unit)?
) {
    if (estado.enCurso) {
        Text(
            text = "Guardando los cambios en el sistema...",
            style = FDType.Caption.copy(fontSize = 12.sp),
            color = FDColors.TextTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 4.dp)
        )
    } else if (estado.exitoMensaje != null) {
        FDBotonPrimario(
            texto = "Listo, continuar",
            onClick = onCerrar,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        )
    } else {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FDBotonSecundario(
                texto = "Cerrar",
                onClick = onCerrar,
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
            )
            if (onReintentar != null) {
                FDBotonPrimario(
                    texto = "Reintentar",
                    onClick = onReintentar,
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                )
            }
        }
    }
}
