package com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.Check
import compose.icons.feathericons.FileText
import compose.icons.feathericons.Package
import compose.icons.feathericons.Plus
import compose.icons.feathericons.Settings
import compose.icons.feathericons.ShoppingCart
import compose.icons.feathericons.Truck
import compose.icons.feathericons.Users

/* ──────────────── 1. INVENTARIO -> LOTES Y VENCIMIENTOS (1:1 CON PANTALLA REAL) ──────────────── */

@Composable
internal fun DemoPantallaLotesFefoFiel(paso: Int, tap: Boolean, progreso: Float) {
    val loteCreado = paso > 1 || (paso == 1 && tap)
    val configurando = paso == 3 && tap

    ShellInventarioMini {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("<", color = EstiloApple.acento, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Paracetamol 500 mg", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Surface(shape = CircleShape, color = EstiloApple.ambar.copy(alpha = 0.14f)) {
                            Text("En el mínimo · 1 blíster", color = EstiloApple.ambar, fontSize = 8.5.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                    Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
                        Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf("Lotes" to true, "Precios" to false, "Kardex" to false, "Demanda" to false).forEach { (tab, act) ->
                                Surface(shape = CircleShape, color = if (act) EstiloApple.fondoPista else Color.Transparent) {
                                    Text(tab, color = if (act) EstiloApple.textoTitulo else EstiloApple.textoSecundario, fontSize = 9.sp, fontWeight = if (act) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                }
                            }
                        }
                    }
                }

                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.weight(0.42f).fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Lotes activos", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text("Orden FEFO", color = EstiloApple.textoSecundario, fontSize = 9.5.sp)
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(if (loteCreado) "Total: 11 blísters" else "Total: 1 blíster · Mín. 1", color = EstiloApple.textoTitulo, fontSize = 9.5.sp)
                                        Text("Reponer", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = EstiloApple.fondoPista,
                                    border = BorderStroke(if (paso == 0) 1.dp else 0.4.dp, if (paso == 0) EstiloApple.acento else EstiloApple.bordeTarjeta),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Text("L2611-26N", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Surface(shape = RoundedCornerShape(4.dp), color = EstiloApple.verde.copy(alpha = 0.16f)) {
                                                    Text("Sale primero", color = EstiloApple.verde, fontSize = 8.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp))
                                                }
                                            }
                                            Text("Vence 11/2028 · Costo S/ 5.00", color = EstiloApple.textoSecundario, fontSize = 8.5.sp)
                                        }
                                        Text("1 blís.", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                if (loteCreado) {
                                    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                                        Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column {
                                                Text("L2612-88B", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                Text("Vence 08/2029 · En espera FEFO", color = EstiloApple.textoSecundario, fontSize = 8.5.sp)
                                            }
                                            Text("10 blís.", color = EstiloApple.verde, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Icon(FeatherIcons.Plus, null, tint = EstiloApple.acento, modifier = Modifier.size(12.dp))
                                Text("Ingresar nuevo lote", color = EstiloApple.acento, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(if (paso == 2) 1.dp else 0.5.dp, if (paso == 2) EstiloApple.acento else EstiloApple.bordeTarjeta),
                        modifier = Modifier.weight(0.58f).fillMaxHeight()
                    ) {
                        Column(modifier = Modifier.padding(11.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column {
                                        Text("LOTE ACTUAL EN USO", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                        Text("L2611-26N", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                    Surface(shape = CircleShape, color = EstiloApple.verde.copy(alpha = 0.14f)) {
                                        Text("Vigente", color = EstiloApple.verde, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                }

                                Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("STOCK LOTE", color = EstiloApple.textoMuted, fontSize = 8.sp)
                                            Text("1 blíster", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("VENCIMIENTO", color = EstiloApple.textoMuted, fontSize = 8.sp)
                                            Text("11/2028 · 735d", color = EstiloApple.verde, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("COSTO UNITARIO", color = EstiloApple.textoMuted, fontSize = 8.sp)
                                            Text("S/ 5.00 (+41%)", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }

                                Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        MiniLineaDetalle("Proveedor", "Droguería Norte SAC")
                                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.4.dp)
                                        MiniLineaDetalle("Documento / ingreso", "F001-00999")
                                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.4.dp)
                                        MiniLineaDetalle("Regla de salida", "FEFO automático (vence primero)")
                                        HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.4.dp)
                                        MiniLineaDetalle("Condición de pago", "PAGADO")
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                Surface(shape = CircleShape, color = if (configurando) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.weight(1f)) {
                                    Text(if (configurando) "Regla FEFO ✓" else "Configurar lote", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                                }
                                Surface(shape = CircleShape, color = EstiloApple.fondoPista, modifier = Modifier.weight(0.85f)) {
                                    Text("Ajustar stock", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                                }
                                Surface(shape = CircleShape, color = EstiloApple.fondoPista, modifier = Modifier.weight(0.95f)) {
                                    Text("Registrar salida", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 6.dp))
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = paso == 1 && !tap,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(1.dp, EstiloApple.acento), shadowElevation = 10.dp, modifier = Modifier.width(340.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Ingresar nuevo lote · Paracetamol 500 mg", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniCampoCompra("Cantidad", if (progreso > 0.25f) "10 blísters" else "0", true, Modifier.weight(1f))
                            MiniCampoCompra("Lote", if (progreso > 0.45f) "L2612-88B" else "Lote", false, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniCampoCompra("Vencimiento", "08/2029", false, Modifier.weight(1f))
                            MiniCampoCompra("Costo unitario", "S/ 4.80", false, Modifier.weight(1f))
                        }
                        Surface(shape = CircleShape, color = EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Text("Guardar entrada de lote", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 2. COMPRAS -> CREAR PROVEEDOR ──────────────── */

@Composable
internal fun DemoPantallaComprasCrearProveedor(paso: Int, tap: Boolean, progreso: Float) {
    val abreForm = paso >= 1 || (paso == 0 && tap)
    val consultado = paso > 1 || (paso == 1 && tap)
    val contactoOk = paso > 2 || (paso == 2 && (tap || progreso > 0.4f))
    val guardado = paso == 3 && tap

    ShellComprasMini(tabActiva = 2) {
        AnimatedContent(
            targetState = abreForm,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "crear_proveedor_anim",
            modifier = Modifier.fillMaxSize()
        ) { enFormulario ->
            if (!enFormulario) {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Directorio de proveedores", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Surface(shape = CircleShape, color = EstiloApple.acento) {
                                Text("+ Nuevo proveedor", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                        MiniLineaDetalle("Droguería Lima S.A.C.", "RUC 20514492011 · Sin mínimo")
                        MiniLineaDetalle("Farmacorp Norte E.I.R.L.", "RUC 20601988212 · Mín. S/ 150")
                    }
                }
            } else {
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Cancelar", color = EstiloApple.acento, fontSize = 10.5.sp)
                            Text("Nuevo proveedor", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Surface(shape = CircleShape, color = if (guardado) EstiloApple.verde else EstiloApple.acento) {
                                Text(if (guardado) "Guardado ✓" else "Guardar", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniCampoCompra("RUC (11 dígitos)", if (paso == 1 && !tap && progreso < 0.25f) "205123..." else "20512345678", paso == 1, Modifier.weight(1f))
                            Surface(shape = CircleShape, color = if (consultado) EstiloApple.verde.copy(alpha = 0.14f) else EstiloApple.acento.copy(alpha = 0.14f)) {
                                Text(if (consultado) "Padrón SUNAT OK ✓" else "Consultar SUNAT", color = if (consultado) EstiloApple.verde else EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniCampoCompra("Razón social", if (consultado) "DROGUERÍA SALUD PERÚ S.A.C." else "Se llena con SUNAT", false, Modifier.weight(1f))
                            MiniCampoCompra("Asesor comercial", if (contactoOk) "Carlos Mendoza" else "Nombre asesor", paso == 2, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MiniCampoCompra("Teléfono", if (contactoOk) "944 812 300" else "944 000 000", false, Modifier.weight(1f))
                            MiniCampoCompra("Correo electrónico", if (contactoOk) "ventas@saludperu.pe" else "correo@...", false, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            MiniCampoCompra("Dirección fiscal", if (consultado) "Av. España 1240, Trujillo" else "Automática SUNAT", false, Modifier.weight(1f))
                            Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, modifier = Modifier.weight(1f)) {
                                Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Sin mínimo", color = EstiloApple.textoSecundario, fontSize = 9.sp, modifier = Modifier.weight(1f).padding(vertical = 5.dp), textAlign = TextAlign.Center)
                                    Surface(shape = RoundedCornerShape(6.dp), color = EstiloApple.fondoTarjeta, modifier = Modifier.weight(1f)) {
                                        Text("Mín. S/ 150", color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 5.dp), textAlign = TextAlign.Center)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 3. COMPRAS -> HACER PEDIDO DETALLADO (ReposicionDirectorio + ReposicionDetalleProveedor) ──────────────── */

@Composable
internal fun DemoPantallaComprasHacerPedido(paso: Int, tap: Boolean) {
    val cantProd = if (paso > 1 || (paso == 1 && tap)) 12 else 0
    val enviado = paso == 3 && tap

    ShellComprasMini(tabActiva = 0) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.36f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("PROVEEDORES PARA PEDIR", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    MiniItemSelectable("Droguería Salud S.A.C.", "3 prod. en stock bajo", true, paso == 0)
                    MiniItemSelectable("Medifarma Distrib.", "1 agotado", false, false)
                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                    Text("POR RECIBIR", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    if (enviado) {
                        MiniItemSelectable("Orden #OC-108 · Salud SAC", "Recién enviada ✓", true, true)
                    } else {
                        MiniItemSelectable("Orden #OC-107", "En camino", false, false)
                    }
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.64f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Droguería Salud S.A.C.", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text("RUC 20512345678 · Pedido mínimo S/ 150.00", color = EstiloApple.textoSecundario, fontSize = 9.sp)
                            }
                            Surface(shape = CircleShape, color = if (paso >= 1) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista) {
                                Text("Sugeridos (3)", color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }

                        Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, border = if (paso == 1) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Amoxicilina 500 mg", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                        Surface(shape = CircleShape, color = EstiloApple.ambar.copy(alpha = 0.14f)) {
                                            Text("Stock: 2 · Mín: 10", color = EstiloApple.ambar, fontSize = 8.5.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                        }
                                    }
                                    Text("Caja × 100 · S/ 28.00 c/u", color = EstiloApple.textoSecundario, fontSize = 9.sp)
                                }
                                Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
                                    Text(" −  $cantProd Cajas  + ", color = EstiloApple.acento, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }

                        Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("Paracetamol 500 mg", color = EstiloApple.textoTitulo, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                    Text("Stock: 1 · Blíster × 10 · S/ 5.00 c/u", color = EstiloApple.textoSecundario, fontSize = 9.sp)
                                }
                                Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
                                    Text(" −  10 Blísters  + ", color = EstiloApple.acento, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            val total = cantProd * 28 + 50
                            Text(if (total >= 150) "Cumple mínimo S/ 150 ✓" else "Falta para mínimo S/ 150", color = if (total >= 150) EstiloApple.verde else EstiloApple.ambar, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            Text("Total orden: S/ $total.00", color = EstiloApple.textoTitulo, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        Surface(shape = CircleShape, color = if (enviado) EstiloApple.verde else EstiloApple.acento) {
                            Text(if (enviado) "Enviada a Por recibir ✓" else "Enviar pedido", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 4A. COMPRAS -> RECIBIR CON FACTURA (CONTADO O CRÉDITO) ──────────────── */

@Composable
internal fun DemoPantallaComprasRecibirConFactura(paso: Int, tap: Boolean) {
    val esCredito = paso >= 3
    val asentado = paso == 3 && tap

    if (paso == 0 && !tap) {
        PantallaBandejaPorRecibir(badge = "En camino", orden = "#OC-108 · Droguería Salud S.A.C.", detalle = "12 Cajas Amoxicilina + 10 Blísters Paracetamol · S/ 386.00")
    } else {
        RecepcionFrameFiel(
            paso = paso,
            subtituloTop = "Orden #OC-108 · Droguería Salud S.A.C.",
            badgeDerecha = "Recepción completa",
            colorBadge = EstiloApple.verde,
            resaltarMatriz = paso == 1
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                CabeceraLiquidacionConSin(conFactura = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniCampoCompra("Comprobante", if (paso >= 2) "F001-00421" else "F001-0000", paso == 2, Modifier.weight(1.1f))
                    MiniCampoCompra("Emisión", "26/11/2026", false, Modifier.weight(0.9f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Surface(shape = RoundedCornerShape(8.dp), color = if (!esCredito) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista, modifier = Modifier.weight(1f)) {
                        Text("Contado", color = if (!esCredito) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 5.dp))
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = if (esCredito) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista, border = if (esCredito) BorderStroke(0.9.dp, EstiloApple.acento) else null, modifier = Modifier.weight(1f)) {
                        Text("Crédito", color = if (esCredito) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 5.dp))
                    }
                }
                if (esCredito) {
                    MiniCampoCompra("Vencimiento de crédito", "26/12/2026 (30 días) · S/ 386.00", true, Modifier.fillMaxWidth())
                } else {
                    MiniCampoCompra("Pago al contado", "Efectivo / Transferencia · S/ 386.00", false, Modifier.fillMaxWidth())
                }
            }
            Surface(shape = CircleShape, color = if (asentado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                Text(if (asentado) "Stock y factura registrados ✓" else "Asentar recepción", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/* ──────────────── 4B. COMPRAS -> RECIBIR SIN FACTURA ──────────────── */

@Composable
internal fun DemoPantallaComprasRecibirSinFactura(paso: Int, tap: Boolean) {
    val sinFactura = paso >= 2
    val asentado = paso == 2 && tap

    if (paso == 0 && !tap) {
        PantallaBandejaPorRecibir(badge = "En camino", orden = "#OC-109 · Medifarma Distrib.", detalle = "6 Cajas Ibuprofeno 400 mg · S/ 120.00")
    } else {
        RecepcionFrameFiel(
            paso = paso,
            subtituloTop = "Orden #OC-109 · Medifarma Distrib.",
            badgeDerecha = "Sin comprobante",
            colorBadge = EstiloApple.textoSecundario,
            resaltarMatriz = paso == 1
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CabeceraLiquidacionConSin(conFactura = !sinFactura)
                Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, border = if (paso == 2 && !tap) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Ingreso sin comprobante · sin deuda", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        Text("26/11/2026", color = EstiloApple.textoSecundario, fontSize = 9.5.sp)
                    }
                }
                MiniCampoCompra("Stock a ingresar", "6 Cajas Ibuprofeno · Lote L26-18A · S/ 120.00", false, Modifier.fillMaxWidth())
            }
            Surface(shape = CircleShape, color = if (asentado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                Text(if (asentado) "Stock ingresado sin deuda ✓" else "Asentar recepción", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/* ──────────────── 4C. COMPRAS -> RECIBIR MERCADERÍA PENDIENTE (ENTREGA PARCIAL) ──────────────── */

@Composable
internal fun DemoPantallaComprasRecibirPendiente(paso: Int, tap: Boolean) {
    val asentado = paso == 2 && tap

    if (paso == 0 && !tap) {
        PantallaBandejaPorRecibir(badge = "Entrega parcial (10/12)", orden = "#OC-108 · Droguería Salud S.A.C.", detalle = "Faltan por llegar: 2 Cajas Amoxicilina 500 mg")
    } else {
        RecepcionFrameFiel(
            paso = paso,
            subtituloTop = "2da entrega · Orden #OC-108",
            badgeDerecha = "Entrega parcial (faltan 2)",
            colorBadge = EstiloApple.ambar,
            resaltarMatriz = paso == 1
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Liquidación", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = CircleShape, color = EstiloApple.ambar.copy(alpha = 0.14f)) {
                        Text("Entrega parcial", color = EstiloApple.ambar, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                Surface(shape = RoundedCornerShape(9.dp), color = EstiloApple.fondoPista, border = if (paso == 2 && !tap) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("Factura vinculada previa", color = EstiloApple.textoMuted, fontSize = 8.5.sp)
                            Text("F001-00421 (o usa Otra factura)", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("Otra factura", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
                MiniCampoCompra("Pendiente completado", "2 de 2 cajas restantes · Lote L26-99B · S/ 56.00", false, Modifier.fillMaxWidth())
            }
            Surface(shape = CircleShape, color = if (asentado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                Text(if (asentado) "Orden completada al 100% ✓" else "Asentar saldo pendiente", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}

/* ──────────────── 4D. COMPRAS -> APLICAR SALDO A FAVOR EN RECEPCIÓN ──────────────── */

@Composable
internal fun DemoPantallaComprasAplicarSaldoRecepcion(paso: Int, tap: Boolean) {
    val notaMarcada = paso > 1 || (paso == 1 && tap)
    val asentado = paso == 2 && tap

    RecepcionFrameFiel(
        paso = paso,
        subtituloTop = "Orden #OC-110 · Droguería Salud S.A.C.",
        badgeDerecha = "Saldo a favor S/ 120.00",
        colorBadge = EstiloApple.verde,
        resaltarMatriz = false
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            MiniCampoCompra("Factura de compra", "F001-00435 · Total S/ 305.00", false, Modifier.fillMaxWidth())
            // Bloque fiel de SaldoAFavorBanner dentro de RecepcionPanelLiquidacion
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.verde.copy(alpha = 0.10f),
                border = BorderStroke(if (paso == 1) 1.1.dp else 0.6.dp, EstiloApple.verde.copy(alpha = 0.55f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Saldo a favor disponible", color = EstiloApple.verde, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Text("S/ 120.00", color = EstiloApple.verde, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Surface(shape = RoundedCornerShape(7.dp), color = EstiloApple.fondoTarjeta, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(7.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("NC-0041 · Devolución previa", color = EstiloApple.textoTitulo, fontSize = 9.sp)
                            Text(if (notaMarcada) "− S/ 120.00 ✓" else "Aplicar", color = if (notaMarcada) EstiloApple.verde else EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            MiniCampoCompra("Neto a pagar hoy", if (notaMarcada) "S/ 185.00 (S/ 120 descontados)" else "S/ 305.00", false, Modifier.fillMaxWidth())
        }
        Surface(shape = CircleShape, color = if (asentado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
            Text(if (asentado) "Saldo aplicado y recepción lista ✓" else "Asentar recepción", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
        }
    }
}

/* ──────────────── 5. COMPRAS -> HISTORIAL DE PEDIDOS ──────────────── */

@Composable
internal fun DemoPantallaComprasHistorial(paso: Int, tap: Boolean) {
    ShellComprasMini(tabActiva = 1) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.42f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Historial de órdenes", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Surface(shape = CircleShape, color = if (paso == 1 && tap) EstiloApple.acento.copy(alpha = 0.14f) else EstiloApple.fondoPista) {
                            Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(FeatherIcons.FileText, null, tint = EstiloApple.acento, modifier = Modifier.size(10.dp))
                                Text("Nov 2026", color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    MiniItemSelectable("#OC-108 · Droguería Salud", "Recibido parcial · F001-00421", true, true)
                    MiniItemSelectable("#OC-104 · Medifarma", "Recibido completo · S/ 640.00", false, false)
                    MiniItemSelectable("#OC-099 · FarmaSur", "Cancelado", false, false)
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (paso == 2) 1.dp else 0.5.dp, if (paso == 2) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Orden #OC-108 · Droguería Salud", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Text("Factura vinculada: F001-00421 · Crédito 30d", color = EstiloApple.textoSecundario, fontSize = 9.5.sp)
                        }
                        Surface(shape = CircleShape, color = EstiloApple.ambar.copy(alpha = 0.14f)) {
                            Text("Recibido parcial", color = EstiloApple.ambar, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                    HorizontalDivider(color = EstiloApple.bordeTarjeta, thickness = 0.5.dp)
                    MiniLineaDetalle("Amoxicilina 500 mg", "10 / 12 cajas · Lote L26-99A · Vence 11/2028")
                    MiniLineaDetalle("Paracetamol 500 mg", "5 / 5 blísters · Lote L26-41C · Vence 08/2028")
                    MiniLineaDetalle("Faltante pendiente", "2 cajas por completar o cerrar con ajuste")
                    Spacer(Modifier.weight(1f))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Total recibido ingresado", color = EstiloApple.textoSecundario, fontSize = 10.sp)
                        Text("S/ 305.00", color = EstiloApple.textoTitulo, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}

/* ──────────────── 6A. COMPRAS -> FACTURAS, ALERTAS, PRÓRROGA Y REGISTRAR PAGO (PanelRegistrarPago) ──────────────── */

@Composable
internal fun DemoPantallaComprasFacturasPagar(paso: Int, tap: Boolean) {
    val abrePanelPago = paso == 2
    val pagoConfirmado = paso == 2 && tap

    ShellComprasMini(tabActiva = 3) {
        AnimatedContent(
            targetState = abrePanelPago,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
            label = "panel_pago_factura",
            modifier = Modifier.fillMaxSize()
        ) { pagando ->
            if (!pagando) {
                Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoTarjeta, modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("SALDO POR PAGAR", color = EstiloApple.textoMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Text("S/ 305.00", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.rojo.copy(alpha = 0.09f), modifier = Modifier.weight(1f)) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text("ALERTAS DE VENCIMIENTO", color = EstiloApple.rojo, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                Text("1 vencida · 1 por vencer", color = EstiloApple.rojo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.38f).fillMaxHeight()) {
                            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                MiniItemSelectable("F001-00421 · Salud SAC", "Por vencer en 3 días · S/ 305", true, paso == 0)
                                MiniItemSelectable("F001-00389 · Medifarma", "Vencida hace 2 días · S/ 410", false, false)
                            }
                        }
                        Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                            Column(modifier = Modifier.padding(11.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text("F001-00421 · Por vencer", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        Surface(shape = RoundedCornerShape(7.dp), color = if (paso == 1 && tap) EstiloApple.acento.copy(alpha = 0.16f) else EstiloApple.fondoPista, border = if (paso == 1) BorderStroke(1.dp, EstiloApple.acento) else null) {
                                            Text(if (paso == 1 && tap) "Prorrogada +15d ✓" else "Prorrogar", color = if (paso == 1) EstiloApple.acento else EstiloApple.textoTitulo, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                        }
                                    }
                                    MiniLineaDetalle("Total S/ 305.00 · Abonado S/ 0.00", "Saldo: S/ 305.00")
                                    MiniLineaDetalle("Vencimiento actual", if (paso == 1 && tap) "10/01/2027 (extendido)" else "26/12/2026")
                                }
                                Surface(shape = CircleShape, color = EstiloApple.acento, modifier = Modifier.align(Alignment.End)) {
                                    Text("Registrar pago", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                // Réplica exacta de PanelRegistrarPago (3 tarjetas resumen + Métodos Apple Pay + Recibo vivo + Confirmar pago)
                Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("<  Registrar pago · F001-00421", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniCampoCompra("Factura", "S/ 305.00", false, Modifier.weight(1f))
                            MiniCampoCompra("Abonado", "S/ 0.00", false, Modifier.weight(1f))
                            MiniCampoCompra("Saldo", if (pagoConfirmado) "S/ 155.00 ✓" else "S/ 305.00", false, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Surface(shape = RoundedCornerShape(11.dp), color = EstiloApple.fondoPista, modifier = Modifier.weight(0.52f).fillMaxHeight()) {
                                Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("MÉTODO DE PAGO", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                    MiniItemSelectable("Transferencia BCP", "Abono hoy: S/ 150.00 · Op #88412", true, true)
                                    MiniItemSelectable("Efectivo de tienda", "Disponible", false, false)
                                }
                            }
                            Surface(shape = RoundedCornerShape(11.dp), color = EstiloApple.fondoPista, modifier = Modifier.weight(0.48f).fillMaxHeight()) {
                                Column(modifier = Modifier.padding(10.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text("RECIBO EN VIVO", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                        MiniLineaDetalle("Abonas hoy", "S/ 150.00")
                                        MiniLineaDetalle("Saldo restante", "S/ 155.00")
                                    }
                                    Surface(shape = CircleShape, color = if (pagoConfirmado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (pagoConfirmado) "Pago registrado ✓" else "Confirmar pago", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 6B. COMPRAS -> NOTA DE CRÉDITO (DialogoNotaCredito REAL) ──────────────── */

@Composable
internal fun DemoPantallaComprasFacturasNotaCredito(paso: Int, tap: Boolean) {
    val abreNota = paso >= 1 || (paso == 0 && tap)
    val aplicada = paso == 2 && tap

    ShellComprasMini(tabActiva = 3) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Fondo real PanelDetalleFactura
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text("Factura F001-00421 · Droguería Salud S.A.C.", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(shape = CircleShape, color = EstiloApple.acento.copy(alpha = 0.14f), border = BorderStroke(1.dp, EstiloApple.acento)) {
                            Text("Nota de crédito", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                        }
                    }
                }
            }

            // Réplica centrada de DialogoNotaCredito (~560dp sheet Apple)
            androidx.compose.animation.AnimatedVisibility(
                visible = abreNota,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(1.dp, if (aplicada) EstiloApple.verde else EstiloApple.acento), shadowElevation = 12.dp, modifier = Modifier.width(380.dp)) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Nota de Crédito · F001-00421", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                Surface(shape = RoundedCornerShape(6.dp), color = EstiloApple.fondoTarjeta, modifier = Modifier.weight(1f)) {
                                    Text("Por producto", color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 4.dp))
                                }
                                Text("Ajuste general", color = EstiloApple.textoSecundario, fontSize = 9.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).padding(vertical = 4.dp))
                            }
                        }
                        Surface(shape = RoundedCornerShape(9.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Amoxicilina 500 mg (S/ 28 c/u)", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                                Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
                                    Text(" −  2 Cajas  + ", color = EstiloApple.acento, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniCampoCompra("N° Nota Crédito", "NC01-00018", false, Modifier.weight(0.95f))
                            MiniCampoCompra("Motivo SUNAT", "Devolución por merma", false, Modifier.weight(1.1f))
                        }
                        MiniLineaDetalle("Monto acreditado", "− S/ 56.00 (rebaja saldo a S/ 249.00)")
                        Surface(shape = CircleShape, color = if (aplicada) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.fillMaxWidth()) {
                            Text(if (aplicada) "Nota de crédito aplicada ✓" else "Aplicar nota de crédito", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 6C. COMPRAS -> ANULAR FACTURA (DialogoAnularFactura REAL) ──────────────── */

@Composable
internal fun DemoPantallaComprasFacturasAnular(paso: Int, tap: Boolean) {
    val abreAnular = paso >= 1 || (paso == 0 && tap)
    val anulada = paso == 2 && tap

    ShellComprasMini(tabActiva = 3) {
        Box(modifier = Modifier.fillMaxSize()) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Factura F001-00421 · Droguería Salud S.A.C.", color = EstiloApple.textoTitulo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Surface(shape = CircleShape, color = if (anulada) EstiloApple.rojo.copy(alpha = 0.14f) else EstiloApple.fondoPista) {
                            Text(if (anulada) "ANULADA ✓" else "Pendiente", color = if (anulada) EstiloApple.rojo else EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                        Surface(shape = CircleShape, color = EstiloApple.rojo.copy(alpha = 0.10f), border = BorderStroke(1.dp, EstiloApple.rojo)) {
                            Text("Anular", color = EstiloApple.rojo, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                        }
                    }
                }
            }

            // Réplica exacta de DialogoAnularFactura.kt (mosaico motivos, inventario, destino dinero y botón rojo Anular factura)
            androidx.compose.animation.AnimatedVisibility(
                visible = abreAnular && !anulada,
                enter = fadeIn(tween(220)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Surface(shape = RoundedCornerShape(16.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(1.dp, EstiloApple.rojo.copy(alpha = 0.6f)), shadowElevation = 12.dp, modifier = Modifier.width(400.dp)) {
                    Column(modifier = Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Anular factura F001-00421", color = EstiloApple.rojo, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            Text("Total S/ 305 · Pagado S/ 150", color = EstiloApple.textoSecundario, fontSize = 9.sp)
                        }
                        Text("MOTIVO DE ANULACIÓN", color = EstiloApple.textoMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Surface(shape = RoundedCornerShape(7.dp), color = EstiloApple.rojo.copy(alpha = 0.14f), border = BorderStroke(0.9.dp, EstiloApple.rojo), modifier = Modifier.weight(1f)) {
                                Text("Me equivoqué al registrarla", color = EstiloApple.rojo, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(6.dp))
                            }
                            Surface(shape = RoundedCornerShape(7.dp), color = EstiloApple.fondoPista, modifier = Modifier.weight(1f)) {
                                Text("Está duplicada", color = EstiloApple.textoSecundario, fontSize = 8.5.sp, modifier = Modifier.padding(6.dp))
                            }
                        }
                        Text("INVENTARIO Y DESTINO DE S/ 150 PAGADOS", color = EstiloApple.textoMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Surface(shape = CircleShape, color = EstiloApple.verde.copy(alpha = 0.14f), border = BorderStroke(0.9.dp, EstiloApple.verde)) {
                                Text("Saldo a favor", color = EstiloApple.verde, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                            Surface(shape = CircleShape, color = EstiloApple.fondoPista) {
                                Text("Devolución recibida", color = EstiloApple.textoSecundario, fontSize = 8.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                            Surface(shape = CircleShape, color = EstiloApple.fondoPista) {
                                Text("Pérdida", color = EstiloApple.textoSecundario, fontSize = 8.5.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        Surface(shape = CircleShape, color = EstiloApple.rojo, modifier = Modifier.fillMaxWidth()) {
                            Text("Anular factura", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 8.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── 7. COMPRAS -> SALDO A FAVOR (DINERO QUE NOS DEBE EL PROVEEDOR) ──────────────── */

@Composable
internal fun DemoPantallaComprasSaldoFavor(paso: Int, tap: Boolean) {
    val aplicado = paso == 2 && tap

    ShellComprasMini(tabActiva = 2) {
        Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.38f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("PROVEEDORES", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.acento.copy(alpha = 0.12f), border = BorderStroke(if (paso == 0) 1.dp else 0.4.dp, EstiloApple.acento), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("Droguería Salud S.A.C.", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Surface(shape = CircleShape, color = EstiloApple.verde.copy(alpha = 0.16f)) {
                                Text(if (aplicado) "Saldo a favor: S/ 0.00" else "Nos debe: S/ 120.00 ✓", color = EstiloApple.verde, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }
                    MiniItemSelectable("Medifarma Distrib.", "Sin saldo pendiente", false, false)
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.62f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(12.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.verde.copy(alpha = 0.10f), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("SALDO A FAVOR VIGENTE", color = EstiloApple.verde, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                                    Text(if (aplicado) "S/ 0.00 · Aplicado a factura ✓" else "S/ 120.00 a nuestro favor", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                                Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta) {
                                    Text("Historial", color = EstiloApple.textoSecundario, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                                }
                            }
                        }

                        Text("NOTAS Y DEVOLUCIONES DISPONIBLES", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                        MiniLineaDetalle("Nota NC-0041 · Devolución blister", if (aplicado) "Consumido ✓" else "Disponible: S/ 80.00")
                        MiniLineaDetalle("Nota NC-0044 · Faltante F001-390", if (aplicado) "Consumido ✓" else "Disponible: S/ 40.00")
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = CircleShape, color = if (aplicado) EstiloApple.verde else EstiloApple.acento, modifier = Modifier.weight(1.2f)) {
                            Text(if (aplicado) "Descontado en factura ✓" else "Aplicar a factura", color = Color.White, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp))
                        }
                        Surface(shape = CircleShape, color = EstiloApple.fondoPista, modifier = Modifier.weight(1f)) {
                            Text("Registrar reembolso", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

/* ──────────────── SHELLS & HELPERS COMPARTIDOS ──────────────── */

@Composable
private fun PantallaBandejaPorRecibir(badge: String, orden: String, detalle: String) {
    ShellComprasMini(tabActiva = 0) {
        Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Pedidos · Bandeja Por recibir", color = EstiloApple.textoTitulo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = CircleShape, color = EstiloApple.acento.copy(alpha = 0.12f)) {
                        Text(badge, color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
                Surface(shape = RoundedCornerShape(11.dp), color = EstiloApple.fondoPista, border = BorderStroke(1.dp, EstiloApple.acento), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(orden, color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text(detalle, color = EstiloApple.textoSecundario, fontSize = 9.5.sp)
                        }
                        Surface(shape = CircleShape, color = EstiloApple.acento) {
                            Text("Ingresar mercadería", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecepcionFrameFiel(
    paso: Int,
    subtituloTop: String,
    badgeDerecha: String,
    colorBadge: Color,
    resaltarMatriz: Boolean,
    panelDerechoContenido: @Composable () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado).padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("<  Recepción · $subtituloTop", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Surface(shape = CircleShape, color = colorBadge.copy(alpha = 0.14f)) {
                Text(badgeDerecha, color = colorBadge, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
            }
        }

        Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(if (resaltarMatriz) 1.dp else 0.5.dp, if (resaltarMatriz) EstiloApple.acento else EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.56f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PRODUCTOS RECIBIDOS (CANTIDAD, LOTE Y COSTO)", color = EstiloApple.textoMuted, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Amoxicilina 500 mg", color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                Text("Lote y fecha obligatorios", color = EstiloApple.acento, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                MiniCampoCompra("Lote", "L26-99A", resaltarMatriz, Modifier.weight(1f))
                                MiniCampoCompra("Vence", "11/2028", false, Modifier.weight(0.85f))
                                MiniCampoCompra("Costo", "S/ 28.00", false, Modifier.weight(0.85f))
                            }
                        }
                    }
                    Surface(shape = RoundedCornerShape(10.dp), color = EstiloApple.fondoPista, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(9.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Paracetamol 500 mg", color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                            Text("Lote L26-41C · Vence 08/2028", color = EstiloApple.textoSecundario, fontSize = 8.5.sp)
                        }
                    }
                }
            }

            Surface(shape = RoundedCornerShape(14.dp), color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), modifier = Modifier.weight(0.44f).fillMaxHeight()) {
                Column(modifier = Modifier.padding(11.dp).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                    panelDerechoContenido()
                }
            }
        }
    }
}

@Composable
private fun CabeceraLiquidacionConSin(conFactura: Boolean) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("Liquidación", color = EstiloApple.textoTitulo, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista) {
            Row(modifier = Modifier.padding(2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Surface(shape = RoundedCornerShape(6.dp), color = if (!conFactura) EstiloApple.fondoTarjeta else Color.Transparent) {
                    Text("Sin factura", color = if (!conFactura) EstiloApple.textoTitulo else EstiloApple.textoSecundario, fontSize = 8.5.sp, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                }
                Surface(shape = RoundedCornerShape(6.dp), color = if (conFactura) EstiloApple.fondoTarjeta else Color.Transparent) {
                    Text("Con factura", color = if (conFactura) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                }
            }
        }
    }
}

@Composable
private fun ShellInventarioMini(contenido: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        MiniSidebarLateral(activoIdx = 1)
        Box(modifier = Modifier.weight(1f).fillMaxHeight().padding(10.dp)) { contenido() }
    }
}

@Composable
private fun ShellComprasMini(tabActiva: Int, contenido: @Composable () -> Unit) {
    Row(modifier = Modifier.fillMaxSize().background(EstiloApple.fondoAgrupado)) {
        MiniSidebarLateral(activoIdx = 2)
        Column(modifier = Modifier.weight(1f).fillMaxHeight().padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = EstiloApple.fondoTarjeta, border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)) {
                Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    listOf("Pedidos", "Historial", "Proveedores", "Facturas").forEachIndexed { idx, txt ->
                        val act = idx == tabActiva
                        Surface(shape = CircleShape, color = if (act) EstiloApple.fondoPista else Color.Transparent) {
                            Text(txt, color = if (act) EstiloApple.textoTitulo else EstiloApple.textoSecundario, fontSize = 9.5.sp, fontWeight = if (act) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) { contenido() }
        }
    }
}

@Composable
private fun MiniSidebarLateral(activoIdx: Int) {
    val iconos = listOf(FeatherIcons.ShoppingCart, FeatherIcons.Package, FeatherIcons.Truck, FeatherIcons.Users, FeatherIcons.Settings)
    Column(
        modifier = Modifier.width(36.dp).fillMaxHeight().background(EstiloApple.fondoTarjeta).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(modifier = Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(EstiloApple.acento))
        Spacer(modifier = Modifier.height(2.dp))
        iconos.forEachIndexed { idx, ico ->
            val act = idx == activoIdx
            Box(modifier = Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(if (act) EstiloApple.acento.copy(alpha = 0.14f) else Color.Transparent), contentAlignment = Alignment.Center) {
                Icon(ico, null, tint = if (act) EstiloApple.acento else EstiloApple.textoMuted, modifier = Modifier.size(11.dp))
            }
        }
    }
    Box(modifier = Modifier.width(0.5.dp).fillMaxHeight().background(EstiloApple.bordeTarjeta))
}

@Composable
private fun MiniCampoCompra(etiqueta: String, valor: String, resaltado: Boolean, modifier: Modifier = Modifier) {
    Surface(shape = RoundedCornerShape(8.dp), color = EstiloApple.fondoPista, border = if (resaltado) BorderStroke(1.dp, EstiloApple.acento) else null, modifier = modifier) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
            Text(etiqueta, color = EstiloApple.textoMuted, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(valor, color = EstiloApple.textoTitulo, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun MiniItemSelectable(titulo: String, subtitulo: String, seleccionado: Boolean, resaltado: Boolean) {
    Surface(shape = RoundedCornerShape(9.dp), color = if (seleccionado) EstiloApple.acento.copy(alpha = 0.12f) else EstiloApple.fondoPista, border = if (resaltado) BorderStroke(0.9.dp, EstiloApple.acento) else null, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(titulo, color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitulo, color = if (seleccionado) EstiloApple.acento else EstiloApple.textoSecundario, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun MiniLineaDetalle(clave: String, valor: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(clave, color = EstiloApple.textoSecundario, fontSize = 9.5.sp)
        Text(valor, color = EstiloApple.textoTitulo, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
