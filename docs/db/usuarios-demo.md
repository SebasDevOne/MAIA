# Usuarios de los datos de demostración

Estas cuentas existen después de correr `05-datos-demo.sql`. **Contraseña de todas: `Maia2026*`** (en la base solo se guarda su hash BCrypt).

Además se conservan las cuentas ADMIN que ya existían, con su contraseña de siempre. La del `.env` es `admin.demo@maia.local`, y su contraseña es `MAIA_BOOTSTRAP_ADMIN_PASSWORD`.

Iniciar sesión:

```http
POST /api/auth/login
{ "email": "laura.gomez@maia.local", "password": "Maia2026*" }
```

## Equipo de la mesa de ayuda

### Administradores (ADMIN)

Administran usuarios, catálogos y SLA, revisan las decisiones del agente y asignan tickets a mano.

| Nombre | Correo | Teléfono | Para mostrar |
|--------|--------|----------|--------------|
| Laura Marcela Gómez Arias | `laura.gomez@maia.local` | 3104567890 | Coordinadora. Corrigió y confirmó triages, asignó a mano y recibe las entregas del agente (HANDOFF) |
| Carlos Eduardo Rincón Paz | `carlos.rincon@maia.local` | 3157894561 | Reabrió un ticket y desactivó un duplicado |

### Supervisora (SUPERVISOR)

Supervisa los tickets y recibe las alertas de SLA.

| Nombre | Correo | Teléfono | Para mostrar |
|--------|--------|----------|--------------|
| Paola Andrea Quintero Lopera | `paola.quintero@maia.local` | 3012345678 | Notificaciones `SLA_ALERT` de los tickets que llegaron al 70 % |

### Técnicos (TECHNICIAN)

El agente asigna al técnico activo y disponible con skill en la categoría, nivel suficiente y cupo. Gana el de menor carga, luego el de mayor skill y luego el de menor id.

| Nombre | Correo | Nivel | Capacidad | Especialidades (skill 1-5) | Estado |
|--------|--------|:-----:|:---------:|----------------------------|--------|
| Andrés Felipe Castaño Ruiz | `andres.castano@maia.local` | 1 | 6 | Impresoras 5, Redes 4, Equipos 4, Accesos 3 | Activo |
| Valentina Ríos Mejía | `valentina.rios@maia.local` | 1 | 6 | Correo 5, Accesos 4, Impresoras 4, Equipos 3 | Activa |
| Diego Alejandro Vargas León | `diego.vargas@maia.local` | 1 | 5 | Telefonía 5, Equipos 4, Impresoras 4, Redes 2 | **De vacaciones** (no disponible) |
| Julián David Ortiz Cárdenas | `julian.ortiz@maia.local` | 2 | 5 | Redes 5, Servidores 4, Seguridad 2, Telefonía 3 (inactiva) | Activo |
| Camila Andrea Torres Villa | `camila.torres@maia.local` | 2 | 5 | ERP 5, Correo 4, Accesos 3 | Activa |
| Santiago Morales Pineda | `santiago.morales@maia.local` | 2 | 5 | Equipos 5, Impresoras 4, Redes 3 | Activo |
| Natalia Herrera Duque | `natalia.herrera@maia.local` | 3 | 4 | Servidores 5, Seguridad 4, Redes 4, ERP 3 | Activa |
| Ricardo Salazar Gómez | `ricardo.salazar@maia.local` | 3 | 3 | Seguridad 5, Servidores 4 | Activo |
| Mauricio Peña Rojas | `mauricio.pena@maia.local` | 1 | 5 | Accesos 5, Equipos 4, Impresoras 3, Correo 3 | **Retirado**: usuario inactivo, no puede entrar |

Casos para mostrar:

- **Diego** es el único con Telefonía activa y está de vacaciones. Por eso los tickets de telefonía recientes quedan "sin técnico elegible" y pasan a revisión humana.
- **Natalia y Ricardo** (nivel 3) reciben los escalamientos de Servidores, Seguridad y ERP.
- **Mauricio** tiene historial de tickets cerrados, pero ya no recibe asignaciones y su cuenta no inicia sesión.

## Clientes (CUSTOMER)

Crean tickets y consultan su estado. El tipo de cliente multiplica el puntaje de prioridad (urgencia × impacto × factor).

| Nombre | Correo | Empresa | Tipo (factor) | Estado |
|--------|--------|---------|---------------|--------|
| Marcela Ospina Trujillo | `marcela.ospina@clinicalosalmendros.com.co` | Clínica Los Almendros S.A.S. | CRITICAL (1.50) | Activa |
| Jhon Fredy Álzate Mesa | `jhon.alzate@clinicalosalmendros.com.co` | Clínica Los Almendros S.A.S. | CRITICAL (1.50) | Activo |
| Luisa Fernanda Cárdenas Ríos | `luisa.cardenas@clinicalosalmendros.com.co` | Clínica Los Almendros S.A.S. | CRITICAL (1.50) | Activa |
| Hernán Darío Muñoz Vélez | `hernan.munoz@coophorizonte.com.co` | Cooperativa Financiera Horizonte | CRITICAL (1.50) | Activo |
| Sandra Milena Lozano Gil | `sandra.lozano@coophorizonte.com.co` | Cooperativa Financiera Horizonte | CRITICAL (1.50) | Activa |
| Óscar Iván Restrepo Londoño | `oscar.restrepo@transandinos.com.co` | Transportes Andinos del Sur S.A.S. | PREMIUM (1.25) | Activo |
| Diana Carolina Peña Soto | `diana.pena@transandinos.com.co` | Transportes Andinos del Sur S.A.S. | PREMIUM (1.25) | Activa |
| Felipe Arango Botero | `felipe.arango@hotelmiradorsierra.com.co` | Hotel Mirador de la Sierra | PREMIUM (1.25) | Activo |
| Mónica Patricia Zuluaga | `monica.zuluaga@hotelmiradorsierra.com.co` | Hotel Mirador de la Sierra | PREMIUM (1.25) | Activa |
| Jorge Enrique Calle Montoya | `jorge.calle@valleverde.com.co` | Agroindustrias Valle Verde S.A. | PREMIUM (1.25) | Activo |
| Gloria Inés Bermúdez | `gloria.bermudez@colegioelroble.edu.co` | Colegio Campestre El Roble | STANDARD (1.00) | Activa |
| Andrés Camilo Ruiz Patiño | `andres.ruiz@colegioelroble.edu.co` | Colegio Campestre El Roble | STANDARD (1.00) | Activo |
| Wilson Ocampo Henao | `wilson.ocampo@elconstructorpaisa.com` | Ferretería El Constructor Paisa | STANDARD (1.00) | Activo |
| Adriana Ramírez Correa | `adriana.ramirez@ramirezasociados.com.co` | Ramírez & Asociados Contadores | STANDARD (1.00) | Activa |
| Rosa Elvira Cano | `rosa.cano@panaderiadonarosa.com` | Panadería Doña Rosa | Sin tipo (1.00 neutro) | Activa |
| Mateo Giraldo Quintero | `contacto@mateogiraldo.co` | Mateo Giraldo Quintero (persona natural) | STANDARD (1.00) | Activo, se registró solo |
| Gustavo Henao Arboleda | `gustavo.henao@lamontana.com.co` | Distribuidora La Montaña Ltda. | STANDARD (1.00) | **Inactivo**: contrato terminado |

Casos para mostrar:

- **Marcela** (clínica, CRITICAL) tiene tickets de prioridad CRITICAL y uno escalado a nivel 3. Sirve para `GET /api/tickets/mine`.
- **Jhon** tiene un ticket corregido por un humano (el agente se equivocó de categoría) y su duplicado desactivado.
- **Hernán** (cooperativa) tiene el ticket en riesgo que el agente reasigna en vivo.
- **Rosa** muestra el factor neutro: mismo cálculo, sin tipo de cliente.
- **Gustavo** tiene tickets históricos, pero la cuenta y la empresa están inactivas: no puede entrar ni crear tickets.

## Consultar los usuarios en la base

```sql
SELECT u.user_full_name, u.user_email, r.role_name, u.user_active,
       c.customer_name, ct.customer_type_name, t.technician_support_level, t.technician_available
FROM user_account u
JOIN role r ON r.role_id = u.role_id
LEFT JOIN requester q ON q.user_id = u.user_id
LEFT JOIN customer c ON c.customer_id = q.customer_id
LEFT JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id
LEFT JOIN technician t ON t.user_id = u.user_id
ORDER BY r.role_id, u.user_full_name;
```
