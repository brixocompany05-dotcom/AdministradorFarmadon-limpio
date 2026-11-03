## Plan: corrección cómoda en BrixoPanel (selector fijo + Antes/Ahora)

Se ejecuta en el proyecto BrixoPanel (aquí la escritura está bloqueada). Farmadon ya escribe `numeroOperacionAnterior` en cada corrección.

Estado: cambios 1-4 aplicados por otro agente y verificados por lectura. Pendiente: verificación en app (pasos manuales abajo).

## Goal

Que observar sea elegir un motivo fijo de una lista (sin texto libre) y que el agente vea qué número cambió al revalidar, sin tocar la lógica de aprobar ni observar.

## Success Criteria

- El agente elige un motivo de la lista fija; sin elección el envío sigue bloqueado.
- Ante una corrección, la tarjeta muestra "ANTES: OP-X → AHORA: OP-Y"; en correcciones viejas sin ese dato, la fila se oculta sola.
- El panel compila limpio; aprobar y observar funcionan igual que antes.

## Approach

Selector de un toque sobre la lista que define BRIXO. Los chips escriben la elección en la misma variable que antes guardaba el texto, así que la validación (obligatorio) y el envío no cambian: cero cambio de lógica. El Antes/Ahora lee el dato que Farmadon ya guarda.

## Steps

1. Modelo (`clientes/datos/modelo/SolicitudPago.kt`): agregar `numeroOperacionAnterior: String = ""` junto a `comprobanteUrlAnterior`. APLICADO.
2. Mapa (`clientes/datos/ClientesMappers.kt`, `toSolicitudPago`): leer `numeroOperacionAnterior` con vacío por defecto. APLICADO.
3. Tarjeta (`clientes/ui/componentes/SolicitudPagoSubsanacionCard.kt`): fila "ANTES → AHORA" visible solo si hay número anterior distinto del actual. APLICADO.
4. Diálogo (`clientes/ui/componentes/ObservarPagoDialog.kt`): convertir los chips en selector fijo obligatorio — quitar el campo de texto libre, renombrar la lista a `MOTIVOS_OBSERVACION`, elegir/deseleccionar a un toque. APLICADO.
5. Compilar el panel limpio y correr sus pruebas existentes.

No tocar: repositorio de pagos, ViewModel, `.bak`, Farmadon ni otros candados.

## Validation Plan

- Compilación sin errores ni avisos nuevos.
- Observar: sin elegir motivo el botón sigue bloqueado; al elegir uno se habilita; el motivo enviado es exactamente el elegido.
- Corregir número desde Farmadon: aparece Antes/Ahora; corrección vieja: fila oculta. Este es el paso de mayor riesgo: confirma que el dato cruza proyectos.
- Aprobar y observar una constancia de prueba: igual que antes.

## Risks / Open Questions

- Ningún riesgo de datos: los cambios son lectura y UI; las escrituras no se tocan.
- La lista fija de motivos la confirma el dueño (ver pregunta al cierre).
- Open questions: lista final de motivos.
