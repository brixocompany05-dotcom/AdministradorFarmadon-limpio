package com.app.administradorfarmadon.soporte.ui.componentes

import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AreaTextoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaOpcionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.soporte.modelo.SoporteCategorias

/**
 * Tema para iniciar un nuevo chat con soporte: cada opción explica qué incluye
 * en palabras cotidianas bajo un selector uniforme Apple HIG.
 */
private data class TemaSoporte(
    val clave: String,
    val titulo: String,
    val descripcion: String,
    val icono: ImageVector
)

/**
 * Diálogo de iOS para iniciar un chat nuevo con soporte: se elige el tema en
 * una lista uniforme y se cuenta qué ocurre para abrir el chat al instante.
 *
 * El texto nunca se borra si algo falla: si el envío no llega, el diálogo
 * sigue abierto con lo escrito para reintentar (R10).
 *
 * @param cargando true mientras se crea el chat.
 * @param error Mensaje de error honesto del último intento (si lo hubo).
 * @param onDismiss Aviso al cerrar el diálogo sin enviar nada.
 * @param onConfirmar Aviso con el tema elegido y lo que contó la persona.
 */
@Composable
fun DialogoNuevaSolicitudApple(
    cargando: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirmar: (categoria: String, descripcion: String) -> Unit
) {
    val temas = remember {
        listOf(
            TemaSoporte(
                clave = SoporteCategorias.FACTURACION,
                titulo = "Facturación y SUNAT",
                descripcion = "Boletas, facturas, RUC o envío electrónico",
                icono = Icons.Default.ReceiptLong
            ),
            TemaSoporte(
                clave = SoporteCategorias.CAJA,
                titulo = "Caja y turnos",
                descripcion = "Cuadre, diferencias o medios de pago",
                icono = Icons.Default.PointOfSale
            ),
            TemaSoporte(
                clave = SoporteCategorias.INVENTARIO,
                titulo = "Inventario y lotes",
                descripcion = "Productos, stock, precios o vencimientos",
                icono = Icons.Default.Inventory2
            ),
            TemaSoporte(
                clave = SoporteCategorias.POS,
                titulo = "Urgencia en mostrador",
                descripcion = "Punto de venta detenido o escáner",
                icono = Icons.Default.Speed
            ),
            TemaSoporte(
                clave = SoporteCategorias.VENTAS,
                titulo = "Ventas y devoluciones",
                descripcion = "Comprobantes emitidos o notas de crédito",
                icono = Icons.Default.ShoppingCart
            ),
            TemaSoporte(
                clave = SoporteCategorias.ERROR_TECNICO,
                titulo = "Reportar un fallo",
                descripcion = "Pantalla trabada o error al guardar",
                icono = Icons.Default.BugReport
            ),
            TemaSoporte(
                clave = SoporteCategorias.OTRO,
                titulo = "Otro tema",
                descripcion = "Usuarios, sucursales u otra consulta",
                icono = Icons.Default.HelpOutline
            )
        )
    }

    var tema by remember { mutableStateOf<String?>(null) }
    var descripcion by remember { mutableStateOf("") }
    var errorLocal by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp)
            ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Nuevo chat con soporte",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Elige el tema y cuéntanos qué pasó. Tu chat se abrirá aquí mismo al enviar.",
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )

                // Lista uniforme de temas con descripción clara (sin tarjetas multicolores redundantes).
                Column {
                    temas.forEachIndexed { indice, item ->
                        if (indice > 0) {
                            LineaFina(modifier = Modifier.padding(start = 48.dp))
                        }
                        FilaOpcionApple(
                            icono = item.icono,
                            titulo = item.titulo,
                            descripcion = item.descripcion,
                            seleccionado = tema == item.clave,
                            onClick = { tema = item.clave }
                        )
                    }
                }

                Text(
                    text = "Cuéntanos qué ocurre",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                AreaTextoApple(
                    valor = descripcion,
                    onValorChange = { descripcion = it },
                    placeholder = "Escribe aquí qué problema estás teniendo…",
                    error = errorLocal != null || (error != null && descripcion.isNotBlank()),
                    minAlto = 82.dp
                )
                Text(
                    text = "El equipo y la sucursal se adjuntan en automático; solo escribe tu duda.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextTertiary
                )

                // El error se ve aquí, donde la persona está escribiendo.
                val mensajeError = errorLocal ?: error
                if (mensajeError != null) {
                    Text(
                        text = mensajeError,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.Error
                    )
                }

                BotonPastilla(
                    texto = if (cargando) "Abriendo chat…" else "Iniciar chat",
                    onClick = {
                        when {
                            tema == null -> errorLocal = "Elige primero sobre qué tema necesitas ayuda."
                            descripcion.trim().length < 8 ->
                                errorLocal = "Cuéntanos con al menos 8 caracteres qué está pasando."

                            else -> {
                                errorLocal = null
                                onConfirmar(tema!!, descripcion.trim())
                            }
                        }
                    },
                    principal = true,
                    habilitado = !cargando,
                    cargando = cargando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    BotonTexto(texto = "Ahora no", onClick = onDismiss)
                }
            }
        }
        }
    }
}

/**
 * Diálogo de iOS para reportar un problema de la app.
 *
 * La persona elige qué le pasó en palabras simples; el contexto técnico lo
 * manda el sistema junto con el reporte.
 *
 * @param cargando true mientras se envía el reporte.
 * @param error Mensaje de error honesto del último intento (si lo hubo).
 * @param onDismiss Aviso al cerrar el diálogo sin enviar nada.
 * @param onEnviar Aviso con el tipo de problema y lo que contó la persona.
 */
@Composable
fun DialogoReportarProblemaApple(
    cargando: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onEnviar: (tipo: String, descripcion: String) -> Unit
) {
    val opciones = remember {
        listOf(
            "Algo no funciona" to Icons.Default.DoNotDisturbOn,
            "Apareció un error" to Icons.Default.ErrorOutline,
            "El sistema está lento" to Icons.Default.Speed,
            "Los datos parecen incorrectos" to Icons.Default.FactCheck,
            "No puedo hacer una operación" to Icons.Default.DoNotDisturbOn
        )
    }

    var tipo by remember { mutableStateOf(opciones.first().first) }
    var descripcion by remember { mutableStateOf("") }
    var errorLocal by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!cargando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
            ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Reportar un problema",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Cuéntalo en simple. Soporte recibe el contexto técnico automáticamente.",
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )

                Column {
                    opciones.forEachIndexed { indice, (texto, icono) ->
                        if (indice > 0) {
                            LineaFina(modifier = Modifier.padding(start = 48.dp))
                        }
                        FilaOpcionApple(
                            icono = icono,
                            titulo = texto,
                            descripcion = null,
                            seleccionado = tipo == texto,
                            onClick = { tipo = texto }
                        )
                    }
                }

                Text(
                    text = "Describe lo ocurrido",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    )
                )
                AreaTextoApple(
                    valor = descripcion,
                    onValorChange = { descripcion = it },
                    placeholder = "Ej: Al cerrar caja dice que sigue abierta…",
                    error = errorLocal != null || (error != null && descripcion.isNotBlank()),
                    minAlto = 110.dp
                )

                val mensajeError = errorLocal ?: error
                if (mensajeError != null) {
                    Text(
                        text = mensajeError,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.Error
                    )
                }

                BotonPastilla(
                    texto = if (cargando) "Enviando…" else "Enviar reporte",
                    onClick = {
                        if (descripcion.trim().length < 8) {
                            errorLocal = "Describe lo ocurrido con al menos 8 caracteres."
                        } else {
                            errorLocal = null
                            onEnviar(tipo, descripcion.trim())
                        }
                    },
                    principal = true,
                    habilitado = !cargando,
                    cargando = cargando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                )
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    BotonTexto(texto = "Cancelar", onClick = onDismiss)
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        }
        }
    }
}
