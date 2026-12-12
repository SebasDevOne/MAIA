# dev/ — utilidades de desarrollo

Recursos para levantar un entorno local con datos de ejemplo. **Nada de esto corre en
producción**: no son migraciones de Flyway, se ejecutan a mano.

## `seed_dev.sql` — datos dummy para desarrollo/demo

Puebla la base con un escenario realista para probar el agente y ver los
indicadores con datos:

- **4 técnicos** con *skills* por categoría → habilita la **asignación automática**.
- **Clientes** STANDARD / PREMIUM / CRITICAL → muestra el **factor de prioridad**.
- **Artículos de solución** extra → sugerencias (HU-13).
- **10 tickets históricos** (resueltos, cerrados y abiertos) con SLA, asignaciones y
  decisiones del agente → el dashboard de **Indicadores** deja de estar vacío.

Es **idempotente**: se puede correr varias veces sin duplicar.

### Requisitos
- El stack de `compose.yaml` levantado (`docker compose up -d --build`).
- Las migraciones aplicadas (el backend las corre al arrancar) y el admin bootstrap
  creado (`MAIA_BOOTSTRAP_ADMIN_*` en el `.env`).

### Cómo correrlo
```bash
docker compose exec -T postgres psql -U maia -d maia < dev/seed_dev.sql
```

### Cuentas creadas (contraseña `Admin123!`)
| Rol | Correo |
|-----|--------|
| Técnicos | `carlos.tec@maia.local`, `ana.tec@maia.local`, `luis.tec@maia.local`, `marta.tec@maia.local` |
| Clientes | `sofia.cliente@maia.local` (PREMIUM), `jorge.cliente@maia.local` (CRITICAL) |

> El admin (`admin@maia.local`) y su contraseña se definen en el `.env`, no aquí.

### Probar la asignación automática
Entra como un cliente, crea un ticket nuevo y míralo pasar directo a **Asignado**:
el agente lo clasifica con la IA y lo asigna a un técnico con *skill* en esa categoría.
