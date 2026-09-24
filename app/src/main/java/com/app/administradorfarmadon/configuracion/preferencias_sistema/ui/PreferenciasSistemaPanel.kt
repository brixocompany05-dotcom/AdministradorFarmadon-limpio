package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.ui.TarjetaMiImpresora
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.datos.TecladoPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.*
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * VENTANA DE PREFERENCIAS DEL SISTEMA (MODO ESCRITORIO / ENTERPRISE).
 *
 * Diseño amplio, limpio y cómodo para pantalla con mouse y teclado:
 * - Tarjetas interactivas con interruptores (On/Off) de respuesta inmediata.
 * - Categorías organizadas y explicaciones concisas.
 * - Guardado automático instantáneo en el dispositivo.
 */
@Composable
fun PreferenciasSistemaPanel(
    isVisible: Boolean,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.85f,
            fontScale = currentDensity.fontScale * 0.85f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val context = LocalContext.current
        LaunchedEffect(Unit) {
            TecladoPrefs.init(context)
            ImpresionPrefs.init(context)
            UxPrefs.init(context)
        }

        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false
            )
        ) {
        Surface(
            modifier = Modifier
                .widthIn(min = 480.dp, max = 580.dp)
                .fillMaxHeight(0.85f)
                .padding(FDSpacing.lg),
            shape = FDShapes.Large,
            color = FDColors.Surface,
            border = BorderStroke(1.dp, FDColors.Border),
            shadowElevation = 12.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(FDSpacing.xl)
            ) {
                // Cabecera tipo Escritorio con icono y botón de cierre
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(FDColors.Primary.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = null,
                                tint = FDColors.Primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                "Preferencias de la Terminal",
                                style = FDType.Heading2.copy(
                                    fontFamily = InterPremium,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                "Ajustes de comodidad para teclado, impresión y pantalla",
                                style = FDType.Caption.copy(fontFamily = InterPremium),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(FDColors.InputBackground)
                    ) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = FDSpacing.md),
                    color = FDColors.Border.copy(alpha = 0.5f)
                )

                // Contenido desplazable con tarjetas interactivas
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
                ) {
                    // SECCIÓN 1: TECLADO Y PERIFÉRICOS
                    GrupoEncabezado(
                        titulo = "Teclado y Periféricos",
                        icono = Icons.Default.Keyboard
                    )

                    TarjetaSwitchPreferencia(
                        titulo = "Ocultar teclado táctil en pantalla",
                        icono = Icons.Default.KeyboardHide,
                        checked = TecladoPrefs.bloquearTeclado,
                        onCheckedChange = { TecladoPrefs.bloquearTeclado = it }
                    )

                    TarjetaSwitchPreferencia(
                        titulo = "Sonidos del sistema",
                        icono = Icons.AutoMirrored.Filled.VolumeUp,
                        checked = UxPrefs.sonidosOperacion,
                        onCheckedChange = { UxPrefs.sonidosOperacion = it }
                    )

                    // SECCIÓN 2: IMPRESIÓN — ÚNICA puerta (mi impresora: tickets Y etiquetas).
                    GrupoEncabezado(
                        titulo = "Impresión de Comprobantes",
                        icono = Icons.Default.Print
                    )

                    TarjetaSwitchPreferencia(
                        titulo = "Impresión automática de ticket",
                        icono = Icons.Default.Receipt,
                        checked = ImpresionPrefs.impresionAutomatica,
                        onCheckedChange = { ImpresionPrefs.impresionAutomatica = it }
                    )

                    TarjetaMiImpresora()

                    Spacer(Modifier.height(FDSpacing.sm))
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = FDSpacing.md),
                    color = FDColors.Border.copy(alpha = 0.5f)
                )

                // Pie con confirmación y botón de cierre
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = FDColors.Success,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            "Guardado automático instantáneo",
                            style = FDType.Caption.copy(fontWeight = FontWeight.Medium),
                            color = FDColors.TextSecondary
                        )
                    }

                    FDBotonPrimario(
                        texto = "Entendido",
                        onClick = onDismiss,
                        modifier = Modifier.width(130.dp)
                    )
                }
            }
        }
    }
}
}

@Composable
private fun GrupoEncabezado(
    titulo: String,
    icono: ImageVector
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs),
        modifier = Modifier.padding(top = FDSpacing.xs)
    ) {
        Icon(
            icono,
            contentDescription = null,
            tint = FDColors.Primary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            titulo.uppercase(),
            style = FDType.Label.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 0.8.sp
            ),
            color = FDColors.TextSecondary
        )
    }
}

/**
 * Tarjeta interactiva clicable para cada preferencia (On/Off).
 */
@Composable
private fun TarjetaSwitchPreferencia(
    titulo: String,
    descripcion: String = "",
    icono: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    var estadoLocal by remember(checked) { mutableStateOf(checked) }

    Surface(
        onClick = {
            val nuevo = !estadoLocal
            estadoLocal = nuevo
            onCheckedChange(nuevo)
        },
        shape = FDShapes.Medium,
        color = if (estadoLocal) FDColors.Primary.copy(alpha = 0.04f) else FDColors.InputBackground,
        border = BorderStroke(
            1.dp,
            if (estadoLocal) FDColors.Primary.copy(alpha = 0.35f) else FDColors.Border.copy(alpha = 0.6f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FDSpacing.lg, vertical = FDSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(FDShapes.Small)
                    .background(if (estadoLocal) FDColors.Primary.copy(alpha = 0.12f) else FDColors.Surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    icono,
                    contentDescription = null,
                    tint = if (estadoLocal) FDColors.Primary else FDColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    titulo,
                    style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = FDColors.TextPrimary
                )
                if (descripcion.isNotBlank()) {
                    Text(
                        descripcion,
                        style = FDType.Caption,
                        color = FDColors.TextSecondary,
                        lineHeight = 16.sp
                    )
                }
            }

            Switch(
                checked = estadoLocal,
                onCheckedChange = {
                    estadoLocal = it
                    onCheckedChange(it)
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = FDColors.Primary,
                    checkedTrackColor = FDColors.Primary.copy(alpha = 0.3f),
                    uncheckedThumbColor = FDColors.TextSecondary,
                    uncheckedTrackColor = FDColors.Border
                )
            )
        }
    }
}
