package com.app.administradorfarmadon.configuracion.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.Award
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.CreditCard
import compose.icons.feathericons.DollarSign
import compose.icons.feathericons.HelpCircle
import compose.icons.feathericons.Lock
import compose.icons.feathericons.LogOut
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.Shield
import compose.icons.feathericons.Sliders
import compose.icons.feathericons.Users
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.PreferenciasSistemaPanel
import com.app.administradorfarmadon.configuracion.sucursales.logica.PermisoSucursales
import com.app.administradorfarmadon.configuracion.ui.componentes.SeparadorFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo

private data class AccesoConfiguracion(
    val icono: ImageVector,
    val colorFondo: Color,
    val titulo: String,
    val subtitulo: String,
    val bloqueado: Boolean,
    val onClick: () -> Unit
)

/**
 * Pantalla principal de Configuración con diseño limpio estilo Apple iPadOS.
 */
@Composable
fun ConfiguracionScreen(
    onNavigateToSucursales: () -> Unit,
    onNavigateToPlan: () -> Unit,
    onNavigateToUsuarios: () -> Unit,
    onNavigateToMetodosPago: () -> Unit,
    onNavigateToPosConfig: () -> Unit = {},
    onNavigateToFiado: () -> Unit = {},
    onNavigateToPuntos: () -> Unit = {},
    onNavigateToTutoriales: () -> Unit = {},
    onLogout: () -> Unit,
    planPermiteMultiSede: Boolean = false,
    onVolver: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (onVolver != null) {
        BackHandler { onVolver() }
    }
    val esDueno = PermisosSesion.esDueno
    val puedePersonal = PermisosSesion.gestionarPersonal
    val puedeSedes = PermisosSesion.gestionarSedes
    val puedePos = PermisosSesion.configurarPos
    val puedePagos = PermisosSesion.configurarPagos
    val esSedePrincipal = SessionManager.sucursalIdEfectiva.equals("principal", true)
    val puedeGestionarSucursales = PermisoSucursales.puedeGestionar(puedeSedes, esSedePrincipal)

    val msgSucursales = PermisoSucursales.mensajeBloqueo(puedeSedes, esSedePrincipal)
    val msgSinPermiso = "El dueño de la farmacia no te habilitó este módulo. " +
        "Pídele que lo active en Personal y permisos."
    val msgSoloDueno = "Solo el dueño puede ver el plan y la suscripción de la farmacia."
    val msgSoloDuenoFiado = "Solo el dueño puede activar y configurar el fiado de la farmacia."

    var showSistemaPanel by remember { mutableStateOf(false) }
    var avisoAcceso by remember { mutableStateOf<String?>(null) }

    val grupoNegocio = listOf(
        AccesoConfiguracion(
            icono = FeatherIcons.MapPin,
            colorFondo = EstiloApple.acento,
            titulo = if (planPermiteMultiSede) "Sedes" else "Mi sede",
            subtitulo = if (planPermiteMultiSede) "Tus locales, direcciones y series de boleta/factura" else "Dirección, datos del local y series de comprobantes",
            bloqueado = !puedeGestionarSucursales,
            onClick = {
                if (puedeGestionarSucursales) onNavigateToSucursales()
                else avisoAcceso = msgSucursales
            }
        ),
        AccesoConfiguracion(
            icono = FeatherIcons.Users,
            colorFondo = EstiloApple.indigo,
            titulo = "Personal",
            subtitulo = "Quién entra al sistema y qué acciones tiene permitidas",
            bloqueado = !puedePersonal,
            onClick = {
                if (puedePersonal) onNavigateToUsuarios()
                else avisoAcceso = msgSinPermiso
            }
        )
    )

    val grupoOperacion = listOf(
        AccesoConfiguracion(
            icono = FeatherIcons.Shield,
            colorFondo = EstiloApple.verde,
            titulo = "Reglas de caja",
            subtitulo = "Límites de descuento, retiros de efectivo y comprobantes",
            bloqueado = !puedePos,
            onClick = {
                if (puedePos) onNavigateToPosConfig()
                else avisoAcceso = msgSinPermiso
            }
        ),
        AccesoConfiguracion(
            icono = FeatherIcons.CreditCard,
            colorFondo = EstiloApple.turquesa,
            titulo = "Métodos de pago",
            subtitulo = "Activa efectivo, tarjeta, Yape, Plin y cuentas de depósito",
            bloqueado = !puedePagos,
            onClick = {
                if (puedePagos) onNavigateToMetodosPago()
                else avisoAcceso = msgSinPermiso
            }
        )
    )

    val grupoModulosOpcionales = listOf(
        AccesoConfiguracion(
            icono = FeatherIcons.Award,
            colorFondo = EstiloApple.verde,
            titulo = "Programa de puntos",
            subtitulo = "Opcional · Premia las compras frecuentes con puntos canjeables en caja",
            bloqueado = false,
            onClick = onNavigateToPuntos
        ),
        AccesoConfiguracion(
            icono = FeatherIcons.DollarSign,
            colorFondo = EstiloApple.grafito,
            titulo = "Fiado y cuentas por cobrar",
            subtitulo = "Opcional · Cartera de créditos por cliente (apagado por defecto en cadenas)",
            bloqueado = false,
            onClick = { onNavigateToFiado() }
        )
    )

    val grupoTerminalYCuenta = listOf(
        AccesoConfiguracion(
            icono = FeatherIcons.Sliders,
            colorFondo = EstiloApple.grafito,
            titulo = "Terminal",
            subtitulo = "Impresora, teclado en pantalla, modo claro/oscuro y tamaño",
            bloqueado = false,
            onClick = { showSistemaPanel = true }
        ),
        AccesoConfiguracion(
            icono = FeatherIcons.HelpCircle,
            colorFondo = EstiloApple.ambar,
            titulo = "Tutoriales y guías",
            subtitulo = "Explicación paso a paso de cada pantalla de tu plan",
            bloqueado = false,
            onClick = { onNavigateToTutoriales() }
        ),
        AccesoConfiguracion(
            icono = FeatherIcons.Award,
            colorFondo = EstiloApple.purpura,
            titulo = "Suscripción",
            subtitulo = "Tu plan actual, fechas de vigencia y comprobantes de pago",
            bloqueado = !esDueno,
            onClick = {
                if (esDueno) onNavigateToPlan()
                else avisoAcceso = msgSoloDueno
            }
        )
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 740.dp

        Column(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (onVolver != null) {
                    Surface(
                        onClick = onVolver,
                        shape = CircleShape,
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Configuración",
                        style = EstiloApple.tituloGrande.copy(color = EstiloApple.textoTitulo)
                    )
                    Text(
                        text = "Administra sedes, personal, reglas de cobro y preferencias de esta terminal",
                        color = EstiloApple.textoSecundario,
                        fontSize = 13.5.sp
                    )
                }
            }

            AnimatedVisibility(
                visible = avisoAcceso != null,
                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(180, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
            ) {
                AvisoApple(
                    icono = FeatherIcons.Lock,
                    colorIcono = EstiloApple.ambar,
                    titulo = "Acceso restringido",
                    texto = avisoAcceso.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    accionCerrar = { avisoAcceso = null }
                )
            }

            val tarjetaCerrarSesion: @Composable () -> Unit = {
                TarjetaGrupo {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onLogout() }
                            .padding(horizontal = 18.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.LogOut,
                            contentDescription = null,
                            tint = EstiloApple.rojo,
                            modifier = Modifier.size(17.dp)
                        )
                        Box(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Cerrar sesión",
                            color = EstiloApple.rojo,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        GrupoTarjetaConfigApple("Farmacia y equipo", grupoNegocio)
                        GrupoTarjetaConfigApple("Caja y cobros", grupoOperacion)
                        GrupoTarjetaConfigApple("Módulos opcionales (botica)", grupoModulosOpcionales)
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        GrupoTarjetaConfigApple("Sistema y cuenta", grupoTerminalYCuenta)
                        tarjetaCerrarSesion()
                    }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    GrupoTarjetaConfigApple("Farmacia y equipo", grupoNegocio)
                    GrupoTarjetaConfigApple("Caja y cobros", grupoOperacion)
                    GrupoTarjetaConfigApple("Módulos opcionales (botica)", grupoModulosOpcionales)
                    GrupoTarjetaConfigApple("Sistema y cuenta", grupoTerminalYCuenta)
                    tarjetaCerrarSesion()
                }
            }
        }

        PreferenciasSistemaPanel(
            isVisible = showSistemaPanel,
            onDismiss = { showSistemaPanel = false }
        )
    }
}

@Composable
private fun GrupoTarjetaConfigApple(
    tituloSeccion: String,
    filas: List<AccesoConfiguracion>
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = tituloSeccion.uppercase(),
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        TarjetaGrupo {
            filas.forEachIndexed { index, acceso ->
                if (index > 0) {
                    SeparadorFilaApple()
                }
                FilaConfigApple(
                    icono = acceso.icono,
                    colorFondo = acceso.colorFondo,
                    titulo = acceso.titulo,
                    subtitulo = acceso.subtitulo,
                    bloqueado = acceso.bloqueado,
                    onClick = acceso.onClick
                )
            }
        }
    }
}

@Composable
private fun FilaConfigApple(
    icono: ImageVector,
    colorFondo: Color,
    titulo: String,
    subtitulo: String,
    bloqueado: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        val fondoBadge = if (bloqueado) {
            Brush.verticalGradient(listOf(EstiloApple.fondoPista, EstiloApple.fondoPista))
        } else {
            Brush.verticalGradient(
                listOf(
                    colorFondo.copy(alpha = 0.88f),
                    colorFondo
                )
            )
        }

        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(fondoBadge),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = if (bloqueado) EstiloApple.textoMuted else Color.White,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = titulo,
                color = if (bloqueado) EstiloApple.textoSecundario else EstiloApple.textoTitulo,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitulo,
                color = EstiloApple.textoSecundario,
                fontSize = 12.5.sp
            )
        }

        Icon(
            imageVector = if (bloqueado) FeatherIcons.Lock else FeatherIcons.ChevronRight,
            contentDescription = null,
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(16.dp)
        )
    }
}
