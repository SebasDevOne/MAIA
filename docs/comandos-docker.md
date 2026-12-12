# Comandos de Docker para MAIA

Todos se ejecutan en PowerShell, desde la raíz del proyecto, con Docker Desktop abierto.

## Antes de la primera vez

Deben existir `.env` (raíz) e `IA/.env`. `IA_SERVICE_API_KEY` y `MAIA_AGENT_LLM_API_KEY` llevan el mismo valor, solo con letras sin tilde, números, puntos y guiones.

## Levantar

| Qué hace | Comando |
|----------|---------|
| Levanta todo | `docker compose up -d` |
| Levanta todo reconstruyendo las imágenes (después de cambiar código) | `docker compose up -d --build` |
| Reconstruye solo el backend | `docker compose up -d --build backend` |
| Reconstruye solo la IA | `docker compose up -d --build ia-service` |
| Levanta la base y la IA, para correr el backend en IntelliJ | `docker compose up -d postgres ia-service` |
| Levanta solo la base de datos | `docker compose up -d postgres` |

Para correr el backend en IntelliJ, el `.env` necesita `MAIA_AGENT_LLM_BASE_URL=http://localhost:18000` y el backend de Docker debe estar detenido (`docker compose stop backend`), porque ambos competirían por el puerto publicado del backend.

## Aplicar cambios en un `.env`

Reiniciar no basta: hay que recrear el contenedor.

```powershell
docker compose up -d --force-recreate backend ia-service
```

## Revisar

| Qué hace | Comando |
|----------|---------|
| Estado de los contenedores | `docker compose ps -a` |
| Registros del backend (últimas 50 líneas) | `docker compose logs --tail 50 backend` |
| Registros de la IA | `docker compose logs --tail 50 ia-service` |
| Registros de la base | `docker compose logs --tail 50 postgres` |
| Registros en vivo (salir con `Ctrl+C`) | `docker compose logs -f` |
| Entrar a la consola de la base (salir con `\q`) | `docker compose exec postgres psql -U maia -d maia` |

## Reiniciar

| Qué hace | Comando |
|----------|---------|
| Reinicia todo | `docker compose restart` |
| Reinicia un servicio | `docker compose restart backend` |

## Bajar

| Qué hace | Comando | ¿Conserva los datos? |
|----------|---------|----------------------|
| Detiene los contenedores | `docker compose stop` | Sí |
| Vuelve a encender los detenidos | `docker compose start` | Sí |
| Detiene solo la IA (deja de llamar a Gemini) | `docker compose stop ia-service` | Sí |
| Detiene y elimina los contenedores | `docker compose down` | Sí |
| Elimina contenedores **y la base de datos** | `docker compose down -v` | **No** |

`docker compose down -v` borra todos los datos locales y no se puede deshacer.

## Datos de demostración

Cargar los artículos para las sugerencias (una vez por base de datos, después de las carpetas 0 a 5 de Postman):

```powershell
Get-Content docs/postman/datos-demo.sql -Raw | docker compose exec -T postgres psql -U maia -d maia
```

## Respaldar y restaurar la base

Crear un respaldo en la carpeta actual:

```powershell
docker compose exec -T postgres pg_dump -U maia -d maia -Fc -f /tmp/maia.dump
docker compose cp postgres:/tmp/maia.dump ./maia.dump
```

Restaurarlo (**reemplaza** los datos actuales; detén antes el backend con `docker compose stop backend`):

```powershell
docker compose cp ./maia.dump postgres:/tmp/maia.dump
docker compose exec -T postgres pg_restore -U maia -d maia --clean --if-exists /tmp/maia.dump
```

El archivo `maia.dump` contiene datos de la aplicación: no lo subas al repositorio.
