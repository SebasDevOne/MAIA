-- =====================================================================================================
-- MAIA - Datos de demostración: la mesa de ayuda como si llevara 45 días funcionando.
-- SOLO PARA LA BASE LOCAL. Borra los datos de operación (usuarios, clientes, técnicos, categorías,
-- tickets y todo lo que cuelga de ellos) y siembra una operación completa. Conserva los catálogos de
-- Flyway (roles, tipos de cliente, prioridades, SLA, estados, transiciones), la configuración del
-- agente y las cuentas ADMIN activas que ya existan (con su misma contraseña).
--
-- Cómo se construye: cada ticket se "juega" en orden cronológico con funciones que imitan al sistema
-- (creación, triage del agente, asignación por menor carga, escalamiento, revisión humana, cierre).
-- Así se cumplen por construcción las 24 reglas de 01-verificar-integridad.sql.
--
-- Las fechas son relativas al momento en que se ejecuta: córrelo el mismo día de la demostración.
-- Contraseña de todos los usuarios sembrados: Maia2026*
--
-- Ejecutar (PowerShell, desde la raíz del proyecto):
--   docker compose cp docs/db postgres:/tmp/
--   docker compose exec postgres psql -U maia -d maia -f /tmp/db/05-datos-demo.sql
-- Si algo falla, la transacción completa se deshace y la base queda como estaba.
-- =====================================================================================================

BEGIN;

-- ---------------------------------------------------------------------------------------------------
-- 0. Limpieza (conserva catálogos y administradores)
-- ---------------------------------------------------------------------------------------------------
CREATE TEMP TABLE keep_admin ON COMMIT DROP AS
SELECT u.user_full_name, u.user_email, u.user_phone, u.user_password_hash, u.user_created_at
FROM user_account u JOIN role r ON r.role_id = u.role_id
WHERE r.role_name = 'ADMIN' AND u.user_active
  AND lower(u.user_email) NOT IN ('laura.gomez@maia.local', 'carlos.rincon@maia.local');

TRUNCATE refresh_token, device, notification, solution_suggestion, solution_article, ticket_triage_retry,
         ticket_assignment, ticket_status_history, agent_decision, ticket_comment, ticket_sla, ticket,
         technician_skill, category, technician, requester, customer, user_account
         RESTART IDENTITY;
ALTER SEQUENCE ticket_code_seq RESTART WITH 1;

-- Catálogos que las pruebas de Postman pueden haber tocado: se dejan como los sembró V2
DELETE FROM customer_type WHERE customer_type_name NOT IN ('STANDARD', 'PREMIUM', 'CRITICAL');
UPDATE customer_type SET customer_type_active = TRUE,
       customer_type_priority_factor = CASE customer_type_name WHEN 'STANDARD' THEN 1.00 WHEN 'PREMIUM' THEN 1.25 ELSE 1.50 END;
UPDATE sla_policy s
SET sla_policy_response_minutes = v.resp, sla_policy_resolution_minutes = v.res,
    sla_policy_alert_threshold_pct = 70, sla_policy_escalation_threshold_pct = 90, sla_policy_max_auto_reassignments = 2
FROM (VALUES ('CRITICAL', 15, 240), ('HIGH', 60, 480), ('MEDIUM', 240, 1440), ('LOW', 480, 4320)) AS v(prioridad, resp, res)
JOIN priority p ON p.priority_name = v.prioridad
WHERE s.priority_id = p.priority_id;

INSERT INTO user_account (role_id, user_full_name, user_email, user_phone, user_password_hash, user_created_at)
SELECT (SELECT role_id FROM role WHERE role_name = 'ADMIN'), user_full_name, user_email, user_phone,
       user_password_hash, user_created_at
FROM keep_admin ORDER BY user_created_at;

-- Fecha local (Bogotá) de hace N días a la hora indicada
CREATE FUNCTION pg_temp.at_day(p_days int, p_hhmm text) RETURNS timestamptz LANGUAGE sql STABLE AS $$
    SELECT (((now() AT TIME ZONE 'America/Bogota')::date - p_days) + p_hhmm::time) AT TIME ZONE 'America/Bogota'
$$;

-- ---------------------------------------------------------------------------------------------------
-- 1. Personas: equipo de la mesa de ayuda y usuarios de los clientes
-- ---------------------------------------------------------------------------------------------------
CREATE TEMP TABLE seed_user (alias text PRIMARY KEY, user_id bigint) ON COMMIT DROP;

WITH v (alias, rol, nombre, correo, telefono, dias) AS (VALUES
    -- Equipo interno
    ('laura',     'ADMIN',      'Laura Marcela Gómez Arias',       'laura.gomez@maia.local',       '3104567890', 120),
    ('carlos',    'ADMIN',      'Carlos Eduardo Rincón Paz',       'carlos.rincon@maia.local',     '3157894561', 118),
    ('paola',     'SUPERVISOR', 'Paola Andrea Quintero Lopera',    'paola.quintero@maia.local',    '3012345678', 115),
    ('andres',    'TECHNICIAN', 'Andrés Felipe Castaño Ruiz',      'andres.castano@maia.local',    '3205551234', 110),
    ('valentina', 'TECHNICIAN', 'Valentina Ríos Mejía',            'valentina.rios@maia.local',    '3186667788', 110),
    ('diego',     'TECHNICIAN', 'Diego Alejandro Vargas León',     'diego.vargas@maia.local',      '3114443322', 105),
    ('julian',    'TECHNICIAN', 'Julián David Ortiz Cárdenas',     'julian.ortiz@maia.local',      '3009998877', 100),
    ('camila',    'TECHNICIAN', 'Camila Andrea Torres Villa',      'camila.torres@maia.local',     '3172223344', 100),
    ('santiago',  'TECHNICIAN', 'Santiago Morales Pineda',         'santiago.morales@maia.local',  '3045556677', 95),
    ('natalia',   'TECHNICIAN', 'Natalia Herrera Duque',           'natalia.herrera@maia.local',   '3128889900', 95),
    ('ricardo',   'TECHNICIAN', 'Ricardo Salazar Gómez',           'ricardo.salazar@maia.local',   '3191112233', 90),
    ('mauricio',  'TECHNICIAN', 'Mauricio Peña Rojas',             'mauricio.pena@maia.local',     '3163334455', 90),
    -- Clientes
    ('marcela',   'CUSTOMER',   'Marcela Ospina Trujillo',         'marcela.ospina@clinicalosalmendros.com.co',   '3101230001', 60),
    ('jhon',      'CUSTOMER',   'Jhon Fredy Álzate Mesa',          'jhon.alzate@clinicalosalmendros.com.co',      '3101230002', 60),
    ('luisa',     'CUSTOMER',   'Luisa Fernanda Cárdenas Ríos',    'luisa.cardenas@clinicalosalmendros.com.co',   '3101230003', 58),
    ('hernan',    'CUSTOMER',   'Hernán Darío Muñoz Vélez',        'hernan.munoz@coophorizonte.com.co',           '3201230004', 60),
    ('sandra',    'CUSTOMER',   'Sandra Milena Lozano Gil',        'sandra.lozano@coophorizonte.com.co',          '3201230005', 57),
    ('oscar',     'CUSTOMER',   'Óscar Iván Restrepo Londoño',     'oscar.restrepo@transandinos.com.co',          '3151230006', 59),
    ('diana',     'CUSTOMER',   'Diana Carolina Peña Soto',        'diana.pena@transandinos.com.co',              '3151230007', 55),
    ('felipe',    'CUSTOMER',   'Felipe Arango Botero',            'felipe.arango@hotelmiradorsierra.com.co',     '3171230008', 56),
    ('monica',    'CUSTOMER',   'Mónica Patricia Zuluaga',         'monica.zuluaga@hotelmiradorsierra.com.co',    '3171230009', 56),
    ('jorge',     'CUSTOMER',   'Jorge Enrique Calle Montoya',     'jorge.calle@valleverde.com.co',               '3111230010', 54),
    ('gloria',    'CUSTOMER',   'Gloria Inés Bermúdez',            'gloria.bermudez@colegioelroble.edu.co',       '3001230011', 53),
    ('andresr',   'CUSTOMER',   'Andrés Camilo Ruiz Patiño',       'andres.ruiz@colegioelroble.edu.co',           '3001230012', 50),
    ('wilson',    'CUSTOMER',   'Wilson Ocampo Henao',             'wilson.ocampo@elconstructorpaisa.com',        '3141230013', 52),
    ('adriana',   'CUSTOMER',   'Adriana Ramírez Correa',          'adriana.ramirez@ramirezasociados.com.co',     '3181230014', 52),
    ('rosa',      'CUSTOMER',   'Rosa Elvira Cano',                'rosa.cano@panaderiadonarosa.com',             '3121230015', 48),
    ('mateo',     'CUSTOMER',   'Mateo Giraldo Quintero',          'contacto@mateogiraldo.co',                    '3131230016', 8),
    ('gustavo',   'CUSTOMER',   'Gustavo Henao Arboleda',          'gustavo.henao@lamontana.com.co',              '3161230017', 60)
), ins AS (
    INSERT INTO user_account (role_id, user_full_name, user_email, user_phone, user_password_hash, user_created_at)
    SELECT r.role_id, v.nombre, v.correo, v.telefono,
           '$2b$10$fU.D0prPJimm0XhrK1qt8e7ulBmXzHDinqu6JQE6qtq8oS4ZfQQU.',   -- Maia2026*
           pg_temp.at_day(v.dias, '08:00')
    FROM v JOIN role r ON r.role_name = v.rol
    RETURNING user_id, user_email
)
INSERT INTO seed_user (alias, user_id)
SELECT v.alias, ins.user_id FROM v JOIN ins ON ins.user_email = v.correo;

CREATE FUNCTION pg_temp.uid(p_alias text) RETURNS bigint LANGUAGE sql STABLE AS $$
    SELECT user_id FROM seed_user WHERE alias = p_alias
$$;

-- ---------------------------------------------------------------------------------------------------
-- 2. Clientes (empresas) y solicitantes
-- ---------------------------------------------------------------------------------------------------
CREATE TEMP TABLE seed_customer (code text PRIMARY KEY, customer_id bigint) ON COMMIT DROP;

WITH v (code, tipo, nombre, nit) AS (VALUES
    ('CLA', 'CRITICAL', 'Clínica Los Almendros S.A.S.',          '900456123-1'),
    ('COO', 'CRITICAL', 'Cooperativa Financiera Horizonte',      '860512334-8'),
    ('TRA', 'PREMIUM',  'Transportes Andinos del Sur S.A.S.',    '901234876-2'),
    ('HOT', 'PREMIUM',  'Hotel Mirador de la Sierra',            '900987321-5'),
    ('AGR', 'PREMIUM',  'Agroindustrias Valle Verde S.A.',       '891300456-9'),
    ('ROB', 'STANDARD', 'Colegio Campestre El Roble',            '800765432-1'),
    ('FER', 'STANDARD', 'Ferretería El Constructor Paisa',       '71654321-4'),
    ('RAM', 'STANDARD', 'Ramírez & Asociados Contadores',        '900111222-3'),
    ('ROS', NULL,       'Panadería Doña Rosa',                   NULL),            -- sin tipo: factor neutro
    ('MAT', 'STANDARD', 'Mateo Giraldo Quintero',                NULL),            -- se registró solo (persona natural)
    ('MON', 'STANDARD', 'Distribuidora La Montaña Ltda.',        '900333444-0')    -- contrato terminado
), ins AS (
    INSERT INTO customer (customer_type_id, customer_name, customer_tax_id)
    SELECT ct.customer_type_id, v.nombre, v.nit
    FROM v LEFT JOIN customer_type ct ON ct.customer_type_name = v.tipo
    RETURNING customer_id, customer_name
)
INSERT INTO seed_customer (code, customer_id)
SELECT v.code, ins.customer_id FROM v JOIN ins ON ins.customer_name = v.nombre;

INSERT INTO requester (user_id, customer_id)
SELECT pg_temp.uid(v.alias), c.customer_id
FROM (VALUES ('marcela','CLA'), ('jhon','CLA'), ('luisa','CLA'), ('hernan','COO'), ('sandra','COO'),
             ('oscar','TRA'), ('diana','TRA'), ('felipe','HOT'), ('monica','HOT'), ('jorge','AGR'),
             ('gloria','ROB'), ('andresr','ROB'), ('wilson','FER'), ('adriana','RAM'), ('rosa','ROS'),
             ('mateo','MAT'), ('gustavo','MON')) AS v(alias, code)
JOIN seed_customer c ON c.code = v.code;

-- ---------------------------------------------------------------------------------------------------
-- 3. Categorías, técnicos y especialidades
-- ---------------------------------------------------------------------------------------------------
CREATE TEMP TABLE seed_cat (code text PRIMARY KEY, category_id bigint) ON COMMIT DROP;

WITH v (code, nombre, descripcion, nivel, activa) AS (VALUES
    ('RED', 'Redes y conectividad',             'Internet, wifi, VPN, cableado y enlaces entre sedes', 1, TRUE),
    ('COR', 'Correo y ofimática',               'Correo corporativo, calendario y paquete de oficina', 1, TRUE),
    ('HW',  'Equipos y periféricos',            'Computadores, portátiles, pantallas, mouse y teclados', 1, TRUE),
    ('IMP', 'Impresoras y escáneres',           'Impresión, escaneo y consumibles', 1, TRUE),
    ('ACC', 'Accesos y contraseñas',            'Creación de usuarios, permisos, desbloqueos y contraseñas', 1, TRUE),
    ('TEL', 'Telefonía IP',                     'Teléfonos, extensiones y conmutador', 1, TRUE),
    ('ERP', 'Software de gestión (ERP)',        'Facturación, contabilidad, nómina, inventarios y módulos de negocio', 2, TRUE),
    ('SRV', 'Servidores y copias de seguridad', 'Servidores, bases de datos, almacenamiento y respaldos', 2, TRUE),
    ('SEG', 'Seguridad informática',            'Phishing, malware, accesos sospechosos y credenciales expuestas', 3, TRUE),
    ('FAX', 'Fax (servicio retirado)',          'Se retiró el servicio de fax; se conserva por los tickets antiguos', 1, FALSE)
), ins AS (
    INSERT INTO category (category_name, category_description, category_min_support_level, category_active)
    SELECT nombre, descripcion, nivel, activa FROM v
    RETURNING category_id, category_name
)
INSERT INTO seed_cat (code, category_id)
SELECT v.code, ins.category_id FROM v JOIN ins ON ins.category_name = v.nombre;

CREATE FUNCTION pg_temp.cid(p_code text) RETURNS bigint LANGUAGE sql STABLE AS $$
    SELECT category_id FROM seed_cat WHERE code = p_code
$$;

INSERT INTO technician (user_id, technician_support_level, technician_max_capacity)
SELECT pg_temp.uid(v.alias), v.nivel, v.capacidad
FROM (VALUES ('andres', 1, 6), ('valentina', 1, 6), ('diego', 1, 5), ('julian', 2, 5), ('camila', 2, 5),
             ('santiago', 2, 5), ('natalia', 3, 4), ('ricardo', 3, 3), ('mauricio', 1, 5)) AS v(alias, nivel, capacidad);

INSERT INTO technician_skill (technician_id, category_id, technician_skill_level, technician_skill_active)
SELECT pg_temp.uid(v.alias), pg_temp.cid(v.cat), v.nivel, v.activa
FROM (VALUES
    ('andres','RED',4,TRUE), ('andres','HW',4,TRUE), ('andres','IMP',5,TRUE), ('andres','ACC',3,TRUE),
    ('valentina','COR',5,TRUE), ('valentina','ACC',4,TRUE), ('valentina','HW',3,TRUE), ('valentina','IMP',4,TRUE),
    ('diego','HW',4,TRUE), ('diego','IMP',4,TRUE), ('diego','TEL',5,TRUE), ('diego','RED',2,TRUE),
    ('julian','RED',5,TRUE), ('julian','SRV',4,TRUE), ('julian','SEG',2,TRUE),
    ('julian','TEL',3,FALSE),          -- dejó de atender telefonía: solo Diego la cubre
    ('camila','ERP',5,TRUE), ('camila','COR',4,TRUE), ('camila','ACC',3,TRUE),
    ('santiago','HW',5,TRUE), ('santiago','IMP',4,TRUE), ('santiago','RED',3,TRUE),
    ('natalia','SRV',5,TRUE), ('natalia','SEG',4,TRUE), ('natalia','RED',4,TRUE), ('natalia','ERP',3,TRUE),
    ('ricardo','SEG',5,TRUE), ('ricardo','SRV',4,TRUE),
    ('mauricio','HW',4,TRUE), ('mauricio','IMP',3,TRUE), ('mauricio','COR',3,TRUE), ('mauricio','ACC',5,TRUE)
) AS v(alias, cat, nivel, activa);

-- Ausencias: desde esa fecha el técnico ya no recibe tickets (Diego de vacaciones, Mauricio se retiró)
CREATE TEMP TABLE seed_absence ON COMMIT DROP AS
SELECT pg_temp.uid('diego') AS user_id, pg_temp.at_day(6, '00:00') AS from_at
UNION ALL SELECT pg_temp.uid('mauricio'), pg_temp.at_day(20, '00:00');

-- ---------------------------------------------------------------------------------------------------
-- 4. Base de conocimiento (HU-13)
-- ---------------------------------------------------------------------------------------------------
INSERT INTO solution_article (category_id, created_by, solution_article_title, solution_article_content,
                              solution_article_created_at, solution_article_active)
SELECT pg_temp.cid(v.cat), pg_temp.uid(v.autor), v.titulo, v.contenido, pg_temp.at_day(v.dias, '10:00'), v.activo
FROM (VALUES
    ('RED','andres','La VPN no conecta: error de conexión',
     'Si la VPN muestra error de conexión: verificar que haya internet, reiniciar el cliente VPN, revisar que el certificado del servidor VPN no esté vencido y renovar las credenciales. Si falla en toda una sede, revisar primero el certificado.', 60, TRUE),
    ('RED','julian','Wifi intermitente o lento en una zona',
     'Revisar el punto de acceso de la zona: firmware actualizado, canal sin interferencia y número de usuarios conectados. Reiniciar el punto de acceso y, si la caída del wifi persiste, cambiar el canal.', 58, TRUE),
    ('RED','julian','Caída del enlace de internet de una sede',
     'Confirmar si el router responde. Si el router del proveedor no responde, reiniciarlo; si la falla de internet sigue, activar el canal de respaldo y abrir caso con el proveedor con el número de servicio.', 55, TRUE),
    ('COR','valentina','No se pueden enviar correos con adjuntos',
     'Revisar el tamaño del buzón y del archivo adjunto (límite de 25 MB). Si el buzón está lleno, archivar correos antiguos y activar el archivado automático.', 59, TRUE),
    ('COR','valentina','Configurar el correo corporativo en el celular',
     'Eliminar la cuenta del celular y agregarla de nuevo con autenticación moderna. Verificar que sincronicen el correo, el calendario y los contactos.', 40, TRUE),
    ('HW','santiago','El computador se reinicia o se apaga solo',
     'Revisar temperatura (ventiladores y pasta térmica), fuente de poder y memoria RAM. Hacer limpieza interna; si el equipo se reinicia con carga, probar con otra fuente de poder.', 57, TRUE),
    ('IMP','santiago','Impresora sin conexión en la red',
     'Comprobar que la impresora esté encendida y en la misma red, imprimir la página de configuración para ver la IP y volver a agregarla desde el equipo.', 60, TRUE),
    ('IMP','valentina','La impresora imprime manchado o atasca el papel',
     'Revisar el nivel de tóner, limpiar el rodillo de fusión y retirar restos de papel atascado. Usar papel del gramaje recomendado por el fabricante.', 50, TRUE),
    ('ACC','valentina','Restablecer contraseña y desbloquear una cuenta',
     'Verificar la identidad del usuario con su jefe o con dos datos registrados. Desbloquear la cuenta, asignar una contraseña temporal y pedir el cambio en el primer ingreso.', 60, TRUE),
    ('ACC','camila','Dar acceso a una carpeta compartida',
     'Pedir la aprobación del responsable de la carpeta y agregar al usuario al grupo de seguridad correspondiente, nunca con permisos individuales.', 45, TRUE),
    ('ERP','camila','Error al exportar reportes a Excel',
     'Los reportes grandes superan el límite de filas del formato .xls. Cambiar la exportación a .xlsx o filtrar el reporte por rango de fechas.', 33, TRUE),
    ('ERP','camila','Facturación electrónica rechazada por certificado vencido',
     'Si las facturas electrónicas son rechazadas por firma inválida, revisar la vigencia del certificado de firma digital, instalar el certificado renovado y reenviar las facturas rechazadas.', 28, TRUE),
    ('SRV','natalia','La copia de seguridad nocturna no se ejecutó',
     'Revisar el registro del trabajo de copia y el espacio en el disco de destino. Rotar las copias antiguas según la política de 30 días y relanzar la copia de seguridad manualmente.', 56, TRUE),
    ('SRV','natalia','Servidor lento por disco lleno',
     'Revisar el espacio en disco del servidor y el crecimiento de los registros de auditoría. Depurar registros antiguos, ampliar el disco y configurar una alerta al 80 %.', 31, TRUE),
    ('SEG','ricardo','Cómo actuar ante un correo de phishing',
     'No abrir enlaces ni adjuntos del correo sospechoso. Reportarlo a la mesa de ayuda, bloquear remitente y dominio en el filtro, eliminarlo de los buzones que lo recibieron y avisar al personal.', 60, TRUE),
    ('SEG','ricardo','Contraseña expuesta o compartida',
     'Cambiar de inmediato la contraseña, cerrar las sesiones abiertas, revisar los ingresos recientes y activar el segundo factor de autenticación.', 50, TRUE),
    ('TEL','diego','Teléfono IP sin tono',
     'Verificar que el teléfono reciba energía y red. Si perdió la configuración, reprovisionarlo desde la consola de telefonía y probar una llamada interna y una externa.', 58, TRUE),
    ('FAX','diego','Configurar el fax en la multifuncional',
     'Procedimiento antiguo para configurar el envío de fax. El servicio se retiró.', 90, FALSE)
) AS v(cat, autor, titulo, contenido, dias, activo);

-- ---------------------------------------------------------------------------------------------------
-- 5. Funciones que imitan al sistema (solo viven en esta sesión)
-- ---------------------------------------------------------------------------------------------------
CREATE FUNCTION pg_temp.sid(p_name text) RETURNS bigint LANGUAGE sql STABLE AS $$
    SELECT ticket_status_id FROM ticket_status WHERE ticket_status_name = p_name
$$;

CREATE FUNCTION pg_temp.pid(p_name text) RETURNS bigint LANGUAGE sql STABLE AS $$
    SELECT priority_id FROM priority WHERE priority_name = p_name
$$;

CREATE FUNCTION pg_temp.first_name(p_user bigint) RETURNS text LANGUAGE sql STABLE AS $$
    SELECT split_part(user_full_name, ' ', 1) FROM user_account WHERE user_id = p_user
$$;

CREATE FUNCTION pg_temp.current_tech(p_ticket bigint) RETURNS bigint LANGUAGE sql STABLE AS $$
    SELECT technician_id FROM ticket_assignment WHERE ticket_id = p_ticket AND ticket_assignment_ended_at IS NULL
$$;

CREATE FUNCTION pg_temp.notify(p_user bigint, p_ticket bigint, p_type text, p_msg text, p_at timestamptz)
RETURNS void LANGUAGE sql AS $$
    INSERT INTO notification (user_id, ticket_id, notification_type, notification_message, notification_is_read, notification_created_at)
    VALUES (p_user, p_ticket, p_type, left(p_msg, 250), p_at < now() - interval '1 day', p_at)
$$;

CREATE FUNCTION pg_temp.comment(p_ticket bigint, p_author bigint, p_text text, p_internal boolean, p_at timestamptz)
RETURNS void LANGUAGE sql AS $$
    INSERT INTO ticket_comment (ticket_id, author_id, ticket_comment_content, ticket_comment_is_internal, ticket_comment_created_at)
    VALUES (p_ticket, p_author, p_text, p_internal, p_at)
$$;

CREATE FUNCTION pg_temp.decide(p_ticket bigint, p_type text, p_just text, p_conf numeric, p_review text,
                               p_payload jsonb, p_at timestamptz)
RETURNS bigint LANGUAGE sql AS $$
    INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification, agent_decision_confidence,
                                agent_decision_review_status, agent_decision_payload, agent_decision_created_at)
    VALUES (p_ticket, p_type, p_just, p_conf, p_review, p_payload, p_at)
    RETURNING agent_decision_id
$$;

-- Cambio de estado con su historial. Valida la transición contra ticket_status_transition (como el sistema).
CREATE FUNCTION pg_temp.move(p_ticket bigint, p_to text, p_at timestamptz, p_user bigint, p_decision bigint, p_reason text)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_from  bigint;
    v_actor text;
BEGIN
    SELECT status_id INTO v_from FROM ticket WHERE ticket_id = p_ticket;
    IF p_decision IS NOT NULL THEN
        v_actor := 'AGENT';
    ELSE
        SELECT r.role_name INTO v_actor FROM user_account u JOIN role r ON r.role_id = u.role_id WHERE u.user_id = p_user;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM ticket_status_transition
                   WHERE from_status_id = v_from AND to_status_id = pg_temp.sid(p_to)
                     AND ticket_status_transition_actor = v_actor) THEN
        RAISE EXCEPTION 'Transicion no permitida en el ticket %: % -> % (%)', p_ticket,
            (SELECT ticket_status_name FROM ticket_status WHERE ticket_status_id = v_from), p_to, v_actor;
    END IF;
    INSERT INTO ticket_status_history (ticket_id, old_status_id, new_status_id, changed_by, decision_id,
                                       ticket_status_history_reason, ticket_status_history_created_at)
    VALUES (p_ticket, v_from, pg_temp.sid(p_to), CASE WHEN p_decision IS NULL THEN p_user END, p_decision, p_reason, p_at);
    UPDATE ticket SET status_id = pg_temp.sid(p_to), ticket_updated_at = p_at, ticket_version = ticket_version + 1
    WHERE ticket_id = p_ticket;
END $$;

-- Vencimientos del SLA a partir de la creación y la política de la prioridad
CREATE FUNCTION pg_temp.plan_sla(p_ticket bigint, p_priority bigint) RETURNS void LANGUAGE sql AS $$
    INSERT INTO ticket_sla (ticket_id, ticket_sla_response_due_at, ticket_sla_resolution_due_at)
    SELECT t.ticket_id, t.ticket_created_at + make_interval(mins => p.sla_policy_response_minutes),
           t.ticket_created_at + make_interval(mins => p.sla_policy_resolution_minutes)
    FROM ticket t JOIN sla_policy p ON p.priority_id = p_priority
    WHERE t.ticket_id = p_ticket
    ON CONFLICT (ticket_id) DO UPDATE
        SET ticket_sla_response_due_at = EXCLUDED.ticket_sla_response_due_at,
            ticket_sla_resolution_due_at = EXCLUDED.ticket_sla_resolution_due_at
$$;

-- % del tiempo de resolución consumido en un instante (igual que EscalationPolicy.consumedPct)
CREATE FUNCTION pg_temp.consumed(p_ticket bigint, p_at timestamptz) RETURNS numeric LANGUAGE sql STABLE AS $$
    SELECT round(greatest(0, extract(epoch FROM p_at - t.ticket_created_at)) * 100
                 / extract(epoch FROM s.ticket_sla_resolution_due_at - t.ticket_created_at), 2)
    FROM ticket t JOIN ticket_sla s ON s.ticket_id = t.ticket_id WHERE t.ticket_id = p_ticket
$$;

-- Sugerencias de la base de conocimiento: misma búsqueda OR del adaptador JPA, filtrada por categoría
CREATE FUNCTION pg_temp.suggest(p_ticket bigint, p_at timestamptz) RETURNS void LANGUAGE sql AS $$
    INSERT INTO solution_suggestion (ticket_id, article_id, solution_suggestion_similarity_score, solution_suggestion_created_at)
    SELECT p_ticket, m.id, round(m.score::numeric, 4), p_at
    FROM (SELECT a.solution_article_id AS id,
                 ts_rank(to_tsvector('spanish', a.solution_article_title || ' ' || a.solution_article_content), q.q) AS score
          FROM ticket t
          CROSS JOIN LATERAL (SELECT replace(plainto_tsquery('spanish', t.ticket_title || ' ' || t.ticket_description)::text,
                                             '&', '|')::tsquery AS q) q
          JOIN solution_article a ON a.category_id = t.category_id AND a.solution_article_active
                                 AND a.solution_article_created_at <= p_at
          WHERE t.ticket_id = p_ticket
            AND to_tsvector('spanish', a.solution_article_title || ' ' || a.solution_article_content) @@ q.q) m
    WHERE m.score >= (SELECT agent_setting_value::numeric FROM agent_setting WHERE agent_setting_key = 'SIMILARITY_MIN_SCORE')
    ORDER BY m.score DESC
    LIMIT (SELECT agent_setting_value::int FROM agent_setting WHERE agent_setting_key = 'SUGGESTIONS_MAX')
$$;

-- Técnico elegible como TechnicianAllocator: activo, disponible, skill activo, nivel suficiente y con
-- capacidad; gana el de menor carga, luego mayor skill y menor id. La carga se mide en el instante p_at.
CREATE FUNCTION pg_temp.pick(p_cat bigint, p_level int, p_at timestamptz, p_exclude bigint)
RETURNS TABLE (tech_id bigint, lvl int, skill int, cap int, load int, eligible int, with_cap int)
LANGUAGE sql STABLE AS $$
    WITH e AS (
        SELECT t.user_id, t.technician_support_level::int AS lvl, s.technician_skill_level::int AS skill,
               t.technician_max_capacity::int AS cap,
               (SELECT count(*) FROM ticket_assignment a
                 WHERE a.technician_id = t.user_id AND a.ticket_assignment_assigned_at <= p_at
                   AND (a.ticket_assignment_ended_at IS NULL OR a.ticket_assignment_ended_at > p_at))::int AS load
        FROM technician t
        JOIN user_account u ON u.user_id = t.user_id
        JOIN technician_skill s ON s.technician_id = t.user_id AND s.category_id = p_cat AND s.technician_skill_active
        WHERE u.user_active AND t.technician_available AND t.technician_support_level >= p_level
          AND t.user_id IS DISTINCT FROM p_exclude
          AND NOT EXISTS (SELECT 1 FROM seed_absence x WHERE x.user_id = t.user_id AND x.from_at <= p_at)
    )
    SELECT user_id, lvl, skill, cap, load, (SELECT count(*) FROM e)::int, (SELECT count(*) FROM e WHERE load < cap)::int
    FROM e WHERE load < cap
    ORDER BY load, skill DESC, user_id
    LIMIT 1
$$;

CREATE FUNCTION pg_temp.assignment_payload(p_tech bigint, p_load int, p_cap int, p_lvl int, p_skill int,
                                           p_eligible int, p_cat bigint, p_req int)
RETURNS jsonb LANGUAGE sql IMMUTABLE AS $$
    SELECT jsonb_build_object('technicianId', p_tech, 'technicianLoad', p_load, 'technicianCapacity', p_cap,
                              'technicianSupportLevel', p_lvl, 'technicianSkillLevel', p_skill,
                              'eligibleCount', p_eligible, 'categoryId', p_cat, 'requiredSupportLevel', p_req)
$$;

-- HU-10: triage confiable o de baja confianza (mismos textos y payload que TriageService)
CREATE FUNCTION pg_temp.triage(p_ticket bigint, p_cat text, p_u int, p_i int, p_conf numeric, p_why text, p_at timestamptz)
RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    c         record;
    pr        record;
    v_type    text;
    v_factor  numeric;
    v_score   numeric;
    v_review  boolean;
    v_desc    text;
    v_dec     bigint;
BEGIN
    SELECT category_id, category_name, category_min_support_level::int AS lvl INTO c
    FROM category WHERE category_id = pg_temp.cid(p_cat);
    SELECT ct.customer_type_name, coalesce(ct.customer_type_priority_factor, 1.00) INTO v_type, v_factor
    FROM ticket t JOIN requester q ON q.user_id = t.requester_id JOIN customer cu ON cu.customer_id = q.customer_id
    LEFT JOIN customer_type ct ON ct.customer_type_id = cu.customer_type_id
    WHERE t.ticket_id = p_ticket;
    v_score := round(p_u * p_i * v_factor, 2);
    SELECT priority_id, priority_name INTO pr FROM priority WHERE v_score >= priority_min_score AND v_score < priority_max_score;
    v_review := p_conf < coalesce((SELECT agent_setting_value::numeric FROM agent_setting
                                    WHERE agent_setting_key = 'CONFIDENCE_THRESHOLD'), 0.90);
    v_desc := 'Factor de tipo de cliente aplicado: ' || v_factor
              || CASE WHEN v_type IS NULL THEN ' (cliente sin tipo, factor neutro)' ELSE ' (' || v_type || ')' END;

    UPDATE ticket SET category_id = c.category_id, ticket_urgency = p_u, ticket_impact = p_i, ticket_priority_score = v_score,
                      priority_id = pr.priority_id, ticket_required_support_level = c.lvl, ticket_requires_review = v_review
    WHERE ticket_id = p_ticket;

    v_dec := pg_temp.decide(p_ticket, 'TRIAGE',
        p_why || ' | Categoria: ' || c.category_name || '. Puntaje: urgencia ' || p_u || ' x impacto ' || p_i
            || ' x factor ' || v_factor || ' = ' || v_score || ' -> prioridad ' || pr.priority_name || '. ' || v_desc || '.'
            || CASE WHEN v_review THEN ' Confianza ' || p_conf || ' por debajo del umbral: requiere revision humana.' ELSE '' END,
        p_conf, CASE WHEN v_review THEN 'PENDING' ELSE 'NOT_REQUIRED' END,
        jsonb_build_object('source', 'LLM', 'categoryId', c.category_id, 'categoryName', c.category_name,
                           'urgency', p_u, 'impact', p_i, 'customerType', v_type, 'factor', v_factor, 'score', v_score,
                           'priorityId', pr.priority_id, 'priorityName', pr.priority_name,
                           'requiredSupportLevel', c.lvl, 'requiresReview', v_review),
        p_at);
    PERFORM pg_temp.move(p_ticket, 'IN_TRIAGE', p_at, NULL, v_dec, 'Clasificacion del agente');
    PERFORM pg_temp.plan_sla(p_ticket, pr.priority_id);
    RETURN v_dec;
END $$;

-- HU-10: el servicio de IA no respondió en ningún intento -> revisión humana con SLA provisional
CREATE FUNCTION pg_temp.triage_fallback(p_ticket bigint, p_at timestamptz) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    v_type   text;
    v_factor numeric;
    v_reason text := 'el servicio de IA no respondio en 4 intento(s) (ultimo error: I/O error on POST request for '
                     || '"http://ia-service:8000/v1/triage": Read timed out)';
    v_dec    bigint;
BEGIN
    SELECT ct.customer_type_name, coalesce(ct.customer_type_priority_factor, 1.00) INTO v_type, v_factor
    FROM ticket t JOIN requester q ON q.user_id = t.requester_id JOIN customer cu ON cu.customer_id = q.customer_id
    LEFT JOIN customer_type ct ON ct.customer_type_id = cu.customer_type_id
    WHERE t.ticket_id = p_ticket;

    INSERT INTO ticket_triage_retry (ticket_id, ticket_triage_retry_attempts, ticket_triage_retry_next_attempt_at,
                                     ticket_triage_retry_last_error, ticket_triage_retry_updated_at)
    VALUES (p_ticket, 4, p_at, 'I/O error on POST request for "http://ia-service:8000/v1/triage": Read timed out', p_at);

    UPDATE ticket SET ticket_requires_review = TRUE WHERE ticket_id = p_ticket;
    PERFORM pg_temp.plan_sla(p_ticket, pg_temp.pid('MEDIUM'));
    v_dec := pg_temp.decide(p_ticket, 'TRIAGE',
        'No se pudo clasificar automaticamente: ' || v_reason || '. Se trata como confianza 0 y pasa a revision humana. '
            || 'Factor de tipo de cliente aplicado: ' || v_factor
            || CASE WHEN v_type IS NULL THEN ' (cliente sin tipo, factor neutro)' ELSE ' (' || v_type || ')' END
            || '. SLA provisional de MEDIUM hasta que un humano fije la prioridad.',
        0, 'PENDING',
        jsonb_build_object('source', 'FALLBACK', 'failure', v_reason, 'customerType', v_type, 'factor', v_factor,
                           'requiresReview', TRUE, 'provisionalSlaPriority', 'MEDIUM'),
        p_at);
    PERFORM pg_temp.move(p_ticket, 'IN_TRIAGE', p_at, NULL, v_dec, 'Triage fallido: requiere revision');
    RETURN v_dec;
END $$;

-- HU-12: asignación automática (o decisión pendiente si no hay técnico elegible)
CREATE FUNCTION pg_temp.assign_auto(p_ticket bigint, p_at timestamptz) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    t     record;
    k     record;
    v_dec bigint;
BEGIN
    SELECT * INTO t FROM ticket WHERE ticket_id = p_ticket;
    SELECT * INTO k FROM pg_temp.pick(t.category_id, t.ticket_required_support_level, p_at, NULL);
    IF k.tech_id IS NULL THEN
        UPDATE ticket SET ticket_requires_review = TRUE WHERE ticket_id = p_ticket;
        PERFORM pg_temp.decide(p_ticket, 'ASSIGNMENT',
            'Sin tecnico elegible: ninguno cumple a la vez usuario activo y disponible, skill activo en la categoria '
                || t.category_id || ', nivel de soporte >= ' || t.ticket_required_support_level
                || ' y carga menor que su capacidad. El ticket queda sin asignar y pasa a revision humana.',
            1, 'PENDING',
            jsonb_build_object('categoryId', t.category_id, 'requiredSupportLevel', t.ticket_required_support_level,
                               'technicianId', NULL, 'reason', 'NO_ELIGIBLE_TECHNICIAN'),
            p_at);
        RETURN NULL;
    END IF;
    v_dec := pg_temp.decide(p_ticket, 'ASSIGNMENT',
        'Asignado al tecnico ' || k.tech_id || ': carga ' || k.load || '/' || k.cap || ', nivel ' || k.lvl || ', skill ' || k.skill
            || '. Criterio: menor carga, luego mayor skill y menor id (' || k.with_cap || ' con capacidad de ' || k.eligible
            || ' elegibles para la categoria ' || t.category_id || ' y nivel >= ' || t.ticket_required_support_level || ').',
        1, 'NOT_REQUIRED',
        pg_temp.assignment_payload(k.tech_id, k.load, k.cap, k.lvl, k.skill, k.eligible, t.category_id,
                                   t.ticket_required_support_level),
        p_at);
    INSERT INTO ticket_assignment (ticket_id, technician_id, decision_id, ticket_assignment_assigned_at)
    VALUES (p_ticket, k.tech_id, v_dec, p_at);
    PERFORM pg_temp.notify(k.tech_id, p_ticket, 'ASSIGNMENT', 'Se te asigno el ticket ' || t.ticket_code || ': ' || t.ticket_title, p_at);
    PERFORM pg_temp.move(p_ticket, 'ASSIGNED', p_at, NULL, v_dec, 'Asignacion automatica');
    RETURN k.tech_id;
END $$;

-- Revisión humana de una decisión (CONFIRMED o CORRECTED), como AgentDecisionReviewService
CREATE FUNCTION pg_temp.review(p_dec bigint, p_admin bigint, p_at timestamptz, p_status text, p_cat text, p_pri text)
RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_ticket bigint;
    v_old    bigint;
BEGIN
    SELECT d.ticket_id, t.priority_id INTO v_ticket, v_old
    FROM agent_decision d JOIN ticket t ON t.ticket_id = d.ticket_id WHERE d.agent_decision_id = p_dec;
    UPDATE agent_decision
    SET agent_decision_review_status = p_status, reviewed_by = p_admin, agent_decision_reviewed_at = p_at,
        agent_decision_review_correction = CASE WHEN p_status = 'CORRECTED'
            THEN jsonb_build_object('categoryId', pg_temp.cid(p_cat), 'priorityId', pg_temp.pid(p_pri)) END
    WHERE agent_decision_id = p_dec;
    IF p_status = 'CORRECTED' THEN
        UPDATE ticket SET category_id = pg_temp.cid(p_cat), priority_id = pg_temp.pid(p_pri),
                          ticket_required_support_level = (SELECT category_min_support_level FROM category
                                                           WHERE category_id = pg_temp.cid(p_cat))
        WHERE ticket_id = v_ticket;
        IF v_old IS DISTINCT FROM pg_temp.pid(p_pri) THEN
            PERFORM pg_temp.plan_sla(v_ticket, pg_temp.pid(p_pri));
        END IF;
    END IF;
    UPDATE ticket SET ticket_updated_at = p_at,
                      ticket_requires_review = EXISTS (SELECT 1 FROM agent_decision WHERE ticket_id = v_ticket
                                                         AND agent_decision_review_status = 'PENDING')
    WHERE ticket_id = v_ticket;
END $$;

-- Asignación manual del administrador (ManualAssignmentService)
CREATE FUNCTION pg_temp.assign_manual(p_ticket bigint, p_tech bigint, p_admin bigint, p_at timestamptz)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by, ticket_assignment_assigned_at)
    VALUES (p_ticket, p_tech, p_admin, p_at);
    PERFORM pg_temp.notify(p_tech, p_ticket, 'ASSIGNMENT',
        'Se te asigno el ticket ' || (SELECT ticket_code || ': ' || ticket_title FROM ticket WHERE ticket_id = p_ticket), p_at);
    PERFORM pg_temp.move(p_ticket, 'ASSIGNED', p_at, p_admin, NULL, 'Asignacion manual');
END $$;

-- HU-15: escalamiento (sube el nivel) o reasignación (mismo nivel), como EscalationService
CREATE FUNCTION pg_temp.move_by_sla(p_ticket bigint, p_at timestamptz, p_escalate boolean) RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    t        record;
    pol      record;
    cur      record;
    k        record;
    v_level  int;
    v_pct    numeric;
    v_dec    bigint;
    v_ctx    jsonb;
BEGIN
    SELECT * INTO t FROM ticket WHERE ticket_id = p_ticket;
    SELECT * INTO pol FROM sla_policy WHERE priority_id = t.priority_id;
    SELECT ticket_assignment_id AS id, technician_id INTO cur FROM ticket_assignment
    WHERE ticket_id = p_ticket AND ticket_assignment_ended_at IS NULL;
    v_pct := pg_temp.consumed(p_ticket, p_at);
    v_level := t.ticket_required_support_level + CASE WHEN p_escalate THEN 1 ELSE 0 END;
    SELECT * INTO k FROM pg_temp.pick(t.category_id, v_level, p_at, cur.technician_id);
    IF k.tech_id IS NULL THEN
        RAISE EXCEPTION 'Sin tecnico para % en el ticket % (nivel %)',
            CASE WHEN p_escalate THEN 'escalar' ELSE 'reasignar' END, t.ticket_code, v_level;
    END IF;

    v_ctx := jsonb_build_object('previousTechnicianId', cur.technician_id, 'consumedPct', v_pct,
                                'escalationThresholdPct', pol.sla_policy_escalation_threshold_pct,
                                'maxAutoReassignments', pol.sla_policy_max_auto_reassignments)
             || pg_temp.assignment_payload(k.tech_id, k.load, k.cap, k.lvl, k.skill, k.eligible, t.category_id, v_level)
             || jsonb_build_object('autoReassignmentCount', t.ticket_auto_reassignment_count + 1);
    v_dec := pg_temp.decide(p_ticket, CASE WHEN p_escalate THEN 'ESCALATION' ELSE 'REASSIGNMENT' END,
        CASE WHEN p_escalate
             THEN 'Escalamiento: se consumio el ' || v_pct || '% del tiempo de resolucion (umbral '
                  || pol.sla_policy_escalation_threshold_pct || '%). El nivel requerido sube a ' || v_level
                  || ' y se reasigna al tecnico ' || k.tech_id || ' (menor carga entre los de ese nivel).'
             ELSE 'Reasignacion: ticket en riesgo con ' || v_pct || '% del tiempo de resolucion consumido (umbral de escalamiento '
                  || pol.sla_policy_escalation_threshold_pct || '%, nivel ' || v_level || '). Pasa al tecnico ' || k.tech_id
                  || ', distinto del actual y con menor carga.' END,
        1, 'NOT_REQUIRED', v_ctx, p_at);

    UPDATE ticket_assignment SET ticket_assignment_ended_at = p_at,
                                 ticket_assignment_end_reason = CASE WHEN p_escalate THEN 'ESCALATED' ELSE 'REASSIGNED' END
    WHERE ticket_assignment_id = cur.id;
    INSERT INTO ticket_assignment (ticket_id, technician_id, decision_id, ticket_assignment_assigned_at)
    VALUES (p_ticket, k.tech_id, v_dec, p_at);
    UPDATE ticket SET ticket_required_support_level = v_level,
                      ticket_auto_reassignment_count = ticket_auto_reassignment_count + 1
    WHERE ticket_id = p_ticket;
    PERFORM pg_temp.move(p_ticket, CASE WHEN p_escalate THEN 'ESCALATED' ELSE 'ASSIGNED' END, p_at, NULL, v_dec,
                         CASE WHEN p_escalate THEN 'Escalamiento automatico por SLA' ELSE 'Reasignacion automatica por SLA' END);
    UPDATE ticket_sla SET ticket_sla_at_risk = FALSE, ticket_sla_last_evaluated_at = p_at WHERE ticket_id = p_ticket;
    PERFORM pg_temp.notify(k.tech_id, p_ticket, CASE WHEN p_escalate THEN 'ESCALATION' ELSE 'ASSIGNMENT' END,
        CASE WHEN p_escalate THEN 'Te escalaron el ticket ' ELSE 'Se te reasigno el ticket ' END
            || t.ticket_code || ' por riesgo de SLA (' || v_pct || ' % consumido)', p_at);
    RETURN k.tech_id;
END $$;

-- HU-16: el agente se detiene y entrega el ticket a un humano
CREATE FUNCTION pg_temp.handoff(p_ticket bigint, p_at timestamptz, p_reason text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    t   record;
    pol record;
BEGIN
    SELECT * INTO t FROM ticket WHERE ticket_id = p_ticket;
    SELECT * INTO pol FROM sla_policy WHERE priority_id = t.priority_id;
    UPDATE ticket SET ticket_requires_review = TRUE, ticket_updated_at = p_at WHERE ticket_id = p_ticket;
    PERFORM pg_temp.decide(p_ticket, 'HANDOFF',
        'El agente se detiene y entrega el ticket a revision humana: ' || p_reason || '.', 1, 'PENDING',
        jsonb_build_object('previousTechnicianId', pg_temp.current_tech(p_ticket),
                           'consumedPct', pg_temp.consumed(p_ticket, p_at),
                           'escalationThresholdPct', pol.sla_policy_escalation_threshold_pct,
                           'maxAutoReassignments', pol.sla_policy_max_auto_reassignments,
                           'reason', p_reason, 'autoReassignmentCount', t.ticket_auto_reassignment_count,
                           'requiredSupportLevel', t.ticket_required_support_level),
        p_at);
    UPDATE ticket_sla SET ticket_sla_last_evaluated_at = p_at WHERE ticket_id = p_ticket;
    PERFORM pg_temp.notify(pg_temp.uid('laura'), p_ticket, 'ESCALATION',
        'El agente entrego el ticket ' || t.ticket_code || ' a revision humana: ' || p_reason, p_at);
END $$;

-- Trabajo del técnico: primer contacto y paso a IN_PROGRESS
CREATE FUNCTION pg_temp.start(p_ticket bigint, p_at timestamptz, p_n int, p_kind text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_tech bigint := pg_temp.current_tech(p_ticket);
    v_req  bigint := (SELECT requester_id FROM ticket WHERE ticket_id = p_ticket);
    v_name text   := pg_temp.first_name(v_req);
    v_msg  text;
BEGIN
    v_msg := CASE p_kind
        WHEN 'escalated'  THEN 'Hola ' || v_name || ', me escalaron tu caso. Ya revisé lo que se ha hecho hasta ahora y sigo con el diagnóstico.'
        WHEN 'reassigned' THEN 'Hola ' || v_name || ', desde ahora atiendo yo tu caso para agilizarlo. Ya lo estoy revisando.'
        WHEN 'reopened'   THEN 'Hola ' || v_name || ', retomo el caso. Lo revisamos de nuevo hoy mismo.'
        ELSE (ARRAY[
            'Hola ' || v_name || ', ya tomé tu caso. Lo estoy revisando y te cuento en cuanto tenga novedades.',
            'Buen día, ' || v_name || '. Recibido. Me voy a conectar de forma remota para revisar; por favor deja el equipo encendido.',
            v_name || ', ya estoy en el caso. ¿Me confirmas si el problema sigue ocurriendo en este momento?',
            'Hola ' || v_name || ', voy para el sitio a revisar. Llego en unos minutos.'])[1 + p_n % 4]
    END;
    PERFORM pg_temp.comment(p_ticket, v_tech, v_msg, FALSE, p_at);
    PERFORM pg_temp.move(p_ticket, 'IN_PROGRESS', p_at + interval '1 minute', v_tech, NULL, 'Inicio de atencion');
    IF p_kind = 'first' THEN
        PERFORM pg_temp.suggest(p_ticket, p_at + interval '2 minutes');
        IF p_n % 3 = 0 THEN
            PERFORM pg_temp.comment(p_ticket, v_req,
                (ARRAY['Sí, sigue pasando. Quedo pendiente.', 'Listo, cualquier cosa me escribes por aquí.',
                       'Gracias por la rapidez.'])[1 + p_n % 3 + (p_n / 3) % 2], FALSE, p_at + interval '9 minutes');
        END IF;
    END IF;
END $$;

CREATE FUNCTION pg_temp.resolve(p_ticket bigint, p_at timestamptz, p_solution text) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_tech bigint := pg_temp.current_tech(p_ticket);
BEGIN
    PERFORM pg_temp.comment(p_ticket, v_tech,
        'Quedó solucionado. ' || p_solution || ' ¿Nos confirmas que ya te funciona para cerrar el caso?', FALSE, p_at);
    PERFORM pg_temp.move(p_ticket, 'RESOLVED', p_at + interval '1 minute', v_tech, NULL, 'Solucion aplicada');
    UPDATE ticket SET ticket_solution = p_solution, ticket_resolved_at = p_at + interval '1 minute' WHERE ticket_id = p_ticket;
END $$;

CREATE FUNCTION pg_temp.close(p_ticket bigint, p_at timestamptz, p_n int) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_tech bigint := pg_temp.current_tech(p_ticket);
BEGIN
    PERFORM pg_temp.comment(p_ticket, (SELECT requester_id FROM ticket WHERE ticket_id = p_ticket),
        (ARRAY['Confirmo que ya funciona. ¡Gracias!', 'Todo bien, muchas gracias por la ayuda.',
               'Perfecto, ya quedó. Pueden cerrar el caso.', 'Funcionando normal. Gracias por la atención.'])[1 + p_n % 4],
        FALSE, p_at - interval '5 minutes');
    PERFORM pg_temp.move(p_ticket, 'CLOSED', p_at, v_tech, NULL, 'Cierre confirmado por el cliente');
    UPDATE ticket SET ticket_closed_at = p_at WHERE ticket_id = p_ticket;
    UPDATE ticket_assignment SET ticket_assignment_ended_at = p_at, ticket_assignment_end_reason = 'RESOLVED'
    WHERE ticket_id = p_ticket AND ticket_assignment_ended_at IS NULL;
END $$;

-- Estado final del SLA como lo dejaría el monitor (HU-14) y la alerta al 70 %
CREATE FUNCTION pg_temp.evaluate_sla(p_ticket bigint) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    t       record;
    s       record;
    v_pct   smallint;
    v_end   timestamptz;
    v_first timestamptz;
    v_alert timestamptz;
    v_tech  bigint;
BEGIN
    SELECT tk.*, st.ticket_status_name AS status INTO t
    FROM ticket tk JOIN ticket_status st ON st.ticket_status_id = tk.status_id WHERE tk.ticket_id = p_ticket;
    SELECT * INTO s FROM ticket_sla WHERE ticket_id = p_ticket;
    IF s.ticket_id IS NULL THEN
        RETURN;
    END IF;
    v_pct := coalesce((SELECT sla_policy_alert_threshold_pct FROM sla_policy WHERE priority_id = t.priority_id), 70);
    v_end := CASE WHEN t.status IN ('RESOLVED', 'CLOSED') THEN t.ticket_resolved_at
                  WHEN NOT t.ticket_active THEN t.ticket_updated_at
                  ELSE now() - interval '20 seconds' END;
    SELECT min(c.ticket_comment_created_at) INTO v_first
    FROM ticket_comment c JOIN technician tc ON tc.user_id = c.author_id WHERE c.ticket_id = p_ticket;

    UPDATE ticket_sla
    SET ticket_sla_first_response_at = v_first,
        ticket_sla_at_risk = pg_temp.consumed(p_ticket, v_end) >= v_pct,
        ticket_sla_breached = v_end > s.ticket_sla_resolution_due_at
                              OR (v_first IS NULL AND v_end > s.ticket_sla_response_due_at)
                              OR coalesce(v_first > s.ticket_sla_response_due_at, FALSE),
        ticket_sla_last_evaluated_at = greatest(coalesce(s.ticket_sla_last_evaluated_at, v_end), v_end)
    WHERE ticket_id = p_ticket;

    v_alert := t.ticket_created_at + (s.ticket_sla_resolution_due_at - t.ticket_created_at) * (v_pct / 100.0);
    IF v_alert <= v_end THEN
        SELECT technician_id INTO v_tech FROM ticket_assignment
        WHERE ticket_id = p_ticket AND ticket_assignment_assigned_at <= v_alert
          AND (ticket_assignment_ended_at IS NULL OR ticket_assignment_ended_at > v_alert);
        PERFORM pg_temp.notify(pg_temp.uid('paola'), p_ticket, 'SLA_ALERT',
            'El ticket ' || t.ticket_code || ' consumio el ' || v_pct || ' % del tiempo de resolucion', v_alert);
        IF v_tech IS NOT NULL THEN
            PERFORM pg_temp.notify(v_tech, p_ticket, 'SLA_ALERT',
                'Tu ticket ' || t.ticket_code || ' esta en riesgo de incumplir el SLA', v_alert);
        END IF;
    END IF;
END $$;

-- ---------------------------------------------------------------------------------------------------
-- 6. Los tickets. Cada fila es un caso real de la operación; "scen" dice hasta dónde llegó.
--    Históricos: d = días atrás y hora local. Abiertos: age = fracción ya consumida del tiempo de
--    resolución (así ninguno vence antes de la demo). Nuevos: mins = minutos desde la creación.
--    rsp/res = fracción del tiempo de respuesta/resolución en que el técnico respondió/resolvió.
-- ---------------------------------------------------------------------------------------------------
CREATE TEMP TABLE seed_ticket (
    n int PRIMARY KEY, req text, tent text, cat text, title text, descr text, why text,
    u int, i int, conf numeric, scen text, d int, hhmm text, age numeric, mins int,
    rsp numeric, res numeric, sol text, fix_cat text, fix_pri text, created_at timestamptz
) ON COMMIT DROP;

INSERT INTO seed_ticket (n, req, tent, cat, title, descr, why, u, i, conf, scen, d, hhmm, age, mins, rsp, res, sol, fix_cat, fix_pri) VALUES
-- ================= Históricos cerrados =================
(1, 'marcela', 'RED', 'RED', 'Sin internet en el área de urgencias',
 'Desde hace unos minutos ningún computador de urgencias tiene internet ni acceso al sistema de historias clínicas. Los demás pisos funcionan normal.',
 'Falla de red que deja sin sistema a urgencias de una clínica: impacto alto y atención de pacientes detenida.',
 5, 4, 0.96, 'closed', 45, '08:10', NULL, NULL, 0.4, 0.55,
 'El switch del piso 1 estaba bloqueado por un bucle de red. Se reinició y se activó la protección contra bucles en los puertos de acceso.', NULL, NULL),
(2, 'adriana', 'COR', 'COR', 'No puedo enviar correos con archivos adjuntos',
 'Cuando envío correos con archivos PDF me sale un error y el correo se queda en la bandeja de salida. Sin adjuntos sí salen.',
 'Problema de envío de correo con adjuntos para una sola usuaria; tiene alternativa temporal.',
 2, 2, 0.93, 'closed', 44, '09:30', NULL, NULL, 0.5, 0.40,
 'El buzón estaba lleno (49,8 GB de 50 GB). Se archivaron los correos de años anteriores y se activó el archivado automático.', NULL, NULL),
(3, 'oscar', 'ERP', 'ERP', 'El módulo de despachos no genera la planilla de viaje',
 'Al dar clic en "Generar planilla" el sistema se queda cargando y no saca el PDF. Tenemos 8 vehículos esperando para salir.',
 'Falla en un módulo del ERP que frena la operación de despachos de la empresa.',
 4, 3, 0.91, 'closed', 43, '14:05', NULL, NULL, 0.3, 0.50,
 'Una actualización dejó desconfigurada la plantilla de impresión de la planilla. Se restauró la versión anterior y se probó con 3 despachos.', NULL, NULL),
(4, 'gloria', 'HW', 'HW', 'El video beam del salón 3 no da imagen',
 'El video beam enciende pero dice "sin señal" con cualquier computador. Lo necesitamos para las clases de la tarde.',
 'Periférico de aula sin imagen; afecta a un salón y hay otros disponibles.',
 2, 2, 0.95, 'closed', 42, '10:20', NULL, NULL, 0.6, 0.30,
 'El cable HDMI estaba dañado. Se reemplazó y se dejó uno de repuesto en coordinación académica.', NULL, NULL),
(5, 'sandra', 'ACC', 'ACC', 'Cuenta bloqueada en el sistema de caja',
 'No puedo entrar al sistema de caja, dice que el usuario está bloqueado. Hay fila de asociados esperando.',
 'Usuaria de caja bloqueada en una cooperativa financiera: impide atender público.',
 5, 3, 0.97, 'closed', 41, '07:45', NULL, NULL, 0.3, 0.20,
 'El bloqueo fue por intentos fallidos. Se desbloqueó la cuenta, se restableció la contraseña y se confirmó el ingreso con la cajera.', NULL, NULL),
(6, 'felipe', 'IMP', 'IMP', 'La impresora de recepción imprime manchado',
 'Las facturas de los huéspedes salen con rayas negras a un lado. Ya apagamos y prendimos la impresora.',
 'Calidad de impresión deficiente en recepción; la impresora sigue funcionando.',
 2, 2, 0.94, 'closed', 40, '11:00', NULL, NULL, 0.5, 0.35,
 'El tóner estaba casi vacío y el rodillo sucio. Se cambió el tóner y se limpió el rodillo de fusión.', NULL, NULL),
(7, 'jorge', 'RED', 'RED', 'La VPN desde la planta no conecta',
 'Ninguno de los computadores de la planta de Palmira se conecta a la VPN desde esta mañana. Sale error de conexión.',
 'Falla de VPN para toda una sede: la planta queda sin acceso a los sistemas centrales.',
 4, 4, 0.94, 'closed', 39, '15:30', NULL, NULL, 0.4, 0.60,
 'El certificado del servidor VPN venció. Se renovó el certificado y se actualizó el perfil en los 6 equipos de la planta.', NULL, NULL),
(8, 'luisa', 'TEL', 'TEL', 'El teléfono de la estación de enfermería no tiene tono',
 'El teléfono de la estación de enfermería del tercer piso no tiene tono desde el corte de luz de anoche.',
 'Teléfono sin servicio en un área asistencial; existen otros teléfonos cercanos.',
 3, 3, 0.92, 'closed', 38, '08:50', NULL, NULL, 0.5, 0.45,
 'El teléfono perdió la configuración tras el corte de energía. Se reprovisionó y se probó una llamada interna y una externa.', NULL, NULL),
(9, 'wilson', 'HW', 'HW', 'El computador de la caja se reinicia solo',
 'El computador de la caja principal se reinicia solo varias veces al día, sobre todo al mediodía.',
 'Equipo inestable en el punto de venta; el negocio puede seguir con la caja auxiliar.',
 3, 2, 0.92, 'closed', 37, '13:10', NULL, NULL, 0.6, 0.65,
 'La fuente de poder estaba defectuosa. Se reemplazó y el equipo quedó 24 horas en observación sin reinicios.', NULL, NULL),
(10, 'hernan', 'SEG', 'SEG', 'Correo sospechoso que pide actualizar datos bancarios',
 'Varios empleados recibieron un correo que parece del banco pidiendo actualizar datos con un enlace. Una persona alcanzó a abrirlo.',
 'Posible campaña de phishing en una entidad financiera con al menos un clic: riesgo de seguridad alto.',
 4, 4, 0.98, 'closed', 36, '09:15', NULL, NULL, 0.4, 0.50,
 'Era un correo de phishing. Se bloquearon el remitente y el dominio en el filtro, se eliminó de los 23 buzones que lo recibieron y se envió una alerta al personal.', NULL, NULL),
(11, 'diana', 'COR', 'ERP', 'Error al exportar la nómina a Excel',
 'Al exportar la nómina del mes a Excel sale "error inesperado" y el archivo queda vacío. Necesito enviarla hoy al contador.',
 'El error ocurre en la exportación del módulo de nómina del ERP, no en el paquete de oficina.',
 3, 3, 0.93, 'closed', 35, '16:40', NULL, NULL, 0.5, 0.55,
 'El reporte de nómina superaba el límite de filas del formato antiguo. Se cambió la exportación a .xlsx.', NULL, NULL),
(12, 'andresr', 'ACC', 'ACC', 'Olvidé la contraseña de la plataforma académica',
 'No recuerdo la contraseña de la plataforma y la opción de recuperar no me llega al correo.',
 'Restablecimiento de contraseña de un docente; sin impacto en otros usuarios.',
 2, 1, 0.97, 'closed', 34, '10:00', NULL, NULL, 0.4, 0.15,
 'Se verificó la identidad del docente, se restableció la contraseña y se activó la recuperación por correo.', NULL, NULL),
(13, 'marcela', 'SRV', 'SRV', 'El sistema de historias clínicas está muy lento',
 'Abrir una historia clínica tarda más de dos minutos. Los médicos de consulta externa no pueden trabajar.',
 'Degradación severa del servidor de historias clínicas: afecta a toda la consulta externa de una clínica.',
 5, 5, 0.95, 'escalated_closed', 33, '08:20', NULL, NULL, 0.5, 1.10,
 'El disco del servidor de base de datos estaba al 98 %. Se depuraron registros de auditoría antiguos, se amplió el disco y se programó una alerta al 80 %.', NULL, NULL),
(14, 'monica', 'RED', 'RED', 'El wifi de huéspedes se cae en el segundo piso',
 'Los huéspedes del segundo piso se quejan de que el wifi se desconecta cada pocos minutos.',
 'Wifi intermitente en una zona del hotel; afecta a huéspedes pero no a la operación interna.',
 3, 3, 0.93, 'reassigned_closed', 32, '14:30', NULL, NULL, 0.6, 0.85,
 'Un punto de acceso tenía el firmware desactualizado y se reiniciaba. Se actualizó y se cambió el canal para evitar interferencia.', NULL, NULL),
(15, 'gustavo', 'HW', 'HW', 'El portátil del vendedor no carga la batería',
 'El portátil de ventas no carga, solo funciona conectado y a veces ni así.',
 'Falla de carga en un portátil; afecta a un solo usuario.',
 2, 2, 0.96, 'closed', 31, '09:40', NULL, NULL, 0.5, 0.30,
 'El cargador estaba dañado. Se cambió por uno original.', NULL, NULL),
(16, 'jhon', 'ERP', 'RED', 'La facturación electrónica rechaza las facturas',
 'Desde ayer todas las facturas electrónicas salen rechazadas con el mensaje "error de envío". No hemos podido facturar a las EPS.',
 'El mensaje habla de un error de envío; podría ser conexión con el proveedor tecnológico.',
 4, 4, 0.62, 'review_corrected_closed', 30, '11:30', NULL, NULL, 0.5, 0.60,
 'El certificado de firma digital de la facturación electrónica venció. Se instaló el certificado renovado y se reenviaron las 41 facturas rechazadas.', 'ERP', 'CRITICAL'),
(17, 'jhon', 'ERP', 'ERP', 'Siguen rechazadas las facturas electrónicas',
 'Escribo de nuevo porque las facturas siguen rechazadas, no sé si ya vieron el caso anterior.',
 'Mismo síntoma reportado minutos antes por el mismo cliente; posible duplicado.',
 4, 4, 0.70, 'duplicate', 30, '11:52', NULL, NULL, NULL, NULL,
 'La facturación electrónica rechaza las facturas', NULL, NULL),
(18, 'rosa', 'IMP', 'IMP', 'La impresora de tiquetes no imprime',
 'La impresora pequeña de los tiquetes de venta no imprime nada desde que el computador se actualizó.',
 'Impresora de punto de venta sin funcionar; el negocio puede vender sin tiquete por un rato.',
 3, 2, 0.94, 'closed', 29, '08:05', NULL, NULL, 0.5, 0.40,
 'Una actualización de Windows desinstaló el controlador. Se reinstaló y se bloqueó la actualización automática de controladores.', NULL, NULL),
(19, 'sandra', 'HW', 'HW', 'El lector de huella de la caja 2 no funciona',
 'El lector de huella de la caja 2 no reconoce a ningún asociado, toca validar con cédula y se demora todo.',
 'Periférico de validación de identidad en caja; obliga a un proceso manual más lento.',
 4, 2, 0.93, 'closed', 28, '15:20', NULL, NULL, 0.5, 0.55,
 'El cable USB del lector estaba suelto. Se aseguró y se reinstaló el controlador del lector.', NULL, NULL),
(20, 'jorge', 'SRV', 'SRV', 'No se hizo la copia de seguridad de anoche',
 'Llegó el correo automático diciendo que la copia de seguridad de anoche falló.',
 'Respaldo fallido del servidor; no hay pérdida de datos todavía pero aumenta el riesgo.',
 3, 4, 0.95, 'closed', 27, '10:10', NULL, NULL, 0.5, 0.45,
 'El disco de copias estaba lleno. Se rotaron las copias de más de 30 días y se relanzó la copia manualmente; terminó sin errores.', NULL, NULL),
(21, 'felipe', NULL, 'ACC', 'No puedo entrar al sistema de reservas',
 'Me dice que la contraseña es incorrecta pero es la misma de siempre. Necesito registrar unas reservas.',
 'Error de autenticación en el sistema de reservas; probable contraseña vencida.',
 4, 3, 0.95, 'closed', 26, '09:00', NULL, NULL, 0.4, 0.25,
 'La contraseña venció por la política de 90 días. Se guió al usuario en el cambio.', NULL, NULL),
(22, 'gloria', 'COR', 'COR', 'Necesito crear correos para 3 docentes nuevos',
 'Ingresaron tres docentes nuevos y necesitan correo institucional. Les envío los nombres por aquí.',
 'Solicitud de alta de cuentas de correo; planificable, sin urgencia.',
 1, 2, 0.96, 'closed', 25, '13:45', NULL, NULL, 0.6, 0.30,
 'Se crearon las 3 cuentas con licencia básica y se enviaron las credenciales temporales a rectoría.', NULL, NULL),
(23, 'hernan', 'RED', 'RED', 'Intermitencia en el enlace de la sucursal Centro',
 'La sucursal Centro se queda sin conexión cada 10 o 15 minutos. Las transacciones quedan a medias.',
 'Enlace intermitente en una sucursal financiera con transacciones afectadas: urgencia e impacto altos.',
 4, 5, 0.93, 'closed', 24, '08:30', NULL, NULL, 0.4, 0.80,
 'El proveedor de internet tenía una falla en la última milla. Se activó el canal de respaldo y el proveedor reparó la fibra.', NULL, NULL),
(24, 'oscar', 'TEL', 'TEL', 'Las extensiones de despacho no reciben llamadas',
 'Las cuatro extensiones de despacho no reciben llamadas externas; los clientes dicen que timbra y se cae.',
 'Telefonía caída para el área que atiende clientes; impacto en el servicio.',
 4, 3, 0.94, 'closed', 23, '11:15', NULL, NULL, 0.5, 0.40,
 'El grupo de timbrado quedó vacío después de un cambio. Se volvieron a agregar las 4 extensiones.', NULL, NULL),
(25, 'adriana', NULL, 'ACC', 'Acceso a la carpeta compartida de clientes',
 'Necesito acceso a la carpeta compartida de clientes, mi jefe ya lo aprobó.',
 'Solicitud de permisos sobre una carpeta compartida con aprobación del jefe.',
 2, 2, 0.91, 'closed', 22, '16:00', NULL, NULL, 0.6, 0.30,
 'La usuaria no estaba en el grupo de la carpeta. Se agregó con permiso de lectura y escritura.', NULL, NULL),
(26, 'luisa', 'HW', 'IMP', 'La impresora de manillas de pacientes no enciende',
 'La impresora de manillas de identificación de pacientes en admisiones no enciende. Estamos escribiendo las manillas a mano.',
 'Es una impresora (de manillas), no un computador; afecta la identificación de pacientes.',
 4, 3, 0.92, 'closed', 21, '09:25', NULL, NULL, 0.4, 0.50,
 'La fuente de alimentación estaba quemada. Se instaló una impresora de reemplazo mientras se repara la original.', NULL, NULL),
(27, 'gustavo', 'COR', 'COR', 'Respaldo del correo antes de terminar el contrato',
 'Vamos a terminar el contrato y necesitamos una copia de todos los correos de la empresa.',
 'Exportación de buzones por fin de contrato; planificable.',
 2, 3, 0.95, 'closed', 20, '14:10', NULL, NULL, 0.5, 0.60,
 'Se exportaron los buzones a archivos PST y se entregaron al cliente en una unidad cifrada.', NULL, NULL),
(28, 'diana', 'SEG', 'SEG', 'Un equipo muestra ventanas emergentes y está lento',
 'El computador de contabilidad abre ventanas de publicidad solo y está muy lento desde ayer.',
 'Síntomas de software malicioso en un equipo con información contable.',
 3, 3, 0.91, 'closed', 19, '10:40', NULL, NULL, 0.5, 0.50,
 'Se encontró un programa no deseado instalado con una extensión del navegador. Se eliminó, se analizó el equipo y se restringió la instalación de extensiones.', NULL, NULL),
(29, 'marcela', 'ACC', 'ACC', 'Crear usuario para médico nuevo en historias clínicas',
 'Ingresa el doctor Pérez a consulta externa el lunes. Necesita usuario en historias clínicas y correo.',
 'Alta de usuario para un médico; no queda claro si es para hoy o para el lunes.',
 3, 2, 0.78, 'review_confirmed_closed', 18, '08:15', NULL, NULL, 0.5, 0.40,
 'Se creó el usuario con el perfil de médico general y se entregó la contraseña temporal.', NULL, NULL),
(30, 'monica', 'ERP', 'ERP', 'El cierre de caja del restaurante no cuadra',
 'El cierre de caja del restaurante muestra más dinero del que hay. Pasa cuando pagan una parte en efectivo y otra con tarjeta.',
 'Inconsistencia contable en el módulo de caja del ERP; afecta el cierre diario.',
 3, 3, 0.92, 'closed', 17, '15:50', NULL, NULL, 0.5, 0.60,
 'El módulo duplicaba los pagos mixtos (efectivo y tarjeta). Se aplicó el parche del proveedor y se recalcularon los cierres de la semana.', NULL, NULL),
(31, 'wilson', 'RED', 'RED', 'No hay internet en la ferretería',
 'Desde esta mañana no hay internet en el local. El datáfono tampoco pasa tarjetas.',
 'Sin internet en todo el negocio: no se pueden recibir pagos con tarjeta.',
 4, 3, 0.94, 'closed', 16, '09:05', NULL, NULL, 0.5, 1.25,
 'El router del proveedor se bloqueó y el proveedor tardó en enviar técnico. Se reinició y se configuró un reinicio programado semanal.', NULL, NULL),
(32, 'jhon', 'COR', 'COR', 'No sincroniza el calendario en el celular',
 'Las citas que me crean en el calendario no me aparecen en el celular.',
 'Sincronización de calendario móvil de un usuario; sin impacto general.',
 2, 3, 0.95, 'closed', 15, '11:20', NULL, NULL, 0.6, 0.30,
 'Se eliminó y se volvió a configurar la cuenta en el celular con autenticación moderna.', NULL, NULL),
(33, 'hernan', 'SRV', 'SRV', 'Alerta de espacio en el servidor de archivos',
 'Nos llegó una alerta de que el servidor de archivos está al 92 % de espacio.',
 'Riesgo de llenar el servidor de archivos de una entidad financiera; preventivo pero prioritario.',
 3, 4, 0.95, 'closed', 14, '13:30', NULL, NULL, 0.4, 0.50,
 'Se movieron 400 GB de archivos de años anteriores al almacenamiento de archivo y se dejó una cuota por área.', NULL, NULL),
(34, 'andresr', 'HW', 'HW', 'El computador de la sala de sistemas no enciende',
 'El computador número 12 de la sala de sistemas no prende. Los demás sí.',
 'Un equipo de aula sin encender; hay equipos de reemplazo.',
 2, 2, 0.96, 'closed', 13, '08:40', NULL, NULL, 0.5, 0.25,
 'La memoria RAM estaba mal asentada. Se reinstaló y el equipo arrancó.', NULL, NULL),
(35, 'jorge', 'ERP', 'ERP', 'El inventario de bodega no descuenta las salidas',
 'Las salidas de bodega de ayer y hoy no se descontaron del inventario. Estamos vendiendo producto que no hay.',
 'Inconsistencia de inventario en el ERP con impacto comercial directo.',
 4, 4, 0.93, 'escalated_closed', 12, '10:00', NULL, NULL, 0.4, 0.98,
 'Un proceso programado de sincronización estaba detenido desde la última actualización. Se reactivó y se reprocesaron las salidas pendientes.', NULL, NULL),
(36, 'felipe', 'TEL', 'TEL', 'El conmutador no transfiere llamadas a las habitaciones',
 'Desde recepción no se pueden transferir llamadas a las habitaciones, se cortan al transferir.',
 'Falla del conmutador que afecta la comunicación con todos los huéspedes.',
 4, 4, 0.95, 'closed', 11, '14:20', NULL, NULL, 0.4, 0.55,
 'Se corrigió el plan de marcación, que había quedado con un prefijo errado después del mantenimiento.', NULL, NULL),
(37, 'rosa', 'RED', 'RED', 'El datáfono no se conecta al wifi',
 'El datáfono no se conecta al wifi y no puedo recibir pagos con tarjeta.',
 'Equipo de pagos sin conexión; el negocio solo recibe efectivo.',
 4, 3, 0.94, 'closed', 10, '09:50', NULL, NULL, 0.5, 0.35,
 'Se había cambiado la contraseña del wifi y el datáfono no se actualizó. Se configuró de nuevo.', NULL, NULL),
(38, 'sandra', 'ACC', 'ACC', 'Acceso al módulo de créditos para nueva asesora',
 'Entró una asesora nueva y necesita acceso al módulo de créditos. El gerente lo aprobó.',
 'Solicitud de permisos con aprobación; afecta el inicio de labores de una persona.',
 2, 3, 0.94, 'closed', 9, '16:30', NULL, NULL, 0.5, 0.30,
 'Se asignó el rol de asesora de crédito con la aprobación del gerente.', NULL, NULL),
(39, 'luisa', 'SEG', 'SEG', 'Un usuario compartió su contraseña por WhatsApp',
 'Una auxiliar envió su usuario y contraseña del sistema por un grupo de WhatsApp para que la reemplazaran en el turno.',
 'Credencial expuesta en un canal no seguro con acceso a datos de pacientes.',
 3, 4, 0.96, 'closed', 8, '08:10', NULL, NULL, 0.4, 0.45,
 'Se cambió la contraseña de la cuenta, se revisaron los ingresos de las últimas 48 horas (sin accesos extraños) y se reforzó la capacitación.', NULL, NULL),
(40, 'diana', 'IMP', 'IMP', 'El escáner de facturas no guarda en la carpeta de red',
 'El escáner dice "error de destino" cuando intento escanear las facturas a la carpeta compartida.',
 'Escaneo a carpeta de red fallido; se puede escanear a USB mientras tanto.',
 2, 3, 0.93, 'closed', 7, '11:40', NULL, NULL, 0.5, 0.40,
 'La carpeta de destino cambió de servidor. Se actualizó la ruta en el escáner.', NULL, NULL),
(41, 'mateo', 'HW', 'HW', 'Mi portátil se calienta y se apaga',
 'Mi portátil se pone muy caliente y se apaga solo cuando tengo varias cosas abiertas.',
 'Sobrecalentamiento de un portátil personal; afecta a un usuario.',
 3, 2, 0.95, 'closed', 6, '15:00', NULL, NULL, 0.5, 0.45,
 'El ventilador estaba obstruido por polvo. Se hizo limpieza interna y cambio de pasta térmica.', NULL, NULL),
(42, 'oscar', 'RED', 'RED', 'Caída de internet en la sede de Ipiales',
 'La sede de Ipiales está sin internet. No pueden registrar los despachos de frontera.',
 'Sede sin conexión que detiene la operación de despachos internacionales.',
 5, 4, 0.94, 'closed', 5, '09:10', NULL, NULL, 0.4, 0.60,
 'Corte de fibra del proveedor por obras en la vía. Se activó el canal de respaldo por 4G hasta la reparación.', NULL, NULL),
(43, 'luisa', 'TEL', 'TEL', 'No funciona el teléfono de la sala de cirugía',
 'El teléfono de la sala de cirugía 2 no tiene tono. Es el que usamos para pedir apoyo urgente.',
 'Teléfono de un área crítica de la clínica sin servicio.',
 4, 4, 0.95, 'no_tech_manual_closed', 4, '10:05', NULL, NULL, 0.5, 0.50,
 'El puerto del switch que alimenta el teléfono estaba dañado. Se pasó a otro puerto y se marcó el dañado.', NULL, NULL),
(44, 'hernan', 'ERP', 'ERP', 'Los extractos de los asociados salen con saldo en cero',
 'Los extractos que se generaron hoy salen todos con saldo en cero. Ya hay asociados llamando preocupados.',
 'Error de datos en reportes financieros visibles para los asociados: urgencia e impacto máximos.',
 5, 5, 0.97, 'closed', 4, '13:30', NULL, NULL, 0.3, 0.75,
 'Error en la consulta del reporte después del cambio de período contable. Se corrigió el filtro de fechas y se regeneraron los extractos.', NULL, NULL),
(45, 'monica', 'COR', 'COR', 'Los correos del hotel llegan a spam',
 'Los clientes nos dicen que las confirmaciones de reserva les llegan a la carpeta de spam.',
 'Problema de entrega de correo que afecta la comunicación con clientes.',
 3, 3, 0.93, 'closed', 3, '13:15', NULL, NULL, 0.5, 0.45,
 'Faltaban los registros SPF y DKIM del dominio. Se publicaron en el DNS y se verificó la entrega.', NULL, NULL),
-- ================= Resueltos, esperando confirmación del cliente =================
(46, 'gloria', 'RED', 'RED', 'Lentitud de internet en la sala de sistemas',
 'El internet de la sala de sistemas está muy lento en las horas de clase.',
 'Lentitud de red en un aula; la operación sigue con dificultad.',
 2, 3, 0.92, 'resolved', 2, '09:00', NULL, NULL, 0.5, 0.45,
 'Un equipo descargaba actualizaciones sin control. Se limitó el ancho de banda de las actualizaciones en horario de clases.', NULL, NULL),
(47, 'jorge', 'HW', 'HW', 'La pantalla del computador de la báscula parpadea',
 'La pantalla del computador de la báscula parpadea y a veces se pone negra.',
 'Falla de pantalla en el equipo de pesaje; se puede seguir con dificultad.',
 3, 2, 0.94, 'resolved', 1, '14:00', NULL, NULL, 0.4, 0.40,
 'El cable de video estaba flojo y deteriorado. Se cambió el cable.', NULL, NULL),
(48, 'luisa', 'ACC', 'ACC', 'Restablecer contraseña de una enfermera del turno noche',
 'Una enfermera del turno noche olvidó la contraseña y no puede registrar los medicamentos.',
 'Usuaria asistencial sin acceso al registro de medicamentos.',
 3, 2, 0.96, 'resolved', 1, '07:30', NULL, NULL, 0.3, 0.20,
 'Se verificó la identidad con la jefe de enfermería y se asignó una contraseña temporal.', NULL, NULL),
-- ================= Abiertos: en atención =================
(49, 'marcela', 'RED', 'RED', 'El monitor de signos vitales no envía datos a la central',
 'Los monitores de la UCI dejaron de enviar datos a la central de enfermería. El equipo médico funciona, pero no se ve en la central.',
 'Falla de red que corta el monitoreo central de la UCI: urgencia máxima.',
 5, 4, 0.94, 'progress', NULL, NULL, 0.45, NULL, 0.4, NULL, NULL, NULL, NULL),
(50, 'oscar', 'ERP', 'ERP', 'No carga el módulo de liquidación de fletes',
 'El módulo de liquidación de fletes se queda en blanco al abrirlo.',
 'Módulo del ERP sin cargar; se pueden liquidar fletes manualmente por hoy.',
 3, 3, 0.92, 'progress', NULL, NULL, 0.30, NULL, 0.5, NULL, NULL, NULL, NULL),
(51, 'sandra', 'IMP', 'IMP', 'La impresora de libretas de ahorro imprime corrido',
 'La impresora de libretas imprime los movimientos una línea más abajo y se monta sobre los anteriores.',
 'Impresora de libretas desalineada en una cooperativa: afecta la atención en caja.',
 3, 3, 0.95, 'progress', NULL, NULL, 0.35, NULL, 0.4, NULL, NULL, NULL, NULL),
(52, 'wilson', 'COR', 'COR', 'No puedo abrir archivos de Excel que me envían',
 'Cuando me mandan archivos de Excel por correo no los puedo abrir, dice que están en vista protegida y se cierra.',
 'Problema de ofimática de un usuario; tiene alternativa en el celular.',
 2, 2, 0.94, 'progress', NULL, NULL, 0.25, NULL, 0.5, NULL, NULL, NULL, NULL),
(53, 'jhon', 'HW', 'IMP', 'El escáner de documentos de admisiones no responde',
 'El escáner de admisiones no aparece en el computador. Necesitamos escanear las órdenes médicas.',
 'Es un escáner (categoría de impresión y escaneo); afecta el ingreso de pacientes.',
 3, 3, 0.93, 'progress', NULL, NULL, 0.20, NULL, 0.5, NULL, NULL, NULL, NULL),
(54, 'adriana', 'ERP', 'ERP', 'El software contable no deja cerrar el mes',
 'Al intentar cerrar noviembre el software dice que hay comprobantes descuadrados, pero no dice cuáles.',
 'Bloqueo del cierre contable mensual en el ERP.',
 4, 3, 0.91, 'progress', NULL, NULL, 0.50, NULL, 0.5, NULL, NULL, NULL, NULL),
(55, 'oscar', 'ACC', 'ACC', 'Los conductores no pueden ingresar a la app de despachos',
 'Ningún conductor puede entrar a la aplicación de despachos desde el celular. Dice "usuario no válido".',
 'Parece un problema de credenciales de los conductores.',
 2, 2, 0.74, 'review_corrected_open', NULL, NULL, 0.30, NULL, 0.5, NULL, NULL, 'ERP', 'HIGH'),
(56, 'andresr', 'IMP', 'IMP', 'La impresora de la sala de profesores atasca el papel',
 'La impresora de la sala de profesores se atasca con cada hoja. Ya sacamos el papel varias veces.',
 'Atasco de papel en una impresora compartida; hay otra impresora en el edificio.',
 2, 2, 0.96, 'reopened', NULL, NULL, 0.66, NULL, 0.5, 0.35,
 'Había restos de papel en el rodillo. Se limpió y se dejó papel del gramaje correcto.', NULL, NULL),
(57, 'hernan', 'SRV', 'SRV', 'Falla en la replicación de la base de datos de la sucursal',
 'La base de datos de la sucursal Norte no se está replicando con la principal desde la madrugada.',
 'Replicación detenida en una entidad financiera: riesgo de inconsistencia de saldos.',
 4, 4, 0.96, 'escalated_open', NULL, NULL, 0.97, NULL, 0.4, NULL, NULL, NULL, NULL),
(58, 'jorge', 'SRV', 'SRV', 'El servidor de la báscula no responde',
 'El servidor que recibe los pesos de la báscula no responde y los camiones están represados en la entrada.',
 'Servidor caído que detiene la recepción de materia prima.',
 4, 4, 0.95, 'handoff', NULL, NULL, 1.05, NULL, 0.4, NULL, NULL, NULL, NULL),
-- ================= Abiertos: asignados sin iniciar =================
(59, 'felipe', 'ACC', 'ACC', 'Crear usuario para el nuevo recepcionista',
 'Entra un recepcionista nuevo mañana. Necesita usuario en el sistema de reservas y en el correo.',
 'Alta de usuario planificada para el día siguiente.',
 2, 2, 0.95, 'assigned', NULL, NULL, 0.04, NULL, NULL, NULL, NULL, NULL, NULL),
(60, 'andresr', 'HW', 'HW', 'El mouse y el teclado del aula 5 no funcionan',
 'En el aula 5 el mouse y el teclado del computador del profesor no responden.',
 'Periféricos de un equipo de aula; baja urgencia.',
 1, 1, 0.97, 'assigned', NULL, NULL, 0.03, NULL, NULL, NULL, NULL, NULL, NULL),
(61, 'monica', 'RED', 'RED', 'No funciona el wifi en el salón de eventos',
 'Hoy tenemos un evento empresarial a las 2 p. m. y el wifi del salón de eventos no aparece.',
 'Wifi caído en el salón de un evento próximo con cliente corporativo.',
 4, 3, 0.93, 'assigned', NULL, NULL, 0.05, NULL, NULL, NULL, NULL, NULL, NULL),
-- ================= Abiertos: esperando a un humano =================
(62, 'luisa', NULL, 'HW', 'Ayuda con el equipo de rayos X',
 'El equipo de rayos X no deja guardar las imágenes. Sale un error raro en la pantalla.',
 'Descripción ambigua: puede ser el equipo médico o el computador que lo controla.',
 3, 3, 0.58, 'review', NULL, NULL, 0.10, NULL, NULL, NULL, NULL, NULL, NULL),
(63, 'diana', 'HW', 'HW', 'Solicitud de computador para practicante',
 'Llega un practicante el lunes y necesita un computador con el software contable.',
 'Parece una solicitud de equipo nuevo más que una falla; no es claro el alcance.',
 1, 2, 0.71, 'review', NULL, NULL, 0.05, NULL, NULL, NULL, NULL, NULL, NULL),
(64, 'sandra', 'SEG', 'SEG', 'Mensaje extraño al abrir la aplicación de asociados',
 'Al abrir la aplicación de asociados en el computador de caja sale un mensaje en inglés pidiendo descargar una actualización.',
 'Puede ser una actualización legítima o un intento de malware; no hay certeza.',
 4, 4, 0.66, 'review', NULL, NULL, 0.08, NULL, NULL, NULL, NULL, NULL, NULL),
(65, 'felipe', 'TEL', 'TEL', 'Las habitaciones del tercer piso no tienen línea',
 'Ninguna habitación del tercer piso tiene tono en el teléfono. Los huéspedes no pueden llamar a recepción.',
 'Telefonía caída en un piso completo del hotel.',
 3, 4, 0.94, 'no_tech', NULL, NULL, 0.10, NULL, NULL, NULL, NULL, NULL, NULL),
(66, 'gloria', NULL, NULL, 'Problema con la página del colegio',
 'La página del colegio muestra un error y los padres no pueden descargar los boletines.',
 NULL, NULL, NULL, NULL, 'fallback', NULL, NULL, 0.15, NULL, NULL, NULL, NULL, NULL, NULL),
-- ================= Recién creados (el agente los va a procesar en vivo) =================
(67, 'mateo', 'ACC', NULL, 'No me llega el correo de recuperación de contraseña',
 'Intenté recuperar mi contraseña tres veces y no me llega ningún correo, ni en spam.',
 NULL, NULL, NULL, NULL, 'retry_new', NULL, NULL, NULL, 4, NULL, NULL, NULL, NULL, NULL),
(68, 'wilson', 'HW', NULL, 'La caja registradora no abre el cajón',
 'El cajón del dinero no se abre al terminar la venta. Lo estamos abriendo con la llave.',
 NULL, NULL, NULL, NULL, 'new', NULL, NULL, NULL, 2, NULL, NULL, NULL, NULL, NULL),
(69, 'monica', NULL, NULL, 'Los televisores de las habitaciones no muestran los canales',
 'Desde hace un rato los televisores de las habitaciones dicen "sin señal" en todos los canales del sistema del hotel.',
 NULL, NULL, NULL, NULL, 'new', NULL, NULL, NULL, 1, NULL, NULL, NULL, NULL, NULL);

-- Fecha de creación: histórica, relativa al SLA (abiertos) o en minutos (recién creados)
UPDATE seed_ticket s
SET created_at = CASE
    WHEN s.d IS NOT NULL THEN pg_temp.at_day(s.d, s.hhmm)
    WHEN s.mins IS NOT NULL THEN now() - make_interval(mins => s.mins)
    ELSE now() - make_interval(mins => (
        SELECT p.sla_policy_resolution_minutes
        FROM sla_policy p
        WHERE p.priority_id = coalesce(
            pg_temp.pid(s.fix_pri),
            CASE WHEN s.scen = 'fallback' THEN pg_temp.pid('MEDIUM') END,
            (SELECT pr.priority_id
             FROM requester q JOIN customer c ON c.customer_id = q.customer_id
             LEFT JOIN customer_type ct ON ct.customer_type_id = c.customer_type_id
             JOIN priority pr ON round(s.u * s.i * coalesce(ct.customer_type_priority_factor, 1.00), 2) >= pr.priority_min_score
                             AND round(s.u * s.i * coalesce(ct.customer_type_priority_factor, 1.00), 2) <  pr.priority_max_score
             WHERE q.user_id = pg_temp.uid(s.req))))) * s.age::float8
END;

-- Juega un ticket de principio a fin según su escenario
CREATE FUNCTION pg_temp.play(r seed_ticket) RETURNS void LANGUAGE plpgsql AS $$
DECLARE
    v_t     bigint;
    v_req   bigint := pg_temp.uid(r.req);
    c       timestamptz := r.created_at;
    tt      timestamptz := r.created_at + interval '6 seconds';
    v_dec   bigint;
    v_tech  bigint;
    W       interval;
    R       interval;
    t_start timestamptz;
    t_res   timestamptz;
    t_close timestamptz;
    k       record;
BEGIN
    INSERT INTO ticket (requester_id, tentative_category_id, status_id, ticket_title, ticket_description,
                        ticket_created_at, ticket_updated_at)
    VALUES (v_req, pg_temp.cid(r.tent), pg_temp.sid('NEW'), r.title, r.descr, c, c)
    RETURNING ticket_id INTO v_t;
    INSERT INTO ticket_status_history (ticket_id, new_status_id, changed_by, ticket_status_history_reason,
                                       ticket_status_history_created_at)
    VALUES (v_t, pg_temp.sid('NEW'), v_req, 'Creacion', c);

    IF r.scen = 'new' THEN
        RETURN;
    ELSIF r.scen = 'retry_new' THEN
        -- La IA no respondió en el primer intento; la recuperación lo reintentará en unos minutos
        INSERT INTO ticket_triage_retry (ticket_id, ticket_triage_retry_attempts, ticket_triage_retry_next_attempt_at,
                                         ticket_triage_retry_last_error, ticket_triage_retry_updated_at)
        VALUES (v_t, 1, now() + interval '1 minute',
                'I/O error on POST request for "http://ia-service:8000/v1/triage": Connection refused', tt);
        RETURN;
    ELSIF r.scen = 'fallback' THEN
        PERFORM pg_temp.triage_fallback(v_t, c + interval '35 minutes');
        RETURN;
    END IF;

    v_dec := pg_temp.triage(v_t, r.cat, r.u, r.i, r.conf, r.why, tt);

    IF r.scen IN ('review', 'duplicate', 'review_confirmed_closed', 'review_corrected_closed', 'review_corrected_open') THEN
        IF r.scen = 'review' THEN
            RETURN;
        END IF;
        tt := tt + interval '27 minutes';
        IF r.scen = 'duplicate' THEN
            PERFORM pg_temp.review(v_dec, pg_temp.uid('carlos'), tt, 'CONFIRMED', NULL, NULL);
            PERFORM pg_temp.comment(v_t, pg_temp.uid('carlos'),
                'Duplicado del ticket ' || (SELECT ticket_code FROM ticket WHERE ticket_title = r.sol)
                    || '. Se atiende en ese caso y se desactiva este.', TRUE, tt + interval '1 minute');
            UPDATE ticket SET ticket_active = FALSE, ticket_updated_at = tt + interval '1 minute' WHERE ticket_id = v_t;
            RETURN;
        END IF;
        PERFORM pg_temp.review(v_dec, pg_temp.uid('laura'), tt,
                               CASE WHEN r.scen LIKE 'review_corrected%' THEN 'CORRECTED' ELSE 'CONFIRMED' END,
                               r.fix_cat, r.fix_pri);
        SELECT * INTO k FROM pg_temp.pick((SELECT category_id FROM ticket WHERE ticket_id = v_t),
                                          (SELECT ticket_required_support_level FROM ticket WHERE ticket_id = v_t),
                                          tt, NULL);
        tt := tt + interval '3 minutes';
        PERFORM pg_temp.assign_manual(v_t, k.tech_id, pg_temp.uid('laura'), tt);
    ELSIF r.scen IN ('no_tech', 'no_tech_manual_closed') THEN
        IF pg_temp.assign_auto(v_t, tt + interval '1 second') IS NOT NULL THEN
            RAISE EXCEPTION 'Se esperaba que el ticket % quedara sin tecnico', r.n;
        END IF;
        IF r.scen = 'no_tech' THEN
            RETURN;
        END IF;
        tt := tt + interval '18 minutes';
        PERFORM pg_temp.review((SELECT max(agent_decision_id) FROM agent_decision WHERE ticket_id = v_t),
                               pg_temp.uid('laura'), tt, 'CONFIRMED', NULL, NULL);
        PERFORM pg_temp.comment(v_t, pg_temp.uid('laura'),
            'Diego está de vacaciones y es el único con telefonía activa. Lo asigno a Julián, que conoce la plataforma.',
            TRUE, tt + interval '1 minute');
        tt := tt + interval '2 minutes';
        PERFORM pg_temp.assign_manual(v_t, pg_temp.uid('julian'), pg_temp.uid('laura'), tt);
    ELSE
        IF pg_temp.assign_auto(v_t, tt + interval '1 second') IS NULL THEN
            RAISE EXCEPTION 'El ticket % no encontro tecnico', r.n;
        END IF;
    END IF;

    IF r.scen = 'assigned' THEN
        RETURN;
    END IF;

    SELECT make_interval(mins => p.sla_policy_resolution_minutes), make_interval(mins => p.sla_policy_response_minutes)
    INTO W, R
    FROM ticket t JOIN sla_policy p ON p.priority_id = t.priority_id WHERE t.ticket_id = v_t;

    t_start := greatest(tt + interval '2 minutes', c + R * coalesce(r.rsp, 0.5)::float8);
    PERFORM pg_temp.start(v_t, t_start, r.n, 'first');

    IF r.scen IN ('progress', 'review_corrected_open') THEN
        IF r.n % 2 = 0 THEN
            PERFORM pg_temp.comment(v_t, pg_temp.current_tech(v_t),
                'Nota interna: ya descarté lo básico; sigo revisando la configuración.', TRUE,
                t_start + (now() - t_start) / 2);
        END IF;
        RETURN;
    END IF;

    IF r.scen IN ('escalated_closed', 'escalated_open') THEN
        PERFORM pg_temp.comment(v_t, pg_temp.current_tech(v_t),
            'Nota interna: no encuentro la causa con lo que tengo; necesito apoyo de un nivel superior.', TRUE,
            c + W * 0.85);
        PERFORM pg_temp.move_by_sla(v_t, c + W * 0.92, TRUE);
        PERFORM pg_temp.start(v_t, c + W * 0.94, r.n, 'escalated');
        IF r.scen = 'escalated_open' THEN
            RETURN;
        END IF;
    ELSIF r.scen = 'reassigned_closed' THEN
        PERFORM pg_temp.move_by_sla(v_t, c + W * 0.75, FALSE);
        PERFORM pg_temp.start(v_t, c + W * 0.77, r.n, 'reassigned');
    ELSIF r.scen = 'handoff' THEN
        PERFORM pg_temp.move_by_sla(v_t, c + W * 0.75, FALSE);
        PERFORM pg_temp.start(v_t, c + W * 0.77, r.n, 'reassigned');
        PERFORM pg_temp.move_by_sla(v_t, c + W * 0.92, TRUE);
        PERFORM pg_temp.handoff(v_t, c + W * 0.97,
            'se alcanzo el limite de reasignaciones automaticas (2/' ||
            (SELECT sla_policy_max_auto_reassignments FROM sla_policy p JOIN ticket t ON t.priority_id = p.priority_id
             WHERE t.ticket_id = v_t) || ')');
        RETURN;
    ELSIF r.scen = 'reopened' THEN
        PERFORM pg_temp.resolve(v_t, c + W * r.res::float8, r.sol);
        PERFORM pg_temp.comment(v_t, v_req, 'Volvió a pasar lo mismo desde esta mañana, se atasca con cada hoja.', FALSE,
                                c + W * 0.615);
        PERFORM pg_temp.comment(v_t, pg_temp.uid('carlos'), 'Se reabre a pedido del cliente: la falla volvió.', TRUE,
                                c + W * 0.62);
        PERFORM pg_temp.move(v_t, 'REOPENED', c + W * 0.62, pg_temp.uid('carlos'), NULL, 'El cliente reporta que la falla volvio');
        PERFORM pg_temp.start(v_t, c + W * 0.63, r.n, 'reopened');
        RETURN;
    END IF;

    -- Último movimiento hasta ahora: la nota y la solución siempre van después
    t_start := (SELECT max(ticket_status_history_created_at) FROM ticket_status_history WHERE ticket_id = v_t);
    t_res := greatest(c + W * coalesce(r.res, 0.45)::float8, t_start + interval '15 minutes');
    IF r.n % 3 = 1 THEN
        PERFORM pg_temp.comment(v_t, pg_temp.current_tech(v_t),
            'Nota interna: diagnóstico, ' || lower(left(r.sol, 1)) || substr(split_part(r.sol, '. ', 1), 2) || '.', TRUE,
            t_start + (t_res - t_start) * 0.7);
    END IF;
    PERFORM pg_temp.resolve(v_t, t_res, r.sol);
    IF r.scen = 'resolved' THEN
        RETURN;
    END IF;
    t_close := t_res + make_interval(hours => 2 + r.n % 19);
    IF t_close < now() THEN
        PERFORM pg_temp.close(v_t, t_close, r.n);
    END IF;
END $$;

DO $$
DECLARE
    r seed_ticket;
BEGIN
    FOR r IN SELECT * FROM seed_ticket ORDER BY created_at, n LOOP
        PERFORM pg_temp.play(r);
    END LOOP;
    PERFORM pg_temp.evaluate_sla(ticket_id) FROM ticket ORDER BY ticket_id;
END $$;

-- ---------------------------------------------------------------------------------------------------
-- 7. Respuestas a las sugerencias, estado final de personas y dispositivos
-- ---------------------------------------------------------------------------------------------------
-- En los tickets ya resueltos el técnico respondió: la mejor sugerencia casi siempre le sirvió
UPDATE solution_suggestion s
SET solution_suggestion_accepted = (x.rk = 1 AND x.ticket_id % 5 <> 0)
FROM (SELECT ss.solution_suggestion_id, ss.ticket_id,
             row_number() OVER (PARTITION BY ss.ticket_id ORDER BY ss.solution_suggestion_similarity_score DESC) AS rk
      FROM solution_suggestion ss JOIN ticket t ON t.ticket_id = ss.ticket_id
      WHERE t.ticket_resolved_at IS NOT NULL) x
WHERE x.solution_suggestion_id = s.solution_suggestion_id;

UPDATE technician SET technician_available = FALSE WHERE user_id = pg_temp.uid('diego');          -- de vacaciones
UPDATE user_account SET user_active = FALSE WHERE user_id IN (pg_temp.uid('mauricio'), pg_temp.uid('gustavo'));
UPDATE customer SET customer_active = FALSE WHERE customer_id = (SELECT customer_id FROM seed_customer WHERE code = 'MON');

INSERT INTO device (user_id, device_push_token, device_platform, device_active)
SELECT u.user_id, md5('push-' || u.user_email), CASE r.role_name WHEN 'TECHNICIAN' THEN 'ANDROID' WHEN 'SUPERVISOR' THEN 'IOS' ELSE 'WEB' END,
       u.user_active
FROM user_account u JOIN role r ON r.role_id = u.role_id
WHERE r.role_name IN ('ADMIN', 'SUPERVISOR', 'TECHNICIAN');

-- ---------------------------------------------------------------------------------------------------
-- 8. Comprobaciones: si algo no cuadra, se deshace todo
-- ---------------------------------------------------------------------------------------------------
DO $$
DECLARE
    v_future int;
    v_over   int;
BEGIN
    SELECT (SELECT count(*) FROM ticket WHERE greatest(ticket_created_at, ticket_updated_at,
                                                       coalesce(ticket_resolved_at, ticket_created_at),
                                                       coalesce(ticket_closed_at, ticket_created_at)) > now())
         + (SELECT count(*) FROM ticket_status_history WHERE ticket_status_history_created_at > now())
         + (SELECT count(*) FROM ticket_comment WHERE ticket_comment_created_at > now())
         + (SELECT count(*) FROM agent_decision WHERE agent_decision_created_at > now())
         + (SELECT count(*) FROM notification WHERE notification_created_at > now())
    INTO v_future;
    IF v_future > 0 THEN
        RAISE EXCEPTION 'Hay % registros con fecha en el futuro', v_future;
    END IF;
    SELECT count(*) INTO v_over
    FROM (SELECT a.technician_id FROM ticket_assignment a JOIN technician t ON t.user_id = a.technician_id
          WHERE a.ticket_assignment_ended_at IS NULL
          GROUP BY a.technician_id, t.technician_max_capacity HAVING count(*) > t.technician_max_capacity) x;
    IF v_over > 0 THEN
        RAISE EXCEPTION 'Hay % tecnicos por encima de su capacidad', v_over;
    END IF;
END $$;

COMMIT;

-- Resumen de lo sembrado
SELECT s.ticket_status_name AS estado, count(*) AS tickets,
       count(*) FILTER (WHERE t.ticket_requires_review) AS esperan_humano,
       count(*) FILTER (WHERE l.ticket_sla_breached) AS sla_incumplido
FROM ticket t
JOIN ticket_status s ON s.ticket_status_id = t.status_id
LEFT JOIN ticket_sla l ON l.ticket_id = t.ticket_id
GROUP BY s.ticket_status_id, s.ticket_status_name
ORDER BY s.ticket_status_id;
