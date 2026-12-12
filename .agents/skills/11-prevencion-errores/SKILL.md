---
name: 11-prevencion-errores
description: Diseña flujos que previenen errores, guían a la persona y dejan recuperación clara. Úsala cuando una acción pueda duplicarse, perder trabajo, producir una decisión equivocada o dejar estados confusos.
---

# 11 — Prevención de Errores y Guía del Sistema (R28)

## Regla madre
Anticipar antes de castigar. Si el sistema ya conoce un límite, conflicto o consecuencia, debe mostrarlo y prevenir el error antes de que la persona pulse confirmar. Cuando algo falla, solo tres causas son errores operativos aceptables (R28); cualquier otro fallo es un defecto del sistema que se corrige en la causa raíz y jamás se tapa con "Ocurrió un error, intenta de nuevo".

---

## 1. Estímulos y Frenos Automáticos
Si al diseñar, programar o revisar detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un `catch (e: Exception)` muestra "Ocurrió un error, intenta de nuevo" o ofrece botón Reintentar para un `NullPointerException`, dato inválido o regla rota | **STOP (R28).** Eso es un defecto, no un error operativo. Corrígelo en la causa raíz (validación previa, modelo o transacción) y nunca lo disfraces de reintentable. |
| Un defecto de código o de Security Rules se muestra al usuario como "Sin conexión" o "Permiso denegado" | **PROHIBIDO.** La causa debe ser real y verificada. Si el usuario debería tener permiso o sesión válida, corrige el bug o la configuración. |
| Un botón de acción principal está deshabilitado (`enabled = false`) sin explicar visiblemente por qué | **EXPLICA EN EL LUGAR.** Todo bloqueo por regla de negocio o falta de dato debe mostrar el motivo concreto en el campo, panel o junto al botón afectado. |
| Pides diálogo "¿Estás seguro?" para cobrar, guardar, avanzar o editar un campo normal | **ELIMINA LA FRICCIÓN.** Las confirmaciones se reservan exclusivamente para acciones destructivas o irreversibles. |
| Un bloque `catch` silencia una excepción, devuelve `false`/`emptyList()` o atrapa `CancellationException` | **REPARA EL CATCH.** Relanza siempre `CancellationException`, registra la causa técnica íntegra en logs y entrega un resultado honesto al flujo. |
| Se crea una alerta, tarea o pendiente en BD antes de confirmar que la acción física/negocio ocurrió | **PROHIBIDO.** Nunca generes tareas, notificaciones ni pendientes fantasma si la operación origen falló o no ocurrió. |
| Se añade un paso extra de validación o modal "por miedo" que no reduce un riesgo real | **SIMPLIFICA.** Prevenir es dar contexto a tiempo, no acumular trabas burocráticas. |

---

## 2. Regla R28 — Los Únicos Tres Errores Operativos Aceptables
A la persona solo pueden llegar como error operativo (con salida de recuperación/reintento) estas 3 causas reales verificadas:

| Causa operativa (R28) | Qué hace el sistema | Salida obligatoria para la persona |
| :--- | :--- | :--- |
| 1. Internet caído / sin conexión | Conserva el borrador escrito y el mismo `operationId`. | Explicar falta de conexión y ofrecer Reintentar (indicando qué se reintenta, sin duplicar). |
| 2. Sesión cerrada, vencida o revocada | Conserva el trabajo seguro en borrador local. | Pedir volver a iniciar sesión sin perder lo avanzado. |
| 3. Permiso denegado real (el rol genuinamente no tiene acceso) | Mantiene el estado sin corromper datos. | Explicar qué permiso falta y a quién solicitarlo. |

**Regla dura contra defectos disfrazados**
Todo lo demás es un defecto: datos inválidos que llegaron al servidor, `null` inesperados, documento inexistente, estado inconsistente, índice faltante, fallo de deserialización o conflicto no manejado.

- **Cero "Reintentar" falso:** Si pulsar Reintentar no puede resolver la causa por sí solo, el botón está prohibido: hay un defecto pendiente que debe corregirse en código, validación previa, transacción o reglas.

---

## 3. Prevención Proactiva (Antes del Error)
Antes de implementar cualquier acción importante, responder y resolver en diseño:

- **¿Qué vuelve inválida o peligrosa esta acción?** ➔ Validarlo en vivo antes de permitir confirmar.
- **¿Qué ya sabe el sistema?** ➔ Mostrar stock real, saldo, vencimiento, consecuencias y cálculos automáticos justo en el punto de decisión (la persona decide, nunca hace cuentas a mano).
- **¿La decisión depende de un dato cambiante?** ➔ Verificar frescura justo antes de aplicarla en el servidor (08 / 09).
- **¿Es destructiva o irreversible?**
  - **Sí** (anular venta, revertir dinero, eliminar registro, descartar formulario con datos escritos) ➔ Confirmación clara indicando la consecuencia exacta.
  - **No** (cobrar, guardar borrador, sumar ítem, corregir en borrador) ➔ Sin diálogo "¿Estás seguro?".

---

## 4. Contrato de Flujo Guiado y Visibilidad
En toda pantalla o flujo, la persona debe saber sin adivinar:

- Qué está haciendo (contexto y título claro).
- Qué falta completar (campos requeridos marcados y validación en sitio).
- Qué va a cambiar (resumen verificado de montos, stock o estado antes de confirmar).
- Cómo confirmar (acción principal evidente y única).
- Cómo cancelar o volver (salida segura sin perder trabajo por accidente).
- Qué ocurrió después (resultado visible y honesto: estado actualizado, rastro real y siguiente paso habilitado).

**Reglas de bloqueo y éxito visible**

- **Bloqueo en el lugar:** Si una regla de negocio, duplicado o conflicto invalida la acción, el aviso aparece exactamente en el campo, fila o botón afectado — nunca en silencio ni con texto técnico.
- **Éxito demostrable:** No basta con que el código termine sin excepciones; la interfaz debe reflejar el cambio confirmado (estado nuevo visible, aviso breve o documento actualizado).
- **Cero tareas fantasma:** No crear alertas, recordatorios ni pendientes de seguimiento si la operación real que los justifica nunca se asentó.

---

## 5. Contrato de Captura Honesta de Errores (Kotlin)
Todo bloque `try/catch` en la capa de lógica o datos cumple tres obligaciones simultáneas: preservar cancelación, registrar diagnóstico técnico y devolver resultado honesto R28.

```kotlin
sealed interface ResultadoAccion<out T> {
    data class Exito<T>(val dato: T) : ResultadoAccion<T>
    data class ErrorOperativoR28(val causa: CausaR28, val mensajeUsuario: String, val accionSugerida: String) : ResultadoAccion<Nothing>
    data class DefectoSistema(val codigoTecnico: String, val mensajeSeguro: String) : ResultadoAccion<Nothing>
}

enum class CausaR28 { SIN_CONEXION, SESION_INVALIDA, PERMISO_DENEGADO }

suspend inline fun <T> ejecutarConHonestidadR28(
    etiquetaLog: String,
    clasificarOperativo: (Throwable) -> ResultadoAccion.ErrorOperativoR28?,
    bloque: () -> T
): ResultadoAccion<T> {
    return try {
        ResultadoAccion.Exito(bloque())
    } catch (e: CancellationException) {
        // Obligatorio: nunca silenciar cancelaciones de corrutinas
        throw e
    } catch (e: Throwable) {
        // 1. El programador conserva la traza real completa
        Log.e(etiquetaLog, "Fallo en operación: ${e.message}", e)

        // 2. Si es una de las 3 causas reales R28, devolver salida operativa honesta
        clasificarOperativo(e)
            // 3. Todo lo demás es defecto: nunca disfrazar de "sin conexión" ni ofrecer Reintentar falso
            ?: ResultadoAccion.DefectoSistema(
                codigoTecnico = e::class.simpleName ?: "ERROR_INTERNO",
                mensajeSeguro = "No se pudo completar la operación por un problema interno. Reporta el código al soporte."
            )
    }
}
```

---

## 6. Fronteras entre Skills (Cero Solapamiento)
- Opciones imposibles eliminadas desde el selector y límites de negocio ➔ `05-reglas-negocio-producto`.
- Mapeo exacto de `FirebaseFirestoreException.Code` a R28 ➔ `08-firebase-android`.
- Prevención de doble envío, `operationId` y carreras entre terminales ➔ `09-blindaje-concurrencia`.
- Matriz de los 6 estados post-mutación, cierre de diálogos y botón Atrás ➔ `10-estado-post-mutacion`.
- Precarga, borradores locales automáticos, sumadores y cero fricción ➔ `14-ahorro-trabajo-usuario` (R33).

---

## 7. Gate de Auditoría Pre-Entrega
Antes de dar por terminado cualquier flujo, comprobar con evidencia real:

- [ ] **R28 estricto:** Solo internet, sesión o permiso denegado muestran salida operativa/reintentable; cualquier otro fallo está prevenido o corregido en la causa raíz.
- [ ] **Cero disfraces:** Ningún defecto técnico se presenta como "Sin conexión", lista vacía ni éxito simulado.
- [ ] **Catch honesto:** Todo catch relanza `CancellationException`, registra el error técnico completo y entrega mensaje + siguiente paso real.
- [ ] **Bloqueo visible:** Todo botón o campo bloqueado por regla de negocio explica claramente el motivo en el lugar afectado.
- [ ] **Confirmación proporcional:** Solo acciones destructivas o irreversibles piden confirmación; cero diálogos "¿Estás seguro?" en tareas normales.
- [ ] **Cero rastros fantasma:** Si la acción no se concretó, no se crearon alertas, tareas ni pendientes falsos.
