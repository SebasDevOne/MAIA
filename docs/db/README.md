# Verificación de la base de datos

Estas consultas comprueban cuatro cosas sobre la base local de MAIA (PostgreSQL 16): que los datos sean coherentes, que la base rechace datos inválidos, que no se pierda información y qué quedó guardado después de usar la API.

| Archivo | Qué comprueba | ¿Modifica datos? |
|---------|---------------|------------------|
| `01-verificar-integridad.sql` | 24 reglas de estructura, catálogos, usuarios, trazabilidad y negocio | No |
| `02-probar-restricciones.sql` | 18 intentos de guardar datos inválidos, que deben ser rechazados | No (termina en `ROLLBACK`) |
| `03-verificar-persistencia.sh` | Los datos son idénticos tras recrear el contenedor y tras respaldar y restaurar | No cambia datos; recrea el contenedor y crea una base temporal que luego borra |
| `04-consultas-demo.sql` | Consultas para mostrar usuarios, tickets, historial y decisiones | No |
| `05-datos-demo.sql` | Siembra una operación de 45 días: 11 clientes, 9 técnicos, 69 tickets en todos los estados | **Sí: borra los datos de operación** (ver abajo) |
| `06-consultas-negocio.sql` | Cumplimiento de SLA, trabajo del agente, bandeja de revisión, carga por técnico, semáforo | No |
| `07-entender-la-base.sql` | Recorrido guiado en 26 consultas: mapa de tablas y relaciones, catálogos, supertipo y subtipos, vida de un ticket, auditoría del agente (JSONB), restricciones e índices | No |
| `usuarios-demo.md` | Cuentas sembradas por `05`, con rol, empresa, nivel y para qué sirve cada una en la demostración | — |

## Datos de demostración (`05-datos-demo.sql`)

Deja la base como si la mesa de ayuda llevara mes y medio funcionando. **Borra** usuarios, clientes, técnicos, categorías, tickets y todo lo que depende de ellos; conserva los catálogos de Flyway, la configuración del agente y las cuentas ADMIN activas (con su misma contraseña). Si algo falla, se deshace todo. Solo para la base local.

```powershell
docker compose cp docs/db postgres:/tmp/
docker compose exec postgres psql -U maia -d maia -f /tmp/db/05-datos-demo.sql
```

Las fechas se calculan desde el momento en que se ejecuta, así que conviene correrlo el mismo día de la demostración (se puede repetir las veces que quieras). Todos los usuarios sembrados entran con la contraseña `Maia2026*`. La lista completa está en [`usuarios-demo.md`](usuarios-demo.md); los principales:

| Rol | Correo | Para mostrar |
|-----|--------|--------------|
| ADMIN | `laura.gomez@maia.local` | Bandeja de revisión, correcciones y asignación manual |
| SUPERVISOR | `paola.quintero@maia.local` | Alertas de SLA |
| TECHNICIAN | `julian.ortiz@maia.local`, `natalia.herrera@maia.local` | Tickets asignados, escalados |
| CUSTOMER | `marcela.ospina@clinicalosalmendros.com.co` | Cliente CRITICAL (factor 1.50) con historial |
| CUSTOMER | `rosa.cano@panaderiadonarosa.com` | Cliente sin tipo (factor neutro) |

Qué hay sembrado:

- **44 cerrados y 3 resueltos** en 45 días, con comentarios, notas internas, sugerencias de la base de conocimiento aceptadas o rechazadas y 4 incumplimientos de SLA.
- **Escalamientos y reasignaciones** por riesgo de SLA (HU-15), una **entrega a humano** al llegar al límite de reasignaciones (HU-16), un ticket **reabierto** y uno **duplicado** desactivado.
- **Revisión humana** (HU-11): triages de baja confianza pendientes, uno confirmado, dos corregidos y luego asignados a mano; un ticket que el servicio de IA no pudo clasificar (SLA provisional MEDIUM).
- **Sin técnico elegible**: la telefonía solo la cubre Diego, que está de vacaciones; el agente deja el ticket en revisión.
- Un técnico retirado (usuario inactivo), un cliente con contrato terminado y una categoría retirada.

Qué hará el sistema en vivo después de sembrar (con el backend arriba):

- Los 3 tickets en `NEW` los clasifica el agente en los minutos siguientes (uno ya tiene un intento fallido contra la IA).
- "Falla en la replicación de la base de datos de la sucursal" está en riesgo con el 97 % consumido: el barrido lo reasigna y, en el siguiente ciclo, lo entrega a revisión humana por el límite de reasignaciones.
- El monitor de SLA irá marcando en riesgo los tickets abiertos a medida que pase el tiempo.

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

Los archivos `01` y `04` también se pueden ejecutar desde la herramienta de base de datos de IntelliJ (`localhost:15432`, base, usuario y clave `maia`). El `02` usa comandos propios de `psql`.

## Cómo leer los resultados

- En `01` y `02`, todas las filas deben decir `OK`. En `01`, la columna `problemas` cuenta los registros que incumplen la regla.
- En `03`, deben salir dos líneas `OK`. Cada tabla se compara por cantidad de filas y por un hash de su contenido.
- Después de `02` pueden quedar saltos en los IDs, porque PostgreSQL no devuelve los valores de las secuencias al deshacer una transacción. No es pérdida de datos.

## Alcance

Estas pruebas validan la base local en el momento en que se ejecutan. No cubren fallas de disco, cargas concurrentes ni rendimiento. El volumen `maia-pgdata` conserva los datos entre reinicios, pero `docker compose down -v` lo borra.
