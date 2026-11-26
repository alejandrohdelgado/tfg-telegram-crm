# Memoria Viva — Pre-Proyecto Investigación Telegram

## Estado Actual
- **Fase:** SPEC-001 implementada: panel estático Angular (T01–T06); build y 14 tests pasan.
- **En curso:** Preparar la siguiente spec atómica para integrar mensajes del backend mediante SSE.

## Decisiones Técnicas Tomadas
- **Interfaz:** Panel web externo en Angular + TypeScript, para un asesor de prueba.
- **Backend y persistencia:** Java + Spring Boot y PostgreSQL local.
- **Telegram:** Bot de prueba que recibe mensajes privados de texto mediante webhook HTTPS y envía una confirmación fija, sin IA.
- **Túnel de desarrollo:** ngrok expondrá temporalmente el webhook local de Spring Boot mediante HTTPS.
- **Actualización del panel:** SSE desde el backend hacia Angular.
- **Alcance excluido:** Datos reales, IA, grupos, archivos y Mini App.
- **Configuración de agentes:** Migrada a nivel global en `~/.config/opencode/` (rol directo con SDD + ODD + TDD).
- **Seguridad y privacidad:** Uso exclusivo de datos sintéticos; el token del bot vive únicamente en el backend mediante variables de entorno.

## Deuda Técnica / Pendientes
- Inicializar el backend Spring Boot y definir sus comandos de build y tests; la integración real con webhook y SSE queda para una siguiente spec.
