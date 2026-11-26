# SPEC-001: Navegación entre conversaciones y mensajes no leídos

- **Estado:** Implementada
- **Fecha:** 2026-11-25

## 1. Objetivo y Contexto (Por qué)
El asesor necesita cambiar rápidamente entre clientes y detectar qué conversaciones tienen mensajes nuevos, para atenderlos desde el panel web.

## 2. Alcance
### Incluye (In-Scope)
- Cabecera con botón de menú que abre y cierra la lista de clientes de prueba.
- Indicador circular rojo en el botón del menú cuando exista al menos una conversación no leída.
- Indicador circular rojo junto al nombre de cada cliente cuya conversación tenga mensajes no leídos.
- Cambio de conversación al seleccionar un cliente y visualización de su historial sintético.
- Recepción simulada de mensajes nuevos para probar los indicadores.
- Los mensajes nuevos recibidos en la conversación activa se muestran sin marcarla como no leída.

### No Incluye (Out-of-Scope)
- Conexión con el backend, Telegram, webhook o SSE; se abordará en otra iteración.
- Envío de mensajes desde el panel.
- Grupos, archivos, datos reales o inteligencia artificial.

## 3. Historias de Usuario y Flujos
### HU-01: Detectar y cambiar conversaciones
- **Como** asesor
- **Quiero** abrir la lista de clientes, reconocer conversaciones con mensajes pendientes y seleccionar un cliente
- **Para** consultar su conversación y atenderla.

**Criterios de Aceptación:**
- **Dado** que el menú está cerrado, **cuando** el asesor pulsa el botón de menú, **entonces** se muestra la lista de clientes de prueba.
- **Dado** que llega un mensaje simulado a una conversación no activa, **cuando** se actualiza el panel, **entonces** aparece un punto rojo en el botón del menú y junto al cliente correspondiente.
- **Dado** que hay varias conversaciones no leídas, **cuando** el asesor abre el menú, **entonces** cada cliente no leído tiene su propio indicador y el indicador global permanece visible.
- **Dado** que una conversación está marcada como no leída, **cuando** el asesor selecciona ese cliente, **entonces** cambia el historial mostrado y la conversación queda marcada como leída.
- **Dado** que hay otras conversaciones no leídas, **cuando** el asesor abre una de ellas, **entonces** sus indicadores se limpian y los de las demás permanecen.
- **Dado** que llega un mensaje simulado a la conversación activa, **cuando** el panel lo muestra, **entonces** aparece en el historial sin activar el indicador de no leído para esa conversación.

## 4. Reglas de Negocio y Casos Borde
- El indicador global se muestra mientras exista al menos una conversación no leída.
- El indicador de una conversación desaparece al seleccionarla; los indicadores de otras conversaciones no cambian.
- El punto rojo debe tener una etiqueta accesible que comunique que hay mensajes sin leer; el color no será la única señal.
- La lista y los mensajes usados en esta iteración son sintéticos.

## 5. Impacto en Contratos y Datos
- **API (`openapi.yaml`):** Sin cambios en esta iteración; los mensajes entrantes se simulan.
- **Base de datos (`database-schema.sql`):** Sin cambios en esta iteración.
