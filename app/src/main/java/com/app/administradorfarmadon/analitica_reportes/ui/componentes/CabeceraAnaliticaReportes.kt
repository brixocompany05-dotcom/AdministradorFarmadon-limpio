package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.analitica_reportes.modelo.SucursalInfo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPopoverApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PopoverAncladoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SuperficieVidrioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.anclaMenu
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple

/**
 * Una de las secciones del módulo de analítica (las que se pueden ver).
 */
private data class OpcionSeccionAnalitica(
    val clave: String,
    val titulo: String
)

private val OPCIONES_SECCION = listOf(
    OpcionSeccionAnalitica("RESUMEN", "Resumen general"),
    OpcionSeccionAnalitica("VENTAS", "Ventas y facturación"),
    OpcionSeccionAnalitica("RENTABILIDAD", "Rentabilidad"),
    OpcionSeccionAnalitica("INVENTARIO", "Inventario y stock"),
    OpcionSeccionAnalitica("COMPRAS", "Compras"),
    OpcionSeccionAnalitica("CLIENTES", "Clientes"),
    OpcionSeccionAnalitica("CAJA", "Caja y movimientos")
)

/**
 * Cabecera de iOS del módulo de Analítica y Reportes.
 *
 * Título grande arriba con su subtítulo y, debajo, una barra de selectores
 * (sección, sede y período) con forma de píldora y su menú flotante. Nada de
 * cajas con borde azul ni de menús cuadrados: se abre, se elige y se cierra.
 *
 * @param nombreSedeActiva Nombre de la sede que se está viendo.
 * @param sedeSeleccionada Id de la sede elegida.
 * @param sucursalesDisponibles Sedes reales a las que se puede mirar.
 * @param mostrarSelectorSede true si de verdad hay más de una sede.
 * @param viendoOtraSede true si se mira una sede distinta a la operativa.
 * @param nombreSedeOperativa Nombre de la sede donde se opera.
 * @param onSeleccionarSede Aviso al cambiar de sede.
 * @param subSeccionSeleccionada Sección visible activa.
 * @param onSeleccionarSubSeccion Aviso al cambiar de sección.
 * @param periodoActivo Período vigente.
 * @param textoPeriodo Texto legible del período.
 * @param onSeleccionarPeriodo Aviso al cambiar de período.
 * @param onAbrirDialogoMes Aviso para abrir el selector de mes.
 * @param onAbrirDialogoRango Aviso para abrir el selector de rango.
 * @param fuentesFallidas Fuentes que no se pudieron leer.
 * @param onReintentar Aviso al reintentar la carga.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun CabeceraAnaliticaReportes(
    nombreSedeActiva: String,
    sedeSeleccionada: String,
    sucursalesDisponibles: List<SucursalInfo>,
    mostrarSelectorSede: Boolean = false,
    viendoOtraSede: Boolean = false,
    nombreSedeOperativa: String = "",
    onSeleccionarSede: (String) -> Unit,
    subSeccionSeleccionada: String = "RESUMEN",
    onSeleccionarSubSeccion: (String) -> Unit = {},
    periodoActivo: PeriodoAnalitica,
    textoPeriodo: String,
    onSeleccionarPeriodo: (PeriodoAnalitica) -> Unit,
    onAbrirDialogoMes: () -> Unit,
    onAbrirDialogoRango: () -> Unit = {},
    fuentesFallidas: Map<*, String> = emptyMap<Any, String>(),
    onReintentar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var menuSeccionAbierto by remember { mutableStateOf(false) }
    var menuSedeAbierto by remember { mutableStateOf(false) }
    var menuPeriodoAbierto by remember { mutableStateOf(false) }
    var anclajeSeccion by remember { mutableStateOf(IntOffset.Zero) }
    var anclajeSede by remember { mutableStateOf(IntOffset.Zero) }
    var anclajePeriodo by remember { mutableStateOf(IntOffset.Zero) }

    val seccionActual = OPCIONES_SECCION.find { it.clave == subSeccionSeleccionada }
        ?: OPCIONES_SECCION.first()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── Título grande (fila propia, sin competencia) ──
        Text(
            text = "Analítica y reportes",
            style = EstiloApple.tituloGrande.copy(
                fontSize = 32.sp,
                letterSpacing = (-0.6).sp
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = "El pulso de tu farmacia: ventas, rentabilidad, stock y caja.",
            style = EstiloApple.auxiliar.copy(fontSize = 14.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // ── Barra de selectores: vidrio flotante sobre el lienzo ──
        SuperficieVidrioApple(
            modifier = Modifier.fillMaxWidth()
        ) {
            // 1. Sección (menú flotante anclado al botón).
            Box {
                BotonSelectorApple(
                    texto = seccionActual.titulo,
                    icono = null,
                    onClick = { menuSeccionAbierto = true },
                    modifier = Modifier.anclaMenu { anclajeSeccion = it }
                )
            }

            // 2. Sede: solo si de verdad hay más de una.
            if (mostrarSelectorSede) {
                Box {
                    BotonSelectorApple(
                        texto = nombreSedeActiva,
                        icono = Icons.Default.Storefront,
                        onClick = { menuSedeAbierto = true },
                        modifier = Modifier.anclaMenu { anclajeSede = it }
                    )
                }
            }

            // 3. Período.
            Box {
                BotonSelectorApple(
                    texto = textoPeriodo,
                    icono = Icons.Default.CalendarMonth,
                    onClick = { menuPeriodoAbierto = true },
                    modifier = Modifier.anclaMenu { anclajePeriodo = it }
                )
            }
        }

        // ── Cinta "ver ≠ operar": mirando otra sede, solo lectura ──
        if (viendoOtraSede) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.ambar.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.ViewInAr,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Solo vista: miras $nombreSedeActiva · operas en $nombreSedeOperativa",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // ── Aviso honesto: hay fuentes que no se pudieron leer ──
        if (fuentesFallidas.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.ambar.copy(alpha = 0.12f))
                    .padding(start = 14.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Información parcial: ${fuentesFallidas.size} ${if (fuentesFallidas.size == 1) "fuente sigue" else "fuentes siguen"} pendiente(s) por red.",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                BotonPastilla(
                    texto = "Reintentar",
                    onClick = onReintentar,
                    icono = Icons.Default.Refresh,
                    modifier = Modifier.heightIn(min = 34.dp)
                )
            }
        }
    }

    // ── Menú de secciones ──
    PopoverAncladoApple(
        abierto = menuSeccionAbierto,
        onCerrar = { menuSeccionAbierto = false },
        ancho = 250.dp,
        offset = anclajeSeccion
    ) {
        OPCIONES_SECCION.forEach { op ->
            FilaPopoverApple(
                texto = op.titulo,
                seleccionado = op.clave == subSeccionSeleccionada,
                onClick = {
                    onSeleccionarSubSeccion(op.clave)
                    menuSeccionAbierto = false
                }
            )
        }
    }

    // ── Menú de sedes ──
    PopoverAncladoApple(
        abierto = menuSedeAbierto,
        onCerrar = { menuSedeAbierto = false },
        ancho = 250.dp,
        offset = anclajeSede
    ) {
        sucursalesDisponibles.forEach { suc ->
            FilaPopoverApple(
                texto = if (suc.activa) suc.nombre else "${suc.nombre} (inactiva)",
                seleccionado = sedeSeleccionada == suc.id,
                onClick = {
                    onSeleccionarSede(suc.id)
                    menuSedeAbierto = false
                }
            )
        }
    }

    // ── Menú de período ──
    if (menuPeriodoAbierto) {
        SelectorPeriodoPro(
            periodoActivo = periodoActivo,
            onSeleccionarPeriodo = { opcion ->
                onSeleccionarPeriodo(opcion)
                menuPeriodoAbierto = false
            },
            onAbrirDialogoMes = {
                menuPeriodoAbierto = false
                onAbrirDialogoMes()
            },
            onDismiss = { menuPeriodoAbierto = false }
        )
    }
}

/**
 * Botón de selector con forma de iOS: píldora clara con su chevron.
 *
 * @param texto Lo que muestra.
 * @param icono Icono opcional a la izquierda.
 * @param onClick Aviso al tocarlo.
 * @param modifier Modificador del contenedor.
 */
@Composable
private fun BotonSelectorApple(
    texto: String,
    icono: ImageVector?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(50))
            .toqueApple { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
        }
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = FDColors.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Default.KeyboardArrowDown,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}
