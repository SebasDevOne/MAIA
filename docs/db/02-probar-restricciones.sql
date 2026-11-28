-- Intenta guardar datos inválidos para comprobar que la base los rechaza por sí sola.
-- No deja rastro: todo corre en una transacción que termina en ROLLBACK
-- (las secuencias sí avanzan, así que pueden quedar saltos en los IDs; es normal en PostgreSQL).
-- Ejecutar el archivo completo con psql.
\set ON_ERROR_STOP on
\pset pager off

BEGIN;

CREATE TEMP TABLE resultado (
    n INT GENERATED ALWAYS AS IDENTITY, prueba TEXT, esperado TEXT, obtenido TEXT
) ON COMMIT DROP;

-- Ejecuta una sentencia que DEBE fallar con el código de error indicado
CREATE FUNCTION pg_temp.debe_fallar(prueba TEXT, codigo TEXT, sentencia TEXT) RETURNS void
LANGUAGE plpgsql AS $$
DECLARE obtenido TEXT := 'se guardó';
BEGIN
    BEGIN
        EXECUTE sentencia;
        RAISE EXCEPTION USING ERRCODE = 'P0099';   -- deshace lo que se alcanzó a guardar
    EXCEPTION
        WHEN SQLSTATE 'P0099' THEN NULL;
        WHEN OTHERS THEN obtenido := SQLSTATE;
    END;
    INSERT INTO resultado (prueba, esperado, obtenido) VALUES (prueba, codigo, obtenido);
END $$;

-- Datos de apoyo (desaparecen con el ROLLBACK)
INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash)
SELECT role_id, 'Prueba BD', 'prueba.bd@maia.local', 'x' FROM role WHERE role_name = 'CUSTOMER';
INSERT INTO customer (customer_name) VALUES ('Cliente de prueba BD');
INSERT INTO requester (user_id, customer_id)
SELECT currval(pg_get_serial_sequence('user_account','user_id')), currval(pg_get_serial_sequence('customer','customer_id'));
INSERT INTO ticket (requester_id, status_id, ticket_title, ticket_description)
SELECT currval(pg_get_serial_sequence('user_account','user_id')), ticket_status_id, 'Ticket de prueba', 'Descripcion de prueba'
FROM ticket_status WHERE ticket_status_name = 'NEW';

SELECT currval(pg_get_serial_sequence('user_account','user_id')) AS usuario,
       currval(pg_get_serial_sequence('ticket','ticket_id'))   AS ticket \gset

-- 23505 = valor duplicado · 23503 = referencia inexistente · 23514 = regla CHECK
-- 23502 = campo obligatorio vacío · 22001 = texto demasiado largo

SELECT pg_temp.debe_fallar('Correo repetido en mayúsculas', '23505',
 'INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash)
  SELECT role_id, user_full_name, upper(user_email), user_password_hash FROM user_account WHERE user_email = ''prueba.bd@maia.local''');
SELECT pg_temp.debe_fallar('Usuario con un rol inexistente', '23503',
 'INSERT INTO user_account (role_id, user_full_name, user_email, user_password_hash) VALUES (999999, ''X'', ''x@maia.local'', ''x'')');
SELECT pg_temp.debe_fallar('Usuario sin correo', '23502',
 'INSERT INTO user_account (role_id, user_full_name, user_password_hash) VALUES (1, ''X'', ''x'')');
SELECT pg_temp.debe_fallar('Factor de prioridad mayor a 1.50', '23514',
 'INSERT INTO customer_type (customer_type_name, customer_type_priority_factor) VALUES (''PRUEBA_BD'', 2.00)');
SELECT pg_temp.debe_fallar('Categoría con nivel de soporte 4', '23514',
 'INSERT INTO category (category_name, category_min_support_level) VALUES (''Prueba BD'', 4)');
SELECT pg_temp.debe_fallar('Segunda regla de SLA para la misma prioridad', '23505',
 'INSERT INTO sla_policy (priority_id, sla_policy_response_minutes, sla_policy_resolution_minutes)
  SELECT priority_id, 10, 20 FROM sla_policy LIMIT 1');
SELECT pg_temp.debe_fallar('SLA que resuelve antes de responder', '23514',
 'UPDATE sla_policy SET sla_policy_resolution_minutes = sla_policy_response_minutes - 1');
SELECT pg_temp.debe_fallar('Ticket con urgencia 6', '23514',
 format('UPDATE ticket SET ticket_urgency = 6 WHERE ticket_id = %s', :ticket));
SELECT pg_temp.debe_fallar('Ticket con título de 121 caracteres', '22001',
 format('UPDATE ticket SET ticket_title = repeat(''a'', 121) WHERE ticket_id = %s', :ticket));
SELECT pg_temp.debe_fallar('Ticket de un solicitante inexistente', '23503',
 format('UPDATE ticket SET requester_id = 999999 WHERE ticket_id = %s', :ticket));
SELECT pg_temp.debe_fallar('Borrar un usuario que tiene tickets', '23503',
 format('DELETE FROM requester WHERE user_id = %s', :usuario));
SELECT pg_temp.debe_fallar('Borrar un estado de ticket en uso', '23503',
 'DELETE FROM ticket_status WHERE ticket_status_name = ''NEW''');
SELECT pg_temp.debe_fallar('Historial sin autor', '23514',
 format('INSERT INTO ticket_status_history (ticket_id, new_status_id) VALUES (%s, 1)', :ticket));
SELECT pg_temp.debe_fallar('Decisión con confianza 1.5', '23514',
 format('INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification, agent_decision_confidence)
         VALUES (%s, ''TRIAGE'', ''x'', 1.5)', :ticket));
SELECT pg_temp.debe_fallar('Decisión confirmada sin revisor', '23514',
 format('INSERT INTO agent_decision (ticket_id, agent_decision_type, agent_decision_justification, agent_decision_confidence, agent_decision_review_status)
         VALUES (%s, ''TRIAGE'', ''x'', 0.5, ''CONFIRMED'')', :ticket));
SELECT pg_temp.debe_fallar('Sugerencia sin fuente', '23514',
 format('INSERT INTO solution_suggestion (ticket_id) VALUES (%s)', :ticket));
SELECT pg_temp.debe_fallar('Transición de un estado hacia sí mismo', '23514',
 'INSERT INTO ticket_status_transition VALUES (1, 1, ''AGENT'')');

-- Dos técnicos asignados a la vez al mismo ticket
INSERT INTO technician (user_id, technician_support_level) VALUES (:usuario, 1);
INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by) VALUES (:ticket, :usuario, :usuario);
SELECT pg_temp.debe_fallar('Dos asignaciones vigentes en un ticket', '23505',
 format('INSERT INTO ticket_assignment (ticket_id, technician_id, assigned_by) VALUES (%s, %s, %s)',
        :ticket, :usuario, :usuario));

SELECT n, prueba, esperado, obtenido,
       CASE WHEN esperado = obtenido THEN 'OK' ELSE 'FALLA' END AS resultado
FROM resultado ORDER BY n;

ROLLBACK;

-- Comprueba que el ROLLBACK no dejó nada
SELECT count(*) AS registros_de_prueba_que_quedaron,
       CASE WHEN count(*) = 0 THEN 'OK' ELSE 'FALLA' END AS resultado
FROM user_account WHERE user_email = 'prueba.bd@maia.local';
