# FASE 28 · AR en el teléfono

- Maestro: MAESTRO_proyecto.md
- Estado: En progreso
- Fecha: 01/12/2026 (PR #276)
- Traza: HU-I04 (#59, #118)

## Objetivo

Con HTTPS listo (fase 24), que "Ver en mi espacio" abra el AR en Android y en iPhone. En un
Redmi Note 15 apareció el aviso "AR disponible en tu celular": `model-viewer` respondió
`canActivateAR = false`.

## Cambios

- [x] Diagnóstico (código de model-viewer 4.4.0): en Android fuera de Firefox siempre ofrece
  Scene Viewer con `mode=ar_preferred`, pero el modo se elige en segundo plano al cargar. Hay
  dos formas de que `canActivateAR` sea `false`:
  1. Se tocó el botón antes de que terminara esa selección.
  2. Un intento anterior de Scene Viewer falló: el navegador no abre enlaces `intent://` (el de
     Xiaomi, el de Facebook o Instagram) o falta la app de Google. Android vuelve a la página
     con `#model-viewer-no-ar-fallback` y model-viewer deja de ofrecer AR, así que el toque
     siguiente mostraba el aviso genérico "AR disponible en tu celular".
- [x] Front: `Visor3D.verEnAR()` ahora es asíncrono y en el teléfono espera hasta 1.5 s a
  que model-viewer elija el modo. Si aun así no se puede, en Android Chrome el aviso ofrece
  "Intentar de nuevo" (Scene Viewer directo con el modelo, escala fija y `ar_preferred`) e
  "Instalar ARCore" (Play Store). Si Scene Viewer no abre, Android vuelve con `#sin-ar` y se
  muestra ese mismo aviso.
- [x] Front: `catalogo/utils/ar.js` con `casoSinAR()` y `AVISOS_AR`: computadora (copiar
  enlace), navegador dentro de una app o navegador de Xiaomi/Oppo/Vivo/Firefox ("Abrir en
  Chrome" con `intent://` a Chrome), iPhone dentro de una app ("Abrir en Safari") e iPhone
  viejo. Se revisó con user agents reales de cada caso.
- [ ] Prueba en Android e iPhone: el mueble aparece a escala real sobre el piso.

## Pruebas

- `npm run lint` y `npm run build` en verde.
- Detección de casos con user agents de Chrome en Redmi, Mi Browser, Instagram (Android e
  iPhone), Safari en iPhone y computadora.
- Falta la prueba en los teléfonos del usuario (Redmi Note 15 y un iPhone): sin ella la fase
  no se cierra.
