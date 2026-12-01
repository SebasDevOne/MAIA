import { IconName } from '@shared/ui/icon';

/**
 * Único lugar con la etiqueta en español, el tono de color y el icono de cada enum.
 * El tono nunca va solo: siempre acompaña a la etiqueta (y al icono), así el color no es el único
 * portador del significado. Los valores desconocidos caen en el caso de respaldo.
 */
export type Tone = 'neutral' | 'info' | 'success' | 'warning' | 'danger';

export interface EnumMeta {
  label: string;
  tone: Tone;
  icon: IconName;
}

const STATUS: Record<string, EnumMeta> = {
  NEW: { label: 'Nuevo', tone: 'info', icon: 'sparkle' },
  IN_TRIAGE: { label: 'En clasificación', tone: 'info', icon: 'sort' },
  ASSIGNED: { label: 'Asignado', tone: 'neutral', icon: 'user' },
  IN_PROGRESS: { label: 'En atención', tone: 'warning', icon: 'play' },
  ESCALATED: { label: 'Escalado', tone: 'danger', icon: 'arrow-up' },
  RESOLVED: { label: 'Resuelto', tone: 'success', icon: 'check' },
  CLOSED: { label: 'Cerrado', tone: 'neutral', icon: 'lock' },
  REOPENED: { label: 'Reabierto', tone: 'warning', icon: 'refresh' },
};

const PRIORITY: Record<string, EnumMeta> = {
  LOW: { label: 'Baja', tone: 'neutral', icon: 'chevron-down' },
  MEDIUM: { label: 'Media', tone: 'info', icon: 'minus' },
  HIGH: { label: 'Alta', tone: 'warning', icon: 'chevron-up' },
  CRITICAL: { label: 'Crítica', tone: 'danger', icon: 'alert' },
};

const ROLE: Record<string, EnumMeta> = {
  ADMIN: { label: 'Administrador', tone: 'danger', icon: 'shield' },
  SUPERVISOR: { label: 'Supervisor', tone: 'info', icon: 'eye' },
  TECHNICIAN: { label: 'Técnico', tone: 'warning', icon: 'wrench' },
  CUSTOMER: { label: 'Cliente', tone: 'neutral', icon: 'user' },
};

const NOTIFICATION: Record<string, EnumMeta> = {
  ASSIGNMENT: { label: 'Asignación', tone: 'info', icon: 'user' },
  ESCALATION: { label: 'Escalamiento', tone: 'danger', icon: 'arrow-up' },
  SLA_ALERT: { label: 'Alerta de SLA', tone: 'warning', icon: 'clock' },
};

function lookup(table: Record<string, EnumMeta>, value: string | null | undefined): EnumMeta {
  if (value && Object.hasOwn(table, value)) return table[value];
  return { label: value ? value : 'Sin dato', tone: 'neutral', icon: 'help' };
}

export const statusMeta = (v: string | null | undefined) => lookup(STATUS, v);
export const priorityMeta = (v: string | null | undefined) =>
  v
    ? lookup(PRIORITY, v)
    : { label: 'Sin prioridad', tone: 'neutral' as Tone, icon: 'help' as IconName };
export const roleMeta = (v: string | null | undefined) => lookup(ROLE, v);
export const notificationMeta = (v: string | null | undefined) => lookup(NOTIFICATION, v);

export const statusLabel = (v: string | null | undefined) => statusMeta(v).label;
export const priorityLabel = (v: string | null | undefined) => priorityMeta(v).label;
export const roleLabel = (v: string | null | undefined) => roleMeta(v).label;
