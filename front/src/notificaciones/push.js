import { pushApi } from './api/pushApi';

/**
 * Avisos push en este navegador. Requieren el service worker (solo en producción), HTTPS y, en
 * iPhone, la app agregada a inicio (iOS 16.4 o más reciente). El permiso solo se pide tras un
 * toque en el interruptor de Cuenta, nunca al entrar.
 */

export function soportaPush() {
  return (
    import.meta.env.PROD &&
    typeof window !== 'undefined' &&
    'serviceWorker' in navigator &&
    'PushManager' in window &&
    'Notification' in window
  );
}

/** 'granted' | 'denied' | 'default' | 'no' (sin soporte). */
export function permisoPush() {
  return soportaPush() ? Notification.permission : 'no';
}

async function suscripcionActual() {
  const registro = await navigator.serviceWorker.ready;
  return registro.pushManager.getSubscription();
}

/** Base64 URL a los bytes que pide applicationServerKey. */
function bytesDeClave(base64) {
  const relleno = '='.repeat((4 - (base64.length % 4)) % 4);
  const binario = atob((base64 + relleno).replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from(binario, (c) => c.charCodeAt(0));
}

function nombreNavegador() {
  const ua = navigator.userAgent;
  const navegador = /Edg\//.test(ua) ? 'Edge' : /Firefox/.test(ua) ? 'Firefox' : /Chrome|CriOS/.test(ua) ? 'Chrome' : /Safari/.test(ua) ? 'Safari' : 'Navegador';
  const sistema = /Android/.test(ua) ? 'Android' : /iPhone|iPad/.test(ua) ? 'iPhone' : /Windows/.test(ua) ? 'Windows' : /Mac/.test(ua) ? 'Mac' : /Linux/.test(ua) ? 'Linux' : '';
  return sistema ? `${navegador} en ${sistema}` : navegador;
}

function aCuerpo(suscripcion) {
  const { endpoint, keys } = suscripcion.toJSON();
  return { endpoint, p256dh: keys.p256dh, auth: keys.auth, agente: nombreNavegador() };
}

/** ¿Este navegador ya recibe los avisos de la cuenta? */
export async function pushActivo(signal) {
  if (permisoPush() !== 'granted') return false;
  const suscripcion = await suscripcionActual();
  if (!suscripcion) return false;
  const { suscrito } = await pushApi.estado(suscripcion.endpoint, signal);
  return suscrito;
}

/** Pide permiso (si falta), se suscribe y lo guarda en el back. Devuelve el permiso final. */
export async function activarPush() {
  const { clave, activo } = await pushApi.clave();
  if (!activo) throw new Error('Los avisos en el teléfono no están disponibles por ahora.');
  const permiso = Notification.permission === 'granted' ? 'granted' : await Notification.requestPermission();
  if (permiso !== 'granted') return permiso;
  const registro = await navigator.serviceWorker.ready;
  let suscripcion = await registro.pushManager.getSubscription();
  // Si la suscripción es de otra clave (se cambiaron las claves del servidor), se rehace.
  const nueva = bytesDeClave(clave);
  const actual = suscripcion?.options?.applicationServerKey;
  if (suscripcion && actual && !new Uint8Array(actual).every((b, i) => b === nueva[i])) {
    await suscripcion.unsubscribe();
    suscripcion = null;
  }
  suscripcion ??= await registro.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: nueva });
  await pushApi.guardar(aCuerpo(suscripcion));
  return 'granted';
}

/** Apaga los avisos de la cuenta en este navegador. */
export async function desactivarPush() {
  const suscripcion = await suscripcionActual();
  if (!suscripcion) return;
  await pushApi.borrar(suscripcion.endpoint);
  await suscripcion.unsubscribe();
}

/**
 * Al cerrar sesión: el navegador deja de estar suscrito sin pedir nada al back (la sesión ya
 * no está). Cuando el back intente mandarle un aviso, el servicio push responde 410 y se borra.
 */
export async function olvidarPushLocal() {
  if (!soportaPush()) return;
  try {
    const registro = await navigator.serviceWorker.getRegistration();
    const suscripcion = await registro?.pushManager.getSubscription();
    await suscripcion?.unsubscribe();
  } catch {
    /* sin service worker no hay nada que olvidar */
  }
}

/**
 * Al abrir la app con sesión: si el navegador ya tiene permiso y suscripción (por ejemplo, la
 * renovó el service worker), se manda de nuevo al back para que quede al día.
 */
export async function sincronizarPush() {
  if (permisoPush() !== 'granted') return;
  try {
    const suscripcion = await suscripcionActual();
    if (suscripcion) await pushApi.guardar(aCuerpo(suscripcion));
  } catch {
    /* sin red o push apagado en el servidor: se intenta la próxima vez */
  }
}
