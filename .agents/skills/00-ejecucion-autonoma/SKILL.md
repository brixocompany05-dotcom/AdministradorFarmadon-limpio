---
name: 00-ejecucion-autonoma
description: Coordina el trabajo completo de Farmadon sin repetir las reglas especializadas. Descubre, implementa, valida y cierra solo dentro del alcance aprobado.
---

# 00 — Ejecución autónoma

## Propósito

El usuario define el objetivo. El agente descubre el camino necesario, lo ejecuta, lo revisa y lo cierra sin inventar producto, ampliar el alcance ni dejar el trabajo a medias.

Esta skill coordina el método. Las reglas de Firebase, concurrencia, arquitectura, diseño, mutaciones, prevención y auditoría viven en sus propias skills.

## Orden de trabajo (Proporcional al Riesgo)

El protocolo se adapta al impacto del cambio; no toda modificación requiere la misma carga de pasos:

- **Para cambios visuales o ajustes menores:** Comprender el objetivo ➔ aplicar el cambio mínimo limpio ➔ verificar interfaz y compilación ➔ cerrar con honestidad.
- **Para cambios críticos (datos, dinero, inventario, permisos, sucursales o concurrencia):** Ejecutar el ciclo completo con rigor:
  1. Comprender la intención y el resultado esperado.
  2. Inspeccionar el código real, dependencias directas y contratos (R25).
  3. Determinar el alcance y riesgos de concurrencia/persistencia.
  4. Planificar los cambios mínimos.
  5. Implementar de extremo a extremo respetando Clean Architecture.
  6. Validar integración, estados y datos.
  7. Revisión adversarial (intentar romper la solución: dos actores, desconexión, reintentos).
  8. Corregir dentro del alcance.
  9. Validar con pruebas unitarias o compilación limpia.
  10. Cerrar con hechos y evidencia verificada.

## Antes de preguntar

No se pregunta algo que el proyecto ya puede responder. Antes de pedir una decisión:

- leer `AGENTS.md` y las skills aplicables;
- buscar implementaciones similares;
- revisar modelos, estado, navegación, persistencia y consumidores;
- distinguir un dato verificado de una suposición;
- consultar al dueño solo cuando la decisión de negocio no esté definida o tenga consecuencias materiales.

## Inspección mínima

Según el impacto, revisar:

- punto de entrada y navegación;
- interfaz, estado y lógica;
- acceso a datos y persistencia;
- modelos, validaciones y errores;
- reglas de contexto y pertenencia;
- otras pantallas y procesos que consumen el dato;
- pruebas, comandos o evidencia disponible.

No se inventan nombres de archivos, campos, métodos, reglas o datos. Primero se comprueban.

## Reglas de ejecución

- **Clean Architecture Obligatoria (R5):** Toda IA o desarrollador DEBE implementar o modificar código respetando las 3 capas: `ui/` (desacoplada de Firebase y dividida en `ui/componentes/`), `logica/` (validaciones puras y UDF), y `datos/` (puerta canónica R5.1 y DataSources). Prohibido crear monolitos o código espagueti.
- **Inspección Quirúrgica Obligatoria (R24):** Toda IA o desarrollador DEBE inspeccionar única y exclusivamente la tarea asignada. Prohibido escanear el proyecto completo, explorar carpetas ajenas o refactorizar código fuera del alcance específico (dueña: `16-inspeccion-quirurgica`).
- Se reutiliza lo existente cuando resuelve el problema.
- Se cambia lo mínimo necesario y se evita el refactor oportunista.
- No se agregan pantallas, permisos, reglas, colores, datos ni valores por defecto sin necesidad aprobada.
- Los cambios que tocan datos, dinero, stock, usuarios o sucursales siguen las skills `08-firebase-android`, `11-blindaje-concurrencia` y `05-estado-post-mutacion`.
- Un problema relacionado que bloquea la tarea se corrige, salvo que ese problema viva en trabajo de otro dueño: ahí rige `12-no-pisar-trabajo-ajeno` (detenerse y explicar). Una mejora independiente se anota, no se mezcla.
- No se cambian reglas del servidor, permisos o planes sin aprobación expresa.

## Decisiones y bloqueos

Detenerse y consultar cuando:

- existe una decisión de negocio genuinamente ambigua;
- hay dos resultados válidos con consecuencias materiales diferentes;
- falta una regla, monto, firma o caso límite aprobado;
- continuar podría causar pérdida, duplicación o corrupción de datos;
- las instrucciones del proyecto se contradicen y no se puede resolver la prioridad.

El bloqueo debe explicar qué falta, qué se comprobó y qué decisión se necesita.

## Validación

La profundidad depende del impacto:

- **cambio local:** revisar el flujo afectado y la compilación si cambió código;
- **funcionalidad nueva:** seguir el flujo completo y sus estados principales;
- **datos, dinero, inventario, usuarios o sucursales:** auditar lectura, escritura, conflicto, error, consecuencias posteriores y consumidores.

Compilar, encontrar una pantalla o ejecutar un camino no demuestra que el flujo completo sea correcto.

## Revisión adversarial

Antes de cerrar, preguntar:

- ¿qué se implementó de más?
- ¿qué camino se omitió?
- ¿puede duplicarse, perderse o quedar viejo algún dato?
- ¿puede una persona o terminal cambiar el mismo recurso al mismo tiempo?
- ¿qué ve la persona si falla, cancela, regresa o repite?
- ¿qué parte sigue sin comprobar?
- ¿se amplió el alcance sin permiso?

La revisión debe corregir solo problemas dentro del alcance aprobado. Si encuentra deuda importante, se informa como riesgo o pendiente, no se disfraza como terminada.

## Evidencia y honestidad

Diferenciar claramente:

- código inspeccionado;
- prueba o flujo ejecutado;
- compilación realizada;
- persistencia comprobada;
- caminos que no se pudieron verificar.

Nunca afirmar que algo está probado, funcionando, seguro o resuelto si no existe esa evidencia.

## Cierre

Un cierre válido son tres líneas (más una cuarta opcional):

1. qué cambió;
2. por qué fue el cambio mínimo y suficiente;
3. qué se verificó y qué quedó sin verificar;
4. riesgos o decisiones pendientes — solo si existen.

No se juzga el trabajo por la cantidad de archivos modificados, sino por el problema real que quedó resuelto sin inventar nada.
