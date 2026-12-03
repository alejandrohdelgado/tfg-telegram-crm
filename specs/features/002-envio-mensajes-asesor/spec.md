# SPEC-002: Envío local de mensajes del asesor

- **Estado:** Implementada
- **Fecha:** 2026-11-26

## 1. Objetivo y Contexto (Por qué)
El asesor necesita responder desde el panel a la conversación seleccionada. Antes de integrar el backend y la persistencia, esta iteración permitirá probar el flujo de composición y envío usando únicamente el estado local del frontend y datos sintéticos.

## 2. Alcance
### Incluye (In-Scope)
- Mostrar una barra de composición al pie de la conversación activa, con un campo de texto multilínea y un botón «Enviar».
- Enviar el mensaje al pulsar el botón o la tecla `Enter`.
- Permitir insertar una nueva línea con `Shift+Enter`.
- Añadir localmente el mensaje enviado a la conversación activa con el remitente `advisor`.
- Limpiar el campo después de un envío válido.
- Impedir el envío de contenido vacío o compuesto únicamente por espacios.
- Desplazar el historial automáticamente hasta el último mensaje después del envío.
- Proporcionar etiquetas accesibles para el campo de texto y el botón.
- Mantener la interfaz coherente con el diseño existente y usable en pantallas estrechas.

### No Incluye (Out-of-Scope)
- Conexión con backend, API, base de datos, Telegram, webhook o SSE.
- Persistencia de mensajes entre recargas.
- Estados de entrega, reintentos o tratamiento de errores de red.
- Grupos, archivos, datos reales o inteligencia artificial.

## 3. Historias de Usuario y Flujos
### HU-01: Enviar una respuesta local
- **Como** asesor
- **Quiero** escribir y enviar un mensaje desde la conversación seleccionada
- **Para** responder al cliente desde el panel.

**Criterios de Aceptación:**
- **Dada** una conversación seleccionada, **cuando** el asesor consulta el historial, **entonces** se muestran el campo de composición y el botón «Enviar» al pie de la conversación.
- **Dado** un texto válido, **cuando** el asesor pulsa «Enviar», **entonces** el mensaje aparece en esa conversación identificado como enviado por el asesor y el campo queda vacío.
- **Dado** un texto válido, **cuando** el asesor pulsa `Enter`, **entonces** el mensaje se envía igual que al pulsar el botón.
- **Dado** un texto en composición, **cuando** el asesor pulsa `Shift+Enter`, **entonces** se inserta una nueva línea y no se envía el mensaje.
- **Dado** que el campo está vacío o solo contiene espacios, **cuando** se intenta enviar, **entonces** no se añade ningún mensaje y el botón no permite el envío.
- **Cuando** se añade un mensaje, **entonces** el historial se desplaza para mostrar el último mensaje.
- **Dado** que no hay una conversación seleccionada, **cuando** se muestra el panel, **entonces** no se muestra la barra de composición.
- **Cuando** se usan tecnologías de asistencia o navegación por teclado, **entonces** el campo y el botón tienen nombres accesibles y controles enfocables.

## 4. Reglas de Negocio y Casos Borde
- Solo se puede enviar a la conversación actualmente seleccionada.
- El mensaje se valida sin espacios al principio o al final; un contenido vacío tras esa validación no se envía.
- Todo mensaje añadido por esta función tiene `sender: 'advisor'` y un identificador único dentro del estado local.
- El envío local no debe marcar la conversación como no leída.
- El campo conserva los saltos de línea escritos con `Shift+Enter`.
- Los mensajes usados en esta iteración son sintéticos y desaparecen al reiniciar o recargar la aplicación.

## 5. Impacto en Contratos y Datos
- **API (`openapi.yaml`):** Sin cambios; no existe comunicación con el backend en esta iteración.
- **Base de datos (`database-schema.sql`):** Sin cambios; no se persisten mensajes.
- **Frontend:** Se ampliará el estado/almacén local para agregar mensajes del asesor y la vista del historial incorporará el compositor.

## 6. Pruebas
- Probar la lógica local para añadir un mensaje a la conversación seleccionada, asignar el remitente correcto y mantener sus indicadores de lectura.
- Probar que el contenido vacío no añade mensajes.
- Probar el envío desde el botón y mediante `Enter`, y que `Shift+Enter` conserva una nueva línea.
- Probar que el compositor no aparece sin una conversación seleccionada.
- Probar la limpieza del campo, el auto-scroll tras enviar y los nombres accesibles.
