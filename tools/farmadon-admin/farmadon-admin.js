#!/usr/bin/env node
'use strict';

/**
 * Puerta de administración de Firestore para Farmadon.
 *
 * Usa la sesión ya iniciada del Firebase CLI (`firebase login`) para leer,
 * respaldar y borrar documentos exactos. No guarda credenciales ni imprime
 * tokens. El borrado siempre exige la frase de confirmación y deja un respaldo
 * local y una línea de auditoría.
 */

const fs = require('fs');
const os = require('os');
const path = require('path');
const { execSync } = require('child_process');

const HOME_FARMADON = path.join(os.homedir(), '.farmadon');
const BACKUP_DIR = path.join(HOME_FARMADON, 'backups');
const AUDIT_FILE = path.join(HOME_FARMADON, 'auditoria-borrados.jsonl');
const FIRESTORE_BASE = 'https://firestore.googleapis.com/v1';

/**
 * Lee el proyecto activo desde `.firebaserc` o usa el valor indicado.
 *
 * @param {string} indicado Proyecto pasado por `--project`.
 * @returns {string} Identificador del proyecto.
 */
function resolverProyecto(indicado) {
  if (indicado) return indicado;
  const archivo = path.resolve(__dirname, '..', '..', '.firebaserc');
  if (fs.existsSync(archivo)) {
    const config = JSON.parse(fs.readFileSync(archivo, 'utf8'));
    const proyecto = config?.projects?.default;
    if (proyecto) return proyecto;
  }
  return 'brixopaneladministrativo1';
}

/**
 * Carga el módulo de autenticación del Firebase CLI instalado globalmente.
 *
 * @returns {object} Módulo `firebase-tools/lib/auth`.
 */
function cargarAuthFirebase() {
  const raizGlobal = execSync('npm root -g', { encoding: 'utf8' }).trim();
  return require(path.join(raizGlobal, 'firebase-tools', 'lib', 'auth'));
}

/**
 * Obtiene un access token vigente de la sesión del Firebase CLI.
 *
 * @returns {Promise<string>} Token Bearer listo para Firestore REST.
 */
async function obtenerToken() {
  const auth = cargarAuthFirebase();
  const cuenta = auth.getGlobalDefaultAccount();
  if (!cuenta || !cuenta.tokens) {
    throw new Error('No hay sesión de Firebase CLI. Ejecuta: firebase login');
  }

  const venceEn = Number(cuenta.tokens.expires_at || 0);
  if (cuenta.tokens.access_token && venceEn > Date.now() + 60_000) {
    return cuenta.tokens.access_token;
  }

  const refrescado = await auth.getAccessToken(
    cuenta.tokens.refresh_token,
    cuenta.tokens.scopes
  );
  const token = typeof refrescado === 'string' ? refrescado : refrescado?.access_token;
  if (!token) throw new Error('No se pudo refrescar la sesión de Firebase CLI. Vuelve a iniciar sesión.');
  return token;
}

/**
 * Normaliza una ruta de documento y elimina el prefijo REST si viene incluido.
 *
 * @param {string} ruta Ruta escrita por la persona, con `/`.
 * @returns {string[]} Segmentos de colección/documento.
 */
function segmentosDeDocumento(ruta) {
  const limpia = String(ruta || '')
    .trim()
    .replace(/^projects\/[^/]+\/databases\/\(default\)\/documents\//, '')
    .replace(/^\/+|\/+$/g, '');
  if (!limpia) throw new Error('Falta la ruta del documento.');
  const segmentos = limpia.split('/').filter(Boolean);
  if (segmentos.length % 2 !== 0) {
    throw new Error('La ruta debe ser un documento (colección/documento/...), no una colección.');
  }
  return segmentos;
}

/**
 * Construye la URL REST de un documento.
 *
 * @param {string} proyecto Proyecto de Firebase.
 * @param {string[]} segmentos Segmentos del documento.
 * @returns {string} URL codificada.
 */
function urlDocumento(proyecto, segmentos) {
  const ruta = segmentos.map(encodeURIComponent).join('/');
  return `${FIRESTORE_BASE}/projects/${encodeURIComponent(proyecto)}/databases/(default)/documents/${ruta}`;
}

/**
 * Construye la URL REST de una colección.
 *
 * @param {string} proyecto Proyecto de Firebase.
 * @param {string[]} segmentos Segmentos de la colección.
 * @param {number} limite Máximo de documentos.
 * @returns {string} URL codificada.
 */
function urlColeccion(proyecto, segmentos, limite) {
  const ruta = segmentos.map(encodeURIComponent).join('/');
  return `${FIRESTORE_BASE}/projects/${encodeURIComponent(proyecto)}/databases/(default)/documents/${ruta}?pageSize=${limite}`;
}

/**
 * Ejecuta una petición contra Firestore REST.
 *
 * @param {string} url URL completa.
 * @param {object} opciones Opciones de fetch.
 * @returns {Promise<{status:number, json:any, texto:string}>} Respuesta normalizada.
 */
async function pedirFirestore(url, opciones = {}) {
  const token = await obtenerToken();
  const respuesta = await fetch(url, {
    ...opciones,
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      ...(opciones.headers || {})
    }
  });
  const texto = await respuesta.text();
  let json = null;
  if (texto) {
    try {
      json = JSON.parse(texto);
    } catch {
      json = null;
    }
  }
  return { status: respuesta.status, json, texto };
}

/**
 * Convierte el nombre REST de un documento en su ruta legible.
 *
 * @param {string} nombre Nombre completo devuelto por Firestore.
 * @returns {string} Ruta después de `/documents/`.
 */
function rutaLegible(nombre) {
  return String(nombre || '').split('/documents/').pop() || '';
}

/**
 * Guarda una copia JSON del documento antes de cualquier borrado.
 *
 * @param {string} proyecto Proyecto de Firebase.
 * @param {string} ruta Ruta legible del documento.
 * @param {object} documento Documento devuelto por Firestore.
 * @returns {string} Ruta del respaldo creado.
 */
function guardarRespaldo(proyecto, ruta, documento) {
  fs.mkdirSync(BACKUP_DIR, { recursive: true });
  const marca = new Date().toISOString().replace(/[:.]/g, '-');
  const nombreSeguro = ruta.replace(/[^a-zA-Z0-9_-]+/g, '_').slice(0, 120);
  const archivo = path.join(BACKUP_DIR, `${marca}_${nombreSeguro}.json`);
  fs.writeFileSync(
    archivo,
    JSON.stringify(
      {
        proyecto,
        ruta,
        respaldadoEn: new Date().toISOString(),
        documento
      },
      null,
      2
    ),
    'utf8'
  );
  return archivo;
}

/**
 * Agrega una línea de auditoría local al historial de borrados.
 *
 * @param {object} entrada Datos del borrado.
 */
function auditar(entrada) {
  fs.mkdirSync(path.dirname(AUDIT_FILE), { recursive: true });
  fs.appendFileSync(AUDIT_FILE, `${JSON.stringify(entrada)}\n`, 'utf8');
}

/**
 * Muestra un documento sin modificarlo.
 *
 * @param {string} proyecto Proyecto de Firebase.
 * @param {string[]} segmentos Segmentos del documento.
 * @param {boolean} completo Si se imprime el JSON completo.
 */
async function previsualizar(proyecto, segmentos, completo) {
  const ruta = segmentos.join('/');
  const respuesta = await pedirFirestore(urlDocumento(proyecto, segmentos));
  if (respuesta.status === 404) {
    console.log(`NO EXISTE: ${ruta}`);
    process.exitCode = 2;
    return;
  }
  if (respuesta.status !== 200) {
    throw new Error(`Firestore respondió ${respuesta.status}: ${respuesta.texto.slice(0, 500)}`);
  }
  console.log(`EXISTE: ${ruta}`);
  console.log(`Actualizado: ${respuesta.json?.updateTime || 'sin dato'}`);
  console.log(`Campos: ${Object.keys(respuesta.json?.fields || {}).join(', ') || 'ninguno'}`);
  if (completo) {
    console.log(JSON.stringify(respuesta.json, null, 2));
  }
}

/**
 * Lista los documentos de una colección.
 *
 * @param {string} proyecto Proyecto de Firebase.
 * @param {string[]} segmentos Segmentos de la colección.
 * @param {number} limite Máximo de documentos.
 */
async function listar(proyecto, segmentos, limite) {
  const respuesta = await pedirFirestore(urlColeccion(proyecto, segmentos, limite));
  if (respuesta.status !== 200) {
    throw new Error(`Firestore respondió ${respuesta.status}: ${respuesta.texto.slice(0, 500)}`);
  }
  const documentos = respuesta.json?.documents || [];
  if (documentos.length === 0) {
    console.log('Sin documentos.');
    return;
  }
  documentos.forEach((doc) => console.log(rutaLegible(doc.name)));
}

/**
 * Borra un documento exacto después de respaldarlo.
 *
 * @param {string} proyecto Proyecto de Firebase.
 * @param {string[]} segmentos Segmentos del documento.
 * @param {string} confirmacion Frase escrita por la persona.
 * @param {boolean} dryRun Si solo se previsualiza.
 * @param {boolean} forceInventario Si acepta borrar un documento de inventario sin limpieza canónica.
 */
async function borrar(proyecto, segmentos, confirmacion, dryRun, forceInventario) {
  const ruta = segmentos.join('/');
  const fraseEsperada = `BORRAR ${ruta}`;
  if (confirmacion !== fraseEsperada) {
    throw new Error(`Confirmación incorrecta. Escribe exactamente: ${fraseEsperada}`);
  }

  if (ruta.includes('/inventario/') && !forceInventario) {
    throw new Error(
      'Esa ruta es un producto de inventario. Para no dejar lotes, kardex, índices ni ficha maestra huérfanos, usa la acción "Eliminar producto" de la app. Si aun así quieres borrar solo el documento, agrega --force-inventario.'
    );
  }

  const respuesta = await pedirFirestore(urlDocumento(proyecto, segmentos));
  if (respuesta.status === 404) {
    throw new Error(`El documento no existe: ${ruta}`);
  }
  if (respuesta.status !== 200) {
    throw new Error(`Firestore respondió ${respuesta.status}: ${respuesta.texto.slice(0, 500)}`);
  }

  console.log(`Documento: ${ruta}`);
  console.log(`Campos: ${Object.keys(respuesta.json?.fields || {}).join(', ') || 'ninguno'}`);
  if (dryRun) {
    console.log('DRY RUN: no se borró nada.');
    return;
  }

  const respaldo = guardarRespaldo(proyecto, ruta, respuesta.json);
  console.log(`Respaldo: ${respaldo}`);

  const borrado = await pedirFirestore(urlDocumento(proyecto, segmentos), { method: 'DELETE' });
  if (borrado.status !== 200) {
    throw new Error(`No se pudo borrar (${borrado.status}): ${borrado.texto.slice(0, 500)}`);
  }

  const verificacion = await pedirFirestore(urlDocumento(proyecto, segmentos));
  if (verificacion.status !== 404) {
    throw new Error(`El documento sigue existiendo después del borrado (${verificacion.status}).`);
  }

  auditar({
    fecha: new Date().toISOString(),
    proyecto,
    ruta,
    accion: 'BORRAR_DOCUMENTO',
    respaldo,
    resultado: 'OK',
    actor: process.env.USERNAME || process.env.USER || 'desconocido'
  });
  console.log(`BORRADO Y VERIFICADO: ${ruta}`);
}

/**
 * Interpreta los argumentos de línea de comandos.
 *
 * @param {string[]} argv Argumentos sin `node` ni el script.
 * @returns {object} Comando, posición y banderas.
 */
function leerArgumentos(argv) {
  const posicionales = [];
  const banderas = {};
  for (let i = 0; i < argv.length; i++) {
    const actual = argv[i];
    if (actual.startsWith('--')) {
      const clave = actual.slice(2);
      const siguiente = argv[i + 1];
      if (!siguiente || siguiente.startsWith('--')) {
        banderas[clave] = true;
      } else {
        banderas[clave] = siguiente;
        i++;
      }
    } else {
      posicionales.push(actual);
    }
  }
  return { comando: posicionales[0], posicionales: posicionales.slice(1), banderas };
}

/**
 * Punto de entrada del comando.
 */
async function main() {
  const { comando, posicionales, banderas } = leerArgumentos(process.argv.slice(2));
  if (!comando || comando === 'help' || banderas.help) {
    console.log(`Uso:
  node tools/farmadon-admin/farmadon-admin.js preview <rutaDocumento> [--json]
  node tools/farmadon-admin/farmadon-admin.js list <rutaColeccion> [--limit 20]
  node tools/farmadon-admin/farmadon-admin.js delete <rutaDocumento> --confirm "BORRAR <rutaDocumento>" [--dry-run] [--force-inventario]

Ejemplo:
  node tools/farmadon-admin/farmadon-admin.js preview farmaciapp/app/farmacias/FARMACIA/sucursales/SEDE/inventario/PRODUCTO
  node tools/farmadon-admin/farmadon-admin.js delete farmaciapp/app/farmacias/FARMACIA/sucursales/SEDE/inventario/PRODUCTO --confirm "BORRAR farmaciapp/app/farmacias/FARMACIA/sucursales/SEDE/inventario/PRODUCTO"`);
    return;
  }

  const proyecto = resolverProyecto(banderas.project);
  const ruta = posicionales[0];
  if (!ruta) throw new Error('Falta la ruta.');

  if (comando === 'preview') {
    const segmentos = segmentosDeDocumento(ruta);
    await previsualizar(proyecto, segmentos, Boolean(banderas.json));
    return;
  }

  if (comando === 'list') {
    const segmentos = String(ruta).replace(/^\/+|\/+$/g, '').split('/').filter(Boolean);
    if (segmentos.length % 2 === 0) {
      throw new Error('La ruta de colección debe tener un número impar de segmentos.');
    }
    await listar(proyecto, segmentos, Number(banderas.limit || 20));
    return;
  }

  if (comando === 'delete') {
    const segmentos = segmentosDeDocumento(ruta);
    await borrar(
      proyecto,
      segmentos,
      String(banderas.confirm || ''),
      Boolean(banderas['dry-run']),
      Boolean(banderas['force-inventario'])
    );
    return;
  }

  throw new Error(`Comando desconocido: ${comando}`);
}

main().catch((error) => {
  console.error(`ERROR: ${error.message}`);
  process.exit(1);
});
