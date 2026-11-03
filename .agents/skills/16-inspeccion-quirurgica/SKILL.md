---
name: 16-inspeccion-quirurgica
description: Exige inspeccionar únicamente el alcance necesario para la tarea, prohibiendo la exploración indiscriminada del proyecto pero permitiendo la investigación rigurosa de dependencias directas, escrituras compartidas y pruebas.
---

# 16 — Inspección Quirúrgica de la Tarea (Alcance Necesario y Riguroso · R24)

## Objetivo Supremo

Garantizar que toda intervención en Farmadon se ejecute con **precisión milimétrica de bisturí**, inspeccionando y modificando **el alcance estrictamente necesario para resolver la tarea asignada con total integridad**.

Queda **terminantemente prohibida la exploración indiscriminada**: listar el árbol completo del proyecto, curiosear módulos no relacionados o realizar refactorizaciones oportunistas fuera del alcance.

Sin embargo, **bisturí no significa ceguera:** la inspección debe abarcar toda **investigación necesaria** (dependencias directas, contratos compartidos Padre-Hijos R25, caminos hermanos involucrados y pruebas asociadas) para garantizar que la solución no deje inconsistencias ni errores ocultos.

---

## 1. El Principio Fundamental: Investigación Necesaria vs. Exploración Indiscriminada

```text
               PETICIÓN O REQUERIMIENTO DEL USUARIO
                                 │
                 ┌───────────────┴───────────────┐
                 ▼                               ▼
       [INVESTIGACIÓN NECESARIA]       [EXPLORACIÓN INDISCRIMINADA (PROHIBIDO)]
       • Archivo exacto de la tarea    • Listar todo el árbol del proyecto
       • Cadena vertical directa:      • Búsquedas globales ciegas y masivas
         Pantalla ──► VM ──► Repo      • Abrir módulos ajenos "por curiosidad"
       • Contratos Padre compartidos   • "Aprovechar para limpiar" código
         y dependencias directas (R25)   que no forma parte del pedido
       • Pruebas unitarias del flujo   • Modificar archivos fuera de alcance
                 │                               │
                 ▼                               ▼
       ÉXITO: Integridad garantizada,  FRACASO: Contexto contaminado,
       cero inconsistencias ocultas   regresiones en módulos ajenos y
       y foco láser en el objetivo.    tiempo perdido.
```

---

## 2. Mandatos Claros: Qué está prohibido y qué es necesario

### A. Prohibición de Exploración Indiscriminada
1. **No listar el árbol general del proyecto:** No ejecutar comandos masivos de exploración de carpetas para "ver qué hay".
2. **No hacer búsquedas globales a ciegas:** Si se busca un símbolo, acotar la búsqueda al paquete, módulo o archivo involucrado.
3. **No curiosear módulos ajenos:** Si la tarea es en `facturacion/`, no abrir archivos de `auth/` o `clientes/` salvo que exista una importación o dependencia directa demostrada.
4. **Cero modificaciones oportunistas:** Si al trabajar se detecta código desprolijo en un archivo vecino no involucrado, **NO SE MODIFICA**. Se anota en el reporte de cierre como observación.

### B. Obligación de Investigación Necesaria (Trazabilidad Responsable)
La inspección **SÍ DEBE AMPLIARSE** cuando el rigor técnico lo exija:
1. **Contratos Padre y escrituras multirrama (R25):** Si la operación toca varias colecciones (ej. stock, ventas, caja), es obligatorio inspeccionar el Contrato Padre compartido para asegurar atomicidad y cero huérfanos.
2. **Causa raíz y caminos hermanos (Freno F5):** Si un bug ocurre en una operación que tiene un camino gemelo directo (ej. anulación con devolución vs. anulación sin devolución), se debe revisar el hermano para no dejar la falla viva.
3. **Pruebas y verificación:** Inspeccionar y ejecutar las pruebas unitarias que validan la lógica modificada.

---

## 3. Protocolo de Inspección en 3 Pasos

1. **Paso 1 — Identificación del Punto de Entrada:**
   Ubicar el archivo específico nombrado por el usuario o donde vive el elemento visual o lógico solicitado (ej: `DialogoCrearProveedor.kt`).

2. **Paso 2 — Trazabilidad Vertical y de Dependencias Relevantes:**
   Descender en línea recta:
   `Vista Composable` ➔ `ViewModel / Coordinador` ➔ `Repositorio / Contrato Padre`.
   Si existen dependencias compartidas, contratos de dominio (R25) o pruebas directamente ligadas a este flujo, inspeccionarlas con precisión.

3. **Paso 3 — Cierre de Inspección y Ejecución:**
   Una vez trazada la cadena completa y asegurada la consistencia de extremo a extremo, ejecutar el cambio mínimo y suficiente. Compilar y verificar con pruebas.

---

## 4. Tabla de Prácticas: Prohibido vs. Necesario

| Práctica Prohibida (Exploración Indiscriminada) | Práctica Necesaria (Inspección Quirúrgica) |
| :--- | :--- |
| Escanear carpetas generales para "entender el proyecto". | Leer `AGENTS.md` y las skills pertinentes que ya documentan el sistema. |
| Detenerse en la superficie e ignorar que una escritura rompe un contrato compartido en Firebase. | Trazar la mutación hasta el Contrato Padre Canónico (R25) para garantizar cero huérfanos. |
| Abrir 5 pantallas distintas no relacionadas "para ver estilos". | Aplicar directamente los tokens de diseño y componentes del tema. |
| Ocultar o ignorar caminos hermanos que cometen el mismo error crítico. | Corregir la causa raíz en la puerta canónica y revisar el camino hermano directamente ligado (F5). |
| Modificar archivos de otros módulos sin justificación. | Limitar las ediciones estrictamente al flujo afectado y sus dependencias directas. |

---

## 5. Checklist de Cierre (Freno F8)

Antes de dar cualquier tarea por finalizada, verificar:
- [ ] ¿Inspeccioné únicamente el alcance necesario para resolver la tarea con integridad?
- [ ] ¿Evité listar directorios o ejecutar búsquedas globales a ciegas?
- [ ] ¿Verifiqué las dependencias directas, contratos Padre (R25) y caminos hermanos involucrados?
- [ ] ¿Me abstuve de modificar código en módulos no relacionados?
- [ ] ¿El cambio es la mínima pieza limpia, modular, testeada y con KDoc que cumple el requerimiento?
