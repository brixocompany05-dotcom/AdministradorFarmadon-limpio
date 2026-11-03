package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpciones
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoUiState

/**
 * Formulario de la constancia: banco, Nº de operación y nota para BRIXO, con
 * el aspecto de iOS.
 *
 * Muestra la observación de BRIXO si la hay, las cuentas oficiales donde se
 * pagó y los campos para completar. La única prueba del pago es el Nº de
 * operación; no se piden ni se suben fotos.
 *
 * @param uiState estado actual del reporte.
 * @param onRecargarDatos reintenta cargar cuentas, plan y última constancia.
 * @param onLimpiarError descarta el error de envío mostrado.
 * @param onBancoSeleccionado recibe el banco elegido por la persona.
 * @param onNumeroOperacionCambiado recibe cada cambio del Nº de operación.
 * @param onNotaAclaratoriaCambiada recibe cada cambio de la nota.
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoFormulario(
    uiState: ReportarPagoUiState,
    onRecargarDatos: () -> Unit,
    onLimpiarError: () -> Unit,
    onBancoSeleccionado: (String) -> Unit,
    onNumeroOperacionCambiado: (String) -> Unit,
    onNotaAclaratoriaCambiada: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ultimaSolicitud = uiState.ultimaSolicitud
    val planInfo = uiState.planInfo

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Observación previa de BRIXO
        if (uiState.estaObservada) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Observación del agente de BRIXO",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = ultimaSolicitud?.mensajeBrixo?.ifBlank { null }
                            ?: "BRIXO solicitó una corrección y tu comprobante necesita ser actualizado.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        lineHeight = 17.sp
                    )
                }
            }

            val urlObs = ultimaSolicitud?.comprobanteUrl
            if (!urlObs.isNullOrBlank()) {
                VisorComprobanteRemoto(
                    url = urlObs,
                    titulo = "Comprobante anterior observado"
                )
            }
        }

        // Banner de error de sincronización de datos con BRIXO
        val errorCarga = uiState.errorCargaDatos
        if (!errorCarga.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorCarga,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                BotonTexto(
                    texto = "Reintentar",
                    onClick = onRecargarDatos,
                    color = EstiloApple.ambar
                )
            }
        }

        // Banner de error al reportar
        val errorEnvio = uiState.errorMensaje
        if (!errorEnvio.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.rojo.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = "Error",
                    tint = EstiloApple.rojo,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = errorEnvio,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                BotonTexto(
                    texto = "Entendido",
                    onClick = onLimpiarError,
                    color = EstiloApple.rojo
                )
            }
        }

        // Resumen Plan y Monto a reportar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconoAjusteApple(
                    icono = Icons.Default.Payments,
                    color = EstiloApple.acento
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Plan contratado",
                        style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                    )
                    Text(
                        text = planInfo.planNombre.ifBlank { "Plan Estándar" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "Monto a reportar",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 10.sp)
                )
                Text(
                    // La moneda la resuelve MonedaHelper desde la sesión (símbolo y código
                    // reales del negocio). Nunca se escribe el símbolo a mano acá.
                    text = MonedaHelper.formatear(uiState.precioCalculado),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 19.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.verde
                )
            }
        }

        // Cuentas oficiales de BRIXO
        Text(
            text = "¿A dónde pagaste? · Cuentas oficiales BRIXO",
            style = EstiloApple.tituloGrupo
        )

        ReportarPagoCuentasBrixo(
            canalesPago = uiState.canalesPago,
            onUsarBanco = onBancoSeleccionado
        )

        // Inputs del reporte
        Text(
            text = "Completa tu constancia",
            style = EstiloApple.tituloGrupo
        )

        // Selector de banco
        if (uiState.hayBancosPublicados) {
            CampoSelectorBanco(
                bancoSeleccionado = uiState.bancoSeleccionado,
                bancosDisponibles = uiState.bancosDisponibles,
                onBancoSeleccionado = onBancoSeleccionado
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.rojo.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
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
                    text = "BRIXO no ha creado cuentas para elegir. Contacta a BRIXO.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary
                )
            }
        }

        // Número de Operación
        CampoEtiquetaApple(
            valor = uiState.numeroOperacion,
            onValorCambio = onNumeroOperacionCambiado,
            etiqueta = "Nº de operación *",
            placeholder = "Ej: 0012345678",
            modifier = Modifier.fillMaxWidth()
        )

        // Nota Aclaratoria
        CampoEtiquetaApple(
            valor = uiState.notaAclaratoria,
            onValorCambio = onNotaAclaratoriaCambiada,
            etiqueta = if (uiState.estaObservada) {
                "Aclaración o descargo para BRIXO *"
            } else {
                "Nota o aclaración para BRIXO (opcional)"
            },
            placeholder = if (uiState.estaObservada) {
                "Explica la corrección (ej: corregí el Nº de operación del BCP)..."
            } else {
                "Detalles adicionales sobre tu pago..."
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Campo selector desplegable para elegir el banco o canal de pago utilizado,
 * con el aspecto de iOS: caja gris con la flecha del desplegable y menú con el
 * visto bueno a la derecha.
 *
 * @param bancoSeleccionado Nombre del banco o canal actualmente seleccionado.
 * @param bancosDisponibles Lista de nombres de bancos/canales activos.
 * @param onBancoSeleccionado Callback que recibe el nombre del banco elegido por la persona.
 */
@Composable
private fun CampoSelectorBanco(
    bancoSeleccionado: String,
    bancosDisponibles: List<String>,
    onBancoSeleccionado: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(EstiloApple.fondoCampo)
                .clickable { expandido = true }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.AccountBalance,
                contentDescription = null,
                tint = EstiloApple.grisIcono,
                modifier = Modifier.size(18.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = if (bancoSeleccionado.isNotBlank()) {
                    bancoSeleccionado
                } else {
                    "Selecciona el banco o canal..."
                },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = if (bancoSeleccionado.isNotBlank()) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (bancoSeleccionado.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Icon(
                imageVector = Icons.Default.KeyboardArrowDown,
                contentDescription = null,
                tint = EstiloApple.grisIcono
            )
        }

        MenuOpciones(
            expanded = expandido,
            onDismissRequest = { expandido = false },
            opciones = bancosDisponibles,
            opcionVacia = null,
            seleccionado = bancoSeleccionado,
            onSeleccion = {
                onBancoSeleccionado(it)
                expandido = false
            }
        )
    }
}
