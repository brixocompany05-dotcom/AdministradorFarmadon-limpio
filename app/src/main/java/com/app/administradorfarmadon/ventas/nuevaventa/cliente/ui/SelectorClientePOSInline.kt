package com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.ResultadoDocUi
import kotlinx.coroutines.delay

@Composable
fun SelectorClientePOSInline(
    cliente: ClienteDeVenta,
    consultando: Boolean,
    resultadoDoc: ResultadoDocUi?,
    esClienteRegistrado: Boolean = true,
    onConsultarDoc: (String) -> Unit,
    onAplicarResultado: (ResultadoDocUi.Encontrado) -> Unit,
    onLimpiarResultado: () -> Unit,
    onLimpiarCliente: () -> Unit,
    onAbrirManual: () -> Unit
) {
    var inputDoc by remember { mutableStateOf(cliente.numeroDocumento) }
    // Documentos nacionales publicados (o legado explícito): etiquetas y regla factura/boleta.
    val paisCli = try {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
    } catch (_: Exception) { "" }
    val etiquetaDocs = com.app.administradorfarmadon.compartido.logica.ConfigNacional.codigosDocs(paisCli)
        .takeIf { it.isNotEmpty() }?.joinToString(" / ") ?: "Documento"
    val esFacturaCli = com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(
        cliente.tipoDocumento, cliente.numeroDocumento, paisCli
    ) == "FACTURA"

    // Boleta simple por defecto: contraído hasta que se necesite documento.
    // Se abre solo al tocar "DNI / RUC", al escribir, al consultar o al asignar.
    var expandido by remember { mutableStateOf(false) }
    // Al quitar el documento se vuelve a la boleta simple contraída.
    LaunchedEffect(cliente.numeroDocumento) {
        if (cliente.numeroDocumento.isBlank()) expandido = false
    }
    val contraido = !expandido && cliente.numeroDocumento.isBlank() && !consultando && resultadoDoc == null
    if (contraido) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Boleta simple · sin documento",
                style = FDType.Body.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { expandido = true }) {
                Text(
                    etiquetaDocs,
                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary)
                )
            }
        }
        return
    }

    // Sincronizar input si el cliente asignado cambia externamente
    LaunchedEffect(cliente.numeroDocumento) {
        if (inputDoc != cliente.numeroDocumento) {
            inputDoc = cliente.numeroDocumento
        }
    }

    // Debounce estricto de 800ms tras dejar de escribir
    LaunchedEffect(inputDoc) {
        val numLimpio = inputDoc.filter { it.isDigit() }.trim()
        if (numLimpio == cliente.numeroDocumento && numLimpio.isNotBlank()) {
            return@LaunchedEffect
        }
        if (numLimpio.length == 8 || numLimpio.length == 11) {
            delay(800L) // 800ms de inactividad
            onConsultarDoc(numLimpio)
        } else if (numLimpio.isBlank()) {
            onLimpiarResultado()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CLIENTE Y FACTURACIÓN",
                style = FDType.Label.copy(
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = FDColors.TextTertiary
            )
            if (cliente.numeroDocumento.isNotBlank()) {
                Surface(
                    color = if (esFacturaCli) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SuccessSubtle,
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        if (esFacturaCli) "FACTURA ELECTRÓNICA" else "BOLETA ELECTRÓNICA",
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (esFacturaCli) FDColors.Primary else FDColors.Success
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (cliente.numeroDocumento.isNotBlank()) {
            // Cliente ya asignado y confirmado a la venta
            Surface(
                color = FDColors.InputBackground,
                shape = FDShapes.Small,
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(FDColors.Surface, RoundedCornerShape(6.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (esFacturaCli) Icons.Default.Business else Icons.Default.Person,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                cliente.nombre,
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.5.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                color = if (esClienteRegistrado) FDColors.SuccessSubtle else FDColors.Primary.copy(alpha = 0.1f),
                                shape = CircleShape
                            ) {
                                Text(
                                    if (esClienteRegistrado) "Cliente registrado" else "Nuevo · se guarda al cobrar",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (esClienteRegistrado) FDColors.Success else FDColors.Primary
                                    ),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "${cliente.tipoDocumento}: ${cliente.numeroDocumento}",
                            style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextSecondary
                        )
                        if (cliente.direccion.isNotBlank()) {
                            Text(
                                "Dirección: ${cliente.direccion}",
                                style = FDType.Caption.copy(fontSize = 10.5.sp),
                                color = FDColors.TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            inputDoc = ""
                            onLimpiarResultado()
                            onLimpiarCliente()
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .background(FDColors.InputBackground, RoundedCornerShape(6.dp))
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Cambiar cliente",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        } else {
            // Input autónomo (no se bloquea ni se mezcla con el resultado)
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.6f),
                shape = FDShapes.Small,
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.PersonSearch,
                        contentDescription = null,
                        tint = FDColors.TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    BasicTextField(
                        value = inputDoc,
                        onValueChange = { nuevo ->
                            val soloDigitos = nuevo.filter { it.isDigit() }.take(15)
                            inputDoc = soloDigitos
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = FDType.Body.copy(
                            color = FDColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.weight(1f),
                        decorationBox = { innerTextField ->
                            if (inputDoc.isBlank()) {
                                Text(
                                    com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisCli),
                                    style = FDType.Caption.copy(
                                        color = FDColors.TextTertiary,
                                        fontSize = 12.sp
                                    )
                                )
                            }
                            innerTextField()
                        }
                    )

                    if (inputDoc.isNotBlank()) {
                        IconButton(
                            onClick = {
                                inputDoc = ""
                                onLimpiarResultado()
                                onLimpiarCliente()
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.Clear,
                                contentDescription = "Limpiar campo",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onAbrirManual,
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                Icons.Default.EditNote,
                                contentDescription = "Llenar manual",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Resultado separado que nace debajo del input (Buscando, Éxito, Error)
            AnimatedVisibility(
                visible = consultando || resultadoDoc != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                when {
                    consultando -> {
                        Surface(
                            color = FDColors.Primary.copy(alpha = 0.06f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = FDColors.Primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "Consultando padrón oficial (RENIEC / SUNAT)...",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.5.sp,
                                        color = FDColors.Primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                    resultadoDoc is ResultadoDocUi.Encontrado -> {
                        Surface(
                            color = FDColors.Success.copy(alpha = 0.08f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(FDColors.Success.copy(alpha = 0.15f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (com.app.administradorfarmadon.compartido.logica.ConfigNacional.tipoComprobanteVenta(resultadoDoc.tipo, resultadoDoc.numero, paisCli) == "FACTURA") Icons.Default.Business else Icons.Default.Person,
                                            contentDescription = null,
                                            tint = FDColors.Success,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = resultadoDoc.nombreCompleto,
                                            style = FDType.Body.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.5.sp
                                            ),
                                            color = FDColors.TextPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                color = FDColors.Success.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    text = "${resultadoDoc.tipo} ${resultadoDoc.numero}",
                                                    style = FDType.Caption.copy(
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = FDColors.Success
                                                    ),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = if (resultadoDoc.esDeDirectorio) "Directorio Local" else "Verificado",
                                                style = FDType.Caption.copy(
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                        if (resultadoDoc.direccion.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = resultadoDoc.direccion,
                                                style = FDType.Caption.copy(fontSize = 10.sp),
                                                color = FDColors.TextTertiary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onAplicarResultado(resultadoDoc) },
                                    shape = FDShapes.Small,
                                    colors = ButtonDefaults.buttonColors(containerColor = FDColors.Success),
                                    contentPadding = PaddingValues(vertical = 6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "Aplicar Cliente a la Venta",
                                        style = FDType.Caption.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.5.sp,
                                            color = Color.White
                                        )
                                    )
                                }
                            }
                        }
                    }
                    resultadoDoc is ResultadoDocUi.Error -> {
                        Surface(
                            color = FDColors.Error.copy(alpha = 0.08f),
                            shape = FDShapes.Small,
                            border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.ErrorOutline,
                                    contentDescription = null,
                                    tint = FDColors.Error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "No se pudo identificar:",
                                        style = FDType.Caption.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = FDColors.Error
                                        )
                                    )
                                    Text(
                                        text = resultadoDoc.mensaje,
                                        style = FDType.Caption.copy(
                                            fontSize = 10.5.sp,
                                            color = FDColors.TextSecondary
                                        ),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                OutlinedButton(
                                    onClick = onAbrirManual,
                                    shape = FDShapes.Small,
                                    border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(
                                        "Llenar Manual",
                                        style = FDType.Caption.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = FDColors.Error
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
