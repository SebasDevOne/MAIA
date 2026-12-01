-- V6: nombres que identifican cada dato. La tabla app_user pasa a llamarse user_account y las columnas propias
-- llevan el nombre de su tabla (user_id, ticket_title, category_name). Las llaves foraneas que ya identificaban a su
-- destino (role_id, ticket_id, ...) se conservan. Solo renombra: no se pierde ningun dato.
-- PostgreSQL actualiza solo las llaves, indices y restricciones que usan estas columnas.

ALTER TABLE app_user RENAME TO user_account;
ALTER SEQUENCE app_user_id_seq RENAME TO user_account_user_id_seq;
ALTER TABLE user_account RENAME CONSTRAINT app_user_pkey TO user_account_pkey;
ALTER TABLE user_account RENAME CONSTRAINT app_user_role_id_fkey TO user_account_role_id_fkey;
ALTER INDEX ux_app_user_email RENAME TO ux_user_account_email;
ALTER INDEX ix_app_user_role RENAME TO ix_user_account_role;

-- agent_decision
ALTER TABLE agent_decision RENAME COLUMN id TO agent_decision_id;
ALTER TABLE agent_decision RENAME COLUMN type TO agent_decision_type;
ALTER TABLE agent_decision RENAME COLUMN justification TO agent_decision_justification;
ALTER TABLE agent_decision RENAME COLUMN confidence TO agent_decision_confidence;
ALTER TABLE agent_decision RENAME COLUMN review_status TO agent_decision_review_status;
ALTER TABLE agent_decision RENAME COLUMN payload TO agent_decision_payload;
ALTER TABLE agent_decision RENAME COLUMN review_correction TO agent_decision_review_correction;
ALTER TABLE agent_decision RENAME COLUMN reviewed_at TO agent_decision_reviewed_at;
ALTER TABLE agent_decision RENAME COLUMN created_at TO agent_decision_created_at;

-- agent_setting
ALTER TABLE agent_setting RENAME COLUMN setting_key TO agent_setting_key;
ALTER TABLE agent_setting RENAME COLUMN setting_value TO agent_setting_value;
ALTER TABLE agent_setting RENAME COLUMN description TO agent_setting_description;
ALTER TABLE agent_setting RENAME COLUMN updated_at TO agent_setting_updated_at;

-- user_account
ALTER TABLE user_account RENAME COLUMN id TO user_id;
ALTER TABLE user_account RENAME COLUMN full_name TO user_full_name;
ALTER TABLE user_account RENAME COLUMN email TO user_email;
ALTER TABLE user_account RENAME COLUMN phone TO user_phone;
ALTER TABLE user_account RENAME COLUMN password_hash TO user_password_hash;
ALTER TABLE user_account RENAME COLUMN active TO user_active;
ALTER TABLE user_account RENAME COLUMN created_at TO user_created_at;

-- category
ALTER TABLE category RENAME COLUMN id TO category_id;
ALTER TABLE category RENAME COLUMN name TO category_name;
ALTER TABLE category RENAME COLUMN description TO category_description;
ALTER TABLE category RENAME COLUMN min_support_level TO category_min_support_level;
ALTER TABLE category RENAME COLUMN active TO category_active;

-- customer
ALTER TABLE customer RENAME COLUMN id TO customer_id;
ALTER TABLE customer RENAME COLUMN name TO customer_name;
ALTER TABLE customer RENAME COLUMN tax_id TO customer_tax_id;
ALTER TABLE customer RENAME COLUMN active TO customer_active;

-- customer_type
ALTER TABLE customer_type RENAME COLUMN id TO customer_type_id;
ALTER TABLE customer_type RENAME COLUMN name TO customer_type_name;
ALTER TABLE customer_type RENAME COLUMN priority_factor TO customer_type_priority_factor;
ALTER TABLE customer_type RENAME COLUMN active TO customer_type_active;

-- device
ALTER TABLE device RENAME COLUMN id TO device_id;
ALTER TABLE device RENAME COLUMN push_token TO device_push_token;
ALTER TABLE device RENAME COLUMN platform TO device_platform;
ALTER TABLE device RENAME COLUMN active TO device_active;

-- notification
ALTER TABLE notification RENAME COLUMN id TO notification_id;
ALTER TABLE notification RENAME COLUMN type TO notification_type;
ALTER TABLE notification RENAME COLUMN message TO notification_message;
ALTER TABLE notification RENAME COLUMN is_read TO notification_is_read;
ALTER TABLE notification RENAME COLUMN created_at TO notification_created_at;

-- priority
ALTER TABLE priority RENAME COLUMN id TO priority_id;
ALTER TABLE priority RENAME COLUMN name TO priority_name;
ALTER TABLE priority RENAME COLUMN level TO priority_level;
ALTER TABLE priority RENAME COLUMN min_score TO priority_min_score;
ALTER TABLE priority RENAME COLUMN max_score TO priority_max_score;

-- refresh_token
ALTER TABLE refresh_token RENAME COLUMN id TO refresh_token_id;
ALTER TABLE refresh_token RENAME COLUMN session_id TO refresh_token_session_id;
ALTER TABLE refresh_token RENAME COLUMN token_hash TO refresh_token_hash;
ALTER TABLE refresh_token RENAME COLUMN expires_at TO refresh_token_expires_at;
ALTER TABLE refresh_token RENAME COLUMN revoked_at TO refresh_token_revoked_at;

-- role
ALTER TABLE role RENAME COLUMN id TO role_id;
ALTER TABLE role RENAME COLUMN name TO role_name;
ALTER TABLE role RENAME COLUMN description TO role_description;
ALTER TABLE role RENAME COLUMN active TO role_active;

-- sla_policy
ALTER TABLE sla_policy RENAME COLUMN id TO sla_policy_id;
ALTER TABLE sla_policy RENAME COLUMN response_minutes TO sla_policy_response_minutes;
ALTER TABLE sla_policy RENAME COLUMN resolution_minutes TO sla_policy_resolution_minutes;
ALTER TABLE sla_policy RENAME COLUMN alert_threshold_pct TO sla_policy_alert_threshold_pct;
ALTER TABLE sla_policy RENAME COLUMN escalation_threshold_pct TO sla_policy_escalation_threshold_pct;
ALTER TABLE sla_policy RENAME COLUMN max_auto_reassignments TO sla_policy_max_auto_reassignments;

-- solution_article
ALTER TABLE solution_article RENAME COLUMN id TO solution_article_id;
ALTER TABLE solution_article RENAME COLUMN title TO solution_article_title;
ALTER TABLE solution_article RENAME COLUMN content TO solution_article_content;
ALTER TABLE solution_article RENAME COLUMN created_at TO solution_article_created_at;
ALTER TABLE solution_article RENAME COLUMN active TO solution_article_active;

-- solution_suggestion
ALTER TABLE solution_suggestion RENAME COLUMN id TO solution_suggestion_id;
ALTER TABLE solution_suggestion RENAME COLUMN similarity_score TO solution_suggestion_similarity_score;
ALTER TABLE solution_suggestion RENAME COLUMN accepted TO solution_suggestion_accepted;
ALTER TABLE solution_suggestion RENAME COLUMN created_at TO solution_suggestion_created_at;

-- technician
ALTER TABLE technician RENAME COLUMN support_level TO technician_support_level;
ALTER TABLE technician RENAME COLUMN max_capacity TO technician_max_capacity;
ALTER TABLE technician RENAME COLUMN available TO technician_available;

-- technician_skill
ALTER TABLE technician_skill RENAME COLUMN skill_level TO technician_skill_level;
ALTER TABLE technician_skill RENAME COLUMN active TO technician_skill_active;

-- ticket
ALTER TABLE ticket RENAME COLUMN id TO ticket_id;
ALTER TABLE ticket RENAME COLUMN code TO ticket_code;
ALTER TABLE ticket RENAME COLUMN title TO ticket_title;
ALTER TABLE ticket RENAME COLUMN description TO ticket_description;
ALTER TABLE ticket RENAME COLUMN urgency TO ticket_urgency;
ALTER TABLE ticket RENAME COLUMN impact TO ticket_impact;
ALTER TABLE ticket RENAME COLUMN priority_score TO ticket_priority_score;
ALTER TABLE ticket RENAME COLUMN required_support_level TO ticket_required_support_level;
ALTER TABLE ticket RENAME COLUMN auto_reassignment_count TO ticket_auto_reassignment_count;
ALTER TABLE ticket RENAME COLUMN requires_review TO ticket_requires_review;
ALTER TABLE ticket RENAME COLUMN solution TO ticket_solution;
ALTER TABLE ticket RENAME COLUMN created_at TO ticket_created_at;
ALTER TABLE ticket RENAME COLUMN updated_at TO ticket_updated_at;
ALTER TABLE ticket RENAME COLUMN resolved_at TO ticket_resolved_at;
ALTER TABLE ticket RENAME COLUMN closed_at TO ticket_closed_at;
ALTER TABLE ticket RENAME COLUMN active TO ticket_active;
ALTER TABLE ticket RENAME COLUMN version TO ticket_version;

-- ticket_assignment
ALTER TABLE ticket_assignment RENAME COLUMN id TO ticket_assignment_id;
ALTER TABLE ticket_assignment RENAME COLUMN assigned_at TO ticket_assignment_assigned_at;
ALTER TABLE ticket_assignment RENAME COLUMN ended_at TO ticket_assignment_ended_at;
ALTER TABLE ticket_assignment RENAME COLUMN end_reason TO ticket_assignment_end_reason;

-- ticket_comment
ALTER TABLE ticket_comment RENAME COLUMN id TO ticket_comment_id;
ALTER TABLE ticket_comment RENAME COLUMN content TO ticket_comment_content;
ALTER TABLE ticket_comment RENAME COLUMN is_internal TO ticket_comment_is_internal;
ALTER TABLE ticket_comment RENAME COLUMN created_at TO ticket_comment_created_at;
ALTER TABLE ticket_comment RENAME COLUMN active TO ticket_comment_active;

-- ticket_sla
ALTER TABLE ticket_sla RENAME COLUMN response_due_at TO ticket_sla_response_due_at;
ALTER TABLE ticket_sla RENAME COLUMN resolution_due_at TO ticket_sla_resolution_due_at;
ALTER TABLE ticket_sla RENAME COLUMN first_response_at TO ticket_sla_first_response_at;
ALTER TABLE ticket_sla RENAME COLUMN at_risk TO ticket_sla_at_risk;
ALTER TABLE ticket_sla RENAME COLUMN breached TO ticket_sla_breached;
ALTER TABLE ticket_sla RENAME COLUMN last_evaluated_at TO ticket_sla_last_evaluated_at;

-- ticket_status
ALTER TABLE ticket_status RENAME COLUMN id TO ticket_status_id;
ALTER TABLE ticket_status RENAME COLUMN name TO ticket_status_name;
ALTER TABLE ticket_status RENAME COLUMN is_final TO ticket_status_is_final;

-- ticket_status_history
ALTER TABLE ticket_status_history RENAME COLUMN id TO ticket_status_history_id;
ALTER TABLE ticket_status_history RENAME COLUMN reason TO ticket_status_history_reason;
ALTER TABLE ticket_status_history RENAME COLUMN created_at TO ticket_status_history_created_at;

-- ticket_status_transition
ALTER TABLE ticket_status_transition RENAME COLUMN actor TO ticket_status_transition_actor;

-- ticket_triage_retry
ALTER TABLE ticket_triage_retry RENAME COLUMN attempts TO ticket_triage_retry_attempts;
ALTER TABLE ticket_triage_retry RENAME COLUMN next_attempt_at TO ticket_triage_retry_next_attempt_at;
ALTER TABLE ticket_triage_retry RENAME COLUMN last_error TO ticket_triage_retry_last_error;
ALTER TABLE ticket_triage_retry RENAME COLUMN updated_at TO ticket_triage_retry_updated_at;
