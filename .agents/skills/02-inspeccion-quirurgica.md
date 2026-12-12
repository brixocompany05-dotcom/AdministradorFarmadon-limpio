---
name: 02-inspeccion-quirurgica
description: Regla obligatoria de inspección quirúrgica (R24): leer, buscar y editar únicamente los archivos de la tarea y sus dependencias inmediatas, con búsqueda dirigida por símbolo, trazado vertical acotado y diff mínimo.
---

# 02 — Inspección Quirúrgica y Alcance Estricto (R24)

## Regla madre
Opera con bisturí, nunca con excavadora. Lee, busca y edita únicamente los archivos directamente relacionados con la tarea y sus consumidores o dependencias inmediatas. Prohibido recorrer carpetas completas del repositorio "para ver cómo está hecho todo" o refactorizar módulos ajenos sin autorización.

---

## 1. Estímulos y Frenos Automáticos
Si al investigar o editar código detectas cualquiera de estas señales, DETENTE y corrige tu enfoque de inmediato:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Estás por listar recursivamente todo el proyecto o leer 10+ archivos "por contexto general" | **STOP (R24).** Usa búsqueda dirigida por símbolo, nombre de clase, colección de Firestore o ruta exacta del módulo afectado. |
| Abriste un archivo de 800 líneas y quieres leerlo entero cuando solo necesitas una función concreta | **VE AL RANGO EXACTO.** Busca la firma o línea del símbolo y lee solo el bloque relevante y sus llamadas directas. |
| Encontraste un archivo vecino "feo" que no causa el problema ni bloquea tu tarea y piensas refactorizarlo | **NO LO TOQUES.** Mantén el diff mínimo y limpio; si detectas un riesgo real fuera de alcance, repórtalo brevemente sin editarlo. |
| Vas a crear una validación, formato o helper nuevo sin comprobar si ya existe en el módulo o sus hermanos | **BÚSQUEDA QUIRÚRGICA PRIMERO (R25).** Busca el símbolo o concepto en el módulo actual y utilidades compartidas antes de duplicar. |
| Modificaste un contrato compartido (data class, método de repositorio, constante) y no buscaste quién lo llama | **TRAZA CONSUMIDORES DIRECTOS.** Haz búsqueda exacta del símbolo modificado para actualizar todos sus usos y no dejar nada roto ni huérfano. |
| Estás editando un archivo ajeno fuera de tu alcance para silenciar un error del build | **PROHIBIDO (R24 · R27).** Aplica `17-no-pisar-trabajo-ajeno` y reporta el error sin tocar código ajeno. |

---

## 2. Protocolo de Búsqueda Quirúrgica (3 Pasos)
1. **Ancla exacta:** Parte del punto de entrada dado (nombre de pantalla, botón, texto visible en UI, nombre de colección Firestore o stacktrace).
2. **Trazado vertical acotado:** Sigue únicamente la cadena real del flujo tocado:
   `UI (@Composable) ➔ ViewModel / UiState ➔ Validador / Contrato ➔ Repositorio / DataSource.`
3. **Búsqueda horizontal solo por necesidad:** Solo salta a otro módulo si existe una llamada directa, un contrato compartido modificado (R25) o una verificación de escuchas en el módulo tocado (R35).

---

## 3. Reglas de Edición Mínima y Suficiente
- **Diff limpio:** Cada línea modificada debe tener justificación directa en lo solicitado. Prohibido reformatear archivos completos, reordenar imports no relacionados o renombrar variables ajenas al cambio.
- **Cero código muerto propio:** Si tu cambio reemplaza una función o estado del módulo tocado, elimínalo por completo en el mismo paso (`03-arquitectura-limpia`).
- **UTF-8 y precisión:** Editar solo los bloques afectados respetando la codificación UTF-8 original (`17-no-pisar-trabajo-ajeno`).

---

## 4. Contraste Directo (Escaneo Masivo vs. Bisturí)
- **Mal:** Para corregir el cálculo de vuelto en `CobroDialogo.kt`, listar todo `app/src/main/java`, leer 18 archivos de `ventas/` y `caja/`, y de paso reformatear `CajaViewModel.kt`.
- **Bien:** Buscar el texto "Vuelto" o `CobroDialogo`, abrir solo el bloque de cálculo, localizar `ValidadorCobro.kt` y su test unitario, corregir la fórmula exacta y verificar consumidores directos.

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Propiedad de archivos cuando hay otro trabajador activo en paralelo ➔ `17-no-pisar-trabajo-ajeno` (R27).
- Verificación línea por línea del mecanismo real dentro del alcance leído ➔ `16-auditoria-verdad-impacto` (R20).
- Barrido de escuchas de Firestore dentro del módulo tocado ➔ `19-escuchas-declaradas` (R35).

---

## 6. Gate de Auditoría Pre-Entrega
- [ ] **Lectura acotada:** Solo se inspeccionaron los archivos del flujo solicitado y sus dependencias directas.
- [ ] **Diff mínimo:** Ningún archivo fuera del alcance fue editado ni reformateado sin necesidad.
- [ ] **Consumidores sincronizados:** Todo símbolo o contrato compartido que cambió tiene sus llamadas actualizadas.
- [ ] **Cero duplicación evitable:** Antes de crear una regla compartida se verificó quirúrgicamente si ya existía una dueña (R25).
