import { createHash } from 'node:crypto';
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, relative } from 'node:path';

/** Lista los archivos de public/ relativos a la carpeta ("iconos/icono-192.png"). */
function archivosPublicos(carpeta, base = carpeta) {
  return readdirSync(carpeta).flatMap((nombre) => {
    const ruta = join(carpeta, nombre);
    if (statSync(ruta).isDirectory()) return archivosPublicos(ruta, base);
    return [relative(base, ruta).replaceAll('\\', '/')];
  });
}

/** Expresión del origen del back dentro del SW; con URL relativa es el mismo de la página. */
function origenApi(apiUrl) {
  return apiUrl.startsWith('/') ? 'self.location.origin' : JSON.stringify(new URL(apiUrl).origin);
}

/** Ruta de la raíz del back, con "/" al final: "/" o, detrás del proxy, "/gc-confort/". */
function prefijoApi(apiUrl) {
  const ruta = apiUrl.startsWith('/') ? apiUrl : new URL(apiUrl).pathname;
  return ruta.replace(/\/+$/, '').replace(/api$/, '');
}

/**
 * Genera /sw.js a partir de pwa/sw.js al compilar:
 * - __PRECACHE__: index.html, el JS que carga al inicio, el CSS y los archivos de public/
 *   (menos public/capturas, que son del manifest).
 *   Los chunks diferidos (panel, model-viewer) no se precargan: se guardan cuando se usan.
 * - __VERSION__: hash de la lista, del código del SW y de public, para que cada cambio tenga
 *   su caché estática.
 * - __API_ORIGEN__: origen de VITE_API_URL (para reconocer /api y /uploads). Si la URL es
 *   relativa ("/api", nginx en Docker), el back está en el mismo origen que la página.
 * - __API_PREFIJO__: ruta de la raíz del back ("/" o "/gc-confort/").
 * - __BASE__: ruta donde vive la app ("/" o "/gc-confort/"); toda ruta propia la lleva.
 */
export default function pluginSw({ apiUrl, base = '/' }) {
  let raiz;
  return {
    name: 'gc-service-worker',
    apply: 'build',
    configResolved(config) {
      raiz = config.root;
    },
    generateBundle(_, bundle) {
      const entrada = Object.values(bundle)
        .filter((b) => (b.type === 'chunk' ? !b.isDynamicEntry : b.fileName.endsWith('.css')))
        .map((b) => base + b.fileName);
      // Las capturas del manifest solo las pide el diálogo de instalación: no se precargan.
      const archivos = archivosPublicos(join(raiz, 'public')).filter((ruta) => !ruta.startsWith('capturas/'));
      const publicos = archivos.map((ruta) => base + ruta);
      const precache = [...new Set([base + 'index.html', ...entrada, ...publicos])].sort();
      const plantilla = readFileSync(join(raiz, 'pwa', 'sw.js'), 'utf8');
      // Lista + código del SW + contenido de public: cambiar el manifest o una estrategia también
      // estrena caché (los assets ya traen su hash en el nombre).
      const huella = createHash('sha256').update(precache.join('|')).update(plantilla);
      for (const ruta of archivos) huella.update(readFileSync(join(raiz, 'public', ruta)));
      const version = huella.digest('hex').slice(0, 10);

      this.emitFile({
        type: 'asset',
        fileName: 'sw.js',
        source: plantilla
          .replace("'__VERSION__'", JSON.stringify(version))
          .replace('__PRECACHE__;', JSON.stringify(precache, null, 2) + ';')
          .replace("'__API_ORIGEN__'", origenApi(apiUrl))
          .replace("'__API_PREFIJO__'", JSON.stringify(prefijoApi(apiUrl)))
          .replace("'__BASE__'", JSON.stringify(base)),
      });
    },
  };
}
