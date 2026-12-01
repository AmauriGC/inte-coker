# FASE 28 · AR en el teléfono

- Maestro: MAESTRO_proyecto.md
- Estado: En progreso
- Fecha: 01/12/2026
- Traza: HU-I04 (#59, #118)

## Objetivo

Con HTTPS listo (fase 24), que "Ver en mi espacio" abra el AR en Android y en iPhone. En un
Redmi Note 15 apareció el aviso "AR disponible en tu celular": `model-viewer` respondió
`canActivateAR = false`.

## Cambios

- [ ] Diagnóstico: navegador (Chrome, el de Xiaomi o el de una app de mensajería), soporte de
  ARCore y modo de AR elegido.
- [ ] Front: si el modo automático falla en Android, abrir Scene Viewer con el enlace
  `intent://` directo al modelo.
- [ ] Front: aviso según el caso (computadora, navegador dentro de una app, iPhone fuera de
  Safari) con "Abrir en el navegador" o "Copiar enlace".
- [ ] Prueba en Android e iPhone: el mueble aparece a escala real sobre el piso.

## Pruebas

- `npm run lint` y `npm run build`; prueba en los teléfonos del usuario.
