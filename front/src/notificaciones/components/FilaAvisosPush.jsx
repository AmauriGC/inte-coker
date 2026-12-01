import { BellRing } from 'lucide-react';
import { motion } from 'motion/react';
import { useEffect, useState } from 'react';
import Interruptor from '../../common/components/Interruptor';
import { abrirHojaInstalar } from '../../pwa/estadoPwa';
import { usePwa } from '../../pwa/usePwa';
import { pushApi } from '../api/pushApi';
import { useNotificaciones } from '../context/NotificacionesContext';
import { activarPush, desactivarPush, permisoPush, pushActivo, soportaPush } from '../push';

/**
 * "Avisos en este teléfono" en Cuenta (fase 29). Estados: sin soporte (se oculta), iPhone sin
 * instalar (lleva a la guía), bloqueados por el navegador (cómo reactivarlos), apagados o activos.
 * Si el servidor no tiene push (sin claves VAPID), no se muestra.
 */
export default function FilaAvisosPush({ i = 0 }) {
  const { ios, instalada } = usePwa();
  const { notificar } = useNotificaciones();
  const [servidor, setServidor] = useState(null);
  const [activo, setActivo] = useState(false);
  const [permiso, setPermiso] = useState(permisoPush);
  const [ocupado, setOcupado] = useState(false);
  const soporte = soportaPush();
  const iosSinInstalar = ios && !instalada && !soporte;

  useEffect(() => {
    if (!soporte && !iosSinInstalar) return undefined;
    const control = new AbortController();
    pushApi
      .clave(control.signal)
      .then(({ activo: hay }) => {
        setServidor(hay);
        if (hay && soporte) return pushActivo(control.signal).then(setActivo);
        return undefined;
      })
      .catch(() => setServidor(false));
    return () => control.abort();
  }, [soporte, iosSinInstalar]);

  if (!servidor || (!soporte && !iosSinInstalar)) return null;

  async function cambiar(encender) {
    setOcupado(true);
    try {
      if (encender) {
        const final = await activarPush();
        setPermiso(final);
        setActivo(final === 'granted');
        if (final === 'granted') {
          notificar({ tipo: 'exito', titulo: 'Avisos activados', texto: 'Te avisaremos aquí aunque la app esté cerrada.', guardar: false });
        }
      } else {
        await desactivarPush();
        setActivo(false);
      }
    } catch (e) {
      notificar({ tipo: 'error', titulo: 'No se pudieron cambiar los avisos', texto: e.message, guardar: false });
    } finally {
      setOcupado(false);
    }
  }

  const bloqueados = permiso === 'denied';
  const detalle = iosSinInstalar
    ? 'En iPhone llegan con la app en tu pantalla de inicio'
    : bloqueados
      ? 'Bloqueados: actívalos en los ajustes del sitio del navegador'
      : activo
        ? 'Pedidos, entregas y existencias, aunque la app esté cerrada'
        : 'Recibe tus pedidos y entregas como notificación';

  return (
    <motion.li initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0, transition: { delay: 0.05 * i } }}>
      <div className="flex items-center gap-3.5 rounded-2xl px-3 py-3">
        <span className="grid size-10 place-items-center rounded-xl bg-crema text-tinta">
          <BellRing className="size-[19px]" aria-hidden />
        </span>
        <span className="min-w-0 flex-1">
          <span className="block text-[15px] font-semibold">Avisos en este teléfono</span>
          <span className="block text-[12.5px] text-gris">{detalle}</span>
        </span>
        {iosSinInstalar ? (
          <button type="button" onClick={abrirHojaInstalar} className="shrink-0 text-[13px] font-semibold text-terracota">
            Instalar
          </button>
        ) : (
          <Interruptor activo={activo} alCambiar={cambiar} etiqueta="Avisos en este teléfono" deshabilitado={ocupado || bloqueados} />
        )}
      </div>
    </motion.li>
  );
}
