import { obtener } from '../../common/api/cliente';

/** Suscripciones push de este navegador (fase 29). */
export const pushApi = {
  /** { clave, activo }: activo=false si el servidor no tiene claves VAPID. */
  clave: (signal) => obtener('/push/clave', { auth: false, signal }),
  guardar: (suscripcion) => obtener('/push/suscripcion', { metodo: 'POST', cuerpo: suscripcion }),
  estado: (endpoint, signal) => obtener('/push/suscripcion/estado', { metodo: 'POST', cuerpo: { endpoint }, signal }),
  borrar: (endpoint) => obtener('/push/suscripcion', { metodo: 'DELETE', cuerpo: { endpoint } }),
};
