# Reparto del frontend

| Persona | Módulos | Carpeta |
|---|---|---|
| Juan Sebastián López | Base del proyecto, autenticación, estructura de la app, tickets, README | `core/`, `shared/`, `features/auth`, `features/tickets`, `features/home` |
| Jonyer | Agente de IA, indicadores, notificaciones | `features/agent`, `features/dashboard`, `features/notifications` |
| Lizeth | Administración e inactivos | `features/administration` |

El contrato de la API está en [`docs/api.md`](../../docs/api.md) (en la raíz del repositorio). Ante una diferencia, manda el código del backend.

## Lo que ya está listo para usar

No lo vuelvas a construir: impórtalo.

| Necesitas | Usa | Archivo |
|---|---|---|
| Saber quién está conectado y su rol | `SessionService` (`profile()`, `role()`) | `@core/auth/session.service` |
| Proteger una ruta por rol | `roleGuard('ADMIN')` en `canMatch` | `@core/auth/guards` |
| Traducir un error HTTP | `toAppError(e)` → `{ status, message, fieldErrors, retryAfterSeconds }` | `@core/http/app-error` |
| Una lista paginada con `X-Total-Count` | `PagedList` (cargando, error, filas, total, página) | `@core/http/paged-list` |
| Leer la respuesta paginada | `toPage` y `toParams` (omite vacíos) | `@shared/util/http` |
| La URL de la API y los intervalos de sondeo | `inject(APP_CONFIG)` (`apiUrl`, `notificationsPollMs`) | `@shared/util/app-config` |
| Categorías, prioridades y técnicos con carga | `CatalogService` (`clear()` tras crear o editar categorías) | `@shared/data-access/catalog.service` |
| Etiqueta, color e icono de un enum | `statusMeta`, `priorityMeta`, `roleMeta`, `notificationMeta` y `<app-badge>` | `@shared/domain/labels`, `@shared/ui/badge` |
| Estados de la vista | `<app-loading>`, `<app-empty>`, `<app-error-state (retry)>`, `<app-alert>` | `@shared/ui/view-state` |
| Paginador | `<app-paginator [page] [size] [total] (pageChange)>` | `@shared/ui/paginator` |
| Confirmar "Desactivar" | `<app-confirm-dialog [open] [danger] (confirmed) (closed)>` | `@shared/ui/confirm-dialog` |
| Título de página con acciones | `<app-page-header title subtitle>` | `@shared/ui/page-header` |
| Iconos (nunca emojis) | `<app-icon name="...">`; si falta uno, agrégalo en la lista | `@shared/ui/icon` |
| Validar como el backend | `textRule`, `numberRule`, `passwordPolicy`, `EMAIL_STRICT` | `@shared/forms/validators` |
| Error junto al campo | `<app-field-error [control]>`, `isInvalid()` y `applyServerErrors(form, e.fieldErrors)` | `@shared/forms/*` |
| Fechas en es-CO | Pipes `dateTime` y `relativeTime` | `@shared/util/date-time` |

Clases CSS globales: `btn btn-primary|secondary|danger|ghost`, `input`, `field-label`, `panel`, `data-table`. Los colores son tokens (`bg-surface`, `text-muted`, `border-line`, `text-danger`...) y funcionan en tema claro y oscuro.

Como ejemplo completo, usa `features/tickets`: modelos en `models/`, HTTP en `data-access/*.api.ts`, store con signals en `data-access/*.store.ts` provisto en la ruta, páginas en `pages/` y componentes de presentación en `components/`.

## Reglas que el lint hace cumplir

- Una funcionalidad no importa de otra (`features/agent` no puede importar de `features/tickets`). Si necesitas algo de otra, se sube a `shared`; avísale a Juan Sebastián.
- `shared` no importa de `core` ni de `features`.
- Entre capas se usan los alias, no rutas relativas.
- Sin `any`, componentes `OnPush`.

Antes de subir cambios corre: `npm run lint`, `npm test` y `npm run build`. Los tres deben pasar sin avisos.

## Jonyer: agente, indicadores y notificaciones

Las rutas están protegidas en `app.routes.ts`: `/agente/**` (solo ADMIN), `/indicadores` (ADMIN y SUPERVISOR) y `/notificaciones` (todos los usuarios autenticados).

**Agente (`features/agent`)**

- [x] `/agente/bandeja`: `GET /agent/decisions/pending` paginado, de la más antigua a la más reciente.
- [x] `/agente/tickets/:id`: expediente con `GET /agent/decisions?ticketId=` y enlace desde el detalle del ticket.
- [x] Vistas de `payload` para TRIAGE, ASSIGNMENT, REASSIGNMENT/ESCALATION y HANDOFF, con validación y vista genérica de respaldo.
- [x] Revisión `PUT /agent/decisions/{id}/review` para decisiones `PENDING`, con validación y pruebas unitarias. El contrato no admite adjuntos.
- [x] Asignación `POST /agent/tickets/{id}/assignment`: técnico activo, disponible, con cupo y distinto del actual (`CatalogService.technicians()`).
- [x] `/agente/ajustes`: `GET /agent/settings` y `PUT /agent/settings/{key}` con validación de rangos.

**Indicadores (`features/dashboard`)**

- [x] `GET /reports/summary` y `GET /reports/technicians`. El backend no ofrece filtros ni series históricas; la carga cuenta asignaciones vigentes en estados no finales, que pueden incluir resueltos.
- [x] `/reports` y `/reports/**` redirigen a `/indicadores` bajo los mismos permisos.
- [ ] Si se quiere que sea la portada de ADMIN o SUPERVISOR, se cambia en `core/auth/home-path.ts`.

**Notificaciones (`features/notifications`)**

- [x] Lista paginada `GET /notifications?unread=&page=&size=`, `PUT /notifications/{id}/read` y `PUT /notifications/read-all`.
- [x] Contador en la barra: `GET /notifications/unread-count` cada `APP_CONFIG.notificationsPollMs` (30 s). El sondeo se detiene con la pestaña oculta o sin sesión y se reanuda al volver.

## Lizeth: administración

La ruta `/administracion/**` ya existe, protegida para ADMIN, con su entrada en el menú. Reemplaza la página provisional de `administration.routes.ts`.

- [ ] Empieza por **categorías** como patrón (lista, crear, editar, desactivar) y replícalo en los demás. Tras crear o editar una categoría, llama a `CatalogService.clear()`.
- [ ] Tipos de cliente, clientes, técnicos y sus especialidades (`/technicians/{id}/skills`), reglas SLA (sin botón de eliminar), artículos y usuarios y roles.
- [ ] Los PUT reemplazan el recurso completo: envía siempre todos los campos. Si omites `available`, el técnico queda no disponible.
- [ ] DELETE es borrado lógico: botón "Desactivar" con `<app-confirm-dialog>`. Los inactivos se listan y reactivan en `/administration/archived/{recurso}`.
- [ ] 409 al desactivar (categoría o cliente con tickets abiertos, tipo de cliente con clientes activos, técnico con tickets asignados): muestra el `detail` y recarga.
- [ ] Validaciones de la tabla de la sección 5 de la guía, con `textRule` y `numberRule`. Para patrones con `\p{L}` usa la bandera `u`.
- [ ] Usuarios: lista paginada con filtros `role`, `active` y `q`; crear (contraseña con `passwordPolicy()`), cambiar rol, cliente y activo. Nadie puede cambiar su propio rol ni desactivarse.
