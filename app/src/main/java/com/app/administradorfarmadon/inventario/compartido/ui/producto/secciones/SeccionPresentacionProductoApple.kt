package com.app.administradorfarmadon.inventario.compartido.ui.producto.secciones

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CabeceraSeccionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEntradaStudio
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaPresentacionFisicaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.CampoActivoCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.FocosCrearProducto
import com.app.administradorfarmadon.inventario.compartido.ui.componentes.TextoConCursorParpadeante
import com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo.PresentacionProductoUi

/**
 * Sección de presentación física compartida por Crear y Editar Producto.
 *
 * Es exactamente la misma pieza visual. La única diferencia de Editar es el
 * candado por existencias, que llega como [PresentacionProductoUi.bloqueada] y
 * [PresentacionProductoUi.motivoBloqueo]: la sección deshabilita los controles
 * y dibuja el aviso ámbar, sin cambiar el layout.
 *
 * @param ui Datos ya resueltos por el adaptador de cada pantalla.
 * @param focos Referencias para llevar el campo activo a la vista.
 * @param campoActivo Campo que está recibiendo el teclado.
 * @param onCambiarCampoActivo Aviso al tocar un campo.
 * @param onEmpaqueYUnidadChange Aviso con la pareja envase/unidad elegida.
 * @param onCantidadContenidoChange Aviso con la cantidad escrita.
 * @param onUnidadMedidaChange Aviso con la unidad elegida.
 * @param onPermiteFraccionarChange Aviso del interruptor de fraccionamiento.
 * @param selectorAbiertoId Selector que está abierto, si hay alguno.
 * @param onCambiarSelectorAbierto Aviso al abrir o cerrar un selector.
 * @param onCerrarSelectorSiEs Aviso para cerrar solo el selector indicado.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SeccionPresentacionProductoApple(
    ui: PresentacionProductoUi,
    focos: FocosCrearProducto,
    campoActivo: CampoActivoCrearProducto,
    onCambiarCampoActivo: (CampoActivoCrearProducto) -> Unit,
    onEmpaqueYUnidadChange: (String, String) -> Unit,
    onCantidadContenidoChange: (String) -> Unit,
    onUnidadMedidaChange: (String) -> Unit,
    onPermiteFraccionarChange: (Boolean) -> Unit,
    selectorAbiertoId: String? = null,
    onCambiarSelectorAbierto: (String?) -> Unit = {},
    onCerrarSelectorSiEs: (String) -> Unit = {},
    onLimpiarCodigoBarras: (() -> Unit)? = null,
    usarSelectorInline: Boolean = false,
    onGenerarEan13: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val esOscuro = FDColors.isDark
    val resumenPresentacion = "${ui.empaque.ifBlank { "Envase" }} de ${ui.cantidadContenido.ifBlank { "1" }} ${ui.unidadMedida.ifBlank { "Unidad" }}"

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        CabeceraSeccionApple(
            numero = "02",
            titulo = "Presentación y Trazabilidad",
            etiqueta = resumenPresentacion,
            etiquetaComoTexto = true,
            etiquetaColor = EstiloApple.acento
        )
        // Presentación física de venta en fila completa dedicada.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(focos.presentacion),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Presentación Física de Venta *",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                if (ui.bloqueada && ui.motivoBloqueo != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EstiloApple.ambar.copy(alpha = 0.12f),
                        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = EstiloApple.ambar,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = ui.motivoBloqueo,
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.ambar
                                )
                            )
                        }
                    }
                }
            }

            FilaPresentacionFisicaApple(
                empaque = ui.empaque,
                cantidad = ui.cantidadContenido,
                unidad = ui.unidadMedida,
                onEmpaqueYUnidadChange = { emp, uni ->
                    if (!ui.bloqueada) onEmpaqueYUnidadChange(emp, uni)
                    onCambiarSelectorAbierto(null)
                },
                onCantidadChange = onCantidadContenidoChange,
                onUnidadChange = { uni ->
                    if (!ui.bloqueada) onUnidadMedidaChange(uni)
                    onCambiarSelectorAbierto(null)
                },
                onActivarCantidad = {
                    if (!ui.bloqueada) {
                        onCambiarCampoActivo(CampoActivoCrearProducto.PRESENTACION)
                    }
                },
                onActivarEmpaque = if (usarSelectorInline) null else {
                    {
                        if (!ui.bloqueada) {
                            onCambiarCampoActivo(CampoActivoCrearProducto.EMPAQUE)
                        }
                    }
                },
                onActivarUnidad = if (usarSelectorInline) null else {
                    {
                        if (!ui.bloqueada) {
                            onCambiarCampoActivo(CampoActivoCrearProducto.UNIDAD_MEDIDA)
                        }
                    }
                },
                empaqueActivo = (if (usarSelectorInline) selectorAbiertoId == "empaque"
                else campoActivo == CampoActivoCrearProducto.EMPAQUE) && !ui.bloqueada,
                unidadActiva = (if (usarSelectorInline) selectorAbiertoId == "unidad_medida"
                else campoActivo == CampoActivoCrearProducto.UNIDAD_MEDIDA) && !ui.bloqueada,
                habilitado = !ui.bloqueada,
                cantidadSoloLectura = true,
                cantidadActiva = campoActivo == CampoActivoCrearProducto.PRESENTACION && !ui.bloqueada,
                empaquesDisponibles = ui.empaquesDisponibles,
                unidadesDisponibles = ui.unidadesDisponibles,
                empaqueAbiertoExterno = selectorAbiertoId == "empaque",
                onEmpaqueAbrirChange = { nuevo ->
                    if (!ui.bloqueada) {
                        if (nuevo) onCambiarSelectorAbierto("empaque")
                        else onCerrarSelectorSiEs("empaque")
                    }
                },
                unidadAbiertaExterno = selectorAbiertoId == "unidad_medida",
                onUnidadAbrirChange = { nuevo ->
                    if (!ui.bloqueada) {
                        if (nuevo) onCambiarSelectorAbierto("unidad_medida")
                        else onCerrarSelectorSiEs("unidad_medida")
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            ui.errorPresentacion?.let { error ->
                Text(
                    text = error,
                    style = FDType.Caption.copy(
                        fontSize = 11.sp,
                        color = FDColors.Error
                    ),
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )
            }
        }

        // Código de barras en fila dedicada (44dp de altura ergonómica).
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(focos.codigoBarras),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Código de Barras",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary,
                        letterSpacing = 0.sp
                    )
                )
                if (onGenerarEan13 != null) {
                    Text(
                        text = "Generar EAN-13 automático",
                        style = FDType.Caption.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.acento
                        ),
                        modifier = Modifier.clickable { onGenerarEan13() }
                    )
                }
            }
            CampoEntradaStudio(
                label = null,
                subLabel = null,
                activo = campoActivo == CampoActivoCrearProducto.CODIGO_BARRAS,
                error = ui.errorCodigoBarras,
                onClick = { onCambiarCampoActivo(CampoActivoCrearProducto.CODIGO_BARRAS) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCode2,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    TextoConCursorParpadeante(
                        texto = ui.codigoBarras,
                        placeholder = "Escanear con pistola o ingresar código",
                        activo = campoActivo == CampoActivoCrearProducto.CODIGO_BARRAS,
                        onLimpiarTodo = onLimpiarCodigoBarras,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Aviso discreto si la búsqueda en otras sedes no se pudo completar por red (R19).
        ui.mensajeErrorOtraSede?.let { mensaje ->
            Text(
                text = mensaje,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    color = FDColors.Error
                ),
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        // Fila Venta Fraccionada estilo Apple Settings List Row.
        HorizontalDivider(
            thickness = 0.5.dp,
            color = if (esOscuro) Color(0x22FFFFFF) else Color(0x0F000000),
            modifier = Modifier.padding(top = 2.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp)
            ) {
                Text(
                    text = "Permitir venta fraccionada en mostrador",
                    style = FDType.Body.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                Text(
                    text = ui.textoFraccionamiento,
                    style = FDType.BodySmall.copy(
                        fontSize = 11.5.sp,
                        color = FDColors.TextSecondary
                    )
                )
            }

            InterruptorApple(
                activo = ui.permiteFraccionar,
                enabled = ui.puedeFraccionar,
                onToggle = { onPermiteFraccionarChange(!ui.permiteFraccionar) }
            )
        }
    }
}
