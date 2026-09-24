package com.app.administradorfarmadon.ventas.nuevaventa.cliente.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet

@Composable
fun DialogoCliente(
    clienteActual: ClienteDeVenta,
    directorioClientes: List<ClienteFarmacia>,
    onDismiss: () -> Unit,
    onGuardar: (ClienteDeVenta, Boolean) -> Unit
) {
    // Tipos del país de la farmacia (R16): Perú DNI/RUC, resto su catálogo. Sin país = legado.
    val paisDlg = try { SessionManager.paisIso.trim().uppercase() } catch (_: Exception) { "" }
    val tiposPais = CatalogoPaises.tiposDocumento(paisDlg).ifEmpty { listOf("DNI", "RUC") }
    val opcionesDoc = tiposPais + "NINGUNO"
    val infoPais = CatalogoPaises.porIso(paisDlg)
    var tipoDoc by remember {
        mutableStateOf(
            if (clienteActual.tipoDocumento.isNotBlank() && clienteActual.tipoDocumento != "NINGUNO") clienteActual.tipoDocumento
            else tiposPais.firstOrNull() ?: "DNI"
        )
    }
    var numDoc by remember { mutableStateOf(clienteActual.numeroDocumento) }
    var nombre by remember { mutableStateOf(if (clienteActual.nombre != "Consumidor Final") clienteActual.nombre else "") }
    var guardarEnDirectorio by remember { mutableStateOf(true) }
    // Tope y caracteres del país (Perú conserva 8/11 exactos).
    val maxLenDoc = infoPais?.docMax ?: if (tipoDoc == "DNI") 8 else 11
    val aceptaK = infoPais?.let { !it.docSoloNumeros } ?: false
    val ayudaDoc = infoPais?.let {
        if (it.docMin == it.docMax) "${it.docMax} caracteres" else "de ${it.docMin} a ${it.docMax} caracteres"
    } ?: if (tipoDoc == "DNI") "8 dígitos" else "11 dígitos"

    val sugerencias = remember(numDoc, nombre, tipoDoc, directorioClientes) {
        if (tipoDoc == "NINGUNO" || (numDoc.isBlank() && nombre.isBlank())) emptyList()
        else {
            val qNum = numDoc.trim()
            val qNom = nombre.trim().uppercase()
            directorioClientes.filter { c ->
                (qNum.length >= 2 && c.numeroDocumento.contains(qNum)) ||
                    (qNom.length >= 2 && c.nombre.uppercase().contains(qNom))
            }.take(3)
        }
    }

    val guardarHabilitado = if (tipoDoc == "NINGUNO") true else numDoc.trim().isNotBlank() && nombre.trim().isNotBlank()

    POSSideSheet(
        visible = true,
        onClose = onDismiss,
        titulo = "Registro Manual de Cliente",
        subtitulo = "Ingresa los datos manualmente si la consulta automática no está disponible.",
        ancho = 560.dp,
        acciones = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f).height(42.dp), shape = FDShapes.Small) {
                Text("Cancelar", color = FDColors.TextSecondary)
            }
            Button(
                onClick = {
                    val c = if (tipoDoc == "NINGUNO") ClienteDeVenta()
                    else ClienteDeVenta(tipoDocumento = tipoDoc, numeroDocumento = numDoc.trim(), nombre = nombre.trim())
                    onGuardar(c, guardarEnDirectorio)
                },
                enabled = guardarHabilitado,
                modifier = Modifier.weight(1.3f).height(42.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
            ) {
                Text("APLICAR", style = FDType.Label.copy(fontWeight = FontWeight.Black))
            }
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    opcionesDoc.forEach { t ->
                        val sel = tipoDoc == t
                        Surface(
                            onClick = {
                                tipoDoc = t
                                if (t == "NINGUNO") {
                                    numDoc = ""
                                    nombre = "Consumidor Final"
                                }
                            },
                            color = if (sel) FDColors.Primary else FDColors.InputBackground,
                            shape = FDShapes.Small,
                            modifier = Modifier.weight(1f).height(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(t, style = FDType.Label.copy(fontSize = 11.sp, fontWeight = if (sel) FontWeight.Black else FontWeight.Bold), color = if (sel) FDColors.PrimaryText else FDColors.TextSecondary)
                            }
                        }
                    }
                }

                if (tipoDoc != "NINGUNO") {
                    FDTextField(
                        value = numDoc,
                        onValueChange = { nuevo ->
                            val filtrado = if (aceptaK) {
                                nuevo.uppercase().filter { it.isDigit() || it == 'K' }
                            } else {
                                nuevo.filter { it.isDigit() }
                            }
                            numDoc = filtrado.take(maxLenDoc)
                        },
                        label = "N° DE $tipoDoc",
                        placeholder = ayudaDoc,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth()
                    )

                    FDTextField(
                        value = nombre,
                        onValueChange = { nombre = it },
                        label = if (tipoDoc == "RUC") "RAZÓN SOCIAL" else "NOMBRES Y APELLIDOS",
                        placeholder = if (tipoDoc == "RUC") "Nombre de la empresa" else "Nombre completo",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (sugerencias.isNotEmpty()) {
                        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Coincidencias en Directorio:", style = FDType.Label.copy(fontSize = 10.sp, color = FDColors.TextTertiary))
                            sugerencias.forEach { s ->
                                Surface(
                                    color = FDColors.InputBackground,
                                    shape = FDShapes.Small,
                                    modifier = Modifier.fillMaxWidth().clickable {
                                        numDoc = s.numeroDocumento
                                        nombre = s.nombre
                                    }
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Default.Person, null, modifier = Modifier.size(14.dp), tint = FDColors.Primary)
                                        Text("${s.numeroDocumento} - ${s.nombre}", style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
