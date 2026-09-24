package com.app.administradorfarmadon.configuracion.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.PreferenciasSistemaPanel
import com.app.administradorfarmadon.configuracion.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.*
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * PANTALLA PRINCIPAL DE CONFIGURACIÓN (SAAS ENTERPRISE TABLET / WEB).
 *
 * Disposición limpia, simétrica y ordenada para pantallas anchas:
 * - Cabecera con datos de la sede y sesión activa.
 * - 2 columnas equilibradas para tablet horizontal y escritorio web.
 * - Tamaños estandarizados de texto e íconos.
 */
@Composable
fun ConfiguracionScreen(
    onNavigateToSucursales: () -> Unit,
    onNavigateToPlan: () -> Unit,
    onNavigateToUsuarios: () -> Unit,
    onNavigateToMetodosPago: () -> Unit,
    onNavigateToPosConfig: () -> Unit = {},
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.85f,
            fontScale = currentDensity.fontScale * 0.85f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val context = LocalContext.current

        val rolActual = SessionManager.rol
        val esAdmin = PuertaDueno.esDueno(rolNombre = rolActual)
        val esSedePrincipal = SessionManager.sucursalIdEfectiva.equals("principal", true)
        val puedeGestionarSucursales = esAdmin && esSedePrincipal
        val msgAdmin = "Solo la administración puede acceder a este módulo."

        val nombreSesion = SessionManager.nombreUsuario
        val sucursalSesion = SessionManager.sucursalNombre
        val emailSesion = SessionManager.email
        val moneda = SessionManager.monedaCodigo

        var showSistemaPanel by remember { mutableStateOf(false) }

        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(FDColors.Background)
                .windowInsetsPadding(WindowInsets.systemBars)
        ) {
        val isWide = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FDSpacing.xxl, vertical = FDSpacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(modifier = Modifier.widthIn(max = FDSizes.contentMaxWidth)) {

                // ── 1. CABECERA PRINCIPAL ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Centro de Configuración",
                            style = FDType.Display.copy(
                                fontFamily = InterPremium,
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            ),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "Administración de sedes, personal, reglas de venta, comprobantes y suscripción BRIXO",
                            style = FDType.Caption.copy(fontFamily = InterPremium, fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                    }

                    // Botón de Cerrar Sesión
                    Surface(
                        onClick = onLogout,
                        color = FDColors.Error.copy(alpha = 0.08f),
                        shape = FDShapes.Medium,
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                tint = FDColors.Error,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Cerrar sesión",
                                style = FDType.Label.copy(
                                    color = FDColors.Error,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(FDSpacing.lg))

                // ── 2. BANNER DE SESIÓN Y SEDE ACTIVA ──
                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Large,
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .padding(horizontal = FDSpacing.xl, vertical = FDSpacing.lg)
                            .fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(FDSpacing.lg)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(FDColors.Primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                if (sucursalSesion.isNotBlank()) {
                                    Text(
                                        text = sucursalSesion.uppercase(),
                                        style = FDType.Caption.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = FDColors.Primary,
                                            fontFamily = InterPremium,
                                            fontSize = 11.sp
                                        )
                                    )
                                }
                                if (nombreSesion.isNotBlank()) {
                                    Text(
                                        text = nombreSesion,
                                        style = FDType.Heading2.copy(
                                            fontFamily = InterPremium,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                if (emailSesion.isNotBlank()) {
                                    Text(
                                        text = emailSesion,
                                        style = FDType.Caption.copy(fontFamily = InterPremium, fontSize = 12.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }

                        // Tags de Estado
                        Row(horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)) {
                            if (rolActual.isNotBlank()) {
                                StatusTag(
                                    label = rolActual.uppercase(),
                                    icono = Icons.Default.Badge,
                                    color = FDColors.Primary
                                )
                            }
                            if (moneda.isNotBlank()) {
                                StatusTag(
                                    label = moneda,
                                    icono = Icons.Default.Payments,
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(FDSpacing.xl))

                // ── 3. GRUPOS DE CONFIGURACIÓN (SIMETRÍA 2 COLUMNAS EN TABLET / WEB) ──
                if (isWide) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                    ) {
                        // Columna 1: Organización, Personal y Terminal
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                        ) {
                            ConfigGroupCard(
                                tituloGrupo = "Organización y Personal",
                                items = {
                                    ConfigOptionRow(
                                        icono = Icons.Default.Storefront,
                                        titulo = "Sedes y Sucursales",
                                        habilitado = puedeGestionarSucursales,
                                        badgeText = if (!puedeGestionarSucursales) "Solo Sede Principal" else null,
                                        onClick = onNavigateToSucursales
                                    )
                                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                                    ConfigOptionRow(
                                        icono = Icons.Default.Group,
                                        titulo = "Personal y Permisos",
                                        habilitado = esAdmin,
                                        badgeText = if (!esAdmin) "Solo Admin" else null,
                                        onClick = {
                                            if (esAdmin) onNavigateToUsuarios()
                                            else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            )

                            ConfigGroupCard(
                                tituloGrupo = "Terminal y Dispositivo",
                                items = {
                                    ConfigOptionRow(
                                        icono = Icons.Default.Tune,
                                        titulo = "Preferencias de la Terminal",
                                        habilitado = true,
                                        badgeText = null,
                                        onClick = { showSistemaPanel = true }
                                    )
                                }
                            )
                        }

                        // Columna 2: Ventas, Caja y Suscripción
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                        ) {
                            ConfigGroupCard(
                                tituloGrupo = "Punto de Venta y Caja",
                                items = {
                                    ConfigOptionRow(
                                        icono = Icons.Default.PointOfSale,
                                        titulo = "Reglas de Ventas y Caja (POS)",
                                        habilitado = esAdmin,
                                        badgeText = if (!esAdmin) "Solo Admin" else null,
                                        onClick = {
                                            if (esAdmin) onNavigateToPosConfig()
                                            else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                                    ConfigOptionRow(
                                        icono = Icons.Default.Payments,
                                        titulo = "Métodos de Cobro y Pago",
                                        habilitado = esAdmin,
                                        badgeText = if (!esAdmin) "Solo Admin" else null,
                                        onClick = {
                                            if (esAdmin) onNavigateToMetodosPago()
                                            else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            )

                            ConfigGroupCard(
                                tituloGrupo = "Suscripción BRIXO",
                                items = {
                                    ConfigOptionRow(
                                        icono = Icons.Default.Star,
                                        titulo = "Plan y Suscripción BRIXO",
                                        habilitado = esAdmin,
                                        badgeText = if (!esAdmin) "Solo Admin" else null,
                                        onClick = {
                                            if (esAdmin) onNavigateToPlan()
                                            else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            )
                        }
                    }
                } else {
                    // Vista Vertical Compacta
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                    ) {
                        ConfigGroupCard(
                            tituloGrupo = "Organización y Personal",
                            items = {
                                ConfigOptionRow(
                                    icono = Icons.Default.Storefront,
                                    titulo = "Sedes y Sucursales",
                                    habilitado = puedeGestionarSucursales,
                                    badgeText = if (!puedeGestionarSucursales) "Solo Sede Principal" else null,
                                    onClick = onNavigateToSucursales
                                )
                                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                                ConfigOptionRow(
                                    icono = Icons.Default.Group,
                                    titulo = "Personal y Permisos",
                                    habilitado = esAdmin,
                                    badgeText = if (!esAdmin) "Solo Admin" else null,
                                    onClick = {
                                        if (esAdmin) onNavigateToUsuarios()
                                        else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        )

                        ConfigGroupCard(
                            tituloGrupo = "Punto de Venta y Caja",
                            items = {
                                ConfigOptionRow(
                                    icono = Icons.Default.PointOfSale,
                                    titulo = "Reglas de Ventas y Caja (POS)",
                                    habilitado = esAdmin,
                                    badgeText = if (!esAdmin) "Solo Admin" else null,
                                    onClick = {
                                        if (esAdmin) onNavigateToPosConfig()
                                        else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                    }
                                )
                                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                                ConfigOptionRow(
                                    icono = Icons.Default.Payments,
                                    titulo = "Métodos de Cobro y Pago",
                                    habilitado = esAdmin,
                                    badgeText = if (!esAdmin) "Solo Admin" else null,
                                    onClick = {
                                        if (esAdmin) onNavigateToMetodosPago()
                                        else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        )

                        ConfigGroupCard(
                            tituloGrupo = "Terminal y Suscripción",
                            items = {
                                ConfigOptionRow(
                                    icono = Icons.Default.Tune,
                                    titulo = "Preferencias de la Terminal",
                                    habilitado = true,
                                    badgeText = null,
                                    onClick = { showSistemaPanel = true }
                                )
                                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                                ConfigOptionRow(
                                    icono = Icons.Default.Star,
                                    titulo = "Plan y Suscripción BRIXO",
                                    habilitado = esAdmin,
                                    badgeText = if (!esAdmin) "Solo Admin" else null,
                                    onClick = {
                                        if (esAdmin) onNavigateToPlan()
                                        else Toast.makeText(context, msgAdmin, Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(FDSpacing.xxl))

                // ── 4. PIE DE PÁGINA CORPORATIVO ──
                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(FDSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "BRIXO © 2026 · Farmadon Administrador",
                        style = FDType.Caption.copy(fontFamily = InterPremium),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = "Versión 2.0.4 - Enterprise Stable",
                        style = FDType.Caption.copy(fontFamily = InterPremium),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        // Panel Modal de Preferencias del Sistema
        PreferenciasSistemaPanel(
            isVisible = showSistemaPanel,
            onDismiss = { showSistemaPanel = false }
        )
    }
}
}

