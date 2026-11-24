-- Reintentos del triage cuando el servicio de IA no esta disponible (modulo del agente).
-- Tabla 1:1 con ticket y propia del agente: no agrega columnas a ticket, que es del modulo de tickets.
-- La fila no se borra cuando el triage por fin funciona: queda como constancia de los intentos fallidos.
CREATE TABLE ticket_triage_retry (
    ticket_id       BIGINT       PRIMARY KEY REFERENCES ticket (id),
    attempts        SMALLINT     NOT NULL CHECK (attempts > 0),
    next_attempt_at TIMESTAMPTZ  NOT NULL,
    last_error      VARCHAR(500) NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_ticket_triage_retry_next ON ticket_triage_retry (next_attempt_at);
