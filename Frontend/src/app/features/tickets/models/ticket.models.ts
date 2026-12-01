import { PriorityName, TicketStatus } from '@shared/domain/enums';

/** `POST /api/tickets` (201). */
export interface CreatedTicket {
  id: number;
  code: string;
  status: TicketStatus;
  title: string;
  description: string;
}

export interface CreateTicketRequest {
  title: string;
  description: string;
}

/** Fila de `GET /api/tickets/mine`. */
export interface MyTicket {
  id: number;
  code: string;
  title: string;
  status: TicketStatus;
  priority: PriorityName | null;
  createdAt: string;
  updatedAt: string;
}

/** Fila de `GET /api/tickets`. */
export interface TicketSummary {
  id: number;
  code: string;
  title: string;
  status: TicketStatus;
  priority: PriorityName | null;
  categoryId: number | null;
  categoryName: string | null;
  requesterName: string;
  technicianId: number | null;
  technicianName: string | null;
  requiresReview: boolean;
  resolutionDueAt: string | null;
  atRisk: boolean;
  breached: boolean;
  createdAt: string;
  updatedAt: string;
}

export type TicketSort = 'recent' | 'priority' | 'due';

/** Filtros de `GET /api/tickets`. */
export interface TicketFilter {
  status: TicketStatus | null;
  priority: PriorityName | null;
  categoryId: number | null;
  technicianId: number | null;
  unassigned: boolean | null;
  requiresReview: boolean | null;
  atRisk: boolean | null;
  breached: boolean | null;
  q: string | null;
  sort: TicketSort | null;
}

export const EMPTY_FILTER: TicketFilter = {
  status: null,
  priority: null,
  categoryId: null,
  technicianId: null,
  unassigned: null,
  requiresReview: null,
  atRisk: null,
  breached: null,
  q: null,
  sort: null,
};

export interface TicketActions {
  /** Estados a los que el usuario actual puede llevar el ticket. Los botones salen de aquí. */
  statuses: TicketStatus[];
  canChangePriority: boolean;
  canAssign: boolean;
  canComment: boolean;
  canCommentInternally: boolean;
  canUseSuggestions: boolean;
}

export interface TicketSla {
  responseDueAt: string | null;
  resolutionDueAt: string | null;
  firstResponseAt: string | null;
  atRisk: boolean;
  breached: boolean;
}

/** `GET /api/tickets/{id}` (también lo devuelven los PUT de estado y prioridad). */
export interface TicketDetail {
  id: number;
  code: string;
  title: string;
  description: string;
  status: TicketStatus;
  priorityId: number | null;
  priority: PriorityName | null;
  categoryId: number | null;
  categoryName: string | null;
  requester: {
    id: number;
    fullName: string;
    email: string;
    customerId: number | null;
    customerName: string | null;
  };
  technician: { id: number; fullName: string } | null;
  solution: string | null;
  requiresReview: boolean;
  sla: TicketSla | null;
  createdAt: string;
  updatedAt: string;
  resolvedAt: string | null;
  closedAt: string | null;
  actions: TicketActions;
}

export interface TicketHistoryEntry {
  id: number;
  fromStatus: TicketStatus | null;
  toStatus: TicketStatus;
  changedByName: string | null;
  byAgent: boolean;
  decisionId: number | null;
  reason: string | null;
  createdAt: string;
}

export interface TicketComment {
  id: number;
  authorId: number;
  authorName: string;
  authorRole: string;
  content: string;
  internal: boolean;
  createdAt: string;
}

/** Sugerencia de solución: trae `articleId` o `similarTicketId`, nunca los dos. */
export interface TicketSuggestion {
  id: number;
  ticketId: number;
  articleId: number | null;
  similarTicketId: number | null;
  title: string;
  snippet: string;
  /** Puntaje de similitud; no es un porcentaje. */
  score: number;
  accepted: boolean | null;
  createdAt: string;
}

export interface StatusChangeRequest {
  status: TicketStatus;
  solution?: string;
  reason?: string;
}

export interface PriorityChangeRequest {
  priorityId: number;
  reason?: string;
}

export interface NewComment {
  content: string;
  internal: boolean;
}
