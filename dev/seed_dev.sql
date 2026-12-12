-- ============================================================
--  MAIA - Set de datos dummy para DESARROLLO / DEMO
--  NO es una migracion de Flyway: no se ejecuta solo. Correr a mano.
--  Idempotente: se puede correr mas de una vez sin duplicar.
--
--  Que siembra:
--    - 4 tecnicos con skills por categoria (habilita asignacion automatica)
--    - clientes STANDARD / PREMIUM / CRITICAL (muestra el factor de prioridad)
--    - articulos de solucion extra (sugerencias HU-13)
--    - 10 tickets historicos con SLA, asignaciones y decisiones del agente
--      (para que Indicadores muestre metricas reales)
--
--  Requiere el catalogo base de las migraciones (categorias se crean aqui,
--  roles/estados/prioridades/SLA vienen de V2) y el admin bootstrap (user_id 1).
--  Todas las cuentas creadas usan la contrasena: Admin123!
--
--  Como correrlo (con el stack de compose levantado):
--    docker compose exec -T postgres psql -U maia -d maia < dev/seed_dev.sql
-- ============================================================
\set hash '{bcrypt}$2a$10$GqRWcxjSLobr/lyJXgJxYOGoTMCVxBLwX.ITYSBz3kUlYmKkMXfwa'

-- ---------- 1. TECNICOS ----------
INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash, user_active) VALUES
  (3, 'Carlos Rojas', 'carlos.tec@maia.local', :'hash', true),
  (3, 'Ana Gomez',    'ana.tec@maia.local',    :'hash', true),
  (3, 'Luis Perez',   'luis.tec@maia.local',   :'hash', true),
  (3, 'Marta Diaz',   'marta.tec@maia.local',  :'hash', true)
ON CONFLICT (lower(user_email)) DO NOTHING;

INSERT INTO technician (user_id, technician_support_level, technician_max_capacity, technician_available)
SELECT u.user_id, v.lvl, v.cap, true
FROM (VALUES
  ('carlos.tec@maia.local', 2, 5),
  ('ana.tec@maia.local',    2, 5),
  ('luis.tec@maia.local',   2, 4),
  ('marta.tec@maia.local',  1, 6)
) v(email, lvl, cap)
JOIN user_account u ON lower(u.user_email) = v.email
ON CONFLICT (user_id) DO NOTHING;

INSERT INTO technician_skill (technician_id, category_id, technician_skill_level, technician_skill_active)
SELECT u.user_id, c.category_id, v.lvl, true
FROM (VALUES
  ('carlos.tec@maia.local', 'Redes', 2),
  ('carlos.tec@maia.local', 'Acceso a sistemas', 1),
  ('ana.tec@maia.local',    'Software', 2),
  ('ana.tec@maia.local',    'Correo electronico', 1),
  ('luis.tec@maia.local',   'Hardware', 2),
  ('marta.tec@maia.local',  'Redes', 1),
  ('marta.tec@maia.local',  'Software', 1),
  ('marta.tec@maia.local',  'Correo electronico', 1),
  ('marta.tec@maia.local',  'Acceso a sistemas', 1)
) v(email, cat, lvl)
JOIN user_account u ON lower(u.user_email) = v.email
JOIN category c ON c.category_name = v.cat
ON CONFLICT DO NOTHING;

-- ---------- 2. CLIENTES (distintos tipos) + solicitantes ----------
INSERT INTO customer (customer_type_id, customer_name, customer_tax_id) VALUES
  (2, 'Empresa XYZ S.A.',  '900555111-2'),   -- PREMIUM  (factor 1.25)
  (3, 'Hospital Central',  '800777222-3')    -- CRITICAL (factor 1.50)
ON CONFLICT (customer_tax_id) DO NOTHING;

INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash, user_active) VALUES
  (4, 'Sofia Castro', 'sofia.cliente@maia.local', :'hash', true),
  (4, 'Jorge Nino',   'jorge.cliente@maia.local', :'hash', true)
ON CONFLICT (lower(user_email)) DO NOTHING;

INSERT INTO requester (user_id, customer_id)
SELECT u.user_id, c.customer_id
FROM (VALUES
  ('sofia.cliente@maia.local', '900555111-2'),
  ('jorge.cliente@maia.local', '800777222-3')
) v(email, tax)
JOIN user_account u ON lower(u.user_email) = v.email
JOIN customer c ON c.customer_tax_id = v.tax
ON CONFLICT (user_id) DO NOTHING;

-- ---------- 3. MAS ARTICULOS DE SOLUCION ----------
INSERT INTO solution_article (category_id, created_by, solution_article_title, solution_article_content)
SELECT c.category_id, 1, v.title, v.content
FROM (VALUES
  ('Hardware', 'El equipo no enciende',
   'Si el equipo no enciende: verificar que el cable de poder este conectado y el tomacorriente tenga energia. Probar otro cable. Mantener presionado el boton de encendido 10 segundos. Si es portatil, conectar el cargador y revisar el led de carga.'),
  ('Hardware', 'Pantalla en negro sin senal',
   'Si la pantalla queda en negro: revisar que el cable de video (HDMI o VGA) este firme en ambos extremos, probar otro puerto o monitor, y verificar que el monitor este encendido y en la entrada correcta.'),
  ('Acceso a sistemas', 'Cuenta bloqueada tras varios intentos',
   'Una cuenta se bloquea tras varios intentos fallidos. Esperar 15 minutos para el desbloqueo automatico o solicitar al administrador el restablecimiento. Verificar que no haya mayusculas activadas al escribir la contrasena.'),
  ('Software', 'La aplicacion se cierra inesperadamente',
   'Si una aplicacion se cierra sola: cerrarla por completo, reiniciar el equipo, instalar las actualizaciones pendientes y, si persiste, reinstalar la aplicacion desde el portal institucional.')
) v(cat, title, content)
JOIN category c ON c.category_name = v.cat
WHERE NOT EXISTS (SELECT 1 FROM solution_article a WHERE a.solution_article_title = v.title);

-- ---------- 4. HISTORIAL DE TICKETS ----------
-- Tickets resueltos/cerrados y algunos abiertos asignados, repartidos en el tiempo.
INSERT INTO ticket (requester_id, status_id, category_id, tentative_category_id, priority_id,
                    ticket_title, ticket_description, ticket_urgency, ticket_impact, ticket_priority_score,
                    ticket_required_support_level, ticket_requires_review,
                    ticket_created_at, ticket_updated_at, ticket_resolved_at, ticket_closed_at)
SELECT r.user_id, v.status_id, c.category_id, c.category_id, v.priority_id,
       v.title, v.descr, v.urg, v.imp, v.score, 1, false,
       now() - v.age_c,
       now() - COALESCE(v.age_r, v.age_c),
       CASE WHEN v.status_id IN (6, 7) THEN now() - v.age_r END,
       CASE WHEN v.status_id = 7 THEN now() - v.age_r END
FROM (VALUES
  ('admin@maia.local',        7, 'Redes',              2, 'Internet lento en el laboratorio',        'El internet del laboratorio de sistemas esta muy lento desde hace dos dias.', 3, 2, 6.0,  interval '18 days', interval '17 days'),
  ('admin@maia.local',        6, 'Redes',              3, 'No carga la intranet academica',          'La intranet academica no carga, queda cargando indefinidamente.',             4, 3, 12.0, interval '15 days', interval '14 days'),
  ('customer@maia.com',       7, 'Correo electronico', 2, 'Outlook no sincroniza los correos',        'Outlook dejo de sincronizar, no llegan correos nuevos desde la manana.',      3, 2, 6.0,  interval '14 days', interval '13 days'),
  ('sofia.cliente@maia.local',6, 'Software',           3, 'Error al abrir el sistema SAP',            'Al abrir SAP sale un error y se cierra, no puedo registrar facturas.',        4, 3, 12.0, interval '12 days', interval '10 days'),
  ('customer@maia.com',       7, 'Hardware',           1, 'La impresora de recepcion no imprime',     'La impresora de recepcion no imprime aunque aparece en linea.',               2, 1, 2.0,  interval '10 days', interval '9 days'),
  ('sofia.cliente@maia.local',6, 'Hardware',           3, 'El computador no enciende',                'El computador de la oficina 203 no enciende, no da senales de vida.',         4, 4, 16.0, interval '8 days',  interval '7 days'),
  ('customer@maia.com',       7, 'Acceso a sistemas',  2, 'Cuenta bloqueada tras varios intentos',    'Mi cuenta quedo bloqueada despues de equivocarme con la contrasena.',         3, 2, 6.0,  interval '6 days',  interval '5 days'),
  ('jorge.cliente@maia.local',6, 'Redes',              4, 'Caida total de la red en sede norte',      'Se cayo toda la red en la sede norte, nadie tiene internet ni telefonia.',    5, 5, 37.5, interval '4 days',  interval '3 days'),
  ('admin@maia.local',        3, 'Redes',              2, 'La VPN se desconecta intermitentemente',   'La VPN se desconecta cada pocos minutos al trabajar desde casa.',             3, 2, 6.0,  interval '2 days',  NULL),
  ('sofia.cliente@maia.local',4, 'Redes',              3, 'Telefono IP sin tono de llamada',          'El telefono IP del area de soporte no tiene tono, no se puede llamar.',       4, 3, 12.0, interval '1 days',  NULL)
) v(req_email, status_id, cat, priority_id, title, descr, urg, imp, score, age_c, age_r)
JOIN user_account r ON lower(r.user_email) = v.req_email
JOIN category c ON c.category_name = v.cat
WHERE NOT EXISTS (SELECT 1 FROM ticket tt WHERE tt.ticket_title = v.title);

-- SLA por ticket (vencimientos segun prioridad; uno vencido, uno en riesgo)
INSERT INTO ticket_sla (ticket_id, ticket_sla_response_due_at, ticket_sla_resolution_due_at,
                        ticket_sla_first_response_at, ticket_sla_at_risk, ticket_sla_breached, ticket_sla_last_evaluated_at)
SELECT t.ticket_id,
       t.ticket_created_at + (v.resp || ' minutes')::interval,
       t.ticket_created_at + (v.reso || ' minutes')::interval,
       CASE WHEN v.first_resp THEN t.ticket_created_at + interval '18 minutes' END,
       v.at_risk, v.breached, now()
FROM ticket t
JOIN (VALUES
  ('Internet lento en el laboratorio',       240, 1440, true,  false, false),
  ('No carga la intranet academica',          60,  480, true,  false, false),
  ('Outlook no sincroniza los correos',      240, 1440, true,  false, false),
  ('Error al abrir el sistema SAP',           60,  480, true,  false, true),
  ('La impresora de recepcion no imprime',   480, 4320, true,  false, false),
  ('El computador no enciende',               60,  480, true,  false, false),
  ('Cuenta bloqueada tras varios intentos',  240, 1440, true,  false, false),
  ('Caida total de la red en sede norte',     15,  240, true,  false, false),
  ('La VPN se desconecta intermitentemente', 240, 1440, true,  false, false),
  ('Telefono IP sin tono de llamada',         60,  480, false, true,  false)
) v(title, resp, reso, first_resp, at_risk, breached) ON t.ticket_title = v.title
ON CONFLICT (ticket_id) DO NOTHING;

-- Asignacion a tecnicos (los abiertos quedan con asignacion activa = carga)
INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by, ticket_assignment_assigned_at, ticket_assignment_ended_at, ticket_assignment_end_reason)
SELECT t.ticket_id, u.user_id, 1,
       t.ticket_created_at + interval '10 minutes',
       CASE WHEN t.status_id IN (6, 7) THEN t.ticket_resolved_at END,
       CASE WHEN t.status_id IN (6, 7) THEN 'RESOLVED' END
FROM ticket t
JOIN (VALUES
  ('Internet lento en el laboratorio',       'carlos.tec@maia.local'),
  ('No carga la intranet academica',         'carlos.tec@maia.local'),
  ('Outlook no sincroniza los correos',      'ana.tec@maia.local'),
  ('Error al abrir el sistema SAP',          'ana.tec@maia.local'),
  ('La impresora de recepcion no imprime',   'luis.tec@maia.local'),
  ('El computador no enciende',              'luis.tec@maia.local'),
  ('Cuenta bloqueada tras varios intentos',  'marta.tec@maia.local'),
  ('Caida total de la red en sede norte',    'carlos.tec@maia.local'),
  ('La VPN se desconecta intermitentemente', 'carlos.tec@maia.local'),
  ('Telefono IP sin tono de llamada',        'marta.tec@maia.local')
) v(title, tech_email) ON t.ticket_title = v.title
JOIN user_account u ON lower(u.user_email) = v.tech_email
WHERE NOT EXISTS (SELECT 1 FROM ticket_assignment a WHERE a.ticket_id = t.ticket_id);

-- Decision TRIAGE del agente por cada ticket historico (source LLM, sin revision)
INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification,
                            agent_decision_confidence, agent_decision_review_status,
                            agent_decision_payload, agent_decision_created_at)
SELECT t.ticket_id, 'TRIAGE',
       'Clasificado automaticamente como ' || c.category_name || ' por el contenido del ticket.',
       0.95, 'NOT_REQUIRED',
       jsonb_build_object('source', 'LLM', 'categoryId', c.category_id, 'categoryName', c.category_name,
                          'urgency', t.ticket_urgency, 'impact', t.ticket_impact, 'requiresReview', false),
       t.ticket_created_at
FROM ticket t
JOIN category c ON c.category_id = t.category_id
WHERE t.category_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM agent_decision d WHERE d.ticket_id = t.ticket_id AND d.agent_decision_type = 'TRIAGE');

-- ---------- RESUMEN ----------
SELECT 'tecnicos' AS dato, count(*) FROM technician
UNION ALL SELECT 'clientes', count(*) FROM customer
UNION ALL SELECT 'articulos', count(*) FROM solution_article
UNION ALL SELECT 'tickets totales', count(*) FROM ticket
UNION ALL SELECT 'asignaciones', count(*) FROM ticket_assignment
UNION ALL SELECT 'decisiones', count(*) FROM agent_decision;
