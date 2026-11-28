# Modelo de datos de MAIA

Corresponde a las migraciones `V1` a `V6` (25 tablas). Cada columna propia lleva el nombre de su tabla (`ticket_title`, `category_name`; en `user_account`, `user_`) y las llaves foráneas conservan el nombre que identifica a su destino. Para exponerlo, primero va la vista general y después un diagrama por módulo. Cada tabla muestra sus columnas en un solo módulo; cuando aparece en otro, va como caja vacía.

## 0. Vista general

```mermaid
erDiagram
    direction LR
    role ||--o{ user_account : "tiene"
    user_account ||--o| requester : "puede ser"
    user_account ||--o| technician : "puede ser"
    customer_type |o--o{ customer : "clasifica"
    customer ||--o{ requester : "agrupa"
    requester ||--o{ ticket : "reporta"
    technician ||--o{ technician_skill : "domina"
    category ||--o{ technician_skill : "requiere"
    category |o--o{ ticket : "clasifica"
    priority |o--o{ ticket : "prioriza"
    priority ||--o| sla_policy : "define"
    ticket ||--o| ticket_sla : "se vigila con"
    ticket_status ||--o{ ticket : "estado actual"
    ticket ||--o{ ticket_status_history : "registra"
    ticket ||--o{ ticket_assignment : "se asigna"
    technician ||--o{ ticket_assignment : "atiende"
    ticket ||--o{ agent_decision : "genera"
    ticket ||--o{ solution_suggestion : "recibe"
    solution_article |o--o{ solution_suggestion : "origina"
```

## 1. Usuarios, acceso y clientes

```mermaid
erDiagram
    direction LR
    role {
        bigint role_id PK
        varchar(30) role_name UK "ADMIN, SUPERVISOR, TECHNICIAN, CUSTOMER"
        varchar(120) role_description
        boolean role_active "borrado logico"
    }
    user_account {
        bigint user_id PK
        bigint role_id FK
        varchar(120) user_full_name
        varchar(150) user_email UK "sin distinguir mayusculas"
        varchar(20) user_phone
        varchar(255) user_password_hash "BCrypt"
        boolean user_active "borrado logico"
        timestamptz user_created_at
    }
    refresh_token {
        bigint refresh_token_id PK
        bigint user_id FK
        uuid refresh_token_session_id "una por inicio de sesion"
        varchar(64) refresh_token_hash UK "solo el hash"
        timestamptz refresh_token_expires_at
        timestamptz refresh_token_revoked_at "nulo = vigente"
    }
    device {
        bigint device_id PK
        bigint user_id FK
        varchar(255) device_push_token UK
        varchar(10) device_platform "ANDROID, IOS, WEB"
        boolean device_active "borrado logico"
    }
    customer_type {
        bigint customer_type_id PK
        varchar(30) customer_type_name UK "STANDARD, PREMIUM, CRITICAL"
        numeric customer_type_priority_factor "maximo 1.50"
        boolean customer_type_active "borrado logico"
    }
    customer {
        bigint customer_id PK
        bigint customer_type_id FK "opcional"
        varchar(150) customer_name
        varchar(20) customer_tax_id UK
        boolean customer_active "borrado logico"
    }
    requester {
        bigint user_id PK, FK "subtipo de user_account"
        bigint customer_id FK
    }

    role ||--o{ user_account : "tiene"
    user_account ||--o{ refresh_token : "abre sesiones"
    user_account ||--o{ device : "registra"
    user_account ||--o| requester : "puede ser"
    customer_type |o--o{ customer : "clasifica"
    customer ||--o{ requester : "agrupa"
```

## 2. Tecnicos, categorias y SLA

```mermaid
erDiagram
    direction LR
    user_account
    technician {
        bigint user_id PK, FK "subtipo de user_account"
        smallint technician_support_level "1 a 3"
        smallint technician_max_capacity
        boolean technician_available
    }
    technician_skill {
        bigint technician_id PK, FK
        bigint category_id PK, FK
        smallint technician_skill_level "1 a 5"
        boolean technician_skill_active "borrado logico"
    }
    category {
        bigint category_id PK
        varchar(80) category_name UK
        varchar(250) category_description
        smallint category_min_support_level "1 a 3"
        boolean category_active "borrado logico"
    }
    priority {
        bigint priority_id PK
        varchar(20) priority_name UK "LOW, MEDIUM, HIGH, CRITICAL"
        smallint priority_level UK "1 a 4"
        numeric priority_min_score "incluido"
        numeric priority_max_score "excluido"
    }
    sla_policy {
        bigint sla_policy_id PK
        bigint priority_id FK, UK
        int sla_policy_response_minutes
        int sla_policy_resolution_minutes
        smallint sla_policy_alert_threshold_pct "70 por defecto"
        smallint sla_policy_escalation_threshold_pct "90 por defecto"
        smallint sla_policy_max_auto_reassignments
    }

    user_account ||--o| technician : "puede ser"
    technician ||--o{ technician_skill : "domina"
    category ||--o{ technician_skill : "requiere"
    priority ||--o| sla_policy : "define"
```

## 3. Ciclo de vida del ticket

```mermaid
erDiagram
    ticket {
        bigint ticket_id PK
        varchar(20) ticket_code UK "TCK-000001"
        bigint requester_id FK
        bigint tentative_category_id FK "la elige el solicitante"
        bigint category_id FK "la confirma el agente"
        bigint priority_id FK "nula hasta el triage"
        bigint status_id FK
        varchar(120) ticket_title
        text ticket_description
        smallint ticket_urgency "1 a 5"
        smallint ticket_impact "1 a 5"
        numeric ticket_priority_score "urgencia x impacto x factor"
        smallint ticket_required_support_level "1 a 3"
        smallint ticket_auto_reassignment_count
        boolean ticket_requires_review
        text ticket_solution
        timestamptz ticket_created_at
        timestamptz ticket_updated_at
        timestamptz ticket_resolved_at
        timestamptz ticket_closed_at
        boolean ticket_active "borrado logico"
        bigint ticket_version "bloqueo optimista"
    }
    ticket_status {
        bigint ticket_status_id PK
        varchar(30) ticket_status_name UK "NEW a REOPENED"
        boolean ticket_status_is_final
    }
    ticket_status_transition {
        bigint from_status_id PK, FK
        bigint to_status_id PK, FK
        varchar(12) ticket_status_transition_actor PK "TECHNICIAN, AGENT, ADMIN"
    }
    ticket_status_history {
        bigint ticket_status_history_id PK
        bigint ticket_id FK
        bigint old_status_id FK "nulo al crear"
        bigint new_status_id FK
        bigint changed_by FK "autor humano"
        bigint decision_id FK "autor agente"
        varchar(250) ticket_status_history_reason
        timestamptz ticket_status_history_created_at
    }
    ticket_assignment {
        bigint ticket_assignment_id PK
        bigint ticket_id FK
        bigint technician_id FK
        bigint assigned_by FK "asignacion manual"
        bigint decision_id FK "asignacion del agente"
        timestamptz ticket_assignment_assigned_at
        timestamptz ticket_assignment_ended_at "nulo = vigente"
        varchar(20) ticket_assignment_end_reason
    }
    ticket_sla {
        bigint ticket_id PK, FK
        timestamptz ticket_sla_response_due_at
        timestamptz ticket_sla_resolution_due_at
        timestamptz ticket_sla_first_response_at
        boolean ticket_sla_at_risk
        boolean ticket_sla_breached
        timestamptz ticket_sla_last_evaluated_at
    }
    ticket_comment {
        bigint ticket_comment_id PK
        bigint ticket_id FK
        bigint author_id FK
        text ticket_comment_content
        boolean ticket_comment_is_internal
        timestamptz ticket_comment_created_at
        boolean ticket_comment_active "borrado logico"
    }
    notification {
        bigint notification_id PK
        bigint user_id FK
        bigint ticket_id FK "opcional"
        varchar(30) notification_type "SLA_ALERT, ASSIGNMENT, ESCALATION"
        varchar(250) notification_message
        boolean notification_is_read
        timestamptz notification_created_at
    }

    requester ||--o{ ticket : "reporta"
    category |o--o{ ticket : "tentativa"
    category |o--o{ ticket : "confirmada"
    priority |o--o{ ticket : "prioriza"
    ticket_status ||--o{ ticket : "estado actual"
    ticket_status ||--o{ ticket_status_transition : "origen"
    ticket_status ||--o{ ticket_status_transition : "destino"
    ticket ||--o{ ticket_status_history : "registra"
    ticket_status |o--o{ ticket_status_history : "anterior"
    ticket_status ||--o{ ticket_status_history : "nuevo"
    user_account |o--o{ ticket_status_history : "cambia"
    agent_decision |o--o{ ticket_status_history : "cambia"
    ticket ||--o{ ticket_assignment : "se asigna"
    technician ||--o{ ticket_assignment : "atiende"
    user_account |o--o{ ticket_assignment : "asigna"
    agent_decision |o--o{ ticket_assignment : "asigna"
    ticket ||--o| ticket_sla : "se vigila con"
    ticket ||--o{ ticket_comment : "tiene"
    user_account ||--o{ ticket_comment : "escribe"
    user_account ||--o{ notification : "recibe"
    ticket |o--o{ notification : "provoca"
```

## 4. Agente inteligente y base de conocimiento

```mermaid
erDiagram
    direction LR
    agent_decision {
        bigint agent_decision_id PK
        bigint ticket_id FK
        varchar(20) agent_decision_type "TRIAGE, ASSIGNMENT, REASSIGNMENT, ESCALATION, SUGGESTION, HANDOFF"
        text agent_decision_justification
        numeric agent_decision_confidence "0 a 1"
        varchar(20) agent_decision_review_status "NOT_REQUIRED, PENDING, CONFIRMED, CORRECTED"
        jsonb agent_decision_payload "que decidio"
        jsonb agent_decision_review_correction "que corrigio la persona"
        bigint reviewed_by FK "opcional"
        timestamptz agent_decision_reviewed_at
        timestamptz agent_decision_created_at
    }
    agent_setting {
        varchar(60) agent_setting_key PK
        varchar(250) agent_setting_value
        varchar(250) agent_setting_description
        timestamptz agent_setting_updated_at
    }
    ticket_triage_retry {
        bigint ticket_id PK, FK
        smallint ticket_triage_retry_attempts
        timestamptz ticket_triage_retry_next_attempt_at
        varchar(500) ticket_triage_retry_last_error
        timestamptz ticket_triage_retry_updated_at
    }
    solution_article {
        bigint solution_article_id PK
        bigint category_id FK
        bigint created_by FK
        varchar(150) solution_article_title
        text solution_article_content
        timestamptz solution_article_created_at
        boolean solution_article_active "borrado logico"
    }
    solution_suggestion {
        bigint solution_suggestion_id PK
        bigint ticket_id FK
        bigint article_id FK "una de las dos fuentes"
        bigint similar_ticket_id FK "una de las dos fuentes"
        numeric solution_suggestion_similarity_score
        boolean solution_suggestion_accepted "nulo sin respuesta"
        timestamptz solution_suggestion_created_at
    }

    ticket ||--o{ agent_decision : "genera"
    user_account |o--o{ agent_decision : "revisa"
    ticket ||--o| ticket_triage_retry : "se reintenta"
    category ||--o{ solution_article : "agrupa"
    user_account ||--o{ solution_article : "escribe"
    ticket ||--o{ solution_suggestion : "recibe"
    ticket |o--o{ solution_suggestion : "similar a"
    solution_article |o--o{ solution_suggestion : "origina"
```
