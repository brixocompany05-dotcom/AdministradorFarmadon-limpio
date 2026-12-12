package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SFSymbols

/**
 * Barra superior modal de la ficha, estilo iPadOS. Una sola cabecera para
 * crear y editar producto: la persona pasa de una pantalla a la otra sin
 * cambiar de idioma visual (R13/R29).
 *
 * Izquierda: pastilla de Cancelar. Centro: Isla Dinámica para alternar
 * entre Producto General y Ficha médica; cuando el producto ya tiene stock
 * o historial, la isla no responde y se muestra una etiqueta fija honesta
 * ([islaFijaTipo]). Derecha: botón de guardar (o nada en modo lectura).
 *
 * El botón de guardar NUNCA se apaga por datos faltantes: tocar explica y
 * lleva a la persona al campo. Se apaga únicamente mientras se guarda o
 * cuando no hay cambios que guardar; quien llama lo fija con [botonHabilitado].
 *
 * @param onCerrar Solicita salir de la ficha.
 * @param esMedicamento true para Ficha médica, false para Producto general.
 * @param onCambiarModoMedicamento Alterna el tipo con la Isla Dinámica.
 * @param textoBotonGuardar Texto ya evaluado ("Guardar", "Guardar cambios",
 *                         "Guardando..." o el aviso de faltantes).
 * @param botonHabilitado false durante el guardado o sin cambios pendientes.
 * @param guardando true mientras se escribe en la nube (spinner en el botón).
 * @param mostrarGuardar false cuando la acción principal vive en otro sitio.
 * @param onGuardar Solicita guardar (o explicar el faltante).
 * @param islaFijaTipo true para dibujar la etiqueta fija en vez de la isla.
 * @param bloqueadoPorHistorial true muestra el candado en la etiqueta fija.
 * @param modifier Modificador de la superficie raíz.
 */
@Composable
fun CabeceraProductoApple(
    onCerrar: () -> Unit,
    esMedicamento: Boolean,
    onCambiarModoMedicamento: (Boolean) -> Unit,
    textoBotonGuardar: String,
    botonHabilitado: Boolean,
    guardando: Boolean,
    mostrarGuardar: Boolean,
    onGuardar: () -> Unit,
    modifier: Modifier = Modifier,
    islaFijaTipo: Boolean = false,
    bloqueadoPorHistorial: Boolean = false,
    breadcrumb: String? = null
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shadowElevation = 0.5.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Botón Cancelar píldora suave iPadOS
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EstiloApple.fondoAgrupado,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = !guardando) { onCerrar() }
                        .semantics { contentDescription = "Cancelar y salir" }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = null,
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Cancelar",
                            style = FDType.Body.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium,
                                color = FDColors.TextPrimary
                            )
                        )
                    }
                }

                if (!breadcrumb.isNullOrBlank()) {
                    val partes = breadcrumb.split("/").map { it.trim() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        partes.forEachIndexed { idx, parte ->
                            val esUltimo = idx == partes.lastIndex
                            if (idx > 0) {
                                Text(
                                    text = "/",
                                    style = FDType.Body.copy(
                                        fontSize = 14.sp,
                                        color = FDColors.TextTertiary
                                    )
                                )
                            }
                            Text(
                                text = parte,
                                style = FDType.Body.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = if (esUltimo) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (esUltimo) FDColors.TextPrimary else FDColors.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            // Centro: Isla Dinámica, o etiqueta fija cuando el tipo está protegido.
            if (islaFijaTipo) {
                EtiquetaTipoFijoApple(
                    esMedicamento = esMedicamento,
                    bloqueado = bloqueadoPorHistorial
                )
            } else {
                IslaDinamicaTipoProductoApple(
                    esMedicamento = esMedicamento,
                    onCambiarModo = onCambiarModoMedicamento
                )
            }

            // Botón Guardar Apple
            if (mostrarGuardar) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (botonHabilitado) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.5f),
                    shadowElevation = if (botonHabilitado) 3.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(enabled = botonHabilitado) { onGuardar() }
                        .bounceClick()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        if (guardando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = textoBotonGuardar,
                            style = FDType.Body.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.width(80.dp))
            }
        }
    }
}

/**
 * Etiqueta fija del tipo de ficha cuando el producto ya tiene stock o historial.
 *
 * No es un botón: no se puede tocar, no abre nada y no promete un cambio que
 * el producto no admite. El candado solo aparece cuando el tipo está protegido.
 */
@Composable
private fun EtiquetaTipoFijoApple(
    esMedicamento: Boolean,
    bloqueado: Boolean
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = EstiloApple.fondoAgrupado,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (bloqueado) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = FDColors.TextSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
            Text(
                text = if (esMedicamento) "Ficha médica" else "Producto general",
                style = FDType.Body.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextSecondary
                )
            )
        }
    }
}

/**
 * Aviso de validación que la pantalla muestra en la píldora superior.
 *
 * @property titulo Campo que la persona debe revisar.
 * @property subtitulo Causa concreta de la validación.
 * @property campoClave Clave del campo en el estado, usada para recuperar el foco.
 */
data class AvisoValidacionApple(
    val titulo: String,
    val subtitulo: String,
    val campoClave: String?
)

/** Orden visual de los campos: la píldora y el foco señalan siempre el primero. */
private val ORDEN_CAMPOS_VALIDACION_APPLE = listOf(
    "nombre",
    "categoria",
    "codigoBarras",
    "principioActivo",
    "concentracionFarmaceutica",
    "formaFarmaceutica",
    "laboratorio",
    "registroSanitario",
    "condicionComercial",
    "empaque",
    "cantidadContenido",
    "unidadMedida",
    "principiosAdicionales"
)

/**
 * Convierte el primer error real del formulario en un aviso breve para la píldora.
 *
 * El mensaje conserva la causa exacta del validador y agrega el nombre del campo
 * para que la persona sepa dónde corregir sin buscar texto rojo debajo del input.
 * Es pura: no depende de Compose, Firebase ni del ciclo de vida de la pantalla.
 *
 * @param errores Errores publicados por el estado único de la ficha.
 * @return Aviso listo para mostrar, o null cuando no hay errores.
 */
fun mensajeValidacionApple(errores: Map<String, String>): AvisoValidacionApple? {
    val campoClave = ORDEN_CAMPOS_VALIDACION_APPLE.firstOrNull { !errores[it].isNullOrBlank() }
        ?: errores.entries.firstOrNull { it.value.isNotBlank() }?.key
        ?: return null
    val causa = errores[campoClave].orEmpty()
    val titulo = when (campoClave) {
        "nombre" -> "Revisa el nombre comercial"
        "categoria" -> "Revisa la categoría"
        "codigoBarras" -> "Revisa el código de barras"
        "principioActivo" -> "Revisa el principio activo"
        "concentracionFarmaceutica" -> "Revisa la concentración"
        "formaFarmaceutica" -> "Revisa la forma farmacéutica"
        "laboratorio" -> "Revisa el laboratorio"
        "registroSanitario" -> "Revisa el registro sanitario"
        "condicionComercial" -> "Revisa la condición comercial"
        "empaque" -> "Revisa el envase"
        "cantidadContenido" -> "Revisa la cantidad"
        "unidadMedida" -> "Revisa la unidad"
        "principiosAdicionales" -> "Revisa las concentraciones"
        else -> "Revisa la ficha"
    }
    return AvisoValidacionApple(
        titulo = titulo,
        subtitulo = causa,
        campoClave = campoClave
    )
}

/**
 * Píldora flotante estilo Dynamic Island que baja desde la parte superior
 * cuando falta completar un campo obligatorio o hay un error antes de guardar.
 *
 * El aviso se anuncia a lectores de pantalla, se puede cerrar con un toque y
 * usa los tokens del tema para mantener el mismo lenguaje visual en claro y oscuro.
 */
@Composable
fun BannerCampoFaltanteApple(
    titulo: String?,
    subtitulo: String?,
    onDismiss: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val forma = RoundedCornerShape(24.dp)
    AnimatedVisibility(
        visible = !titulo.isNullOrBlank(),
        enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            slideInVertically(tween(220, easing = FastOutSlowInEasing)) { alto -> -alto } +
            scaleIn(initialScale = 0.98f, animationSpec = tween(180, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(120)) +
            slideOutVertically(tween(140)) { alto -> -alto / 2 } +
            scaleOut(targetScale = 0.98f, animationSpec = tween(120)),
        modifier = modifier.widthIn(max = 520.dp)
    ) {
        Surface(
            shape = forma,
            color = EstiloApple.fondoTarjeta.copy(alpha = 0.97f),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta.copy(alpha = 0.7f)),
            shadowElevation = 12.dp,
            modifier = Modifier
                .clip(forma)
                .then(if (onDismiss != null) Modifier.clickable { onDismiss() } else Modifier)
                .semantics { liveRegion = LiveRegionMode.Polite }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = EstiloApple.ambar.copy(alpha = 0.14f),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = SFSymbols.ExclamationmarkTriangle,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = titulo.orEmpty(),
                        style = FDType.Body.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                    )
                    if (!subtitulo.isNullOrBlank()) {
                        Text(
                            text = subtitulo,
                            style = FDType.Caption.copy(
                                fontSize = 12.5.sp,
                                color = FDColors.TextSecondary
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Mapea un nombre de campo faltante a un título y subtítulo claros para
 * [BannerCampoFaltanteApple].
 */
fun mensajeCampoFaltanteApple(campoPendiente: String): Pair<String, String> = when (campoPendiente) {
    "Nombre" -> "Falta el nombre comercial" to "Completa el nombre en catálogo"
    "Categoría" -> "Falta la categoría oficial" to "Selecciona una categoría del catálogo"
    "Principio activo" -> "Falta el principio activo" to "Selecciona el principio activo (DCI)"
    "Concentración" -> "Falta la concentración" to "Ingresa la dosis y unidad (ej. 500 mg)"
    "Forma farmacéutica" -> "Falta la forma farmacéutica" to "Elige tableta, jarabe, ampolla, etc."
    "Laboratorio" -> "Falta el laboratorio" to "Selecciona el laboratorio fabricante"
    "Registro sanitario" -> "Falta el registro sanitario" to "Ingresa el código DIGEMID vigente"
    "Envase" -> "Falta el tipo de envase" to "Elige caja, frasco, blíster, etc."
    "Contenido" -> "Falta la cantidad" to "Indica cuántas unidades trae"
    "Unidad" -> "Falta la unidad" to "Elige la unidad"
    "Condición de venta" -> "Falta la condición de venta" to "Elige OTC, con receta o controlado"
    "Condición comercial" -> "Falta la condición comercial" to "Elige comercial o genérico"
    else -> "Falta completar: $campoPendiente" to "Revisa el campo marcado en la ficha"
}

/**
 * Genera un código de barras EAN-13 interno válido de 13 dígitos (prefijo 200).
 */
fun generarCodigoEan13Interno(): String {
    val cuerpo = "200" + (1..9).map { kotlin.random.Random.nextInt(0, 10) }.joinToString("")
    var suma = 0
    cuerpo.forEachIndexed { idx, ch ->
        val digito = ch - '0'
        suma += if (idx % 2 == 0) digito else digito * 3
    }
    val verificador = (10 - (suma % 10)) % 10
    return "$cuerpo$verificador"
}
