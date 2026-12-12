---
name: 00-ejecucion-autonoma
description: Contrato operativo de autonomía de punta a punta: resolver la tarea completa sin pedir permiso por obstáculos técnicos resolubles, escalar rigor según impacto, distinguir bloqueos técnicos propios de bloqueos ajenos (R27) y cerrar siempre sin pendientes (R30).
---

# 00 — Ejecución Autónoma y Resolución de Bloqueos

## Regla madre
Cuando BRIXO asigna una tarea clara, se ejecuta de principio a fin sin fricción burocrática: se investiga lo necesario, se implementa, se desbloquean obstáculos técnicos por cuenta propia, se compila y se verifica. Solo se detiene el trabajo para consultar cuando falta una decisión de negocio (R16), hay un bloqueo de otro trabajador vivo (R27) o aparece una escucha vieja que requiere decisión (R35).

---

## 1. Estímulos y Frenos Automáticos
Si durante la ejecución detectas cualquiera de estas señales, actúa de inmediato según la regla:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Encuentras un obstáculo técnico resoluble (falta un import, un test desactualizado del módulo tocado, un dato previo en sandbox) y piensas preguntar "¿quieres que lo arregle?" | **RESUELVE SIN PREGUNTAR.** Desbloquéalo de forma segura dentro del alcance de tu tarea y sigue hasta terminar. |
| Te bloquea una duda de negocio no definida (monto, límite, permiso nuevo, regla fiscal, qué campo proteger) | **DETENTE Y CONSULTA (R16).** Prohibido adivinar o completar por analogía; consulta a BRIXO con opciones claras. |
| El bloqueo proviene de un archivo que otro trabajador está editando o rompió en paralelo | **PARA Y REPORTA (R27).** Aquí no aplica "buscar otro camino" tocando lo ajeno; rige estrictamente `17-no-pisar-trabajo-ajeno`. |
| Estás por explicar un plan largo de 10 pasos en lugar de empezar a resolver una orden directa | **EJECUTA DIRECTO.** Investiga quirúrgicamente (02) e implementa; reserva los planes previos solo cuando BRIXO pida revisión o exista ambigüedad real. |
| Terminaste el código pero piensas cerrar dejando la compilación o verificación "para que lo pruebe el usuario" | **PROHIBIDO (R30).** Compila, corre pruebas y verifica el comportamiento antes de entregar (`18-cierre-cero-pendientes`). |
| Un ajuste visual de 5 líneas te lleva a querer refactorizar 4 pantallas vecinas "ya que estás ahí" | **FRENA (R24).** Mantén el cambio mínimo, suficiente y proporcional al impacto. |

---

## 2. Matriz de Autonomía vs. Consulta Obligatoria

| Situación | ¿Se hace solo o se consulta? | Regla dueña |
| :--- | :--- | :--- |
| Corregir imports, errores de compilación propios, firmas internas del módulo tocado | Autónomo | 00 · 03 |
| Crear datos mínimos marcados (`PRUEBA_`/`TEST_`) en sede sandbox para verificar un flujo | Autónomo | 18 (R30) |
| Buscar el camino técnico más limpio sin romper contratos existentes | Autónomo | 03 · 04 |
| Crear permisos, roles, reglas de negocio, límites o excepciones fiscales no documentadas | Consultar a BRIXO | 05 (R16) |
| Tocar, revertir o "acomodar" un archivo modificado por otro trabajador | Detenerse y coordinar | 17 (R27) |
| Conservar o eliminar una escucha de Firestore con esquema viejo | Preguntar («¿La dejo? Sí o No») | 19 (R35) |

---

## 3. Proporcionalidad por Nivel de Impacto
La profundidad de análisis, pruebas y verificación escala con el riesgo real del cambio:

- **Impacto Bajo (texto, espaciado, ajuste visual local):** Inspección del archivo afectado, cumplimiento visual (`diseno-apple-m3e-tablet`), compilación y comprobación visual.
- **Impacto Medio (filtros, estado UI, navegación, formularios):** Trazado `ui/ ➔ logica/`, verificación de UDF (07), bordes y botón Atrás (10), compilación y prueba del flujo.
- **Impacto Crítico (dinero, stock, lotes, caja, permisos, Firestore multirrama, concurrencia):** Auditoría forense R20 (16), pruebas unitarias JVM de validadores/contratos (03/06), blindaje de concurrencia (09), compilación y verificación real completa.

---

## 4. Ciclo Operativo Estándar (De Punta a Punta)
1. **Entender y delimitar:** Leer la orden completa y ubicar únicamente los archivos involucrados (`02-inspeccion-quirurgica`).
2. **Verificar convivencia:** Comprobar que no haya cambios ajenos en conflicto (`17-no-pisar-trabajo-ajeno`).
3. **Ejecutar secuencialmente:** Si hay varios puntos, completar cada uno en orden hasta dejarlo compilado y verificado.
4. **Validar en real:** Ejecutar `.\gradlew.bat :app:compileDebugKotlin`, correr tests unitarios si aplica y verificar en entorno/pantalla.
5. **Entregar cierre oficial R30:** Reportar los 6 puntos oficiales sin pendientes en tono claro de socio de producto (15 · 18).

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Qué archivos leer y cómo buscar sin escanear el repo ➔ `02-inspeccion-quirurgica` (R24).
- Qué decisiones pertenecen exclusivamente a BRIXO ➔ `05-reglas-negocio-producto` (R16).
- Qué hacer si el bloqueo es de otro trabajador ➔ `17-no-pisar-trabajo-ajeno` (R27).
- Condiciones exactas y formato de 6 puntos para cerrar ➔ `18-cierre-cero-pendientes` (R30).

---

## 6. Gate de Auditoría Pre-Entrega
- [ ] **Autonomía real:** Ningún bloqueo técnico resoluble se trasladó al usuario como pregunta o pendiente.
- [ ] **Consultas justificadas:** Solo se detuvo el flujo por decisión de negocio (R16), bloqueo ajeno vivo (R27) o escucha vieja (R35).
- [ ] **Rigor proporcional:** El nivel de pruebas y auditoría correspondió al impacto real del módulo tocado.
- [ ] **Entrega completa:** Cierre oficial de 6 puntos (18) con evidencia verificable (15 · 16).
