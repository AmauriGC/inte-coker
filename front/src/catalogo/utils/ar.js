/**
 * Ayudas para "Ver en mi espacio" cuando model-viewer no puede abrir el AR por su cuenta.
 *
 * En Android, model-viewer abre Scene Viewer con un enlace intent:// a la app de Google. Si el
 * navegador no sabe abrir ese enlace (el de Xiaomi, el que va dentro de Facebook o Instagram)
 * o falta la app de Google o ARCore, Android vuelve a la página y model-viewer deja de ofrecer
 * AR. Aquí se distingue cada caso para decirle a la persona qué hacer.
 */

const UA = typeof navigator === 'undefined' ? '' : navigator.userAgent;

export const ES_ANDROID = /android/i.test(UA);
export const ES_IOS = /iPad|iPhone|iPod/.test(UA) || (/Macintosh/.test(UA) && typeof navigator !== 'undefined' && navigator.maxTouchPoints > 1);

/** Navegador dentro de otra app (Facebook, Instagram, TikTok, LINE) o WebView de Android. */
const EN_APP = /FBAN|FBAV|FB_IAB|Instagram|Line\/|TikTok|musical_ly|Snapchat|; wv\)/i.test(UA);
/** Navegadores de Android que no abren bien los enlaces intent:// a otras apps. */
const NAVEGADOR_LIMITADO = /MiuiBrowser|XiaoMi|HeyTapBrowser|OppoBrowser|VivoBrowser|Firefox|OculusBrowser/i.test(UA);
/** En iPhone, Quick Look solo abre desde Safari (o un navegador que lo admita); no desde apps. */
const IOS_FUERA_DE_SAFARI = ES_IOS && (EN_APP || /GSA\//.test(UA));

/**
 * Qué decir cuando el AR no se pudo abrir:
 * 'computadora' | 'app' (navegador dentro de una app) | 'navegador' (Android, no es Chrome)
 * | 'ios-app' | 'android' (Chrome, pero falta la app de Google o ARCore) | 'ios' (iPhone viejo).
 */
export function casoSinAR() {
  if (ES_ANDROID) {
    if (EN_APP) return 'app';
    if (NAVEGADOR_LIMITADO) return 'navegador';
    return 'android';
  }
  if (ES_IOS) return IOS_FUERA_DE_SAFARI ? 'ios-app' : 'ios';
  return 'computadora';
}

/** Abre esta misma página en Chrome (Android), desde otro navegador o desde una app. */
export function abrirEnChrome() {
  const { host, pathname, search } = window.location;
  window.location.href = `intent://${host}${pathname}${search}#Intent;scheme=https;package=com.android.chrome;end`;
}

/**
 * Abre Scene Viewer directo con el modelo, a escala real y en el piso. Con ar_preferred, si el
 * teléfono no tiene ARCore se abre el visor 3D de Google en lugar de fallar.
 * Si no hay app de Google, Android vuelve a la página con #sin-ar.
 */
export function abrirSceneViewer(urlModelo, titulo) {
  const modelo = new URL(urlModelo, window.location.href);
  const volver = new URL(window.location.href);
  volver.hash = 'sin-ar';
  const params = new URLSearchParams({
    file: modelo.toString(),
    mode: 'ar_preferred',
    resizable: 'false',
    disable_occlusion: 'true',
    title: titulo,
  });
  window.location.href = `intent://arvr.google.com/scene-viewer/1.2?${params}#Intent;scheme=https;`
    + `package=com.google.android.googlequicksearchbox;action=android.intent.action.VIEW;`
    + `S.browser_fallback_url=${encodeURIComponent(volver.toString())};end;`;
}

export const URL_ARCORE = 'https://play.google.com/store/apps/details?id=com.google.ar.core';

/** Textos del aviso para cada caso de casoSinAR(); las acciones las pone la pantalla. */
export const AVISOS_AR = {
  computadora: {
    titulo: 'AR disponible en tu celular',
    texto: 'Abre esta página en un teléfono Android o en un iPhone para ver el mueble a escala real en tu espacio.',
    boton: 'Entendido',
    extra: 'Copiar enlace',
  },
  app: {
    titulo: 'Ábrelo en Chrome',
    texto: 'El navegador de esta app no abre la realidad aumentada. Abre la página en Chrome para ver el mueble en tu espacio.',
    boton: 'Abrir en Chrome',
    extra: 'Copiar enlace',
  },
  navegador: {
    titulo: 'Ábrelo en Chrome',
    texto: 'Este navegador no abre la realidad aumentada. Abre la página en Chrome para ver el mueble a escala real en tu espacio.',
    boton: 'Abrir en Chrome',
    extra: 'Copiar enlace',
  },
  android: {
    titulo: 'No se abrió la realidad aumentada',
    texto: 'Tu teléfono necesita la app de Google y "Servicios de Google Play para RA" (ARCore). Si ya los tienes, inténtalo otra vez.',
    boton: 'Intentar de nuevo',
    extra: 'Instalar ARCore',
  },
  'ios-app': {
    titulo: 'Ábrelo en Safari',
    texto: 'Desde esta app no se abre la realidad aumentada. Toca el menú y elige "Abrir en Safari", o copia el enlace.',
    boton: 'Entendido',
    extra: 'Copiar enlace',
  },
  ios: {
    titulo: 'Realidad aumentada no disponible',
    texto: 'Abre esta página en Safari, en un iPhone o iPad con iOS 12 o más reciente, para ver el mueble en tu espacio.',
    boton: 'Entendido',
    extra: 'Copiar enlace',
  },
};
