package com.app.administradorfarmadon.configuracion.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.PreferenciasSistemaPanel
import com.app.administradorfarmadon.configuracion.sucursales.logica.PermisoSucursales
import com.app.administradorfarmadon.configuracion.ui.componentes.EncabezadoConfiguracionApple
import com.app.administradorfarmadon.configuracion.ui.componentes.FilaAjusteApple
import com.app.administradorfarmadon.configuracion.ui.componentes.FilaCerrarSesionApple
import com.app.administradorfarmadon.configuracion.ui.componentes.GrupoAjustesApple
import com.app.administradorfarmadon.configuracion.ui.componentes.SeparadorFilaApple
import com.app.administradorfarmadon.configuracion.ui.componentes.TarjetaSesionApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaGrupo

/**
 * Un acceso del Centro de Configuración: lo que se ve en una fila de iOS.
 *
 * @param icono Glifo del acceso.
 * @param colorIcono Color del cuadro de icono.
 * @param titulo Nombre del acceso.
 * @param descripcion Explicación corta de qué hay adentro o por qué está cerrado.
 * @param bloqueado true si esta sesión no puede abrir el acceso.
 * @param onClick Aviso al tocar la fila.
 */
private data class AccesoConfiguracion(
    val icono: ImageVector,
    val colorIcono: Color,
    val titulo: String,
    val descripcion: String,
    val bloqueado: Boolean,
    val onClick: () -> Unit
)

/**
 * Un grupo de accesos: una tarjeta de Ajustes de iOS con su título y, si
 * hace falta, una nota al pie que explica la regla.
 *
 * @param titulo Nombre del grupo.
 * @param nota Explicación corta bajo la tarjeta (opcional).
 * @param accesos Filas del grupo.
 */
private data class GrupoConfiguracion(
    val titulo: String,
    val nota: String? = null,
    val accesos: List<AccesoConfiguracion>
)

/**
 * PANTALLA PRINCIPAL DE CONFIGURACIÓN con el aspecto de iOS (iOS / iPadOS).
 *
 * Estructura de Ajustes de Apple: fondo gris agrupado, título grande arriba a
 * la izquierda, ficha de la sesión activa y los accesos repartidos en tarjetas
 * blancas con borde de pelo, separadas por líneas finas y con el cuadro de
 * icono de color a la izquierda.
 *
 * Las puertas cerradas (sin permiso) se muestran con candado y su razón
 * escrita debajo: nadie tiene que adivinar por qué no abre, y al tocarla la
 * pantalla explica el motivo con calma, sin gritar.
 *
 * En tablet horizontal y escritorio los grupos se reparten en dos columnas
 * equilibradas; en teléfono se apilan en una sola.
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
    val rolActual = SessionManager.rol
    val esAdmin = PuertaDueno.esDueno(rolNombre = rolActual)
    val esSedePrincipal = SessionManager.sucursalIdEfectiva.equals("principal", true)
    val puedeGestionarSucursales = PermisoSucursales.puedeGestionar(esAdmin, esSedePrincipal)

    // Cartel honesto (regla única): "Solo Dueño" para colaboradores,
    // "Solo Sede Principal" para el dueño parado en otra sede.
    val badgeSucursales = PermisoSucursales.etiquetaBloqueo(esAdmin, esSedePrincipal)
    val msgSucursales = PermisoSucursales.mensajeBloqueo(esAdmin, esSedePrincipal)
    val msgAdmin = "Solo la administración puede acceder a este módulo. " +
        "Pídele al dueño de la farmacia que te habilite el acceso."

    val nombreSesion = SessionManager.nombreUsuario
    val sucursalSesion = SessionManager.sucursalNombre
    val emailSesion = SessionManager.email
    val monedaSesion = SessionManager.monedaCodigo

    var showSistemaPanel by remember { mutableStateOf(false) }
    var avisoAcceso by remember { mutableStateOf<String?>(null) }

    val grupos = listOf(
        GrupoConfiguracion(
            titulo = "Organización",
            nota = "El dueño administra las sedes; el equipo usa los permisos que él abre.",
            accesos = listOf(
                AccesoConfiguracion(
                    icono = Icons.Default.Storefront,
                    colorIcono = EstiloApple.acento,
                    titulo = "Sedes y Sucursales",
                    descripcion = if (puedeGestionarSucursales) {
                        "Crea y administra las sedes de tu farmacia."
                    } else {
                        badgeSucursales.orEmpty()
                    },
                    bloqueado = !puedeGestionarSucursales,
                    onClick = {
                        if (puedeGestionarSucursales) {
                            onNavigateToSucursales()
                        } else {
                            avisoAcceso = msgSucursales
                        }
                    }
                ),
                AccesoConfiguracion(
                    icono = Icons.Default.Group,
                    colorIcono = EstiloApple.indigo,
                    titulo = "Personal y Permisos",
                    descripcion = if (esAdmin) {
                        "Quién puede vender, cobrar y administrar."
                    } else {
                        "Solo Admin"
                    },
                    bloqueado = !esAdmin,
                    onClick = {
                        if (esAdmin) onNavigateToUsuarios() else avisoAcceso = msgAdmin
                    }
                )
            )
        ),
        GrupoConfiguracion(
            titulo = "Ventas y caja",
            nota = "Cada sede aplica las reglas de su propia caja.",
            accesos = listOf(
                AccesoConfiguracion(
                    icono = Icons.Default.PointOfSale,
                    colorIcono = EstiloApple.verde,
                    titulo = "Reglas de Ventas y Caja (POS)",
                    descripcion = if (esAdmin) {
                        "Descuentos, devoluciones, comprobantes y receta."
                    } else {
                        "Solo Admin"
                    },
                    bloqueado = !esAdmin,
                    onClick = {
                        if (esAdmin) onNavigateToPosConfig() else avisoAcceso = msgAdmin
                    }
                ),
                AccesoConfiguracion(
                    icono = Icons.Default.Payments,
                    colorIcono = EstiloApple.ambar,
                    titulo = "Métodos de Cobro y Pago",
                    descripcion = if (esAdmin) {
                        "Efectivo, tarjeta y otros medios de pago."
                    } else {
                        "Solo Admin"
                    },
                    bloqueado = !esAdmin,
                    onClick = {
                        if (esAdmin) onNavigateToMetodosPago() else avisoAcceso = msgAdmin
                    }
                )
            )
        ),
        GrupoConfiguracion(
            titulo = "Terminal",
            accesos = listOf(
                AccesoConfiguracion(
                    icono = Icons.Default.Tune,
                    colorIcono = EstiloApple.turquesa,
                    titulo = "Preferencias de la Terminal",
                    descripcion = "Teclado, impresión y pantalla de esta caja.",
                    bloqueado = false,
                    onClick = { showSistemaPanel = true }
                )
            )
        ),
        GrupoConfiguracion(
            titulo = "Suscripción",
            accesos = listOf(
                AccesoConfiguracion(
                    icono = Icons.Default.Star,
                    colorIcono = EstiloApple.purpura,
                    titulo = "Plan y Suscripción BRIXO",
                    descripcion = if (esAdmin) {
                        "Tu plan, lo que incluye y cuándo se renueva."
                    } else {
                        "Solo Admin"
                    },
                    bloqueado = !esAdmin,
                    onClick = {
                        if (esAdmin) onNavigateToPlan() else avisoAcceso = msgAdmin
                    }
                )
            )
        )
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado)
            .windowInsetsPadding(WindowInsets.systemBars)
    ) {
        val esAncho = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 1080.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(22.dp)
            ) {

                // ── 1. TÍTULO ──
                EncabezadoConfiguracionApple(
                    titulo = "Configuración",
                    subtitulo = "Administra tus sedes, tu equipo y las reglas de venta de la farmacia."
                )

                // ── 2. AVISO DE ACCESO RESTRINGIDO ──
                AnimatedVisibility(
                    visible = avisoAcceso != null,
                    enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                        expandVertically(tween(180, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
                ) {
                    AvisoApple(
                        icono = Icons.Default.Lock,
                        colorIcono = EstiloApple.ambar,
                        titulo = "Acceso restringido",
                        texto = avisoAcceso.orEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                        accionCerrar = { avisoAcceso = null }
                    )
                }

                // ── 3. SESIÓN ACTIVA ──
                TarjetaSesionApple(
                    nombre = nombreSesion,
                    correo = emailSesion,
                    sucursal = sucursalSesion,
                    rol = rolActual,
                    moneda = monedaSesion
                )

                // ── 4. GRUPOS DE ACCESOS ──
                if (esAncho) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            ListaGruposConfiguracion(grupos.filterIndexed { indice, _ -> indice % 2 == 0 })
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            ListaGruposConfiguracion(grupos.filterIndexed { indice, _ -> indice % 2 == 1 })
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                        ListaGruposConfiguracion(grupos)
                    }
                }

                // ── 5. SALIR DE LA SESIÓN ──
                TarjetaGrupo {
                    FilaCerrarSesionApple(onClick = onLogout)
                }

                // ── 6. PIE DE PÁGINA ──
                PieConfiguracionApple()
            }
        }

        // Panel de Preferencias de la Terminal.
        PreferenciasSistemaPanel(
            isVisible = showSistemaPanel,
            onDismiss = { showSistemaPanel = false }
        )
    }
}

/**
 * Dibuja una lista de grupos de Ajustes: cada grupo es una tarjeta blanca con
 * sus filas separadas por líneas de pelo.
 */
@Composable
private fun ListaGruposConfiguracion(grupos: List<GrupoConfiguracion>) {
    grupos.forEach { grupo ->
        GrupoAjustesApple(titulo = grupo.titulo, nota = grupo.nota) {
            grupo.accesos.forEachIndexed { indice, acceso ->
                if (indice > 0) {
                    SeparadorFilaApple()
                }
                FilaAjusteApple(
                    icono = acceso.icono,
                    colorIcono = acceso.colorIcono,
                    titulo = acceso.titulo,
                    descripcion = acceso.descripcion,
                    bloqueada = acceso.bloqueado,
                    onClick = acceso.onClick
                )
            }
        }
    }
}

/**
 * Pie de página del Centro de Configuración: una línea discreta con la
 * marca y la versión, como el pie de Ajustes en iOS.
 */
@Composable
private fun PieConfiguracionApple() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "BRIXO © 2026 · Farmadon Administrador",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextTertiary
        )
        Text(
            text = "Versión 2.0.4 - Enterprise Stable",
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextTertiary
        )
    }
}
