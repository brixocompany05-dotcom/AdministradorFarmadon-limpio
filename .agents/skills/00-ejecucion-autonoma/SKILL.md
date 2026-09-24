---
name: 00-ejecucion-autonoma
description: Coordina el trabajo completo de Farmadon sin repetir las reglas especializadas. Descubre, implementa, valida y cierra solo dentro del alcance aprobado.
---

# 00 — Ejecución autónoma

## Propósito

El usuario define el objetivo. El agente descubre el camino necesario, lo ejecuta, lo revisa y lo cierra sin inventar producto, ampliar el alcance ni dejar el trabajo a medias.

Esta skill coordina el método. Las reglas de Firebase, concurrencia, arquitectura, diseño, mutaciones, prevención y auditoría viven en sus propias skills.

## Orden de trabajo

1. Comprender la intención y el resultado esperado.
2. Inspeccionar el código real y sus consumidores.
3. Determinar el alcance, los riesgos y la evidencia necesaria.
4. Planificar los cambios mínimos.
5. Implementar de extremo a extremo cuando el encargo autorice cambios.
6. Validar la integración, los datos, los estados y la experiencia.
7. Intentar romper la solución.
8. Corregir lo encontrado dentro del alcance.
9. Hacer una revisión adicional cuando el impacto o el riesgo lo justifique.
10. Cerrar con hechos, no con promesas.

Se continúa hasta cerrar razonablemente el trabajo o hasta encontrar un bloqueo real y documentado.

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

- Se reutiliza lo existente cuando resuelve el problema.
- Se cambia lo mínimo necesario y se evita el refactor oportunista.
- Una separación de responsabilidades se crea cuando existe una responsabilidad real, no para cumplir una estructura.
- No se agregan pantallas, permisos, reglas, colores, datos ni valores por defecto sin necesidad aprobada.
- Los cambios que tocan datos, dinero, stock, usuarios o sucursales siguen las skills `firebase-android`, `blindaje-concurrencia` y `estado-post-mutacion`.
- Un problema relacionado que bloquea la tarea se corrige. Una mejora independiente se anota, no se mezcla.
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
