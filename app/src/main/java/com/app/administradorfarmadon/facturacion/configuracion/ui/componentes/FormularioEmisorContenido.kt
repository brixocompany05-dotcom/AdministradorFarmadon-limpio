package com.app.administradorfarmadon.facturacion.configuracion.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaDosCamposApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFichaApple

/**
 * Formulario del emisor fiscal, con el aspecto de iOS.
 *
 * Vive **dentro del panel izquierdo** (una tarjeta blanca): cada bloque es un
 * rótulo gris y sus campos "inset" debajo, con una línea de pelo entre
 * bloques. Los campos cortos van en pareja (RUC y razón social; Persona ID y
 * token) para que la ficha no se vea estirada y se lea de un vistazo.
 *
 * @param state Estado único de la configuración fiscal.
 * @param viewModel ViewModel de configuración fiscal.
 */
@Composable
fun FormularioEmisorContenido(
    state: FacturacionConfigUiState,
    viewModel: FacturacionConfigViewModel
) {
    var mostrarToken by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // ── 1. IDENTIDAD FISCAL ──
        TituloSeccionEmisor("Identidad fiscal")

        FilaDosCamposApple(
            primero = { modificador ->
                FDCampoEntradaSerio(
                    valor = state.formRuc,
                    onValorCambio = { viewModel.onFieldChanged("ruc", it) },
                    etiqueta = "RUC (11 dígitos)",
                    placeholder = "20XXXXXXXXX",
                    iconoInicio = Icons.Default.Badge,
                    esError = state.formErrores.containsKey("ruc"),
                    textoError = state.formErrores["ruc"],
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    habilitado = state.puedeEditar,
                    modifier = modificador
                )
            },
            segundo = { modificador ->
                FDCampoEntradaSerio(
                    valor = state.formRazonSocial,
                    onValorCambio = { viewModel.onFieldChanged("razonSocial", it) },
                    etiqueta = "Razón social fiscal",
                    placeholder = "Razón social ante SUNAT",
                    iconoInicio = Icons.Default.Business,
                    esError = state.formErrores.containsKey("razonSocial"),
                    textoError = state.formErrores["razonSocial"],
                    habilitado = state.puedeEditar,
                    modifier = modificador
                )
            }
        )

        SeparadorFichaApple()

        FDCampoEntradaSerio(
            valor = state.formDireccionFiscal,
            onValorCambio = { viewModel.onFieldChanged("direccionFiscal", it) },
            etiqueta = "Dirección fiscal principal",
            placeholder = "Dirección del domicilio tributario",
            iconoInicio = Icons.Default.LocationOn,
            esError = state.formErrores.containsKey("direccionFiscal"),
            textoError = state.formErrores["direccionFiscal"],
            habilitado = state.puedeEditar,
            modifier = Modifier.fillMaxWidth()
        )

        SeparadorFichaApple()

        // ── 2. CREDENCIALES DE CONEXIÓN ──
        TituloSeccionEmisor("Credenciales APISUNAT")

        FilaDosCamposApple(
            primero = { modificador ->
                FDCampoEntradaSerio(
                    valor = state.formPersonaId,
                    onValorCambio = { viewModel.onFieldChanged("personaId", it) },
                    etiqueta = "Persona ID",
                    placeholder = "ID de APISUNAT",
                    iconoInicio = Icons.Default.VpnKey,
                    esError = state.formErrores.containsKey("personaId"),
                    textoError = state.formErrores["personaId"],
                    habilitado = state.puedeEditar,
                    modifier = modificador
                )
            },
            segundo = { modificador ->
                FDCampoEntradaSerio(
                    valor = state.formPersonaToken,
                    onValorCambio = { viewModel.onFieldChanged("personaToken", it) },
                    etiqueta = "Persona Token",
                    placeholder = "Token secreto",
                    iconoInicio = Icons.Default.Password,
                    iconoFin = {
                        IconButton(onClick = { mostrarToken = !mostrarToken }) {
                            Icon(
                                imageVector = if (mostrarToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (mostrarToken) "Ocultar token" else "Ver token",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    visualTransformation = if (mostrarToken) VisualTransformation.None else PasswordVisualTransformation(),
                    esError = state.formErrores.containsKey("personaToken"),
                    textoError = state.formErrores["personaToken"],
                    habilitado = state.puedeEditar,
                    modifier = modificador
                )
            }
        )

        SeparadorFichaApple()

        // ── 3. MODO DE OPERACIÓN ──
        TituloSeccionEmisor("Modo de operación")

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SelectorModoBoton(
                titulo = "Desarrollo",
                subtitulo = "Pruebas, sin validez fiscal",
                seleccionado = state.formModo == EmisorFiscal.MODO_DESARROLLO,
                enabled = state.puedeEditar,
                onClick = { viewModel.onModoChanged(EmisorFiscal.MODO_DESARROLLO) },
                modifier = Modifier.weight(1f)
            )

            SelectorModoBoton(
                titulo = "Producción",
                subtitulo = "Oficial, declarado a SUNAT",
                seleccionado = state.formModo == EmisorFiscal.MODO_PRODUCCION,
                enabled = state.puedeEditar,
                onClick = { viewModel.onModoChanged(EmisorFiscal.MODO_PRODUCCION) },
                modifier = Modifier.weight(1f)
            )
        }

        SeparadorFichaApple()

        // ── 4. SERIES FISCALES POR SEDE ──
        TituloSeccionEmisor("Series por sede")

        if (state.sedes.isEmpty()) {
            Text(
                text = "No hay sedes registradas.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                color = FDColors.TextTertiary,
                modifier = Modifier.padding(vertical = 6.dp)
            )
        } else {
            Column {
                state.sedes.forEachIndexed { indice, sede ->
                    if (indice > 0) LineaFina(modifier = Modifier.padding(vertical = 8.dp))
                    Column(
                        modifier = Modifier.padding(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = sede.nombre.ifBlank { "Sede" },
                                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary
                            )
                            if (sede.esPrincipal) {
                                InsigniaCapsula(
                                    texto = "Principal",
                                    color = EstiloApple.acento
                                )
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChipSerie("Boleta", sede.serieBoleta.ifBlank { "B001" })
                            ChipSerie("Factura", sede.serieFactura.ifBlank { "F001" })
                            ChipSerie("NC boleta", sede.serieNotaCreditoBoleta.ifBlank { "BC01" })
                            ChipSerie("NC factura", sede.serieNotaCreditoFactura.ifBlank { "FC01" })
                        }
                    }
                }
            }
        }
    }
}

/**
 * Rótulo de bloque dentro del panel (gris, en mayúsculas): separa los
 * grupos del formulario sin encadenar cajas.
 *
 * @param texto Nombre del bloque.
 */
@Composable
private fun TituloSeccionEmisor(texto: String) {
    Text(
        text = texto.uppercase(),
        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
        modifier = Modifier.padding(top = 6.dp, bottom = 10.dp)
    )
}

/**
 * Ficha de una serie fiscal: la etiqueta pequeña y el código destacado.
 *
 * @param etiqueta Qué tipo de serie es.
 * @param valor Código de la serie.
 */
@Composable
private fun ChipSerie(etiqueta: String, valor: String) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(EstiloApple.fondoPista)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = etiqueta,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = EstiloApple.acento
        )
    }
}
