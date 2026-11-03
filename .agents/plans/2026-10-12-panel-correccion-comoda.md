## Hoja de ejecución: corrección cómoda en BrixoPanel

La escritura directa al proyecto BrixoPanel está bloqueada desde esta sesión.
Cambios 1-4 ya aplicados por otro agente y verificados por lectura.
Pendiente: verificación en app (abajo).

## Cambios 1-3 — APLICADOS Y VERIFICADOS

- Modelo `clientes/datos/modelo/SolicitudPago.kt`: campo `numeroOperacionAnterior` presente (:31).
- Mapa `clientes/datos/ClientesMappers.kt`: lectura del campo presente (:178).
- Tarjeta `clientes/ui/componentes/SolicitudPagoSubsanacionCard.kt`: fila Antes/Ahora presente (:94-:98).
- Diálogo `clientes/ui/componentes/ObservarPagoDialog.kt`: lista y chips presentes (:23-:70). Falta convertirlos en selector fijo (abajo).

## Cambio 4 — Diálogo: selector fijo obligatorio (APLICADO Y VERIFICADO)

Archivo: `app/src/main/java/com/brixo/panel/clientes/ui/componentes/ObservarPagoDialog.kt`

4a. Buscar:
```
/**
 * Motivos frecuentes de observación. Al tocar uno se escribe solo en el campo;
 * el agente puede ajustarlo antes de enviar.
 */
private val MOTIVOS_RAPIDOS_OBSERVACION = listOf(
    "El número de operación no coincide",
    "El banco no coincide con la operación",
    "El pago no llegó al banco"
)
```

Reemplazar por:
```
/**
 * Motivos fijos de observación. El agente elige uno obligatoriamente; sin texto
 * libre. La lista la define BRIXO: no se agregan motivos por iniciativa propia.
 */
private val MOTIVOS_OBSERVACION = listOf(
    "El número de operación no coincide",
    "El banco no coincide con la operación",
    "El pago no llegó al banco"
)
```

4b. Buscar:
```
                Text(
                    text = "Indica la razón por la cual no se puede validar este pago. La botica recibirá esta explicación en su tablet:",
                    style = ty.caption.copy(color = BrixoColors.BrixoGrayLight)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MOTIVOS_RAPIDOS_OBSERVACION.forEach { razon ->
                        FilterChip(
                            selected = motivoObservacion == razon,
                            onClick = { motivoObservacion = razon },
                            label = { Text(razon, fontSize = 12.sp) }
                        )
                    }
                }
                OutlinedTextField(
                    value = motivoObservacion,
                    onValueChange = { motivoObservacion = it },
                    label = { Text("Motivo de observación") },
                    placeholder = { Text("Ej: Número de operación no figura en cuenta BCP") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = BrixoColors.BrixoWhite,
                        unfocusedTextColor = BrixoColors.BrixoWhite,
                        focusedBorderColor = BrixoColors.StatusPending,
                        unfocusedBorderColor = BrixoColors.BrixoBorderSubtle
                    )
                )
```

Reemplazar por:
```
                Text(
                    text = "Selecciona el motivo por el cual no se puede validar este pago. La botica recibirá esta explicación en su tablet:",
                    style = ty.caption.copy(color = BrixoColors.BrixoGrayLight)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MOTIVOS_OBSERVACION.forEach { razon ->
                        FilterChip(
                            selected = motivoObservacion == razon,
                            onClick = { motivoObservacion = if (motivoObservacion == razon) "" else razon },
                            label = { Text(razon, fontSize = 12.sp) }
                        )
                    }
                }
```

Notas: la lógica de envío y el bloqueo sin motivo NO se tocan (siguen valiendo igual: elegido = texto, vacío = bloqueado). No sobra ningún import (todo es comodín o sigue en uso).

## Verificación del ejecutor

- Compilar el panel limpio (`gradlew.bat :app:compileDebugKotlin`) sin avisos nuevos.
- Observar sin elegir: botón bloqueado. Elegir un motivo: se habilita y el motivo enviado es exactamente el elegido. Tocar el elegido otra vez lo suelta.
- Corregir desde Farmadon cambiando el número: la tarjeta del panel muestra "ANTES: OP-X → AHORA: OP-Y". En correcciones viejas sin ese dato, la fila se oculta sola.
- Aprobar y observar siguen funcionando igual (no se tocó su lógica).
