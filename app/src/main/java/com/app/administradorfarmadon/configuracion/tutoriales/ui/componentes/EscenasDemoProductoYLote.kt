package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.Check
import compose.icons.feathericons.Package
import compose.icons.feathericons.Settings
import compose.icons.feathericons.Shield
import compose.icons.feathericons.ShoppingCart
import compose.icons.feathericons.Truck
import compose.icons.feathericons.Users

/* ──────────────── 1. LOTE -> AJUSTAR CONTEO FÍSICO ──────────────── */

@Composable
internal fun DemoPantallaLoteAjustarConteo(paso: Int, tap: Boolean) {
    val contado = paso > 0 || (paso == 0 && tap)
    val motivoElegido = paso > 1 || (paso == 1 && tap)
    val guardado = paso == 2 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraMiniLote("< Lote", "Ajustar conteo", "Lote L2611-26N · Vence 11/2028")

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.60f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Conteo físico en estante", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Escribe lo que ves hoy sin convertir mentalmente.", color = EstiloApple.textoSecundario, fontSize = 8.5.sp)

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniCampoLote("Cajas completas", if (contado) "1 caja" else "2 cajas", paso == 0, Modifier.weight(1f))
                            MiniCampoLote("Blísters sueltos", if (contado) "9 blísters" else "0", paso == 0, Modifier.weight(1f))
                        }

                        Text("Motivo del descuadre", color = EstiloApple.textoSecundario, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniTileOpcion("Diferencia en conteo", motivoElegido, EstiloApple.acento, Modifier.weight(1f))
                            MiniTileOpcion("Error de ingreso", false, EstiloApple.acento, Modifier.weight(1f))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.40f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Diferencia calculada", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (contado) EstiloApple.ambar.copy(alpha = 0.14f) else EstiloApple.verde.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (contado) "− 1 blíster faltante" else "Sistema: 2 cajas (20 blís.)",
                                    color = if (contado) EstiloApple.ambar else EstiloApple.verde,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                            MiniRowLote("En sistema hoy", "2 cajas (20 blísters)")
                            MiniRowLote("Conteo en estante", if (contado) "1 caja + 9 blísters" else "2 cajas (20 blísters)")
                            MiniRowLote("Nuevo saldo", if (contado) "19 blísters" else "20 blísters")
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (guardado) EstiloApple.verde else EstiloApple.acento,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(if (guardado) "Conteo cuadrado ✓" else "Descontar 1 blíster", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 2. LOTE -> SACAR STOCK ──────────────── */

@Composable
internal fun DemoPantallaLoteSacarStock(paso: Int, tap: Boolean) {
    val motivo = paso > 0 || (paso == 0 && tap)
    val cantOk = paso > 1 || (paso == 1 && tap)
    val confirmado = paso == 2 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraMiniLote("< Lote", "Sacar stock", "L2611-26N · Disponible: 19 blísters")

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.60f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Motivo real de salida", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniTileOpcion("Merma / Dañado", motivo, EstiloApple.rojo, Modifier.weight(1f))
                            MiniTileOpcion("Vencido", false, EstiloApple.rojo, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniTileOpcion("Consumo interno", false, EstiloApple.rojo, Modifier.weight(1f))
                            MiniTileOpcion("Devolución", false, EstiloApple.rojo, Modifier.weight(1f))
                        }
                        MiniCampoLote("Cantidad a descontar", if (cantOk) "− 3 blísters +" else "0", paso == 1, Modifier.fillMaxWidth())
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.40f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Resumen de salida", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            MiniRowLote("Motivo", if (motivo) "Merma / Dañado" else "Sin elegir")
                            MiniRowLote("Salida", if (cantOk) "3 blísters" else "0")
                            MiniRowLote("Queda en lote", if (cantOk) "16 blísters" else "19 blísters")
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (confirmado) EstiloApple.verde else EstiloApple.rojo,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(if (confirmado) "Salida registrada ✓" else "Registrar salida", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 3. LOTE -> RETENER UNIDADES ──────────────── */

@Composable
internal fun DemoPantallaLoteRetenerUnidades(paso: Int, tap: Boolean) {
    val motivo = paso > 0 || (paso == 0 && tap)
    val cantOk = paso > 1 || (paso == 1 && tap)
    val confirmado = paso == 2 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraMiniLote("< Lote", "Retener unidades", "Aparta stock observado sin eliminarlo")

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.60f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Motivo de retención", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniTileOpcion("Envase observado", motivo, EstiloApple.ambar, Modifier.weight(1f))
                            MiniTileOpcion("Control de calidad", false, EstiloApple.ambar, Modifier.weight(1f))
                        }
                        MiniCampoLote("Unidades a apartar en cuarentena", if (cantOk) "− 2 blísters +" else "0", paso == 1, Modifier.fillMaxWidth())
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.40f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Efecto inmediato en POS", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            MiniRowLote("Disponible en venta", if (cantOk) "14 blísters" else "16 blísters")
                            MiniRowLote("En retención", if (cantOk) "2 blísters (bloqueado)" else "0")
                            Text("No se pierden del sistema; luego puedes liberarlas o darlas de baja.", color = EstiloApple.textoSecundario, fontSize = 8.5.sp)
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (confirmado) EstiloApple.verde else EstiloApple.ambar,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(if (confirmado) "Unidades retenidas ✓" else "Retener unidades", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 4. LOTE -> RETIRAR LOTE COMPLETO ──────────────── */

@Composable
internal fun DemoPantallaLoteRetirarLote(paso: Int, tap: Boolean) {
    val fuenteDigemid = paso > 1 || (paso == 1 && tap)
    val confirmado = paso == 2 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraMiniLote("< Lote", "Retirar lote", "Bloquea el lote entero en toda la farmacia")

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.60f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Lote afectado: L2611-26N", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            Surface(shape = CircleShape, color = EstiloApple.rojo.copy(alpha = 0.14f)) {
                                Text("Se bloqueará en POS", color = EstiloApple.rojo, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                        Text("Fuente de la orden", color = EstiloApple.textoSecundario, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                        Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                listOf("Laboratorio" to !fuenteDigemid, "DIGEMID" to fuenteDigemid, "Proveedor" to false).forEach { (txt, act) ->
                                    Surface(shape = RoundedCornerShape(6.dp), color = if (act) EstiloApple.fondoTarjeta else Color.Transparent, modifier = Modifier.weight(1f)) {
                                        Text(txt, color = if (act) EstiloApple.textoTitulo else EstiloApple.textoSecundario, fontSize = 8.5.sp, fontWeight = if (act) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(vertical = 5.dp, horizontal = 4.dp))
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniTileOpcion("Alerta sanitaria", fuenteDigemid, EstiloApple.rojo, Modifier.weight(1f))
                            MiniTileOpcion("Lote defectuoso", !fuenteDigemid, EstiloApple.rojo, Modifier.weight(1f))
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.40f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Bloqueo inmediato", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            MiniRowLote("Fuente", if (fuenteDigemid) "DIGEMID" else "Laboratorio")
                            MiniRowLote("Motivo", if (fuenteDigemid) "Alerta sanitaria" else "Lote defectuoso")
                            MiniRowLote("Stock bloqueado", "14 blísters")
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (confirmado) EstiloApple.verde else EstiloApple.rojo,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(if (confirmado) "Lote retirado ✓" else "Retirar lote", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 5. PRECIOS Y PRESENTACIONES (6 PASOS COMPLETOS: VÁLIDO VS INVÁLIDO) ──────────────── */

@Composable
internal fun DemoPantallaPreciosPresentaciones(paso: Int, tap: Boolean) {
    val blisterAgregado = paso >= 1
    val errorDivisor = paso == 2
    val errorMezcla = paso == 3
    val precioFijado = paso >= 4
    val guardado = paso == 5 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraTabsProductoMini("Paracetamol 500 mg", activoTab = 1)

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Izquierda: Lista de presentaciones del MISMO producto
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.40f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Presentaciones del producto", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            MiniItemSelectable("Caja x 100 Tab · Maestro", "Costo S/ 40.00 · Venta S/ 50.00", paso == 0, paso == 0)
                            if (blisterAgregado) {
                                MiniItemSelectable(
                                    titulo = when {
                                        errorDivisor -> "Blíster x 13 Tab (Error)"
                                        errorMezcla -> "Jarabe 120ml / 850mg (Error)"
                                        else -> "Blíster x 10 Tab"
                                    },
                                    subtitulo = when {
                                        errorDivisor -> "No divide exacto a 100 Tab"
                                        errorMezcla -> "Otro fármaco o unidad"
                                        precioFijado -> "Venta S/ 5.50 (+37% margen)"
                                        else -> "10 blísters por Caja"
                                    },
                                    seleccionado = paso >= 1,
                                    resaltado = paso == 2 || paso == 3
                                )
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.acento.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                Text("+ Agregar presentación", color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Derecha: Regla de equivalencia y advertencias claras
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.weight(0.60f).fillMaxHeight()
                ) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text(
                                text = when {
                                    errorDivisor -> "Cuándo NO es válido: divisor inexacto"
                                    errorMezcla -> "NUNCA mezcles otro producto o dosis"
                                    paso == 0 -> "Paso 1: Envase maestro manda"
                                    paso == 1 -> "Cuándo SÍ es válido: divisor exacto"
                                    paso == 4 -> "Precio proporcional sin pérdida"
                                    else -> "Listo para mostrador y conteo"
                                },
                                color = if (errorDivisor || errorMezcla) EstiloApple.rojo else EstiloApple.textoTitulo,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                MiniCampoLote(
                                    etiqueta = "Envase",
                                    valor = if (errorMezcla) "Frasco 120 ml" else if (paso == 0) "Caja" else "Blíster",
                                    resaltado = errorMezcla,
                                    modifier = Modifier.weight(1f)
                                )
                                MiniCampoLote(
                                    etiqueta = "Contiene",
                                    valor = when {
                                        paso == 0 -> "100 Tab"
                                        errorDivisor -> "13 Tab"
                                        errorMezcla -> "Amoxicilina"
                                        else -> "10 Tab"
                                    },
                                    resaltado = errorDivisor || errorMezcla,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (errorDivisor || errorMezcla) EstiloApple.rojo.copy(alpha = 0.12f) else EstiloApple.verde.copy(alpha = 0.12f),
                                border = BorderStroke(0.7.dp, if (errorDivisor || errorMezcla) EstiloApple.rojo else EstiloApple.verde),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (errorDivisor || errorMezcla) FeatherIcons.AlertTriangle else FeatherIcons.Check,
                                        contentDescription = null,
                                        tint = if (errorDivisor || errorMezcla) EstiloApple.rojo else EstiloApple.verde,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = when {
                                            errorDivisor -> "100 ÷ 13 no es exacto: quedarían tabletas rotas. Usa 10, 20 o 1 Tab."
                                            errorMezcla -> "Prohibido meter otro medicamento, otro ml o dosis (500 vs 850 mg). Crea un producto nuevo."
                                            paso == 0 -> "Todo fraccionado nace del envase maestro: Caja de 100 Tab (S/ 0.40 c/u)."
                                            else -> "Válido: 100 ÷ 10 = 10 blísters exactos · Mismo principio y unidad Tab."
                                        },
                                        color = if (errorDivisor || errorMezcla) EstiloApple.rojo else EstiloApple.verde,
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            if (!errorDivisor && !errorMezcla) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                    MiniCampoLote("Precio venta", if (precioFijado) "S/ 5.50" else "S/ 0.00", paso == 4, Modifier.weight(1f))
                                    MiniCampoLote("Visibilidad", if (paso >= 5) "Vender en POS ✓" else "POS y conteo", paso == 5, Modifier.weight(1f))
                                }
                            }
                        }

                        Surface(
                            shape = CircleShape,
                            color = if (guardado) EstiloApple.verde else if (errorDivisor || errorMezcla) EstiloApple.textoMuted else EstiloApple.acento,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    text = when {
                                        guardado -> "Presentación guardada ✓"
                                        errorDivisor || errorMezcla -> "Corrige para guardar"
                                        else -> "Guardar cambios"
                                    },
                                    color = Color.White,
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 6. KARDEX DEL PRODUCTO ──────────────── */

@Composable
internal fun DemoPantallaProductoKardex(paso: Int, tap: Boolean) {
    val filtroVentas = paso > 0 || (paso == 0 && tap)
    val auditoriaAbierta = paso == 2

    ShellInventarioProductoMini {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CabeceraTabsProductoMini("Paracetamol 500 mg", activoTab = 2)

                Surface(shape = RoundedCornerShape(12.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column { Text("ENTRADAS", color = EstiloApple.textoMuted, fontSize = 8.sp); Text("+20 blís.", color = EstiloApple.verde, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Column { Text("SALIDAS", color = EstiloApple.textoMuted, fontSize = 8.sp); Text("−14 blís.", color = EstiloApple.rojo, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Column { Text("SALDO ACTUAL", color = EstiloApple.textoMuted, fontSize = 8.sp); Text("6 blís.", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                }

                Surface(shape = RoundedCornerShape(9.dp), color = EstiloApple.fondoTarjeta, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        listOf("Todos" to !filtroVentas, "Ventas" to filtroVentas, "Entradas" to false, "Mermas" to false, "Ajustes" to false).forEach { (txt, act) ->
                            Surface(shape = RoundedCornerShape(7.dp), color = if (act) EstiloApple.fondoPista else Color.Transparent, modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                                    Text(txt, color = if (act) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 8.5.sp, fontWeight = if (act) FontWeight.Bold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                }

                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        MiniItemSelectable("Venta Boleta B001-00142 · −2 blís.", "Lote L2611-26N · Antes 8 → Saldo 6", paso == 2, paso == 2)
                        if (!filtroVentas) {
                            MiniItemSelectable("Compra F001-00421 · +10 blís.", "Droguería Salud · Antes 0 → Saldo 10", false, false)
                            MiniItemSelectable("Merma registrada · −1 blís.", "Envase dañado · Antes 9 → Saldo 8", false, false)
                        } else {
                            MiniItemSelectable("Venta Boleta B001-00138 · −4 blís.", "Lote L2611-26N · Antes 12 → Saldo 8", false, false)
                        }
                    }
                }
            }

            if (auditoriaAbierta) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(1.2.dp, EstiloApple.acento),
                    shadowElevation = 10.dp,
                    modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.58f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Auditoría del movimiento", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        MiniRowLote("Operación", "Venta POS · B001-00142")
                        MiniRowLote("Lote descontado", "L2611-26N (FEFO)")
                        MiniRowLote("Saldo antes → después", "8 blís. → 6 blís.")
                        MiniRowLote("Responsable", "Cajero turno día")
                    }
                }
            }
        }
    }
}

/* ──────────────── 7. DEMANDA DEL PRODUCTO ──────────────── */

@Composable
internal fun DemoPantallaProductoDemanda(paso: Int, tap: Boolean) {
    val revisaRitmo = paso >= 1
    val listoPedir = paso == 2 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraTabsProductoMini("Paracetamol 500 mg", activoTab = 3)

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EstiloApple.ambar.copy(alpha = 0.12f),
                border = BorderStroke(0.8.dp, EstiloApple.ambar.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("DECISIÓN DE REPOSICIÓN", color = EstiloApple.ambar, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("Stock alcanza para 5 días · Pide 8 cajas esta semana", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = CircleShape, color = if (listoPedir) EstiloApple.verde else EstiloApple.acento) {
                        Text(if (listoPedir) "Sugerido ✓" else "Reponer", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
                    }
                }
            }

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Ritmo real de ventas (30 días)", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                            listOf(0.45f to "Sem 1", 0.65f to "Sem 2", 0.85f to "Sem 3", 0.95f to "Sem 4").forEach { (h, lbl) ->
                                Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                    Box(modifier = Modifier.fillMaxWidth(0.6f).fillMaxHeight(h).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(if (revisaRitmo) EstiloApple.acento else EstiloApple.fondoPista))
                                    Text(lbl, color = EstiloApple.textoMuted, fontSize = 8.sp)
                                }
                            }
                        }
                        MiniRowLote("Promedio diario", "1.4 blísters / día")
                    }
                }

                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Cómo saber cuánto pedir", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                        MiniRowLote("Stock actual", "7 blísters")
                        MiniRowLote("Proveedor habitual", "Droguería Salud")
                        MiniRowLote("Demora en llegar", "2 días hábiles")
                        MiniRowLote("Ganancia último mes", "S/ 184.00")
                    }
                }
            }
        }
    }
}

/* ──────────────── 8. AJUSTES DEL PRODUCTO ──────────────── */

@Composable
internal fun DemoPantallaProductoAjustes(paso: Int, tap: Boolean) {
    val minimoOk = paso >= 0
    val ubicacionOk = paso >= 1
    val guardado = paso == 2 && tap

    ShellInventarioProductoMini {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CabeceraTabsProductoMini("Paracetamol 500 mg", activoTab = 4)

            Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Alertas y ubicación", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniCampoLote("Stock mínimo alerta", if (minimoOk) "20 blísters" else "10", paso == 0, Modifier.weight(1f))
                            MiniCampoLote("Aviso vencimiento", "90 días antes", paso == 0, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            MiniCampoLote("Ubicación en tienda", if (ubicacionOk) "Pasillo B · Nivel 2" else "Sin asignar", paso == 1, Modifier.weight(1f))
                            MiniCampoLote("Código de barras", "775084210093", false, Modifier.weight(1f))
                        }
                    }
                }

                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                    Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Estado del producto", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            MiniRowLote("Visible en POS", "Activo ✓")
                            MiniRowLote("Alerta stock bajo", "Cuando baje de 20 blís.")
                            MiniRowLote("Alerta por vencer", "3 meses antes")
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (guardado) EstiloApple.verde else EstiloApple.acento,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                                Text(if (guardado) "Ajustes guardados ✓" else "Guardar configuración", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── HELPERS LOCALES LIMPIOS ──────────────── */

@Composable
private fun ShellInventarioProductoMini(contenido: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        val iconos = listOf(FeatherIcons.ShoppingCart, FeatherIcons.Package, FeatherIcons.Truck, FeatherIcons.Users, FeatherIcons.Settings)
        Column(
            modifier = Modifier.width(36.dp).fillMaxHeight().background(EstiloApple.fondoTarjeta).padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(EstiloApple.acento))
            Spacer(modifier = Modifier.height(2.dp))
            iconos.forEachIndexed { idx, ico ->
                val act = idx == 1
                Box(modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (act) EstiloApple.acento.copy(alpha = 0.14f) else Color.Transparent), contentAlignment = Alignment.Center) {
                    Icon(ico, null, tint = if (act) EstiloApple.acento else EstiloApple.textoMuted, modifier = Modifier.size(11.dp))
                }
            }
        }
        Box(modifier = Modifier.width(0.5.dp).fillMaxHeight().background(EstiloApple.bordeTarjeta))
        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(10.dp)) { contenido() }
    }
}

@Composable
private fun CabeceraMiniLote(volver: String, titulo: String, subtitulo: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)) {
            Text(volver, color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
        }
        Text(titulo, color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
            Text(subtitulo, color = EstiloApple.textoSecundario, fontSize = 8.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CabeceraTabsProductoMini(nombre: String, activoTab: Int) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("< $nombre", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
        Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
            Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("Lotes", "Precios", "Kardex", "Demanda", "Ajustes").forEachIndexed { idx, tab ->
                    val act = idx == activoTab
                    Surface(shape = CircleShape, color = if (act) EstiloApple.fondoPista else Color.Transparent) {
                        Text(tab, color = if (act) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 8.5.sp, fontWeight = if (act) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniCampoLote(etiqueta: String, valor: String, resaltado: Boolean, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, border = if (resaltado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(etiqueta, color = EstiloApple.textoMuted, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valor, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniTileOpcion(titulo: String, seleccionado: Boolean, color: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (seleccionado) color.copy(alpha = 0.14f) else EstiloApple.fondoPista,
        border = if (seleccionado) BorderStroke(1.dp, color) else null,
        modifier = modifier
    ) {
        Text(titulo, color = if (seleccionado) color else EstiloApple.textoTitulo, fontSize = 8.5.sp, fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp))
    }
}

@Composable
private fun MiniRowLote(clave: String, valor: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(clave, color = EstiloApple.textoSecundario, fontSize = 9.sp)
        Text(valor, color = EstiloApple.textoTitulo, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
