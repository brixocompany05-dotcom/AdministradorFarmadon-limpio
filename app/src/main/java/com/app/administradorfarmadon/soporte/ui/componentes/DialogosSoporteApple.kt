package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AreaTextoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaOpcionApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Tema de una solicitud nueva, con su icono.
 *
 * Los temas son los que la central realmente atiende; el texto lo pone la
 * persona, no el sistema (cero tecnicismos que rellenar).
 */
private data class TemaSoporte(
    val clave: String,
    val titulo: String,
    val icono: ImageVector
)

/**
 * Diálogo de iOS para abrir una solicitud nueva: se elige el tema y se cuenta
 * el problema con palabras propias.
 *
 * El texto nunca se borra si algo falla: si el envío no llega, el diálogo
 * sigue abierto con lo escrito para reintentar (R10).
 *
 * @param cargando true mientras se envía la solicitud.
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
            TemaSoporte("FACTURACION_ELECTRONICA", "Facturación electrónica", Icons.Default.ReceiptLong),
            TemaSoporte("CAJA", "Caja", Icons.Default.PointOfSale),
            TemaSoporte("INVENTARIO", "Inventario", Icons.Default.Inventory2),
            TemaSoporte("VENTAS", "Ventas", Icons.Default.ShoppingCart),
            TemaSoporte("USUARIOS", "Usuarios", Icons.Default.People),
            TemaSoporte("CONFIGURACION", "Configuración", Icons.Default.Settings),
            TemaSoporte("ERROR_TECNICO", "Reportar un error", Icons.Default.BugReport),
            TemaSoporte("OTRO", "Otro problema", Icons.Default.HelpOutline)
        )
    }

    var tema by remember { mutableStateOf<String?>(null) }
    var descripcion by remember { mutableStateOf("") }
    var errorLocal by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = { if (!cargando) onDismiss() }) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "¿En qué podemos ayudarte?",
                    style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Elige un tema y cuéntanos. Un agente te atenderá aquí mismo.",
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary)
                )

                // Lista de temas: filas separadas por líneas de pelo (iOS).
                Column {
                    temas.forEachIndexed { indice, item ->
                        if (indice > 0) {
                            LineaFina(modifier = Modifier.padding(start = 48.dp))
                        }
                        FilaOpcionApple(
                            icono = item.icono,
                            titulo = item.titulo,
                            descripcion = null,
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
                    minAlto = 110.dp
                )
                Text(
                    text = "Lo técnico (sede, usuario, equipo) lo juntamos nosotros. Tú solo cuéntalo con tus palabras.",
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
                    texto = if (cargando) "Enviando…" else "Enviar solicitud",
                    onClick = {
                        when {
                            tema == null -> errorLocal = "Elige primero en qué podemos ayudarte."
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
                        .height(48.dp)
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

    Dialog(onDismissRequest = { if (!cargando) onDismiss() }) {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .imePadding()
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
