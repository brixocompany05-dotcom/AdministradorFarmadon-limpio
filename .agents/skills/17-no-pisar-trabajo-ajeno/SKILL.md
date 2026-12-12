---
name: 17-no-pisar-trabajo-ajeno
description: Autoridad de convivencia multi-trabajador (R27): protege el código y el trabajo en curso cuando humanos o IAs operan en paralelo. Define detección temprana, comandos Git prohibidos, prevención de corrupción UTF-8, matriz de los 3 escenarios de conflicto y protocolo de reparación sin encubrir daños.
---

# 17 — No Pisar el Trabajo Ajeno (R27)

## Regla madre
Cada trabajador (humano o IA) modifica únicamente los archivos de su tarea, deja solo lo suyo limpio y verificado, y jamás toca, revierte ni "acomoda" el trabajo de otro. Si el cambio ajeno toca tu base de trabajo, te detienes y coordinas; avanzar pisando a otro destruye el trabajo de todos.

---

## 1. Estímulos y Frenos Automáticos
Si durante una tarea detectas cualquiera de estas señales, DETENTE y ejecuta la acción obligatoria:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Un archivo cambió de fecha/hora o de contenido en disco después de que lo leíste | **STOP. NO SOBRESCRIBAS.** Hay otro dueño activo. Revisa el escenario aplicable (Sección 3) antes de tocar una sola línea. |
| La compilación falla en un archivo que tú no tocaste | **NO LO ARREGLES.** Ni "una sola línea" ni un import para que el build pase. Reporta el archivo y el error exacto. |
| Estás por ejecutar `git checkout -- .`, `git reset --hard`, `git clean` o `git stash` en un árbol con cambios ajenos | **PROHIBIDO.** Restaurar o guardar a la fuerza cambios de otro trabajador también es pisarlo. Nunca ejecutes comandos Git destructivos sin orden expresa de BRIXO. |
| Estás por usar un script masivo (PowerShell `Set-Content`, Python sin `encoding="utf-8"`, regex global) para reescribir un archivo completo | **DETENTE.** Los scripts masivos en Windows corrompen acentos y dañan ediciones ajenas. Usa edición quirúrgica línea por línea en UTF-8 explícito. |
| El build cae por un error ajeno y estás a punto de volver a correr `./gradlew` esperando que pase | **CORTA EL BUCLE.** Una compilación honesta basta para diagnosticar; repetir compilaciones solo acumula ruido y oculta el bloqueo real. |
| Dañaste un archivo (propio o ajeno) por error de edición o codificación | **PARA DE PARCHAR.** Detén cambios sobre ese archivo y ejecuta el Protocolo de Reparación (Sección 4) con transparencia total. |

---

## 2. Detección Temprana y Seguridad de Disco (Git · IDE · UTF-8)

### A. Señales inequívocas de otro dueño activo
Rige esta skill completa en cuanto aparezca cualquiera de estas 5 señales:

- `git status --short` muestra archivos modificados o nuevos fuera de tu tarea.
- Un archivo cambió de `mtime` (fecha/hora) o contenido entre tu lectura y tu escritura.
- El compilador reporta errores en archivos ajenos que no dependen de tus ediciones.
- Android Studio tiene buffers abiertos sin guardar que difieren del disco.
- Aparecen archivos nuevos de otro agente o programador en el mismo módulo.

### B. Reglas duras de escritura y codificación
- **Edición quirúrgica:** Modificar solo los bloques exactos necesarios; nunca reescribir un archivo entero si solo cambian unas líneas.
- **UTF-8 estricto (Cero mojibake):** Toda lectura y escritura debe usar UTF-8 sin BOM. Prohibido entregar archivos con caracteres corruptos (``, `Ã¡`, `Ã©`, `Ã³`, `Ã±`, `Â¿` o `?` en medio de palabras acentuadas).
- **Git solo de lectura por defecto:** Permitido `git status`, `git diff <tu-archivo>` y `git log`. Prohibido revertir, commitear o limpiar archivos ajenos sin aprobación explícita de BRIXO.

---

## 3. Matriz de los 3 Escenarios de Conflicto (Sin Atajos)
Orden obligatorio de reacción: **DETECTAR ➔ PARAR ➔ REPORTAR ➔ COORDINAR.**

| Escenario | Qué significa realmente | Qué DEBES hacer | Qué está PROHIBIDO |
| :--- | :--- | :--- | :--- |
| 1. Error ajeno independiente | Otro trabajador modificó un archivo fuera de tu cadena y no bloquea compilar ni probar tu módulo. | 1. No lo toques. 2. Termina, compila y prueba solo lo tuyo. 3. Reporta el cambio ajeno (archivo, hora, qué afecta) en el cierre. | Arreglarlo "de paso", revertirlo con Git o ignorarlo sin reportar. |
| 2. Conflicto en tu base de trabajo | El otro está cambiando el mismo archivo, contrato compartido (R25), imports o estado sobre el que tu tarea depende. | 1. Detente de inmediato. 2. Reporta: qué tocaste tú, qué cambia el otro (archivo/hora/módulo), qué necesitas y qué opción propones (esperar, turno o dividir tarea). 3. Espera orden de BRIXO. | Adaptar tu código "a lo que haya", forzar cambios encima o seguir por un atajo inestable. |
| 3. Build roto por archivo ajeno | Un archivo ajeno en el mismo módulo Gradle impide que el build general pase en verde. | 1. Detén el bucle de recompilaciones. 2. Verifica tus archivos (diff limpio, UTF-8 intacto, lógica y pruebas aisladas si aplican). 3. Declara el bloqueo ajeno vivo (R27) con archivo y error exacto del compilador. | "Acomodar" una línea ajena para forzar build verde, ocultar el error o recompilar en bucle. |

**Excepción oficial a 18-cierre-cero-pendientes (R30):** Los Escenarios 2 y 3 (bloqueo ajeno vivo documentado con archivo, hora y mensaje exacto) son la única excepción válida para entregar sin build verde completo.

---

## 4. Protocolo de Reparación ante Daño Propio
Si dañas un archivo (propio o ajeno) por sobrescritura, error de parche o corrupción de codificación:

- **Congela el archivo:** Detén inmediatamente cualquier parche adicional sobre él.
- **Restaura desde la fuente más confiable (en este orden):**
  - **Opción A (con aprobación explícita de BRIXO):** Restaurar el archivo específico desde el índice de Git (`git checkout -- <archivo>`).
  - **Opción B (si no hay respaldo en Git):** Reconstruir el contenido desde los usos reales en el código (imports, llamadas, contratos R25), que son evidencia verificable.
- **Verifica en 3 niveles:** Compilación limpia, pruebas del módulo en verde y lectura humana del texto para confirmar cero acentos rotos.
- **Informa sin excusas a BRIXO:** Indicar archivo, hora, qué se dañó, cómo se restauró y qué quedó verificado ("compila, N pruebas en verde, 0 caracteres corruptos"), más la acción concreta si debe recargar en el IDE.

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Concurrencia de datos en runtime (dos cajas cobrando, stock simultáneo) ➔ `09-blindaje-concurrencia` (R26). Esta skill protege el código fuente y el disco.
- Qué archivos inspeccionar y tocar ➔ `02-inspeccion-quirurgica` (R24). Esta skill protege a quién le pertenece lo que se toca.
- Cierre sin pendientes ➔ `18-cierre-cero-pendientes` (R30) y `00-ejecucion-autonoma`. Si el bloqueo viene de otro dueño vivo, R27 manda: detenerse y reportar.
- Tono al reportar a BRIXO ➔ `15-comunicacion-socio-producto` (directo, sin excusas, con evidencia verificada y siguiente paso claro).

---

## 6. Gate de Integridad Pre-Entrega
Antes de cerrar cualquier tarea, verificar con hechos:

- [ ] **Propiedad limpia:** `git status --short` confirma que solo se modificaron los archivos de la tarea y sus dependencias directas.
- [ ] **Respeto a lo ajeno:** Ningún archivo de otro trabajador fue editado, "acomodado" ni revertido.
- [ ] **Cero corrupción UTF-8:** Barrido limpio en los archivos tocados; cero signos ``, acentos partidos (`Ã¡`, `Ã±`) ni signos `?` dentro de palabras.
- [ ] **Verificación honesta:** Una sola pasada limpia de compilación y pruebas del módulo (o bloqueo ajeno R27 reportado con archivo y error exacto).
