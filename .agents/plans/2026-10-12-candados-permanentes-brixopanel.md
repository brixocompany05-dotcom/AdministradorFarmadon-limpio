## Plan: candados de comprobante permanentes en BrixoPanel

Alcance de mi revisión: zona de pagos del panel (bandeja, aprobación, observación, historial y candados) más su acople con Farmadon. No revisé el resto del panel.

## Goal

Que un comprobante y un Nº de operación aprobados no puedan volver a aprobarse nunca, según tu regla (número y ticket únicos para siempre, historial permanente). Base de datos vacía: sin migración.

## Success Criteria

- La misma constancia no se puede aprobar dos veces, sin límite de tiempo.
- El mismo Nº de operación de la misma farmacia no se puede validar dos veces, sin límite de tiempo.
- El panel compila limpio y ningún otro candado cambia de comportamiento.

## Approach

No escribir vencimiento en los candados nuevos. Las revisiones ya tratan "sin vencimiento" como permanente (misma convención de `LockIdempotente.kt`), así que el cambio mínimo es dejar de guardar `expireAt`. Verificado: ningún limpiador borra candados, el archivo `.bak` es copia vieja no compilada, y la ventana de 7 días coincide en ambos proyectos (no se toca).

## Steps

1. Releer `clientes/datos/PagosRepository.kt` aprobación (`:73`-`:314`) y `clientes/datos/LockIdempotente.kt` (convención de referencia).
2. Quitar `"expireAt" to expireTtl()` de las dos escrituras de candado (`:240`-`:261`). Dejar el resto igual.
3. Borrar `expireTtl()` (`:434`-`:435`), que queda sin uso. No tocar las revisiones (`:106`-`:129`): ya tratan la falta de vencimiento como permanente.
4. Actualizar el comentario de idempotencia (`:100`-`:113`) para que diga que los candados no vencen.
5. Compilar el panel limpio y correr sus pruebas unitarias existentes.
6. Prueba funcional: aprobar una constancia de prueba dos veces (la segunda debe fallar con "ya fue procesada"); reportar el mismo Nº de operación en otra constancia e intentar aprobar (debe fallar con número ya validado).

No tocar: el `.bak`, los otros candados con vencimiento (`processed_requests` y demás), Farmadon ni la ventana de 7 días.

## Validation Plan

- Compilación del panel sin errores ni avisos nuevos.
- Pruebas unitarias del panel en verde.
- Las dos pruebas funcionales del paso 6 con el mensaje de rechazo esperado. La de mayor riesgo es la del Nº duplicado: confirma que el candado por operación quedó armado.

## Risks / Open Questions

- Si algún día un banco reciclara un número, el candado permanente lo frenaría: es lo que tu regla ordena (el agente decide esos casos).
- Los candados se acumulan para siempre: son documentos mínimos y no hay limpiador que los toque.
- Open questions: None.
