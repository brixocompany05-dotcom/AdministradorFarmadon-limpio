---
name: 13-cerebro-experiencia-ux
description: Autoridad de ergonomía emocional, comodidad universal (R29) y política de avisos no invasivos en Farmadon: tono sereno sin presión, separación entre toasts efímeros y avisos de ciclo con persistencia real de descarte, y preferencias personales editables sin comprometer seguridad.
---

# 13 — Cerebro de Experiencia y Comodidad Universal (UX · R29)

## Regla madre
La persona usa Farmadon para trabajar —vender, atender, cobrar—, no para sentirse vigilada ni apurada. Ningún aviso, color, sonido o flujo puede generar presión, vergüenza o fatiga ("otra vez esto"). La experiencia se diseña para cualquier rol, experiencia y tablet (R29), con tono tranquilo, cero persecución y salidas claras.

---

## 1. Estímulos y Frenos Automáticos
Si al diseñar o programar detectas cualquiera de estas señales, DETENTE y corrige de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un aviso de ciclo (ej. vencimiento de plan) guarda su estado "cerrado" solo en `remember { mutableStateOf(...) }` | **PERSISTE EL DESCARTE.** Al reiniciar o cambiar pantalla volvería a salir ("otra vez esto"). Guarda `usuarioId + avisoId + cicloId` en persistencia real (DataStore/BD). |
| Un aviso informativo operativo (ej. "Producto agregado") exige tocar «Entendido» para cerrarse | **AUTO-CIERRA (R33).** Los toasts operativos desaparecen solos en 3–4s. «Entendido» es exclusivo de avisos de ciclo o decisiones reales. |
| Un mensaje usa mayúsculas agresivas, signos de alarma (¡PAGUE YA! 🔴), culpa o amenaza | **REESCRIBE EN TONO SERENO.** Informa con calma en español neutro/claro y da una salida concreta ("Tu plan vence el 15 de octubre. Coordina tu renovación con BRIXO."). |
| Un aviso no crítico (plan próximo a vencer, novedad, recordatorio) abre un modal bloqueante sobre el POS | **DESBLOQUEA.** Usa un banner discreto descartable en un toque; nunca tapes ni interrumpas una venta en curso. |
| Un atajo, densidad o vista diseñada para un usuario experto se impone a toda la farmacia sin opción de ajuste | **CONVIERTE EN PREFERENCIA (R29).** Valor por defecto neutro y seguro para principiantes; ajuste personal editable y reversible por usuario. |
| Una preferencia personal intenta desactivar validaciones de caja, stock, vencimientos o confirmaciones destructivas | **BLOQUEA (R29).** Ninguna preferencia personal puede saltarse seguridad, duplicar operaciones ni alterar el significado de un dato. |
| Un aviso administrativo útil para la operación solo se muestra al dueño y deja a cajeros sin contexto | **VISIBILIDAD OPERATIVA.** Los avisos que afectan la operación diaria (ej. estado de plan o mantenimiento próximo) los ve también el personal de turno, con tono tranquilo. |

---

## 2. Regla R29 — Comodidad Universal y Preferencias Personales
El sistema debe funcionar igual de bien para una persona nueva en su primer turno y para una experta, en cualquier sede y tablet.

**Qué SÍ puede ser preferencia personal editable**
- Densidad visual (cómoda vs. compacta), tema visual, orden de vista de listas, sonido/vibración del escáner y atajos de teclado o mouse.
- **Requisitos obligatorios:** valor por defecto neutro y seguro, guardado por usuario (nunca pisando a toda la farmacia) y reversible en cualquier momento sin perder trabajo.

**Qué NUNCA es preferencia personal**
- Validaciones de dinero, stock, lotes, permisos o confirmaciones destructivas.
- Datos del negocio (costos, precios, moneda, reglas fiscales) o el significado de un estado.

---

## 3. Política de Avisos: 3 Tipos Exactos (Cero Contradicción con R33)
Todo mensaje en pantalla pertenece a una sola de estas categorías:

| Tipo de aviso | Ejemplos | Formato visual | Cierre y repetición |
| :--- | :--- | :--- | :--- |
| 1. Operativo efímero (Toast) | "Producto agregado", "Orden completa" | Toast discreto que no tapa controles | Se cierra solo en 3–4s o al tocar otra zona. Prohibido botón «Entendido» (`14-ahorro-trabajo-usuario`). |
| 2. Aviso de ciclo (Recordatorio) | "Tu plan vence el 15 de octubre. Coordina tu renovación con BRIXO." | Banner tranquilo no bloqueante | Se descarta en 1 toque con «Entendido» y se persiste (`usuarioId + avisoId + cicloId`). Prohibido volver a mostrarlo en ese ciclo. |
| 3. Bloqueo operativo real | Suscripción vencida, sesión revocada, sin permiso | Pantalla o panel dedicado, sereno | Explica la causa real y ofrece la salida exacta (renovar, iniciar sesión, pedir acceso). Nunca usa tono agresivo. |

**Reglas de redacción para todo aviso**
- **Informa, nunca regaña:** Español natural y respetuoso (sin modismos mezclados ni tecnicismos).
- **Causa + salida:** Siempre dice qué pasa y qué puede hacer la persona después.
- **Cero ruido repetitivo por bugs:** Un defecto técnico nunca se convierte en un banner o alerta repetitiva (R28).

---

## 4. Contrato Técnico de Persistencia de Avisos de Ciclo
Para garantizar la regla "nunca otra vez esto", todo aviso de ciclo debe modelarse con clave compuesta persistente:

```kotlin
/**
 * Clave inmutable que identifica un aviso descartado dentro de un ciclo natural
 * (ej. "renovacion_plan_2026_10") para un usuario concreto.
 */
data class MarcaAvisoVisto(
    val usuarioId: String,
    val avisoId: String,
    val cicloId: String
)

interface PreferenciasAvisosRepositorio {
    fun observarAvisosVistos(usuarioId: String): Flow<Set<String>> // formato: "$avisoId::$cicloId"
    suspend fun marcarComoVisto(marca: MarcaAvisoVisto)
}
```

**Regla de visibilidad:** El banner solo se renderiza si `"$avisoId::$cicloId"` no está en `avisosVistos`.

**Cambio de ciclo:** Al llegar el mes o ciclo siguiente (`cicloId` distinto), el aviso vuelve a mostrarse una única vez de forma natural.

---

## 5. Contraste Directo (Prohibido vs. Correcto)
- **Mal:** Modal rojo bloqueando el POS: "¡ATENCIÓN! Pague ahora o perderá el acceso 🔴" cada vez que se abre la app.
- **Bien:** Banner superior tranquilo: "Tu plan vence el 15 de octubre. Coordina tu renovación con BRIXO." + botón «Entendido». Al tocarlo, se guarda en `PreferenciasAvisosRepositorio` y no reaparece en ese ciclo.

---

## 6. Fronteras entre Skills (Cero Solapamiento)
- Taxonomía de los 3 errores operativos aceptables y corrección de defectos (R28) ➔ `11-prevencion-errores-guia`.
- Precarga, toasts de 3–4s, sumadores y reducción de clics (R33) ➔ `14-ahorro-trabajo-usuario`.
- Redacción en lenguaje humano sin tecnicismos ➔ `15-cerebro-comunicacion`.
- Espaciado, jerarquía y estados visuales en tablet ➔ `diseno-apple-m3e-tablet`.

---

## 7. Gate de Auditoría Pre-Entrega
Antes de dar por terminado cualquier aviso, preferencia o flujo UX, verificar:

- [ ] **Tono sereno:** Ningún texto regaña, presiona ni usa colores de alarma innecesarios; todo aviso dice causa + salida en lenguaje no técnico.
- [ ] **Cero persecución:** Todo aviso de ciclo persiste su descarte por `usuarioId + avisoId + cicloId` (nunca solo en memoria `remember`).
- [ ] **Sin interrupciones falsas:** Los avisos no críticos no bloquean el POS ni tapan acciones activas; los toasts operativos se cierran solos sin «Entendido».
- [ ] **R29 cumplido:** Valores por defecto neutros y seguros; preferencias personales aisladas por usuario, reversibles y sin afectar validaciones críticas.
- [ ] **R28 respetado:** Ningún defecto técnico se disfraza de aviso repetitivo.
