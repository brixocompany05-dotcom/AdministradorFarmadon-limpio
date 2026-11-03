package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaValorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Panel de estado del emisor fiscal, con el aspecto de iOS.
 *
 * Vive dentro del panel derecho (una tarjeta blanca): arriba el estado con
 * su semáforo, después los requisitos que faltan para poder operar, luego el
 * último cambio registrado y, al pie, la acción de guardar y verificar.
 *
 * @param state Estado único de la configuración fiscal.
 * @param viewModel ViewModel de configuración fiscal.
 * @param onIrAAuditoria Aviso para llevar a la pestaña de auditoría.
 */
@Composable
fun PanelEstadoFiscal(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel,
    onIrAAuditoria: (() -> Unit)? = null
) {
    // Indicador semáforo según estado derivado
    val colorEstado = when {
        state.estaCompleta -> EstiloApple.verde
        state.verificadoOk -> EstiloApple.acento
        state.ultimoError.isNotBlank() -> EstiloApple.rojo
        else -> EstiloApple.ambar
    }

    val badgeTexto = when {
        state.estaCompleta -> "Configuración completa y verificada"
        state.verificadoOk -> "Conexión verificada"
        state.ultimoError.isNotBlank() -> "Error en la conexión fiscal"
        else -> "Configuración pendiente"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── SEMÁFORO DEL EMISOR ──
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colorEstado.copy(alpha = 0.10f),
            shape = RoundedCornerShape(14.dp)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(colorEstado.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            state.estaCompleta -> Icons.Default.CheckCircle
                            state.ultimoError.isNotBlank() -> Icons.Default.ErrorOutline
                            else -> Icons.Default.WarningAmber
                        },
                        contentDescription = null,
                        tint = colorEstado,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = badgeTexto,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                    )
                    Text(
                        text = if (state.estaCompleta) {
                            "Tus cajas ya pueden emitir comprobantes oficiales."
                        } else {
                            "Completa los requisitos de abajo para poder operar."
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        // ── REQUISITOS PENDIENTES ──
        if (!state.estaCompleta) {
            TituloSeccionEstado("Requisitos para operar")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (state.formRuc.trim().length != 11) {
                    FilaRequisitoItem(cumplido = false, texto = "RUC de 11 dígitos válido")
                }
                if (state.formRazonSocial.isBlank()) {
                    FilaRequisitoItem(cumplido = false, texto = "Razón social registrada")
                }
                if (state.formDireccionFiscal.isBlank()) {
                    FilaRequisitoItem(cumplido = false, texto = "Dirección fiscal")
                }
                if (state.formPersonaId.isBlank() || state.formPersonaToken.isBlank()) {
                    FilaRequisitoItem(cumplido = false, texto = "Credenciales Persona ID y Token de APISUNAT")
                }
                if (!state.verificadoOk) {
                    FilaRequisitoItem(cumplido = false, texto = "Conexión exitosa con APISUNAT")
                }
            }
        }

        // ── ÚLTIMO ERROR DEL PROVEEDOR ──
        if (state.ultimoError.isNotBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = EstiloApple.rojo.copy(alpha = 0.08f),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Detalle de la respuesta del proveedor",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.rojo
                        )
                    )
                    Text(
                        text = state.ultimoError,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }

        // ── ÚLTIMA AUDITORÍA REGISTRADA ──
        if (state.historial.isNotEmpty()) {
            val ultimo = state.historial.first()
            LineaFina(modifier = Modifier.padding(vertical = 2.dp))
            TituloSeccionEstado("Último cambio registrado")
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FilaValorApple(
                    etiqueta = "Fecha",
                    valor = ultimo.fechaLegible.ifBlank { "Reciente" }
                )
                FilaValorApple(
                    etiqueta = "Responsable",
                    valor = ultimo.usuarioNombre.ifBlank { "Administrador" }
                )
                FilaValorApple(
                    etiqueta = "Resultado",
                    valor = if (ultimo.verificadoOk) "Conexión validada" else "Rechazado por APISUNAT",
                    colorValor = if (ultimo.verificadoOk) EstiloApple.verde else EstiloApple.rojo
                )
            }

            if (onIrAAuditoria != null) {
                BotonPastilla(
                    texto = "Ver auditoría (${state.historial.size})",
                    onClick = onIrAAuditoria,
                    icono = Icons.Default.History,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

/**
 * Rótulo de bloque dentro del panel (gris, en mayúsculas).
 *
 * @param texto Nombre del bloque.
 */
@Composable
private fun TituloSeccionEstado(texto: String) {
    Text(
        text = texto.uppercase(),
        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
    )
}

/**
 * Barra de acción del emisor fiscal: la acción principal siempre a la vista,
 * fija al pie del panel (como la barra de acción de iOS).
 *
 * @param state Estado único de la configuración fiscal.
 * @param viewModel ViewModel de configuración fiscal.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun BarraAccionEstadoFiscal(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LineaFina()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BotonPastilla(
                texto = if (state.guardando) "Verificando con APISUNAT…" else "Guardar y verificar conexión",
                onClick = { viewModel.guardarYVerificar() },
                icono = Icons.Default.CloudSync,
                principal = true,
                habilitado = state.puedeEditar && !state.guardando,
                cargando = state.guardando,
                modifier = Modifier.fillMaxWidth()
            )

            if (!state.puedeEditar) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Botón inhabilitado: se requieren privilegios de administrador en la sede principal.",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        color = FDColors.TextTertiary
                    )
                }
            }
        }
    }
}

/**
 * Requisito pendiente del emisor fiscal, con el visto bueno o la cruz.
 *
 * @param cumplido true si el requisito ya está cubierto.
 * @param texto Lo que falta o lo que ya está.
 */
@Composable
private fun FilaRequisitoItem(cumplido: Boolean, texto: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(vertical = 6.dp)
    ) {
        Icon(
            imageVector = if (cumplido) Icons.Default.Check else Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = if (cumplido) EstiloApple.verde else EstiloApple.rojo,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = texto,
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
            color = if (cumplido) FDColors.TextSecondary else FDColors.TextPrimary
        )
    }
}
