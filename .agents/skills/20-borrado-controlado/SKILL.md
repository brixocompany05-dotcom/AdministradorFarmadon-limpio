---
name: 20-borrado-controlado
description: Procedimiento para ejecutar una orden de borrado del dueño/programador sobre Firestore con ruta exacta, respaldo, confirmación y auditoría.
---

# 20 — Borrado controlado (dueño/programador)

## Quién ordena

BRAYA es el programador y dueño del proyecto. Cuando dice **“borra X”**, no se le trata como usuario final ni se le pide permiso de farmacia: la orden es la autorización. Los frenos de esta skill existen para evitar un borrado accidental, no para negarle acceso.

## Herramienta

`tools/farmadon-admin/farmadon-admin.js` usa la sesión ya iniciada del Firebase CLI. No requiere una llave nueva ni un service account.

## Procedimiento obligatorio

1. **Resolver la ruta exacta** del documento en Firestore.
   - Si la orden es por nombre y hay varios candidatos, preguntar una sola vez cuál es.
   - Si la orden ya trae ID o ruta, no volver a preguntar.

2. **Previsualizar** antes de borrar:
   ```powershell
   node tools/farmadon-admin/farmadon-admin.js preview <rutaDocumento> --json
   ```

3. **Borrar con la frase exacta**:
   ```powershell
   node tools/farmadon-admin/farmadon-admin.js delete <rutaDocumento> --confirm "BORRAR <rutaDocumento>"
   ```

4. **Inventario:** si la ruta contiene `/inventario/`, la herramienta se niega por defecto para no dejar lotes, kardex, índices, ficha maestra ni presentaciones huérfanas. La vía canónica es la acción **Eliminar producto** de la app. Si el dueño ordena explícitamente borrar solo el documento crudo, se usa `--force-inventario` y se advierte qué ramas quedan sin limpiar.

5. **Informar** siempre:
   - ruta borrada,
   - archivo de respaldo en `C:\Users\<usuario>\.farmadon\backups`,
   - línea de auditoría en `C:\Users\<usuario>\.farmadon\auditoria-borrados.jsonl`,
   - verificación de que el documento ya no existe.

## Prohibiciones

- No borrar sin ruta exacta.
- No borrar una colección completa con esta herramienta.
- No eliminar usuarios de Firebase Authentication con esta herramienta.
- No usar `--force-inventario` sin una orden explícita del dueño.
- No tocar documentos fuera del objetivo pedido (R24).
