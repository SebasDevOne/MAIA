# Verificación de la base de datos

Estas consultas comprueban cuatro cosas sobre la base local de MAIA (PostgreSQL 16): que los datos sean coherentes, que la base rechace datos inválidos, que no se pierda información y qué quedó guardado después de usar la API.

| Archivo | Qué comprueba | ¿Modifica datos? |
|---------|---------------|------------------|
| `01-verificar-integridad.sql` | 24 reglas de estructura, catálogos, usuarios, trazabilidad y negocio | No |
| `02-probar-restricciones.sql` | 18 intentos de guardar datos inválidos, que deben ser rechazados | No (termina en `ROLLBACK`) |
| `03-verificar-persistencia.sh` | Los datos son idénticos tras recrear el contenedor y tras respaldar y restaurar | No cambia datos; recrea el contenedor y crea una base temporal que luego borra |
| `04-consultas-demo.sql` | Consultas para mostrar usuarios, tickets, historial y decisiones | No |

## Cómo ejecutarlas

Postgres debe estar arriba (`docker compose up -d postgres`) y el backend debe haber arrancado al menos una vez, porque Flyway crea las tablas.

En PowerShell, desde la raíz del proyecto (se copia la carpeta al contenedor para conservar las tildes):

```powershell
docker compose cp docs/db postgres:/tmp/
docker compose exec postgres psql -U maia -d maia -f /tmp/db/01-verificar-integridad.sql
docker compose exec postgres psql -U maia -d maia -f /tmp/db/02-probar-restricciones.sql
docker compose exec postgres psql -U maia -d maia -f /tmp/db/04-consultas-demo.sql
```

En Git Bash:

```bash
docker compose exec -T postgres psql -U maia -d maia < docs/db/01-verificar-integridad.sql
docker compose exec -T postgres psql -U maia -d maia < docs/db/02-probar-restricciones.sql
bash docs/db/03-verificar-persistencia.sh
```

Los archivos `01` y `04` también se pueden ejecutar desde la herramienta de base de datos de IntelliJ (`localhost:5432`, base, usuario y clave `maia`). El `02` usa comandos propios de `psql`.

## Cómo leer los resultados

- En `01` y `02`, todas las filas deben decir `OK`. En `01`, la columna `problemas` cuenta los registros que incumplen la regla.
- En `03`, deben salir dos líneas `OK`. Cada tabla se compara por cantidad de filas y por un hash de su contenido.
- Después de `02` pueden quedar saltos en los IDs, porque PostgreSQL no devuelve los valores de las secuencias al deshacer una transacción. No es pérdida de datos.

## Alcance

Estas pruebas validan la base local en el momento en que se ejecutan. No cubren fallas de disco, cargas concurrentes ni rendimiento. El volumen `maia-pgdata` conserva los datos entre reinicios, pero `docker compose down -v` lo borra.
