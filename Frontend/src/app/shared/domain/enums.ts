export const ROLES = ['ADMIN', 'SUPERVISOR', 'TECHNICIAN', 'CUSTOMER'] as const;
export type RoleName = (typeof ROLES)[number];

export const TICKET_STATUSES = [
  'NEW',
  'IN_TRIAGE',
  'ASSIGNED',
  'IN_PROGRESS',
  'ESCALATED',
  'RESOLVED',
  'CLOSED',
  'REOPENED',
] as const;
export type TicketStatus = (typeof TICKET_STATUSES)[number];

/** Orden ascendente. Rangos de puntaje: [0,6) [6,12) [12,20) [20,38). */
export const PRIORITY_NAMES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'] as const;
export type PriorityName = (typeof PRIORITY_NAMES)[number];

export const NOTIFICATION_TYPES = ['ASSIGNMENT', 'ESCALATION', 'SLA_ALERT'] as const;
export type NotificationType = (typeof NOTIFICATION_TYPES)[number];

export function isRole(value: unknown): value is RoleName {
  return typeof value === 'string' && (ROLES as readonly string[]).includes(value);
}

export function isTicketStatus(value: unknown): value is TicketStatus {
  return typeof value === 'string' && (TICKET_STATUSES as readonly string[]).includes(value);
}
