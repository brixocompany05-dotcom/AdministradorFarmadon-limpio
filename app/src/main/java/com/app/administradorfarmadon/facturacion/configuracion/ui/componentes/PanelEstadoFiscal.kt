package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.facturacion.configuracion.logica.TraductorErroresSunat
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Circle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Headphones
import compose.icons.feathericons.Lock
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Send

/**
 * Panel derecho de diagnóstico y estado del emisor fiscal (2026+ Apple HIG + M3E).
 *
 * Superficie limpia sin tarjetas anidadas, 90% neutra con puntos mínimos de estado (`7.dp`)
 * e iconos `FeatherIcons`.
 */
@Composable
fun PanelEstadoFiscal(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel,
    onIrAAuditoria: (() -> Unit)? = null,
    onIrASoporte: (() -> Unit)? = null
) {
    val colorEstado = when {
        state.estaCompleta -> EstiloApple.verde
        state.verificadoOk -> EstiloApple.acento
        state.ultimoError.isNotBlank() -> EstiloApple.rojo
        else -> EstiloApple.ambar
    }

    val badgeTexto = when {
        state.estaCompleta -> "Emisor activo y verificado"
        state.verificadoOk -> "Conexión OSE verificada"
        state.ultimoError.isNotBlank() -> "Error de conexión fiscal"
        else -> "Configuración pendiente"
    }

    val rucOk = state.formRuc.trim().length == 11 && state.formRuc.trim().all { it.isDigit() }
    val identidadOk = state.formRazonSocial.isNotBlank() && state.formDireccionFiscal.isNotBlank()
    val credencialesOk = state.formPersonaId.isNotBlank() && state.formPersonaToken.isNotBlank()
    val verificacionOk = state.verificadoOk

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Estado principal del emisor
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(EstiloApple.fondoSubbloque)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(colorEstado, colorEstado.copy(alpha = 0.82f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        state.estaCompleta || state.verificadoOk -> FeatherIcons.CheckCircle
                        state.ultimoError.isNotBlank() -> FeatherIcons.AlertCircle
                        else -> FeatherIcons.AlertTriangle
                    },
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = badgeTexto,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    )
                )
                Text(
                    text = if (state.estaCompleta) {
                        "Tus cajas ya emiten comprobantes electrónicos oficiales."
                    } else {
                        "Completa y verifica los requisitos abajo."
                    },
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        color = EstiloApple.textoSecundario
                    )
                )
            }
        }

        // Lista de verificación Inset Grouped (0.5.dp divisores, cero borde exterior extra)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "LISTA DE VERIFICACIÓN SUNAT / OSE",
                style = EstiloApple.tituloGrupo.copy(
                    fontSize = 11.sp,
                    letterSpacing = 0.5.sp,
                    color = EstiloApple.textoMuted
                )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EstiloApple.fondoSubbloque)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                FilaRequisitoBento(
                    cumplido = rucOk,
                    texto = "RUC válido de 11 dígitos numéricos"
                )
                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                FilaRequisitoBento(
                    cumplido = identidadOk,
                    texto = "Razón social y dirección tributaria"
                )
                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                FilaRequisitoBento(
                    cumplido = credencialesOk,
                    texto = "Credenciales Persona ID y Token APISUNAT"
                )
                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                FilaRequisitoBento(
                    cumplido = verificacionOk,
                    texto = "Conexión en vivo validada con APISUNAT"
                )
            }
        }

        // Último error con diagnóstico humano (fondo neutro + punto rojo)
        if (state.ultimoError.isNotBlank()) {
            val diagnostico = TraductorErroresSunat.diagnosticar(state.ultimoError)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EstiloApple.fondoSubbloque)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.rojo)
                    )
                    Text(
                        text = diagnostico.titulo,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                }
                Text(
                    text = diagnostico.causa,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = EstiloApple.textoSecundario
                    )
                )
                Text(
                    text = "Solución: ${diagnostico.solucion}",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoTitulo
                    )
                )
                if (diagnostico.sugiereSoporte && onIrASoporte != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoTarjeta)
                            .toqueApple(onClick = onIrASoporte)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Headphones,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Pedir ayuda a Soporte Brixo",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.acento
                            )
                        )
                    }
                }
            }
        }

        // Herramientas de puesta en marcha
        if (state.estaCompleta && state.puedeEditar) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "HERRAMIENTAS DE PUESTA EN MARCHA",
                    style = EstiloApple.tituloGrupo.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp,
                        color = EstiloApple.textoMuted
                    )
                )
                BotonPastilla(
                    texto = if (state.sincronizandoCorrelativos) {
                        "Sincronizando correlativos…"
                    } else {
                        "Sincronizar correlativos APISUNAT"
                    },
                    onClick = { viewModel.sincronizarCorrelativosManual() },
                    icono = FeatherIcons.RefreshCw,
                    destacado = true,
                    cargando = state.sincronizandoCorrelativos,
                    habilitado = !state.guardando && !state.sincronizandoCorrelativos,
                    modifier = Modifier.fillMaxWidth()
                )
                if (state.formModo == EmisorFiscal.MODO_DESARROLLO) {
                    BotonPastilla(
                        texto = if (state.probandoEmisionSandbox) {
                            "Emitiendo boleta Sandbox…"
                        } else {
                            "Emitir boleta de prueba (S/ 1.00)"
                        },
                        onClick = { viewModel.emitirPruebaSandbox() },
                        icono = FeatherIcons.FileText,
                        destacado = false,
                        cargando = state.probandoEmisionSandbox,
                        habilitado = !state.guardando && !state.probandoEmisionSandbox,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        state.resumenCorrelativosSincronizados?.let { resumenSync ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.fondoSubbloque)
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.acento)
                )
                Text(
                    text = resumenSync,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = EstiloApple.textoTitulo
                    )
                )
            }
        }

        state.resultadoPruebaSandbox?.let { msgPrueba ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.fondoSubbloque)
                    .padding(12.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 5.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.verde)
                )
                Text(
                    text = msgPrueba,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = EstiloApple.textoTitulo
                    )
                )
            }
        }

        // Resumen del último cambio en auditoría
        if (state.historial.isNotEmpty()) {
            val ultimo = state.historial.first()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "ÚLTIMO CAMBIO REGISTRADO",
                    style = EstiloApple.tituloGrupo.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.5.sp,
                        color = EstiloApple.textoMuted
                    )
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(EstiloApple.fondoSubbloque)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilaMetadataEstado(
                        etiqueta = "Fecha",
                        valor = ultimo.fechaLegible.ifBlank { "Reciente" },
                        colorPunto = null
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                    FilaMetadataEstado(
                        etiqueta = "Responsable",
                        valor = ultimo.usuarioNombre.ifBlank { "Administrador" },
                        colorPunto = null
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.separador.copy(alpha = 0.45f))
                    FilaMetadataEstado(
                        etiqueta = "Resultado",
                        valor = if (ultimo.verificadoOk) "Validado OK" else "Rechazado",
                        colorPunto = if (ultimo.verificadoOk) EstiloApple.verde else EstiloApple.rojo
                    )
                }

                if (onIrAAuditoria != null) {
                    BotonPastilla(
                        texto = "Abrir auditoría completa (${state.historial.size})",
                        onClick = onIrAAuditoria,
                        icono = FeatherIcons.Clock,
                        destacado = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

/**
 * Barra de acción principal fijada al pie del panel derecho del Emisor Fiscal.
 */
@Composable
fun BarraAccionEstadoFiscal(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = EstiloApple.separador.copy(alpha = 0.45f)
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BotonPastilla(
                texto = if (state.guardando) "Verificando con APISUNAT…" else "Guardar y verificar conexión",
                onClick = { viewModel.guardarYVerificar() },
                icono = FeatherIcons.Send,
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
                        imageVector = FeatherIcons.Lock,
                        contentDescription = null,
                        tint = EstiloApple.textoMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Solo editable por el dueño o administrador general.",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 11.5.sp,
                            color = EstiloApple.textoMuted
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun FilaRequisitoBento(
    cumplido: Boolean,
    texto: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (cumplido) FeatherIcons.CheckCircle else FeatherIcons.Circle,
            contentDescription = null,
            tint = if (cumplido) EstiloApple.verde else EstiloApple.ambar,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = if (cumplido) FontWeight.Medium else FontWeight.SemiBold,
                color = if (cumplido) EstiloApple.textoSecundario else EstiloApple.textoTitulo
            )
        )
    }
}

@Composable
private fun FilaMetadataEstado(
    etiqueta: String,
    valor: String,
    colorPunto: Color?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.sp,
                color = EstiloApple.textoMuted
            )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (colorPunto != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colorPunto)
                )
            }
            Text(
                text = valor,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoTitulo
                )
            )
        }
    }
}
