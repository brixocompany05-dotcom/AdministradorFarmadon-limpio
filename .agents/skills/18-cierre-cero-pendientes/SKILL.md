---
name: 18-cierre-cero-pendientes
description: Autoridad de cierre de tareas (R30): prohíbe entregar respuestas con pendientes, "siguientes pasos" o trabajo a medias. Define la condición de salida obligatoria (código + compilación/tests + datos + verificación real), desbloqueo seguro en entorno de prueba, corrección doble (código + datos) y las únicas dos excepciones válidas (R27 y R35).
---

# 18 — Cierre de Tareas sin Pendientes (R30)

## Regla madre
Una tarea entregada es una tarea terminada al 100 %. Prohibido usar la respuesta final para aparcar trabajo incompleto bajo títulos como "Pendiente", "Por hacer", "Falta verificar" o "Siguientes pasos". Todo lo solicitado se programa, compila, prueba y verifica antes de cerrar, sin inventar evidencia (R20) ni trasladar trabajo al usuario.

---

## 1. Estímulos y Frenos Automáticos
Si al preparar el cierre o durante la ejecución detectas cualquiera de estas señales, DETENTE y corrige antes de responder:

| Señal / Estímulo detectado | Acción obligatoria |
| :--- | :--- |
| Estás escribiendo "Pendiente", "Falta probar", "Queda para otra sesión" o "Siguientes pasos" | **BORRA Y EJECUTA AHORA.** Si está dentro de lo pedido, no se reporta como deuda: se completa antes de entregar. |
| Resolviste 2 de 4 puntos pedidos y piensas cerrar "para avanzar rápido" | **NO CIERRES.** Completa los 4 puntos en orden secuencial (código ➔ compilación/tests ➔ verificación) antes de entregar. |
| Dijiste "debería compilar" o "verificado en pantalla" cuando solo leíste el código | **PROHIBIDO (R20).** Ejecuta el comando real de Gradle y comprueba el flujo real. Nunca fabriques resultados. |
| Corregiste un bug en código que ya había guardado registros corruptos en BD y diste por cerrada la tarea | **APLICA CORRECCIÓN DOBLE.** Localiza los registros dañados y corrígelos por la puerta canónica (o lístalos con evidencia si pertenecen a otra farmacia en producción). |
| No puedes probar el flujo porque faltan datos previos en el entorno de prueba y vas a pedir permiso | **DESBLOQUEA EN SANDBOX.** Crea el dato mínimo marcado (TEST / PRUEBA) dentro de la sede de prueba, verifica y limpia/documenta el rastro. Nunca inyectes datos falsos en producción real. |
| Al tocar validadores, lógica pura o contratos Padre-Hijos solo corriste `compileDebugKotlin` | **CORRE TESTS UNITARIOS.** Además de compilar, ejecuta las pruebas unitarias del módulo afectado. |
| Aparece un archivo ajeno roto que tumba el build | **NO LO TOQUES (R27).** Aplica la excepción de Bloqueo ajeno vivo: cierra el 100 % de lo tuyo y declara el bloqueo con archivo y error exacto. |

---

## 2. Las 5 Reglas Innegociables de Cierre

### 1. Ejecución secuencial completa (Cero trabajo a medias)
Si la solicitud contiene varios puntos, se resuelven uno por uno en el orden recibido, llevando cada punto de punta a punta (editado ➔ compilado/probado ➔ verificado) antes de pasar al siguiente.

**Única agrupación válida:** Si dos puntos modifican el mismo archivo o contrato, se implementan juntos y se validan juntos sin dejar ninguno parcial.

### 2. Condición de salida obligatoria (Ningún punto cierra sin cumplirlas)
Cada punto solicitado solo se declara terminado cuando cumple estos requisitos verificados con evidencia real:

| Requisito | Evidencia obligatoria |
| :--- | :--- |
| A. Código editado y compilando | Cambio mínimo y suficiente aplicado + `.\gradlew.bat :app:compileDebugKotlin` (o tarea del módulo) en verde, sin warnings nuevos propios. |
| B. Pruebas unitarias (si aplica) | Si se tocaron validadores, reglas de negocio o contratos Padre-Hijos (03/06), los tests unitarios JVM del módulo corren en verde. |
| C. Datos consistentes (si aplica) | Registros corruptos previos corregidos (Regla 4) o datos mínimos de prueba creados y saneados (Regla 3). |
| D. Funcionamiento comprobado | Flujo verificado en el entorno/pantalla real (tablet/emulador) mostrando el resultado esperado; nunca asumido solo por lectura de código. |

### 3. Desbloqueo autónomo de pruebas (Alineado con 08-firebase-android)
Si el estado actual del entorno de prueba impide verificar el cambio (ej. caja cerrada, sin lote disponible, sin registro base), no se detiene la tarea para pedir permiso: se prepara el estado mínimo necesario cumpliendo estas 5 barreras de seguridad:

- **Solo entorno / sede de prueba (R1 · R7):** Únicamente en la farmacia/sede sandbox designada para pruebas. Prohibido inyectar datos ficticios en cuentas reales de producción (`08-firebase-android`).
- **Marcado y reversible:** Todo registro de prueba lleva prefijo explícito (`PRUEBA_` / `TEST_`) y se revierte o limpia al terminar (o se declara su estado exacto si debe quedar para inspección).
- **Cero dinero ni documentos fiscales falsos:** No emitir comprobantes reales, notas de crédito ni cobros que ensucien caja o facturación.
- **Cero borrado de evidencia real:** Nunca eliminar ventas, kardex o historiales reales para "poder probar".
- **Rastro explícito:** Anotar en el cierre qué se creó/ajustó temporalmente, para probar qué y cómo quedó al finalizar.

### 4. Corrección doble (Código + Datos históricos)
Cuando se corrige un defecto que ya persitió datos incorrectos, arreglar el código es solo la mitad del trabajo:

- Corregir la causa raíz en el código.
- Localizar los registros afectados mediante lectura real (nunca por suposición).
- Si es entorno de prueba o cuenta autorizada: corregirlos usando la puerta canónica (R5.1), transacción atómica (R25) y, si toca dinero o inventario, con su asiento y responsable (F4); luego comprobar en pantalla que se leen bien.
- Si es producción de otra farmacia (R1 · R7): no modificar datos ajenos a ciegas; entregar el código corregido junto con la lista exacta de IDs/registros afectados para que el dueño ejecute o autorice la corrección.

### 5. Honestidad forense (R20 · R28)
Prohibido dejar trabajo sin hacer, pero más prohibido aún mentir:

- Nunca declarar "probado en pantalla" algo que solo se leyó en código (R20).
- Nunca disfrazar un defecto pendiente con un aviso amable (R28).
- Si una verificación física no puede ejecutarse por falta de hardware/entorno, desbloquearla con el mecanismo disponible (emulador, test instrumentado o unitario); si el bloqueo es estrictamente externo (sin dispositivo ni emulador), declararlo con precisión sin simular una verificación visual que no ocurrió.

---

## 3. Únicas Dos Excepciones Válidas
- **Bloqueo ajeno vivo (`17-no-pisar-trabajo-ajeno` · R27):** Si otro trabajador tiene en caliente un archivo roto o el módulo en disputa que impide compilar o avanzar, no se toca ni se "arregla" su código. Se cierra al 100 % todo lo propio no bloqueado y se reporta el bloqueo ajeno con archivo, hora y mensaje exacto.
- **Escucha vieja detectada (R35):** Si al cerrar aparece una escucha (listener) con código o datos viejos, se pregunta directamente a BRIXO: «¿La dejo? Sí o No». Sin un «Sí» explícito, la escucha vieja se elimina, la base se corrige y el cierre continúa hasta completarse.

---

## 4. Formato Canónico de Entrega Final (Cierre Oficial R30)
Al terminar una tarea de implementación, cerrar siempre con esta estructura clara y humana (`15-comunicacion-socio-producto`), sin listas de pendientes ni "siguientes pasos":

1. **Qué cambió (punto por punto):** Resumen humano de cada punto resuelto con enlaces clicables `[Archivo.kt](file:///ruta/exacta#L10-L25)`.
2. **Por qué fue el cambio mínimo y suficiente:** Confirmación de que se resolvió la causa raíz sin tocar código ajeno (R24).
3. **Qué se compiló y probó en código:** Comando exacto ejecutado (`compileDebugKotlin` / tests unitarios) y resultado real.
4. **Qué se verificó en pantalla / entorno:** Comportamiento observable comprobado.
5. **Datos creados o corregidos (si aplica):** Registros saneados por corrección doble o datos temporales de prueba con su estado final.
6. **Skills aplicadas:** Lista exacta de las skills que gobernaron la tarea.

---

## 5. Fronteras entre Skills (Cero Solapamiento)
- Autonomía durante la ejecución y búsqueda de alternativas ante bloqueos técnicos ➔ `00-ejecucion-autonoma`.
- Tono humano, enlaces clicables y formato para auditorías (cuando no hay implementación) ➔ `15-comunicacion-socio-producto`.
- Método forense de verificación línea por línea (R20) ➔ `16-auditoria-verdad-impacto`.
- Protección de archivos y coordinación ante bloqueos de otro trabajador (R27) ➔ `17-no-pisar-trabajo-ajeno`.

---

## 6. Gate de Auditoría Pre-Entrega
Antes de enviar la respuesta final, comprobar:

- [ ] **100 % cubierto:** Cada punto de la solicitud original fue releído y completado en orden.
- [ ] **Compilación y tests reales:** Comando Gradle ejecutado con éxito (y tests unitarios en verde si aplica).
- [ ] **Verificación real:** Flujo comprobado en entorno/pantalla sin inventar resultados (R20).
- [ ] **Datos sanos:** Corrección doble aplicada si había datos corruptos; datos temporales de prueba limpios o documentados (solo en sandbox).
- [ ] **Cero pendientes:** El texto final no contiene "Pendiente", "Por hacer", "Falta verificar" ni "Siguientes pasos" (salvo bloqueo ajeno R27 declarado con evidencia).
- [ ] **Cierre completo:** Incluye los 6 elementos del Formato Canónico de Entrega Final.
