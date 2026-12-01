# Endpoints pendientes en el backend

Pantallas del frontend que necesitan algo que la API todavía no ofrece. No se simula nada en el cliente: se pide al equipo del backend.

| Pantalla | Qué falta | Hoy en el frontend |
|---|---|---|
| Ingresar | Recuperar la contraseña olvidada (solicitud y restablecimiento) | No se muestra el enlace "¿Olvidaste tu contraseña?" |
| Menú de usuario | Cambiar la propia contraseña | No se ofrece |
| Detalle del ticket (sugerencias) | Leer un artículo de conocimiento sin ser ADMIN (`GET /api/articles/{id}` o similar) | Se muestran el título y el fragmento (`snippet`) de la sugerencia, sin enlace al artículo completo |

Fuera de alcance por diseño del backend, y no son pendientes: adjuntos, edición o borrado de tickets y comentarios, WebSockets/SSE (las notificaciones se consultan por sondeo) y series históricas para gráficos.
