# Farmadon Admin — puerta de borrado controlado

Herramienta local para leer, respaldar y borrar documentos exactos de Firestore usando la sesión ya iniciada del Firebase CLI. No guarda credenciales, no imprime tokens y no toca la app Android.

## Requisitos

- Node.js 22 o superior.
- Firebase CLI instalado y con sesión iniciada (`firebase login`).
- Proyecto activo en `.firebaserc` o indicado con `--project`.

Comprobar la sesión:

```powershell
firebase login:list
```

## Comandos

### Ver un documento

```powershell
node tools/farmadon-admin/farmadon-admin.js preview <rutaDocumento> --json
```

### Listar una colección

```powershell
node tools/farmadon-admin/farmadon-admin.js list <rutaColeccion> --limit 20
```

### Borrar un documento

```powershell
node tools/farmadon-admin/farmadon-admin.js delete <rutaDocumento> --confirm "BORRAR <rutaDocumento>"
```

El comando:

1. Exige la frase exacta `BORRAR <rutaDocumento>`.
2. Lee el documento y lo guarda en `C:\Users\<usuario>\.farmadon\backups`.
3. Borra el documento.
4. Verifica que ya no exista.
5. Agrega una línea a `C:\Users\<usuario>\.farmadon\auditoria-borrados.jsonl`.

Para simular sin borrar:

```powershell
node tools/farmadon-admin/farmadon-admin.js delete <rutaDocumento> --confirm "BORRAR <rutaDocumento>" --dry-run
```

## Regla especial para inventario

Si la ruta contiene `/inventario/`, la herramienta se niega por defecto. Un producto tiene lotes, kardex, índices de códigos, ficha maestra y presentaciones; borrar solo el documento deja huérfanos.

Para un producto, usa la acción **Eliminar producto del inventario** de la app con un usuario autorizado. Si el programador dueño necesita borrar el documento crudo, puede agregar `--force-inventario`, aceptando que la limpieza de las otras ramas queda bajo su responsabilidad.

## Formato de ruta

La ruta usa el formato de Firestore:

```text
farmaciapp/app/farmacias/{farmaciaId}/sucursales/{sucursalId}/inventario/{productoId}
```

También acepta el prefijo REST completo:

```text
projects/brixopaneladministrativo1/databases/(default)/documents/farmaciapp/app/farmacias/...
```

## Qué no hace

- No borra colecciones completas de forma recursiva.
- No borra las subcolecciones que cuelguen de un documento; si el documento las tiene, quedan intactas y deben revisarse aparte.
- No elimina usuarios de Firebase Authentication.
- No reemplaza la limpieza canónica de un producto.
- No escribe en Firestore fuera del borrado solicitado.
