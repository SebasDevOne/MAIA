# Demostración de MAIA con Postman

## Antes de la clase

1. Abrir Docker Desktop.
2. En la raíz del proyecto: `docker compose up -d postgres`
3. Levantar el backend con JDK 21, desde `Backend/`: `./mvnw spring-boot:run` (o desde IntelliJ). No recompilar el proyecto mientras se hace la demo.
4. En Postman: **Import** y elegir `docs/postman/MAIA.postman_collection.json`.

Las credenciales del administrador de la colección (`adminEmail` y `adminPassword`) deben coincidir con `MAIA_BOOTSTRAP_ADMIN_*` del `.env`.

Para empezar con la base vacía: `docker compose down -v` (borra **todos** los datos locales de MAIA) y repetir los pasos 2 y 3.

## Orden de la exposición

Las peticiones se ejecutan de arriba hacia abajo; cada una guarda los tokens e IDs que usan las siguientes. La explicación de cada petición está en su pestaña de documentación.

| Carpeta | Qué se explica |
|---------|----------------|
| 0. Preparación | El sistema está arriba. Ejecutarla siempre primero. |
| 1. Autenticación | Registro, login con JWT, validaciones, renovación y cierre de sesión. |
| 2. Administración | Tipos de cliente, categorías, técnicos y reglas de SLA. |
| 3. Tickets | El cliente crea un ticket y el agente lo procesa solo. |
| 4. Agente | Cómo decidió: puntaje, prioridad, técnico y justificación. |
| 5. Revisión humana | Con baja confianza, una persona confirma o corrige. |
| 6. Sugerencias | Artículos de solución parecidos al ticket. |
| 7. Métricas | Observabilidad, solo para administradores. |

Antes de la carpeta 6, cargar los artículos de ejemplo (una sola vez por base de datos):

```bash
docker compose exec -T postgres psql -U maia -d maia < docs/postman/datos-demo.sql
```

En PowerShell, que no admite `<`:

```powershell
Get-Content docs/postman/datos-demo.sql -Raw | docker compose exec -T postgres psql -U maia -d maia
```

Los artículos quedan en la primera categoría activa y la petición **Aceptar sugerencia** se omite si no hay resultados.

## Qué conviene aclarar en clase

- Sin `MAIA_AGENT_LLM_BASE_URL`, la clasificación la hace un **stub** con valores fijos (urgencia 3, impacto 3, confianza 0.95), no la IA de Gemini. Por eso la categoría siempre es la primera activa.
- El escalamiento (HU-15 y HU-16) no tiene endpoint: se demuestra con `docs/demo/marcar-ticket-en-riesgo.sql`.
